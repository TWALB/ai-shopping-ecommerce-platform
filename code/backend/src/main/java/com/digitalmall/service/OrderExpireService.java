package com.digitalmall.service;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.digitalmall.entity.Order;
import com.digitalmall.entity.OrderItem;
import com.digitalmall.entity.Product;
import com.digitalmall.entity.ProductSku;
import com.digitalmall.mapper.OrderItemMapper;
import com.digitalmall.mapper.OrderMapper;
import com.digitalmall.mapper.ProductMapper;
import com.digitalmall.mapper.ProductSkuMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 超时未支付订单自动关闭。
 *
 * <p>解决的是一笔「看不见的账」：下单时库存已被预扣，若用户始终不付款又不主动取消，
 * 这批库存会永久锁死，销量也被虚增，越积越多。取消订单本来就能回补，缺的是「谁来触发」。
 *
 * <p>并发正确性靠一个条件更新抢占，而不是先查后改：
 * <pre>UPDATE `order` SET status = 4 WHERE id = ? AND status = 0</pre>
 * 支付（{@code PaymentServiceImpl}）与用户手动取消走的也是 {@code status = 0} 的条件更新，
 * 因此三者对同一行只会有一个成功。抢到才回补库存，没抢到说明订单已经被付款或已取消，
 * 立刻跳过——否则会出现「钱收了、库存还加回去了」这种对不上账的结果。
 *
 * <p>单个订单失败不影响同批其他订单：每条订单各自一个事务，异常只记日志，下一轮扫描会重试
 * （订单仍是待付款状态，天然可重入）。
 */
@Service
@Slf4j
public class OrderExpireService {

    /** 待付款 */
    private static final int STATUS_PENDING = 0;
    /** 已取消 */
    private static final int STATUS_CANCELLED = 4;

    /**
     * 单轮最多处理多少单：积压很多时分批消化，避免一次长事务把连接池占满。
     * 代价是一笔反复失败的订单会一直排在队首占位；量级到不了 200 笔坏单，
     * 真到了也该人工排查，而不是让任务无限重试。
     */
    private static final int BATCH_LIMIT = 200;

    private final OrderMapper orderMapper;
    private final OrderItemMapper orderItemMapper;
    private final ProductSkuMapper productSkuMapper;
    private final ProductMapper productMapper;
    private final TransactionTemplate transactionTemplate;

    public OrderExpireService(OrderMapper orderMapper,
                              OrderItemMapper orderItemMapper,
                              ProductSkuMapper productSkuMapper,
                              ProductMapper productMapper,
                              PlatformTransactionManager transactionManager) {
        this.orderMapper = orderMapper;
        this.orderItemMapper = orderItemMapper;
        this.productSkuMapper = productSkuMapper;
        this.productMapper = productMapper;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
    }

    /**
     * 扫描并关闭一批超时未支付订单。
     *
     * @param timeoutMinutes 下单后多少分钟内未支付即视为超时
     * @return 本轮实际关闭的订单数（被支付或手动取消抢先的不计入）
     */
    public int closeExpired(int timeoutMinutes) {
        LocalDateTime deadline = LocalDateTime.now().minusMinutes(timeoutMinutes);

        List<Order> candidates = orderMapper.selectList(Wrappers.<Order>lambdaQuery()
                .select(Order::getId, Order::getOrderNo)
                .eq(Order::getStatus, STATUS_PENDING)
                .lt(Order::getCreatedTime, deadline)
                .orderByAsc(Order::getId)
                .last("limit " + BATCH_LIMIT));

        if (candidates.isEmpty()) {
            return 0;
        }

        int closed = 0;
        for (Order candidate : candidates) {
            try {
                Boolean done = transactionTemplate.execute(status -> closeOne(candidate.getId()));
                if (Boolean.TRUE.equals(done)) {
                    closed++;
                    log.info("[超时关单] 订单 {} 超过 {} 分钟未支付，已关闭并回补库存",
                            candidate.getOrderNo(), timeoutMinutes);
                }
            } catch (Exception e) {
                // 不抛出：一单失败不应连累同批其他订单，下轮扫描会再试
                log.warn("[超时关单] 订单 {} 关闭失败，留待下一轮重试：{}",
                        candidate.getOrderNo(), e.getMessage());
            }
        }
        if (closed > 0) {
            log.info("[超时关单] 本轮扫描 {} 单，关闭 {} 单", candidates.size(), closed);
        }
        return closed;
    }

    /**
     * 关闭单个订单：抢占状态位 → 回补库存与销量。
     *
     * @return true 表示本方法成功关闭；false 表示订单已被支付/已取消，本次什么都没做
     */
    private boolean closeOne(Long orderId) {
        int updated = orderMapper.update(null, new LambdaUpdateWrapper<Order>()
                .set(Order::getStatus, STATUS_CANCELLED)
                .set(Order::getUpdatedTime, LocalDateTime.now())
                .eq(Order::getId, orderId)
                .eq(Order::getStatus, STATUS_PENDING));
        if (updated == 0) {
            // 抢占失败：用户刚好付款，或自己取消了。此时绝不能碰库存。
            return false;
        }

        List<OrderItem> items = orderItemMapper.selectList(Wrappers.<OrderItem>lambdaQuery()
                .eq(OrderItem::getOrderId, orderId));
        for (OrderItem item : items) {
            if (item.getSkuId() != null) {
                productSkuMapper.update(null, new LambdaUpdateWrapper<ProductSku>()
                        .setSql("stock = stock + {0}", item.getQuantity())
                        .eq(ProductSku::getId, item.getSkuId()));
            }
            if (item.getProductId() != null) {
                // 与手动取消保持同一口径：销量只减不增，减到 0 为止
                productMapper.update(null, new LambdaUpdateWrapper<Product>()
                        .setSql("sales = GREATEST(sales - {0}, 0)", item.getQuantity())
                        .eq(Product::getId, item.getProductId()));
            }
        }
        return true;
    }
}
