package com.digitalmall.unit;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.digitalmall.common.BusinessException;
import com.digitalmall.entity.Order;
import com.digitalmall.mapper.OrderMapper;
import com.digitalmall.mapper.PaymentMapper;
import com.digitalmall.security.UserContext;
import com.digitalmall.service.impl.PaymentServiceImpl;
import com.digitalmall.vo.PaymentVO;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * 支付幂等与越权测试。
 *
 * <p>重复支付靠乐观更新挡住：{@code UPDATE order SET status=1 WHERE id=? AND status=0}，
 * 第二次点击时条件不成立、影响 0 行，于是中止并报错。
 * 这里断言两件事——<b>影响 0 行必须抛错</b>，以及<b>抛错前不能写支付流水</b>。
 * 后者更容易被漏掉：如果先写流水再改状态，用户会看到两条支付记录而订单只算一次。
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class PaymentIdempotentTest {

    private static final long ORDER_ID = 1L;
    private static final long BUYER = 7L;

    @Mock
    private OrderMapper orderMapper;
    @Mock
    private PaymentMapper paymentMapper;

    @InjectMocks
    private PaymentServiceImpl paymentService;

    /**
     * MyBatis-Plus 的 LambdaUpdateWrapper 需要实体表元数据缓存才能把 Order::getStatus 解析成列名。
     * 正常运行时由 Spring 启动过程注册；这里是纯 Mockito 环境，必须手工初始化，
     * 否则会在构造 wrapper 时抛 "can not find lambda cache for this entity"。
     */
    @BeforeAll
    static void initTableInfo() {
        TableInfoHelper.initTableInfo(
                new MapperBuilderAssistant(new MybatisConfiguration(), ""), Order.class);
    }

    @BeforeEach
    void setUp() {
        UserContext.set(new UserContext.CurrentUser(BUYER, "buyer", 0));
    }

    @AfterEach
    void tearDown() {
        UserContext.clear();
    }

    @Test
    @DisplayName("重复支付：状态已是待发货时，条件更新 0 行 → 抛错且不写流水")
    void secondPaymentRejectedWithoutWritingRecord() {
        when(orderMapper.selectById(ORDER_ID)).thenReturn(order(BUYER, 1));
        when(orderMapper.update(any(), any())).thenReturn(0);

        BusinessException ex = catchThrowableOfType(
                () -> paymentService.pay(ORDER_ID), BusinessException.class);

        assertThat(ex).isNotNull();
        assertThat(ex.getMessage()).contains("状态不允许支付");
        verify(paymentMapper, never()).insert(any());
    }

    @Test
    @DisplayName("首次支付：条件更新 1 行 → 写一条流水，状态置为已支付")
    void firstPaymentWritesExactlyOneRecord() {
        when(orderMapper.selectById(ORDER_ID)).thenReturn(order(BUYER, 0));
        when(orderMapper.update(any(), any())).thenReturn(1);

        PaymentVO vo = paymentService.pay(ORDER_ID);

        assertThat(vo.getStatus()).isEqualTo(1);
        assertThat(vo.getPaymentNo()).isNotBlank();

        ArgumentCaptor<com.digitalmall.entity.Payment> captor =
                ArgumentCaptor.forClass(com.digitalmall.entity.Payment.class);
        verify(paymentMapper, times(1)).insert(captor.capture());
        assertThat(captor.getValue().getOrderId()).isEqualTo(ORDER_ID);
        assertThat(captor.getValue().getAmount()).isEqualByComparingTo("1999.00");
    }

    @Test
    @DisplayName("不能支付别人的订单")
    void cannotPayOthersOrder() {
        when(orderMapper.selectById(ORDER_ID)).thenReturn(order(99L, 0));

        BusinessException ex = catchThrowableOfType(
                () -> paymentService.pay(ORDER_ID), BusinessException.class);

        assertThat(ex).isNotNull();
        assertThat(ex.getCode()).isEqualTo(403);
        verify(orderMapper, never()).update(any(), any());
        verify(paymentMapper, never()).insert(any());
    }

    @Test
    @DisplayName("订单不存在返回 404")
    void missingOrderReturns404() {
        when(orderMapper.selectById(ORDER_ID)).thenReturn(null);

        BusinessException ex = catchThrowableOfType(
                () -> paymentService.pay(ORDER_ID), BusinessException.class);

        assertThat(ex).isNotNull();
        assertThat(ex.getCode()).isEqualTo(404);
    }

    private static Order order(Long userId, int status) {
        Order o = new Order();
        o.setId(ORDER_ID);
        o.setOrderNo("DM20260101000001");
        o.setUserId(userId);
        o.setStatus(status);
        o.setPayAmount(new BigDecimal("1999.00"));
        o.setTotalAmount(new BigDecimal("1999.00"));
        return o;
    }
}
