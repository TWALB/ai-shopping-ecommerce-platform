package com.digitalmall.task;

import com.digitalmall.service.OrderExpireService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 超时未支付订单自动关闭的定时入口。
 *
 * <p>默认每 5 分钟扫一次、超过 30 分钟仍待付款即关闭；两个值都能在 {@code application.yml}
 * 的 {@code order.timeout.*} 下调，不需要改代码。
 *
 * <p>用 {@code fixedDelay} 而不是 {@code fixedRate}：上一轮没跑完就不再叠加下一轮，
 * 避免库存积压时多个扫描线程抢同一批订单。
 *
 * <p>{@code order.timeout.enabled=false} 可整体关掉（例如只想手工触发时）。
 */
@Component
@Slf4j
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "order.timeout", name = "enabled", havingValue = "true", matchIfMissing = true)
public class OrderTimeoutTask {

    private final OrderExpireService orderExpireService;

    @Value("${order.timeout.minutes:30}")
    private int timeoutMinutes;

    @Scheduled(fixedDelayString = "${order.timeout.scan-interval-ms:300000}",
            initialDelayString = "${order.timeout.initial-delay-ms:60000}")
    public void closeExpiredOrders() {
        try {
            int closed = orderExpireService.closeExpired(timeoutMinutes);
            if (closed > 0) {
                log.info("[超时关单] 定时任务关闭 {} 笔订单", closed);
            }
        } catch (Exception e) {
            // 定时任务里抛异常会打断后续调度语义（日志刷屏但任务仍在），这里兜住并留痕
            log.error("[超时关单] 定时扫描失败：{}", e.getMessage(), e);
        }
    }
}
