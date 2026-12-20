package com.trading.blockchain.service;

import com.trading.blockchain.domain.ChainWriteLock;
import com.trading.blockchain.repository.ChainWriteLockRepository;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * 【職責】啟動時確保 {@link ChainWriteLock} 那唯一一列存在，之後所有寫入交易才有列可以鎖。
 * <p>【技巧】在 {@link ApplicationRunner} 階段（HTTP 尚未接流量）建立，避免第一批併發請求各自搶著建列；
 * 多實例同時啟動時，後到者撞主鍵直接忽略即可。
 * <p>【概念】鎖列本身沒有業務資料，只是互斥鎖的「把手」；存在與否不影響既有區塊。
 */
@Component
public class ChainWriteLockInitializer implements ApplicationRunner {

    private final ChainWriteLockRepository repository;
    private final TransactionTemplate tx;

    public ChainWriteLockInitializer(ChainWriteLockRepository repository, PlatformTransactionManager txManager) {
        this.repository = repository;
        this.tx = new TransactionTemplate(txManager);
    }

    /**
     * 不存在就建立鎖列。
     */
    @Override
    public void run(ApplicationArguments args) {
        try {
            tx.executeWithoutResult(status -> {
                if (!repository.existsById(ChainWriteLock.SINGLETON_ID)) {
                    repository.saveAndFlush(ChainWriteLock.singleton());
                }
            });
        } catch (DataIntegrityViolationException alreadyCreatedByAnotherInstance) {
            // 另一個實例剛建好：目的已達成
        }
    }
}
