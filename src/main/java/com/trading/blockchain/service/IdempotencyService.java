package com.trading.blockchain.service;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;
import com.trading.blockchain.domain.IdempotencyKey;
import com.trading.blockchain.repository.IdempotencyKeyRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;
import java.util.function.Supplier;

/**
 * 【職責】冪等鍵查詢與落庫，避免重複提交造成重複扣款。
 */
@Service
public class IdempotencyService {

    private final IdempotencyKeyRepository repository;
    private final ObjectMapper objectMapper;

    public IdempotencyService(IdempotencyKeyRepository repository, ObjectMapper objectMapper) {
        this.repository = repository;
        this.objectMapper = objectMapper;
    }

    /**
     * 查既有回應。
     */
    @Transactional(readOnly = true)
    public Optional<IdempotencyKey> find(String requestKey) {
        if (requestKey == null || requestKey.isBlank()) {
            return Optional.empty();
        }
        return repository.findByRequestKey(requestKey);
    }

    /**
     * 在同一個交易內「先佔 key → 執行 → 回填回應」。
     * <p>【技巧】先 {@code saveAndFlush} 一列空回應的 key：唯一索引讓同 key 的併發請求在 INSERT 這一步排隊，
     * 前者 commit 後，後者拿到 {@link org.springframework.dao.DataIntegrityViolationException}、整筆回滾，
     * 由 Controller 用 {@link #find(String)} 回放前者的回應。action 失敗（如餘額不足）時連同佔位一起回滾，
     * 客戶端可用同一個 key 重試。
     * <p>【概念】修前是「先查 → 做事 → 最後存 key」：循序重送正確，但 N 個併發請求會同時穿過「先查」，
     * 各做一次（下單建出多張、入金入多次）。
     *
     * @param requestKey Idempotency-Key；空白＝不做冪等，直接執行
     * @param status     要記錄的 HTTP 狀態碼
     * @param action     實際業務動作（會加入本交易）
     * @return action 的回應
     */
    @Transactional
    public <T> T execute(String requestKey, int status, Supplier<T> action) {
        if (requestKey == null || requestKey.isBlank()) {
            return action.get();
        }
        // 1) 先佔 key：同 key 的併發請求在這裡被唯一索引擋住
        IdempotencyKey claim = repository.saveAndFlush(new IdempotencyKey(requestKey, status, ""));
        // 2) 執行業務；失敗則整筆（含佔位）回滾
        T body = action.get();
        // 3) 回填回應，與業務資料一起 commit
        claim.setResponseBody(toJson(body));
        return body;
    }

    private String toJson(Object body) {
        try {
            return objectMapper.writeValueAsString(body);
        } catch (JacksonException e) {
            throw new IllegalStateException("cannot serialize idempotent response", e);
        }
    }

    /**
     * 反序列化已存回應。
     */
    public <T> T readBody(IdempotencyKey key, Class<T> type) {
        try {
            return objectMapper.readValue(key.getResponseBody(), type);
        } catch (JacksonException e) {
            throw new IllegalStateException("cannot deserialize idempotent response", e);
        }
    }
}
