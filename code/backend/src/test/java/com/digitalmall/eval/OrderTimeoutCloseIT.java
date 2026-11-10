package com.digitalmall.eval;

import com.digitalmall.service.OrderExpireService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;

import java.math.BigDecimal;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 超时关单在真实数据库上的行为验证（需要 MySQL）。
 *
 * <p>单测只能证明「调用序列对」，证明不了库存数字真的回到原位。这里造两笔真实订单：
 * 一笔下单于 31 分钟前（该关），一笔刚下单（不该关），共用同一条临时 SKU，
 * 跑一遍 {@code closeExpired(30)} 后核对：
 * <ul>
 *   <li>超时那笔状态变 4（已取消），库存 +2</li>
 *   <li>刚下单那笔状态仍为 0，库存不受影响</li>
 * </ul>
 *
 * <p>为什么不走 HTTP 接口：需要登录态与定时任务时序，验证成本高于直接调服务；
 * 接口本身只是把这次调用暴露出去，没有额外逻辑。手工验证时用
 * {@code POST /api/admin/order/close-expired}。
 *
 * <p>用法：{@code cd code/backend && mvn -Dtest=OrderTimeoutCloseIT test}。
 * 数据自建自清，包括把被改动的商品销量还原，不污染演示数据。
 */
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.NONE,
        properties = "order.timeout.enabled=false") // 测试里不让定时任务插一脚，只要显式调用的结果
class OrderTimeoutCloseIT {

    private static final int TIMEOUT_MINUTES = 30;
    private static final long TEMP_PRODUCT_ID = 1L;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private OrderExpireService orderExpireService;

    private final List<Long> tempOrderIds = new ArrayList<>();
    private Long tempSkuId;
    private Integer productSalesBefore;

    @AfterEach
    void cleanUp() {
        for (Long orderId : tempOrderIds) {
            jdbcTemplate.update("DELETE FROM order_item WHERE order_id = ?", orderId);
            jdbcTemplate.update("DELETE FROM `order` WHERE id = ?", orderId);
        }
        tempOrderIds.clear();

        if (tempSkuId != null) {
            jdbcTemplate.update("DELETE FROM product_sku WHERE id = ?", tempSkuId);
            tempSkuId = null;
        }
        if (productSalesBefore != null) {
            // 回补销量时减过，这里还原，避免反复跑测试把商品销量越跑越低
            jdbcTemplate.update("UPDATE product SET sales = ? WHERE id = ?",
                    productSalesBefore, TEMP_PRODUCT_ID);
            productSalesBefore = null;
        }
    }

    @Test
    @DisplayName("超时订单被关闭并回补库存，刚下的单不受影响")
    void closesOnlyExpiredOrder() {
        productSalesBefore = jdbcTemplate.queryForObject(
                "SELECT sales FROM product WHERE id = ?", Integer.class, TEMP_PRODUCT_ID);

        tempSkuId = insertTempSku(10);

        Long expiredOrderId = insertOrder("TEST-EXPIRED", LocalDateTime.now().minusMinutes(TIMEOUT_MINUTES + 1), 0);
        insertOrderItem(expiredOrderId, 2);

        Long freshOrderId = insertOrder("TEST-FRESH", LocalDateTime.now(), 0);
        insertOrderItem(freshOrderId, 1);

        int closed = orderExpireService.closeExpired(TIMEOUT_MINUTES);

        Integer expiredStatus = statusOf(expiredOrderId);
        Integer freshStatus = statusOf(freshOrderId);
        Integer stock = jdbcTemplate.queryForObject(
                "SELECT stock FROM product_sku WHERE id = ?", Integer.class, tempSkuId);

        System.out.printf("[超时关单测试] 本轮关闭 %d 单；超时单状态=%d，新单状态=%d，库存 10+2=%d%n",
                closed, expiredStatus, freshStatus, stock);

        assertThat(closed).as("至少关闭了本用例造的那一笔").isGreaterThanOrEqualTo(1);
        assertThat(expiredStatus).as("31 分钟未支付应变为已取消(4)").isEqualTo(4);
        assertThat(freshStatus).as("刚下单的订单不能被误关").isZero();
        assertThat(stock).as("只有超时单的 2 件回补到库存").isEqualTo(12);
    }

