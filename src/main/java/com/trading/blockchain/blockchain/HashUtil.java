package com.trading.blockchain.blockchain;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/**
 * 【職責】SHA-256 雜湊工具（教學 Hash Chain）。
 * <p>【技巧】固定 UTF-8；輸出小寫 hex。
 */
public final class HashUtil {

    private HashUtil() {
    }

    /**
     * 計算 SHA-256 hex。
     *
     * @param data 原始字串
     * @return 64 字元 hex
     */
    public static String sha256(String data) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(data.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 not available", e);
        }
    }
}
