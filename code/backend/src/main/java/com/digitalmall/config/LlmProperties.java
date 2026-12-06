package com.digitalmall.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 大模型导购配置（OpenAI 兼容接口）
 * api-key 未填写（或仍为占位符）时，导购自动降级为本地检索 + 模板回答模式
 */
@Data
@Component
@ConfigurationProperties(prefix = "llm")
public class LlmProperties {

    private String baseUrl = "https://ark.cn-beijing.volces.com/api/v3";

    private String apiKey = "your-api-key";

    private String model = "doubao-pro-32k";

    private String embeddingModel = "doubao-embedding";

    private Double temperature = 0.3;

    /** 向量库参数（TTL 与自愈巡检） */
    private Vector vector = new Vector();

    /**
     * 是否启用真实大模型（api-key 为空/占位符则关闭）
     */
    public boolean available() {
        return apiKey != null
                && !apiKey.isBlank()
                && !"your-api-key".equalsIgnoreCase(apiKey.trim());
    }

    /**
     * 向量库参数。
     *
     * <p>TTL 必须有：Redis 里存的是纯缓存，留着永不回收的键没意义；但 TTL 一到键就静默消失，
     * 页面会从「已就绪」变回「未就绪」，所以还要有自愈巡检负责续期和补建，
     * 不能指望人工记得重建。
     */
    @Data
    public static class Vector {

        /** 向量键有效期（天）；<=0 表示不设过期。默认 30 天，配合巡检自动续期 */
        private int ttlDays = 30;

        /** 自愈巡检间隔（毫秒）：补齐缺失向量、把已有向量续期到满额。默认 6 小时 */
        private long healIntervalMs = 21_600_000L;

        /** 启动后首次巡检延迟（毫秒）：等服务就绪、避开启动期 SQL 争用 */
        private long healInitialDelayMs = 120_000L;
    }
}
