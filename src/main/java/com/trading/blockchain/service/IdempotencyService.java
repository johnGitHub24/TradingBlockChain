package com.trading.blockchain.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.trading.blockchain.domain.IdempotencyKey;
import com.trading.blockchain.repository.IdempotencyKeyRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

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
     * 儲存成功回應。
     */
    @Transactional
    public void save(String requestKey, int status, Object body) {
        if (requestKey == null || requestKey.isBlank()) {
            return;
        }
        try {
            String json = objectMapper.writeValueAsString(body);
            repository.save(new IdempotencyKey(requestKey, status, json));
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("cannot serialize idempotent response", e);
        }
    }

    /**
     * 反序列化已存回應。
     */
    public <T> T readBody(IdempotencyKey key, Class<T> type) {
        try {
            return objectMapper.readValue(key.getResponseBody(), type);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("cannot deserialize idempotent response", e);
        }
    }
}
