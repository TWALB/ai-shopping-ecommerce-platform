package com.digitalmall.unit;

import com.digitalmall.entity.Brand;
import com.digitalmall.entity.Category;
import com.digitalmall.entity.Product;
import com.digitalmall.mapper.BrandMapper;
import com.digitalmall.mapper.CategoryMapper;
import com.digitalmall.mapper.ProductAttrMapper;
import com.digitalmall.mapper.ProductMapper;
import com.digitalmall.service.LlmClient;
import com.digitalmall.service.ProductRetrievalService;
import com.digitalmall.vo.ProductBriefVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.data.redis.core.StringRedisTemplate;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

/**
 * 检索层硬约束测试。
 *
 * <p>这些用例锁住的是「修复前最严重的三个缺陷」，任何一个回退都会让弃答能力瞬间归零：
 * <ol>
 *   <li>品类错配：问手机却返回笔记本——缺少品类硬约束；</li>
 *   <li>预算越界：1000 元预算返回 5000 元机型——缺少预算硬约束；</li>
 *   <li>永不弃答：无符合条件商品时凑满 5 条——命中不足就放开约束的兜底逻辑。</li>
 * </ol>
 *
 * <p>刻意只测本地结构化通路（{@code allowVector=false}）：向量通路需要 Redis + Embedding 服务，
 * 结果不可复现；而线上未配 Key 时走的正是这条本地通路，它才是「一定会被执行到」的代码。
 *
 * <p>语料固定为 4 件商品，与 {@code db/测试商品数据.sql} 的品类结构一致但不依赖数据库——
 * 这样 {@code mvn test} 在没有 MySQL / Redis 的机器上也能跑通。
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class RetrievalConstraintTest {

    private static final long CAT_PHONE = 1L;
    private static final long CAT_LAPTOP = 2L;
    private static final long CAT_EARPHONE = 3L;

    @Mock
    private ProductMapper productMapper;
    @Mock
    private CategoryMapper categoryMapper;
    @Mock
    private BrandMapper brandMapper;
    @Mock
    private ProductAttrMapper productAttrMapper;
    @Mock
    private StringRedisTemplate redisTemplate;
    @Mock
    private LlmClient llmClient;

    @InjectMocks
    private ProductRetrievalService retrievalService;

    private List<Product> corpus;

    @BeforeEach
    void setUp() {
        // 语料：一台低价手机、一台高价手机、一台笔记本、一副耳机
        corpus = List.of(
                product(1L, "小米 15", CAT_PHONE, 480L, 4499),
                product(2L, "iPhone 17 Pro", CAT_PHONE, 480L, 8999),
                product(3L, "MacBook Air 13", CAT_LAPTOP, 480L, 7999),
                product(4L, "小米 Buds 5", CAT_EARPHONE, 480L, 399)
        );

        when(productMapper.selectList(any())).thenReturn(corpus);
        when(categoryMapper.selectList(any())).thenReturn(List.of(
                category(CAT_PHONE, "手机通讯"),
                category(CAT_LAPTOP, "笔记本电脑"),
                category(CAT_EARPHONE, "音频耳机")
        ));
        when(brandMapper.selectList(any())).thenReturn(List.of(
                brand(480L, "小米")
        ));
    }

    @Test
    @DisplayName("品类硬约束：问到手机时，笔记本与耳机不得出现在结果里")
    void categoryIsHardFilter() {
        List<ProductBriefVO> got = retrievalService.retrieve(
                slots("手机", null, null), "想买个手机", "find_product", false);

        assertThat(ids(got))
                .as("只应返回手机品类，实际返回 %s", names(got))
                .containsExactlyInAnyOrder(1L, 2L);
        assertThat(names(got)).noneMatch(n -> n.contains("MacBook") || n.contains("Buds"));
    }

    @Test
    @DisplayName("预算硬约束：超过预算 20% 即剔除，正好 120% 仍保留")
    void budgetToleranceIsExactly120Percent() {
        // 预算 1000 → 容忍上限 1200：1199 保留，1201 剔除
        List<Product> goods = List.of(
                product(11L, "千元机 A", CAT_PHONE, 480L, 999),
                product(12L, "千元机 B", CAT_PHONE, 480L, 1200),
                product(13L, "千元机 C", CAT_PHONE, 480L, 1201),
                product(14L, "旗舰机 D", CAT_PHONE, 480L, 5999)
        );
        when(productMapper.selectList(any())).thenReturn(goods);

        List<ProductBriefVO> got = retrievalService.retrieve(
                slots(null, 1000, null), "预算 1000 的手机", "find_product", false);

        assertThat(ids(got))
                .as("1200 元是容忍上限应保留，1201 与 5999 必须剔除")
                .containsExactlyInAnyOrder(11L, 12L);
    }

    @Test
    @DisplayName("弃答：无满足硬约束的商品时返回空列表，不凑数")
    void abstainsInsteadOfPaddingResults() {
        // 最便宜的手机 4499，预算 500 时池子必然为空
        List<ProductBriefVO> got = retrievalService.retrieve(
                slots("手机", 500, null), "500 元以内的手机", "find_product", false);

        assertThat(got)
                .as("无符合条件商品时应返回空列表，让上层如实告知用户")
                .isNotNull()
                .isEmpty();
    }

    @Test
    @DisplayName("相关度门槛：关键词零命中时不返回无关商品")
    void keywordMissReturnsEmpty() {
        List<ProductBriefVO> got = retrievalService.retrieve(
                slots(null, null, "卫星电话"), "有卫星电话吗", "find_product", false);

        assertThat(got).as("语料里没有卫星电话，任何商品都不算相关").isEmpty();
    }

    @Test
    @DisplayName("对比意图：只返回用户点名的机型，不夹带其他商品")
    void compareIntentMatchesNamedProductsOnly() {
        List<ProductBriefVO> got = retrievalService.retrieve(
                new HashMap<>(), "小米 15 和 iPhone 17 Pro 哪个值得买", "compare", false);

        assertThat(ids(got))
                .as("点名了两款，就只返回这两款")
                .containsExactlyInAnyOrder(1L, 2L);
        assertThat(got).allSatisfy(vo ->
                assertThat(vo.getSimilarity()).as("点名匹配给满分相似度").isEqualTo(1.0));
    }

    // ==================== 构造辅助 ====================

    private static Map<String, Object> slots(String category, Integer budget, String keyword) {
        Map<String, Object> m = new HashMap<>();
        if (category != null) {
            m.put("category", category);
        }
        if (budget != null) {
            m.put("budget", budget);
        }
        if (keyword != null) {
            m.put("keyword", keyword);
        }
        return m;
    }

    private static Product product(Long id, String name, Long categoryId, Long brandId, int price) {
        Product p = new Product();
        p.setId(id);
        p.setProductName(name);
        p.setProductTitle(name + " 官方旗舰");
        p.setCategoryId(categoryId);
        p.setBrandId(brandId);
        p.setShopId(1L);
        p.setPrice(BigDecimal.valueOf(price));
        p.setSales(100);
        p.setStock(50);
        p.setStatus(1);
        return p;
    }

    private static Category category(Long id, String name) {
        Category c = new Category();
        c.setId(id);
        c.setCategoryName(name);
        return c;
    }

    private static Brand brand(Long id, String name) {
        Brand b = new Brand();
        b.setId(id);
        b.setBrandName(name);
        return b;
    }

    private static List<Long> ids(List<ProductBriefVO> list) {
        return list.stream().map(ProductBriefVO::getId).collect(Collectors.toList());
    }

    private static List<String> names(List<ProductBriefVO> list) {
        return list.stream().map(ProductBriefVO::getProductName).collect(Collectors.toList());
    }
}