    @Test
    @DisplayName("已付款订单即使创建很早也不会被误关，库存不重复回补")
    void doesNotTouchPaidOrder() {
        productSalesBefore = jdbcTemplate.queryForObject(
                "SELECT sales FROM product WHERE id = ?", Integer.class, TEMP_PRODUCT_ID);
        tempSkuId = insertTempSku(10);

        Long paidOrderId = insertOrder("TEST-PAID", LocalDateTime.now().minusHours(2), 1);
        insertOrderItem(paidOrderId, 3);

        orderExpireService.closeExpired(TIMEOUT_MINUTES);

        Integer status = statusOf(paidOrderId);
        Integer stock = jdbcTemplate.queryForObject(
                "SELECT stock FROM product_sku WHERE id = ?", Integer.class, tempSkuId);

        System.out.printf("[超时关单测试] 已付款单状态=%d，库存仍为 %d%n", status, stock);

        assertThat(status).as("已付款订单状态不能被改成已取消").isEqualTo(1);
        assertThat(stock).as("已付款订单的库存不能被回补").isEqualTo(10);
    }

    // ===== 造数与读数 =====

    private Long insertTempSku(int stock) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcTemplate.update(con -> {
            PreparedStatement ps = con.prepareStatement("""
                    INSERT INTO product_sku (product_id, sku_name, price, stock, sales, status)
                    VALUES (?, '超时关单测试规格', ?, ?, 0, 1)""",
                    Statement.RETURN_GENERATED_KEYS);
            ps.setLong(1, TEMP_PRODUCT_ID);
            ps.setBigDecimal(2, new BigDecimal("100.00"));
            ps.setInt(3, stock);
            return ps;
        }, keyHolder);
        Number key = keyHolder.getKey();
        if (key == null) {
            throw new IllegalStateException("临时 SKU 插入失败，未取到自增主键");
        }
        return key.longValue();
    }

    private Long insertOrder(String orderNo, LocalDateTime createdTime, int status) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcTemplate.update(con -> {
            PreparedStatement ps = con.prepareStatement("""
                    INSERT INTO `order` (order_no, user_id, shop_id, total_amount, freight_amount, pay_amount,
                                         receiver_name, receiver_phone, receiver_address, status, created_time)
                    VALUES (?, 1, 1, ?, 0, ?, '测试收货人', '13800000000', '测试地址', ?, ?)""",
                    Statement.RETURN_GENERATED_KEYS);
            ps.setString(1, orderNo);
            ps.setBigDecimal(2, new BigDecimal("200.00"));
            ps.setBigDecimal(3, new BigDecimal("200.00"));
            ps.setInt(4, status);
            ps.setTimestamp(5, Timestamp.valueOf(createdTime));
            return ps;
        }, keyHolder);
        Number key = keyHolder.getKey();
        if (key == null) {
            throw new IllegalStateException("临时订单插入失败，未取到自增主键");
        }
        Long id = key.longValue();
        tempOrderIds.add(id);
        return id;
    }

    private void insertOrderItem(Long orderId, int quantity) {
        jdbcTemplate.update("""
                INSERT INTO order_item (order_id, product_id, sku_id, product_name, sku_name, price, quantity, total_amount)
                VALUES (?, ?, ?, '超时关单测试商品', '超时关单测试规格', ?, ?, ?)""",
                orderId, TEMP_PRODUCT_ID, tempSkuId,
                new BigDecimal("100.00"), quantity, new BigDecimal("100.00").multiply(BigDecimal.valueOf(quantity)));
    }

    private Integer statusOf(Long orderId) {
        return jdbcTemplate.queryForObject("SELECT status FROM `order` WHERE id = ?", Integer.class, orderId);
    }
}
