package com.digitalmall.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 订单列表项
 */
@Data
public class OrderVO {

    private Long id;

    private String orderNo;

    private Long shopId;

    private String shopName;

    /** 0待付款 1待发货 2待收货 3已完成 4已取消 5售后中 */
    private Integer status;

    private BigDecimal totalAmount;

    private BigDecimal freightAmount;

    private BigDecimal payAmount;

    /** 商品件数 */
    private Integer itemCount;

    /** 首图 */
    private String firstImage;

    /** 首件商品名（快照）：列表里认得出买的是哪件，不必点进详情 */
    private String firstItemName;

    /** 已提交评价条数（0 表示未评价） */
    private Integer commented;

    private LocalDateTime createdTime;

    /**
     * 支付截止时间（仅待付款订单有值）：createdTime + order.timeout.minutes。
     * 给前端展示「请于 xx:xx 前支付」，同时作为倒计时的权威依据。
     */
    private LocalDateTime payDeadline;

    /**
     * 剩余支付秒数（仅待付款订单有值，已超时为 0）。
     * 由服务端用同一个时钟算出，前端只做本地递减——避免前端硬编码 30 分钟、
     * 或客户端时钟不准导致倒计时与真实关单时间对不上。
     */
    private Integer payRemainingSeconds;
}
