package com.digitalmall.common;

import com.digitalmall.vo.OrderDetailVO;
import com.digitalmall.vo.OrderVO;

import java.time.Duration;
import java.time.LocalDateTime;

/**
 * 待付款订单的支付倒计时计算。
 *
 * <p>为什么要放服务端算：关单阈值在 {@code order.timeout.minutes} 里，前端若写死 30 分钟，
 * 配置一改（演示时常调成 1 分钟）倒计时就和真实关单时间对不上了；而且直接用浏览器本地时间
 * 减下单时间，客户端时钟不准的人会看到「明明还没到点却显示已超时」。
 *
 * <p>所以下发给前端的是两个值：{@code payDeadline}（展示「请于 17:23 前支付」）与
 * {@code payRemainingSeconds}（当前还剩多少秒，前端只在这个基数上本地递减）。
 *
 * <p>已超时统一返回 0，不返回负数——负数会让前端格式化成「-01:-30」这种明显是 bug 的文案。
 */
public final class PayDeadline {

    /** 待付款 */
    private static final int STATUS_PENDING = 0;

    private PayDeadline() {
    }

    /** 支付截止时间；createdTime 为空时返回 null */
    public static LocalDateTime deadline(LocalDateTime createdTime, int timeoutMinutes) {
        return createdTime == null ? null : createdTime.plusMinutes(timeoutMinutes);
    }

    /** 剩余支付秒数；已超时或时间缺失返回 0 */
    public static int remainingSeconds(LocalDateTime createdTime, LocalDateTime now, int timeoutMinutes) {
        if (createdTime == null) {
            return 0;
        }
        long seconds = Duration.between(now, createdTime.plusMinutes(timeoutMinutes)).getSeconds();
        return seconds > 0 ? (int) seconds : 0;
    }

    /** 给列表项填充倒计时字段；非待付款订单不填（前端据 null 判断是否展示） */
    public static void fill(OrderVO vo, int timeoutMinutes) {
        if (vo == null || !isPending(vo.getStatus()) || vo.getCreatedTime() == null) {
            return;
        }
        vo.setPayDeadline(deadline(vo.getCreatedTime(), timeoutMinutes));
        vo.setPayRemainingSeconds(remainingSeconds(vo.getCreatedTime(), LocalDateTime.now(), timeoutMinutes));
    }

    /** 给详情填充倒计时字段 */
    public static void fill(OrderDetailVO vo, int timeoutMinutes) {
        if (vo == null || !isPending(vo.getStatus()) || vo.getCreatedTime() == null) {
            return;
        }
        vo.setPayDeadline(deadline(vo.getCreatedTime(), timeoutMinutes));
        vo.setPayRemainingSeconds(remainingSeconds(vo.getCreatedTime(), LocalDateTime.now(), timeoutMinutes));
    }

    private static boolean isPending(Integer status) {
        return status != null && status == STATUS_PENDING;
    }
}
