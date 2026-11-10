package com.digitalmall.eval;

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
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 超卖并发测试（需要真实 MySQL）。
 *
 * <p>为什么要单独写：单测能证明「影响 0 行就中止下单」的判定成立，但证明不了
 * 「两个线程同时抢最后一件时，只有一个能成功」——那取决于数据库行锁与条件更新语义。
 *
 * <p>这里不复用 {@code OrderService}，而是直接并发执行下单时用的那句 SQL：
 * <pre>UPDATE product_sku SET stock = stock - 1 WHERE id = ? AND stock >= 1</pre>
 * 原因有两点：一是避开用户/地址/店铺等前置数据依赖，二是把被测对象收敛到「这一句 SQL 能不能防超卖」。
 * 若这句成立，{@code OrderServiceImpl} 只需正确地根据影响行数中止，两层合起来才是完整的防超卖。
 *
 * <p>用法（不进 {@code mvn test}，需要 MySQL 已启动并导入了建表脚本）：
 * <pre>cd code/backend &amp;&amp; mvn -Dtest=StockOversellIT test</pre>
 *
 * <p>测试数据自建自清：插入一条临时 SKU，跑完删除，不污染演示数据。
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
class StockOversellIT {

    private static final int INITIAL_STOCK = 5;
    private static final int CONCURRENT_BUYERS = 20;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private Long tempSkuId;

    @AfterEach
    void cleanUp() {
        if (tempSkuId != null) {
            jdbcTemplate.update("DELETE FROM product_sku WHERE id = ?", tempSkuId);
            tempSkuId = null;
        }
    }

    @Test
    @DisplayName("20 个请求抢 5 件库存：只能成功 5 次，库存归零且不为负")
    void concurrentOrdersNeverOversell() throws Exception {
        tempSkuId = insertTempSku(INITIAL_STOCK);

        ExecutorService pool = Executors.newFixedThreadPool(CONCURRENT_BUYERS);
        CountDownLatch startGate = new CountDownLatch(1);
        List<Future<Integer>> futures = new ArrayList<>();

        try {
            for (int i = 0; i < CONCURRENT_BUYERS; i++) {
                futures.add(pool.submit(() -> {
                    startGate.await(); // 所有线程在同一瞬间起跑，制造真实竞争
                    return jdbcTemplate.update(
                            "UPDATE product_sku SET stock = stock - 1 WHERE id = ? AND stock >= 1",
                            tempSkuId);
                }));
            }
            startGate.countDown();

            int succeeded = 0;
            for (Future<Integer> f : futures) {
                succeeded += f.get(30, TimeUnit.SECONDS);
            }

            Integer finalStock = jdbcTemplate.queryForObject(
                    "SELECT stock FROM product_sku WHERE id = ?", Integer.class, tempSkuId);

            System.out.printf("[超卖测试] 库存 %d，并发 %d，成功扣减 %d 次，最终库存 %d%n",
                    INITIAL_STOCK, CONCURRENT_BUYERS, succeeded, finalStock);

            assertThat(succeeded)
                    .as("成功扣减次数必须等于初始库存，多一次就是超卖")
                    .isEqualTo(INITIAL_STOCK);
            assertThat(finalStock)
                    .as("最终库存必须是 0，不能出现负数")
                    .isZero();
        } finally {
            pool.shutdownNow();
        }
    }

    /** 插入一条临时 SKU：product_id 复用 1（逻辑外键，无物理约束），测完删除 */
    private Long insertTempSku(int stock) {
        // 用 KeyHolder 而不是 SELECT LAST_INSERT_ID()：后者是连接级的，
        // 连接池下取主键那次很可能换了连接，会拿到 0。
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcTemplate.update(con -> {
            PreparedStatement ps = con.prepareStatement("""
                    INSERT INTO product_sku (product_id, sku_name, price, stock, sales, status)
                    VALUES (1, '并发测试规格', ?, ?, 0, 1)""",
                    Statement.RETURN_GENERATED_KEYS);
            ps.setBigDecimal(1, new BigDecimal("100.00"));
            ps.setInt(2, stock);
            return ps;
        }, keyHolder);
        Number key = keyHolder.getKey();
        if (key == null) {
            throw new IllegalStateException("临时 SKU 插入失败，未取到自增主键");
        }
        return key.longValue();
    }
}
