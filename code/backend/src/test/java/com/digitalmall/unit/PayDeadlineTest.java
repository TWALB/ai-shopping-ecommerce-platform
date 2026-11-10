package com.digitalmall.unit;

import com.digitalmall.common.PayDeadline;
import com.digitalmall.vo.OrderDetailVO;
import com.digitalmall.vo.OrderVO;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 支付倒计时的计算规则（纯函数，无外部依赖）。
 *
 * <p>这段逻辑是「提示」与「真实关单」之间唯一的对齐点：前端只负责递减，
 * 基数与截止时间都来自这里。算错的表现很难看——按钮写着还能付，订单已经被关了；
 * 或者倒计时显示「-00:30」。
 */
class PayDeadlineTest {

    private static final int TIMEOUT_MINUTES = 30;
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 11, 10, 17, 0, 0);

    @Test
    @DisplayName("刚下单：剩余时间等于完整阈值")
    void fullWindowWhenJustCreated() {
        assertThat(PayDeadline.remainingSeconds(NOW, NOW, TIMEOUT_MINUTES)).isEqualTo(1800);
    }

    @Test
    @DisplayName("下单 10 分钟：剩余 20 分钟")
    void countsDownNormally() {
        assertThat(PayDeadline.remainingSeconds(NOW.minusMinutes(10), NOW, TIMEOUT_MINUTES))
                .isEqualTo(1200);
    }

    @Test
    @DisplayName("最后一分钟：剩余 30 秒，仍然大于 0")
    void lastMinuteIsStillPayable() {
        LocalDateTime created = NOW.minusMinutes(TIMEOUT_MINUTES).plusSeconds(30);
        assertThat(PayDeadline.remainingSeconds(created, NOW, TIMEOUT_MINUTES)).isEqualTo(30);
    }

    @Test
    @DisplayName("正好到点：返回 0，不能返回负数")
    void exactlyAtDeadlineIsZero() {
        assertThat(PayDeadline.remainingSeconds(NOW.minusMinutes(TIMEOUT_MINUTES), NOW, TIMEOUT_MINUTES))
                .isZero();
    }

    @Test
    @DisplayName("已超时 35 分钟：仍返回 0（负数会渲染成 -05:00 这种明显 bug）")
    void expiredNeverReturnsNegative() {
        assertThat(PayDeadline.remainingSeconds(NOW.minusMinutes(TIMEOUT_MINUTES + 5), NOW, TIMEOUT_MINUTES))
                .isZero();
    }

    @Test
    @DisplayName("下单时间缺失：返回 0 而不是抛异常")
    void nullCreatedTimeIsZero() {
        assertThat(PayDeadline.remainingSeconds(null, NOW, TIMEOUT_MINUTES)).isZero();
        assertThat(PayDeadline.deadline(null, TIMEOUT_MINUTES)).isNull();
    }

    @Test
    @DisplayName("列表项：待付款订单填充截止时间与剩余秒数")
    void fillsPendingOrder() {
        OrderVO vo = new OrderVO();
        vo.setStatus(0);
        vo.setCreatedTime(LocalDateTime.now().minusMinutes(10));

        PayDeadline.fill(vo, TIMEOUT_MINUTES);

        assertThat(vo.getPayDeadline()).isNotNull();
        assertThat(vo.getPayRemainingSeconds()).isBetween(1195, 1200);
    }

    @Test
    @DisplayName("列表项：非待付款订单不填充（前端据 null 决定不展示倒计时）")
    void leavesNonPendingOrderAlone() {
        for (int status : new int[]{1, 2, 3, 4, 5}) {
            OrderVO vo = new OrderVO();
            vo.setStatus(status);
            vo.setCreatedTime(LocalDateTime.now().minusMinutes(5));

            PayDeadline.fill(vo, TIMEOUT_MINUTES);

            assertThat(vo.getPayDeadline()).as("status=%d 不该有支付截止时间", status).isNull();
            assertThat(vo.getPayRemainingSeconds()).as("status=%d 不该有剩余秒数", status).isNull();
        }
    }

    @Test
    @DisplayName("详情：待付款订单同样填充，且与列表口径一致")
    void fillsPendingOrderDetail() {
        OrderDetailVO vo = new OrderDetailVO();
        vo.setStatus(0);
        vo.setCreatedTime(LocalDateTime.now().minusMinutes(29));

        PayDeadline.fill(vo, TIMEOUT_MINUTES);

        assertThat(vo.getPayDeadline()).isNotNull();
        // 只剩 1 分钟，允许 5 秒执行误差
        assertThat(vo.getPayRemainingSeconds()).isBetween(55, 60);
    }
}
