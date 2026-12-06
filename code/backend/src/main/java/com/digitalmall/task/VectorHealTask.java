package com.digitalmall.task;

import com.digitalmall.service.ProductRetrievalService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 向量通路自愈巡检。
 *
 * <p>解决的正是「昨天还好好的，今天页面变未就绪」：向量键有 TTL，到期、Redis 重启、
 * 换了向量模型都会让键消失，而导购的语义召回只是静默降级到本地检索，没人会察觉，
 * 直到打开管理端才发现 0/N。
 *
 * <p>每轮只做两件事：给已有向量续期、给缺失的商品补建。已有向量不重算，
 * 所以正常情况下一轮巡检除了一百多次 EXISTS 之外没有任何模型调用。
 *
 * <p>参数在 {@code application.yml} 的 {@code llm.vector.*} 下调：
 * {@code heal-interval-ms} 控制间隔，{@code heal-initial-delay-ms} 控制启动后首次延迟。
 */
@Component
@Slf4j
@RequiredArgsConstructor
public class VectorHealTask {

    private final ProductRetrievalService retrievalService;

    @Scheduled(fixedDelayString = "${llm.vector.heal-interval-ms:21600000}",
            initialDelayString = "${llm.vector.heal-initial-delay-ms:120000}")
    public void heal() {
        try {
            int repaired = retrievalService.ensureVectors();
            if (repaired > 0) {
                log.info("[向量自愈] 本轮补建 {} 条商品向量，当前已建 {} 条",
                        repaired, retrievalService.vectorizedIds().size());
            }
        } catch (Exception e) {
            // 巡检失败不能影响其他调度任务，也不能让服务起不来
            log.warn("[向量自愈] 巡检失败：{}", e.getMessage());
        }
    }
}
