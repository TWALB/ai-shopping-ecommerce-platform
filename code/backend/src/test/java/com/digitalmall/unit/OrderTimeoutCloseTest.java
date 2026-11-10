package com.digitalmall.unit;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.digitalmall.entity.Order;
import com.digitalmall.entity.OrderItem;
import com.digitalmall.entity.Product;
import com.digitalmall.entity.ProductSku;
import com.digitalmall.mapper.OrderItemMapper;
import com.digitalmall.mapper.OrderMapper;
import com.digitalmall.mapper.ProductMapper;
import com.digitalmall.mapper.ProductSkuMapper;
import com.digitalmall.service.OrderExpireService;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.SimpleTransactionStatus;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.*;

/**
 * 超时关单的判定逻辑（纯 Mockito，不依赖 MySQL / Redis）。
 *
 * <p>核心只有一句话：<b>抢占失败就绝对不能动库存</b>。
 * 定时任务扫单与用户付款可能落在同一毫秒，若先查状态再改，会出现「用户已付款、
 * 定时任务却把库存加回去」的对不上账。因此实现必须先执行
 * {@code UPDATE ... WHERE id = ? AND status = 0}，只有影响行数为 1 才回补。
 * 这里把这条约束钉死。
 */
class OrderTimeoutCloseTest {

    private static final int TIMEOUT_MINUTES = 30;

    private OrderMapper orderMapper;
    private OrderItemMapper orderItemMapper;
    private ProductSkuMapper productSkuMapper;
    private ProductMapper productMapper;
    private OrderExpireService service;

    /**
     * MyBatis-Plus 的 LambdaUpdateWrapper 需要实体表元数据缓存才能把 Order::getStatus 解析成列名，
     * 正常由 Spring 启动注册；纯 Mockito 环境下必须手工初始化。
     */
    @BeforeAll
    static void initTableInfo() {
        MybatisConfiguration cfg = new MybatisConfiguration();
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(cfg, "");
        TableInfoHelper.initTableInfo(assistant, Order.class);
        TableInfoHelper.initTableInfo(assistant, OrderItem.class);
        TableInfoHelper.initTableInfo(assistant, ProductSku.class);
        TableInfoHelper.initTableInfo(assistant, Product.class);
    }

    @BeforeEach
    void setUp() {
        orderMapper = mock(OrderMapper.class);
        orderItemMapper = mock(OrderItemMapper.class);
        productSkuMapper = mock(ProductSkuMapper.class);
        productMapper = mock(ProductMapper.class);

        // 事务管理器用 mock：真正的事务边界由 @Transactional/TransactionTemplate 保证，
        // 这里要验的是「在事务内做了什么」，不是「事务怎么提交」。
        PlatformTransactionManager txManager = mock(PlatformTransactionManager.class);
        when(txManager.getTransaction(any())).thenAnswer(inv -> new SimpleTransactionStatus());

        service = new OrderExpireService(orderMapper, orderItemMapper,
                productSkuMapper, productMapper, txManager);
    }

    @Test
    @DisplayName("抢占成功：关闭订单并回补库存与销量")
    void closesOrderAndRestoresStock() {
        when(orderMapper.selectList(any())).thenReturn(List.of(order(1L, "DM001")));
        when(orderMapper.update(isNull(), any())).thenReturn(1);
        when(orderItemMapper.selectList(any())).thenReturn(List.of(item(1L, 300L, 7L, 2)));

        int closed = service.closeExpired(TIMEOUT_MINUTES);

        assertThat(closed).isEqualTo(1);
        verify(productSkuMapper).update(isNull(), any());
        verify(productMapper).update(isNull(), any());
    }

    @Test
    @DisplayName("抢占失败（用户刚好付款）：一单都不关，库存与销量都不许动")
    void neverTouchesStockWhenAlreadyPaid() {
        when(orderMapper.selectList(any())).thenReturn(List.of(order(1L, "DM002")));
        when(orderMapper.update(isNull(), any())).thenReturn(0);

        int closed = service.closeExpired(TIMEOUT_MINUTES);

        assertThat(closed).isZero();
        verify(orderItemMapper, never()).selectList(any());
        verifyNoInteractions(productSkuMapper, productMapper);
    }

    @Test
    @DisplayName("批量中混合结果：只有抢占成功的订单回补库存")
    void onlyClaimedOrdersGetStockBack() {
        when(orderMapper.selectList(any())).thenReturn(List.of(
                order(1L, "DM101"), order(2L, "DM102"), order(3L, "DM103")));
        // 第 2 单在扫描与关闭之间被支付了
        when(orderMapper.update(isNull(), any())).thenReturn(1, 0, 1);
        when(orderItemMapper.selectList(any())).thenReturn(List.of(item(1L, 300L, 7L, 1)));

        int closed = service.closeExpired(TIMEOUT_MINUTES);

        assertThat(closed).isEqualTo(2);
        verify(productSkuMapper, times(2)).update(isNull(), any());
        verify(productMapper, times(2)).update(isNull(), any());
    }

    @Test
    @DisplayName("没有超时订单：不产生任何写操作")
    void doesNothingWhenNoExpiredOrder() {
        when(orderMapper.selectList(any())).thenReturn(List.of());

        int closed = service.closeExpired(TIMEOUT_MINUTES);

        assertThat(closed).isZero();
        verify(orderMapper, never()).update(any(), any());
        verifyNoInteractions(orderItemMapper, productSkuMapper, productMapper);
    }

    @Test
    @DisplayName("订单明细为空（历史脏数据）：仍算关闭成功，且不抛 NPE")
    void toleratesEmptyItems() {
        when(orderMapper.selectList(any())).thenReturn(List.of(order(1L, "DM201")));
        when(orderMapper.update(isNull(), any())).thenReturn(1);
        when(orderItemMapper.selectList(any())).thenReturn(new ArrayList<>());

        int closed = service.closeExpired(TIMEOUT_MINUTES);

        assertThat(closed).isEqualTo(1);
        verifyNoInteractions(productSkuMapper, productMapper);
    }

    @Test
    @DisplayName("单笔异常被隔离：不连累同批其他订单，也不向上抛")
    void oneFailureDoesNotAbortTheBatch() {
        when(orderMapper.selectList(any())).thenReturn(List.of(order(1L, "DM301"), order(2L, "DM302")));
        when(orderMapper.update(isNull(), any())).thenReturn(1);
        when(orderItemMapper.selectList(any()))
                .thenThrow(new RuntimeException("模拟数据库抖动"))
                .thenReturn(List.of(item(2L, 300L, 7L, 1)));

        int closed = service.closeExpired(TIMEOUT_MINUTES);

        assertThat(closed)
                .as("第一笔因异常回滚、第二笔照常关闭")
                .isEqualTo(1);
        verify(productSkuMapper, times(1)).update(isNull(), any());
    }

    // ===== 构造测试数据 =====

    private static Order order(Long id, String orderNo) {
        Order o = new Order();
        o.setId(id);
        o.setOrderNo(orderNo);
        return o;
    }

    private static OrderItem item(Long orderId, Long productId, Long skuId, int quantity) {
        OrderItem it = new OrderItem();
        it.setOrderId(orderId);
        it.setProductId(productId);
        it.setSkuId(skuId);
        it.setQuantity(quantity);
        it.setPrice(new BigDecimal("100.00"));
        return it;
    }
}
