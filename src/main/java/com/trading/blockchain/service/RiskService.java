package com.trading.blockchain.service;

import com.trading.blockchain.config.TradingProperties;
import com.trading.blockchain.domain.OrderSide;
import com.trading.blockchain.domain.TradingAccount;
import com.trading.blockchain.domain.AccountStatus;
import com.trading.blockchain.domain.Wallet;
import com.trading.blockchain.repository.TradingAccountRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * 【職責】交易前風控：帳戶狀態、最小量、名目上限、可用餘額。
 * <p>【概念】買單檢查 quote 可用；賣單檢查 base 可用。
 */
@Service
public class RiskService {

    private final TradingProperties properties;
    private final TradingAccountRepository tradingAccountRepository;
    private final WalletService walletService;

    public RiskService(TradingProperties properties,
                       TradingAccountRepository tradingAccountRepository,
                       WalletService walletService) {
        this.properties = properties;
        this.tradingAccountRepository = tradingAccountRepository;
        this.walletService = walletService;
    }

    /**
     * 下單前驗證並回傳需凍結資產代碼與數量。
     *
     * @return FreezeSpec
     */
    @Transactional(readOnly = true)
    public FreezeSpec validateAndFreezeSpec(Long accountId, String symbol, OrderSide side,
                                            BigDecimal price, BigDecimal quantity) {
        TradingAccount account = tradingAccountRepository.findById(accountId)
                .orElseThrow(() -> new IllegalArgumentException("account not found"));
        if (account.getStatus() != AccountStatus.ACTIVE) {
            throw new IllegalArgumentException("account not active");
        }
        if (quantity.compareTo(properties.risk().minOrderQuantity()) < 0) {
            throw new IllegalArgumentException("quantity below minimum");
        }
        BigDecimal notional = price.multiply(quantity).setScale(8, RoundingMode.HALF_UP);
        if (notional.compareTo(properties.risk().maxOrderNotional()) > 0) {
            throw new IllegalArgumentException("order notional exceeds risk limit");
        }
        String[] parts = splitSymbol(symbol);
        String base = parts[0];
        String quote = parts[1];
        if (side == OrderSide.BUY) {
            Wallet quoteWallet = walletService.getOrCreate(accountId, quote);
            if (quoteWallet.available().compareTo(notional) < 0) {
                throw new IllegalArgumentException("insufficient " + quote + " balance");
            }
            return new FreezeSpec(quote, notional);
        }
        Wallet baseWallet = walletService.getOrCreate(accountId, base);
        if (baseWallet.available().compareTo(quantity) < 0) {
            throw new IllegalArgumentException("insufficient " + base + " balance");
        }
        return new FreezeSpec(base, quantity);
    }

    /**
     * 拆解交易對，例如 BTC-USDT → [BTC, USDT]。
     */
    public static String[] splitSymbol(String symbol) {
        if (symbol == null || !symbol.contains("-")) {
            throw new IllegalArgumentException("symbol must be BASE-QUOTE");
        }
        String[] parts = symbol.split("-", 2);
        if (parts[0].isBlank() || parts[1].isBlank()) {
            throw new IllegalArgumentException("symbol must be BASE-QUOTE");
        }
        return parts;
    }

    /**
     * 凍結規格。
     */
    public record FreezeSpec(String asset, BigDecimal amount) {
    }
}
