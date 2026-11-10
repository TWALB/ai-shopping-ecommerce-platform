package com.digitalmall.unit;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.digitalmall.common.BusinessException;
import com.digitalmall.dto.CreateOrderRequest;
import com.digitalmall.entity.Product;
import com.digitalmall.entity.ProductSku;
import com.digitalmall.entity.UserAddress;
import com.digitalmall.mapper.*;
import com.digitalmall.security.UserContext;
import com.digitalmall.service.impl.OrderServiceImpl;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * 下单环节的守卫测试：库存扣减、数量兜底、金额兜底。
 *
 * <p><b>这里测的不是「并发」，而是「并发时唯一的判定依据」。</b>
 * 防超卖的实现方式是条件更新 {@code stock = stock - qty WHERE id = ? AND stock >= qty}，
 * 然后看影响行数是否为 0 —— 这个返回值就是并发冲突的信号。
 * 只要「影响 0 行必须中止下单」这条断言成立，剩下的是 MySQL 行锁的事，不需要在测试里模拟。
 *
 * <p>真并发的验证需要真实数据库（多线程 + 独立事务），放在 {@code StockOversellIT}，
 * 由 {@code mvn -Dtest=StockOversellIT test} 单独执行，不进入 {@code mvn test}。
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class OrderStockGuardTest {

    private static final long USER_ID = 7L;
    private static final long ADDRESS_ID = 100L;
    private static final long SKU_ID = 300L;
    private static final long PRODUCT_ID = 500L;

    @Mock
    private OrderMapper orderMapper;
    @Mock
    private OrderItemMapper orderItemMapper;
    @Mock
    private CartMapper cartMapper;
    @Mock
    private ProductSkuMapper productSkuMapper;
    @Mock
    private ProductMapper productMapper;
    @Mock
    private ShopMapper shopMapper;
    @Mock
    private UserAddressMapper userAddressMapper;
    @Mock
    private LogisticsMapper logisticsMapper;
    @Mock
    private LogisticsTrackMapper logisticsTrackMapper;
    @Mock
    private PaymentMapper paymentMapper;

    @InjectMocks
    private OrderServiceImpl orderService;

    /** 纯 Mockito 环境下需要手工注册实体表元数据，否则 LambdaUpdateWrapper 解析不出列名 */
    @BeforeAll
    static void initTableInfo() {
        MybatisConfiguration cfg = new MybatisConfiguration();
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(cfg, "");
        TableInfoHelper.initTableInfo(assistant, ProductSku.class);
        TableInfoHelper.initTableInfo(assistant, Product.class);
        TableInfoHelper.initTableInfo(assistant, com.digitalmall.entity.Order.class);
        TableInfoHelper.initTableInfo(assistant, com.digitalmall.entity.OrderItem.class);
    }

    @BeforeEach
    void setUp() {
        UserContext.set(new UserContext.CurrentUser(USER_ID, "buyer", 0));

        UserAddress addr = new UserAddress();
        addr.setId(ADDRESS_ID);
        addr.setUserId(USER_ID);
        addr.setReceiverName("张三");
        addr.setReceiverPhone("13800000000");
        addr.setProvince("福建省");
        addr.setCity("厦门市");
        addr.setDistrict("集美区");
        addr.setDetailAddress("某路 1 号");
        when(userAddressMapper.selectById(ADDRESS_ID)).thenReturn(addr);
    }

    @AfterEach
    void tearDown() {
        UserContext.clear();
    }

    @Test
    @DisplayName("库存不足：条件更新影响 0 行时必须中止下单，不能生成订单")
    void stockShortageAbortsOrder() {
        stubSku(10, 1999);
        // 条件更新没命中，模拟「库存已被别人抢走」
        when(productSkuMapper.update(any(), any())).thenReturn(0);

        BusinessException ex = catchThrowableOfType(
                () -> orderService.create(buyRequest(2)), BusinessException.class);

        assertThat(ex).as("库存扣减失败必须抛业务异常").isNotNull();
        assertThat(ex.getMessage()).contains("库存不足");
        assertThat(ex.getCode()).isEqualTo(409);

        // 关键：库存没扣成功，就不能有任何订单落库
        verify(orderMapper, never()).insert(any());
        verify(orderItemMapper, never()).insert(any());
    }

    @Test
    @DisplayName("库存充足：扣减成功后订单与明细各写一条")
    void stockDeductedThenOrderPersisted() {
        stubSku(10, 1999);
        when(productSkuMapper.update(any(), any())).thenReturn(1);

        orderService.create(buyRequest(2));

        verify(productSkuMapper, times(1)).update(any(), any());
        verify(orderMapper, times(1)).insert(any());
        verify(orderItemMapper, times(1)).insert(any());
    }

    @Test
    @DisplayName("数量为 0 时在进入扣减前就被拒绝")
    void zeroQuantityRejectedBeforeTouchingStock() {
        BusinessException ex = catchThrowableOfType(
                () -> orderService.create(buyRequest(0)), BusinessException.class);

        assertThat(ex).isNotNull();
        assertThat(ex.getCode()).isEqualTo(400);
        assertThat(ex.getMessage()).contains("数量");
        verify(productSkuMapper, never()).update(any(), any());
    }

    @Test
    @DisplayName("数量超过 999 时被拒绝，防止误操作与脏数据放大")
    void oversizedQuantityRejected() {
        BusinessException ex = catchThrowableOfType(
                () -> orderService.create(buyRequest(1000)), BusinessException.class);

        assertThat(ex).isNotNull();
        assertThat(ex.getCode()).isEqualTo(400);
        verify(productSkuMapper, never()).update(any(), any());
    }

    @Test
    @DisplayName("商品已下架时不能下单")
    void offShelfProductRejected() {
        ProductSku sku = sku(10, 1999);
        when(productSkuMapper.selectById(SKU_ID)).thenReturn(sku);
        Product p = product(0); // status=0 已下架
        when(productMapper.selectById(PRODUCT_ID)).thenReturn(p);

        BusinessException ex = catchThrowableOfType(
                () -> orderService.create(buyRequest(1)), BusinessException.class);

        assertThat(ex).isNotNull();
        assertThat(ex.getCode()).isEqualTo(404);
        assertThat(ex.getMessage()).contains("下架");
    }

    @Test
    @DisplayName("金额为 0 时阻止下单，不产生 0 元订单")
    void zeroAmountOrderRejected() {
        stubSku(10, 0);
        when(productSkuMapper.update(any(), any())).thenReturn(1);

        BusinessException ex = catchThrowableOfType(
                () -> orderService.create(buyRequest(1)), BusinessException.class);

        assertThat(ex).as("0 元订单必须被拦下").isNotNull();
        assertThat(ex.getMessage()).contains("金额异常");
        verify(orderMapper, never()).insert(any());
    }

    // ==================== 构造辅助 ====================

    private void stubSku(int stock, int price) {
        when(productSkuMapper.selectById(SKU_ID)).thenReturn(sku(stock, price));
        when(productMapper.selectById(PRODUCT_ID)).thenReturn(product(1));
    }

    private static ProductSku sku(int stock, int price) {
        ProductSku s = new ProductSku();
        s.setId(SKU_ID);
        s.setProductId(PRODUCT_ID);
        s.setSkuName("测试规格");
        s.setPrice(BigDecimal.valueOf(price));
        s.setStock(stock);
        s.setStatus(1);
        return s;
    }

    private static Product product(int status) {
        Product p = new Product();
        p.setId(PRODUCT_ID);
        p.setProductName("测试手机");
        p.setShopId(11L);
        p.setPrice(BigDecimal.valueOf(1999));
        p.setStatus(status);
        return p;
    }

    private static CreateOrderRequest buyRequest(int quantity) {
        CreateOrderRequest req = new CreateOrderRequest();
        req.setAddressId(ADDRESS_ID);
        req.setFromCart(false);
        req.setRemark("单测");

        CreateOrderRequest.OrderItemLine line = new CreateOrderRequest.OrderItemLine();
        line.setSkuId(SKU_ID);
        line.setQuantity(quantity);
        req.setItemList(List.of(line));
        return req;
    }
}
