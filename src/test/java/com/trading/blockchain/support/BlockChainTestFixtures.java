package com.trading.blockchain.support;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * 【職責】載入 {@code docs/test-data/{domain}/{CASE-ID}.json} 情境參數（EOS {@code testing.md} §Fixture）。
 * <p>【技巧】Gradle 測試的工作目錄＝專案根，直接用相對路徑讀檔；找不到檔案就讓測試失敗，不默默用預設值。
 * <p>【概念】初始餘額、執行緒數、每筆金額、預期成功筆數都放 JSON，改情境不必改 Java。
 */
public final class BlockChainTestFixtures {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final Path ROOT = Path.of("docs", "test-data");

    private BlockChainTestFixtures() {
    }

    /**
     * 讀取一個 Case 的 fixture。
     *
     * @param domain 子目錄（如 {@code wallet}、{@code order}、{@code transfer}）
     * @param caseId Case ID（檔名不含副檔名）
     * @return JSON 根節點
     */
    public static JsonNode load(String domain, String caseId) {
        Path file = ROOT.resolve(domain).resolve(caseId + ".json");
        try {
            return MAPPER.readTree(Files.readString(file, StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new IllegalStateException("cannot read fixture " + file.toAbsolutePath(), e);
        }
    }
}
