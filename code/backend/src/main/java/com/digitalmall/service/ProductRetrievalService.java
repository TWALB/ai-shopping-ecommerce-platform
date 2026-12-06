package com.digitalmall.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.digitalmall.config.LlmProperties;
import com.digitalmall.entity.Brand;
import com.digitalmall.entity.Category;
import com.digitalmall.entity.Product;
import com.digitalmall.entity.ProductAttr;
import com.digitalmall.mapper.BrandMapper;
import com.digitalmall.mapper.CategoryMapper;
import com.digitalmall.mapper.ProductAttrMapper;
import com.digitalmall.mapper.ProductMapper;
import com.digitalmall.vo.ProductBriefVO;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

/**
 * 商品知识库检索：
 * - 配置了 LLM 时：Embedding + Redis 余弦相似度召回
 * - 未配置/调用失败时：本地结构化匹配（品类/预算/关键词/品牌/销量）
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ProductRetrievalService {

    private static final String EMBED_KEY_PREFIX = "product:embedding:";
    private static final int TOP_N = 5;
    /** 预算上浮容忍：留 20% 余量（与评测口径一致），超过即视为不满足约束 */
    private static final double BUDGET_TOLERANCE = 1.2;

    /** 关键词同义词组，提升"拍照/续航"等需求的命中率 */
    private static final Map<String, List<String>> SYNONYMS = Map.of(
            "拍照", List.of("拍照", "影像", "徕卡", "相机", "像素", "摄像头"),
            "续航", List.of("续航", "电池", "快充", "充电"),
            "游戏", List.of("游戏", "性能", "散热", "骁龙", "天玑", "高刷"),
            "轻薄", List.of("轻薄", "便携", "重量", "手感"),
            "降噪", List.of("降噪", "主动降噪", "噪音")
    );

    private final ProductMapper productMapper;
    private final CategoryMapper categoryMapper;
    private final BrandMapper brandMapper;
    private final ProductAttrMapper productAttrMapper;
    private final StringRedisTemplate redisTemplate;
    private final LlmClient llmClient;
    private final LlmProperties llmProperties;
    private final ObjectMapper objectMapper = new ObjectMapper();

    /** 按槽位召回商品（Top5） */
    public List<ProductBriefVO> retrieve(Map<String, Object> slots, String content, String intent) {
        return retrieve(slots, content, intent, llmClient.available());
    }

    /**
     * 按槽位召回商品（Top5）。
     * allowVector=false 时跳过向量通路，强制走本地结构化匹配——评测需要可复现的确定性结果，
     * 避免“是否配置了 Key”“向量库是否同步过”影响同一份数据集的横向对比。
     */
    public List<ProductBriefVO> retrieve(Map<String, Object> slots, String content, String intent, boolean allowVector) {
        List<Product> products = onSaleProducts();
        if (products.isEmpty()) {
            return Collections.emptyList();
        }
        // 0. 对比意图：优先精确匹配用户点名的机型
        if ("compare".equals(intent) && content != null && !content.isBlank()) {
            List<Product> named = matchNamedProducts(products, content);
            if (!named.isEmpty()) {
                return named.stream()
                        .limit(TOP_N)
                        .map(p -> toBrief(p, 1.0))
                        .collect(Collectors.toList());
            }
        }
        // 1. 优先向量检索
        if (allowVector && llmClient.available()) {
            try {
                List<ProductBriefVO> byVector = vectorRetrieve(products, slots);
                if (!byVector.isEmpty()) {
                    return byVector;
                }
            } catch (Exception e) {
                log.warn("向量召回失败，降级本地匹配: {}", e.getMessage());
            }
        }
        // 2. 本地结构化匹配
        return localRetrieve(products, slots);
    }

    /** 在用户输入中匹配被点名的商品（先去空格小写，兼容"小米15"与"小米 15"） */
    private List<Product> matchNamedProducts(List<Product> products, String content) {
        String norm = normalizeText(content);
        List<Product> named = products.stream()
                .filter(p -> p.getProductName() != null
                        && norm.contains(normalizeText(p.getProductName())))
                .collect(Collectors.toList());
        if (!named.isEmpty()) {
            return named;
        }
        // 退回品牌级匹配："小米和华为对比"
        List<Brand> brands = brandMapper.selectList(null);
        List<Product> byBrand = products.stream()
                .filter(p -> {
                    Brand b = brands.stream().filter(x -> x.getId().equals(p.getBrandId())).findFirst().orElse(null);
                    return b != null && b.getBrandName() != null && norm.contains(normalizeText(b.getBrandName()));
                })
                .collect(Collectors.toList());
        return byBrand;
    }

    private String normalizeText(String s) {
        return s == null ? "" : s.replaceAll("\\s+", "").toLowerCase();
    }

    /**
     * 一次重建的结果。
     *
     * <p>只回「成功几条」是不够的：失败全被吞成日志，管理端看到的就是一个 0，
     * 分不清「没建过」「Key 不对」「接口 4xx」还是「模型名写错」。这里把失败条数和
     * 首个错误一并带回，页面上能直接看到原因。
     */
    public record SyncOutcome(int synced, int failed, String firstError) {
        public boolean ok() {
            return failed == 0;
        }
    }

    /** 商品知识库向量化（full=true 全量重建） */
    public SyncOutcome syncKnowledge(boolean full) {
        if (!llmClient.available()) {
            throw new IllegalStateException("未配置可用的大模型 api-key，无法执行向量化；当前导购使用本地检索模式");
        }
        List<Product> products = onSaleProducts();
        if (full) {
            Set<String> keys = redisTemplate.keys(EMBED_KEY_PREFIX + "*");
            if (keys != null && !keys.isEmpty()) {
                redisTemplate.delete(keys);
            }
        }
        int synced = 0;
        int failed = 0;
        String firstError = null;
        for (Product p : products) {
            try {
                float[] vec = llmClient.embed(buildProductText(p));
                if (vec == null) {
                    failed++;
                    if (firstError == null) {
                        firstError = "向量接口未返回结果（确认 Key 与向量模型名可用）";
                    }
                    continue;
                }
                writeVector(p.getId(), vec);
                synced++;
            } catch (Exception e) {
                failed++;
                if (firstError == null) {
                    firstError = e.getMessage();
                }
                log.warn("商品 {} 向量化失败: {}", p.getId(), e.getMessage());
            }
        }
        if (failed > 0) {
            log.warn("向量重建完成但有失败：成功 {} 条，失败 {} 条，首个错误：{}", synced, failed, firstError);
        }
        return new SyncOutcome(synced, failed, firstError);
    }

    /** 单个商品向量化（管理端「商品知识库」按条重建） */
    public int syncOne(Long productId) {
        if (!llmClient.available()) {
            throw new IllegalStateException("未配置可用的大模型 api-key，无法执行向量化；当前导购使用本地检索模式");
        }
        Product p = productMapper.selectById(productId);
        if (p == null) {
            throw new IllegalStateException("商品不存在：" + productId);
        }
        try {
            float[] vec = llmClient.embed(buildProductText(p));
            if (vec == null) {
                return 0;
            }
            writeVector(p.getId(), vec);
            return 1;
        } catch (Exception e) {
            log.warn("商品 {} 向量化失败: {}", productId, e.getMessage());
            return 0;
        }
    }

    /**
     * 自愈巡检：补齐缺失的商品向量，并把已有向量续期到满额 TTL。
     *
     * <p>只补缺不重建：已有向量不动，避免每次巡检都白烧一遍 Embedding 额度。
     * 这样即使向量键因 TTL 到期或 Redis 重启丢失，最多一个巡检周期就能自己回来，
     * 不用人工盯着「向量通路未就绪」。
     *
     * @return 本次补建的条数（0 表示本来就齐全，只做了续期）
     */
    public int ensureVectors() {
        if (!llmClient.available()) {
            return 0;
        }
        List<Product> products = onSaleProducts();
        int repaired = 0;
        for (Product p : products) {
            String key = EMBED_KEY_PREFIX + p.getId();
            if (Boolean.TRUE.equals(redisTemplate.hasKey(key))) {
                renewVector(key);
                continue;
            }
            try {
                float[] vec = llmClient.embed(buildProductText(p));
                if (vec == null) {
                    continue;
                }
                writeVector(p.getId(), vec);
                repaired++;
            } catch (Exception e) {
                log.warn("商品 {} 向量补建失败: {}", p.getId(), e.getMessage());
            }
        }
        if (repaired > 0) {
            log.info("向量自愈：补齐 {} / {} 条商品向量", repaired, products.size());
        }
        return repaired;
    }

    /** 写向量键，TTL 由 llm.vector.ttl-days 控制（<=0 表示不过期） */
    private void writeVector(Long productId, float[] vec) throws Exception {
        String key = EMBED_KEY_PREFIX + productId;
        String payload = objectMapper.writeValueAsString(vec);
        int ttlDays = llmProperties.getVector().getTtlDays();
        if (ttlDays > 0) {
            redisTemplate.opsForValue().set(key, payload, ttlDays, TimeUnit.DAYS);
        } else {
            redisTemplate.opsForValue().set(key, payload);
        }
    }

    /** 把已有向量键的 TTL 刷新到满额，避免「一直在用、却因为不写就过期」 */
    private void renewVector(String key) {
        int ttlDays = llmProperties.getVector().getTtlDays();
        if (ttlDays > 0) {
            redisTemplate.expire(key, ttlDays, TimeUnit.DAYS);
        }
    }

    /** 向量索引是否可用：已配置 Key 且至少有一条商品向量 */
    public boolean vectorReady() {
        if (!llmClient.available()) {
            return false;
        }
        Set<String> keys = redisTemplate.keys(EMBED_KEY_PREFIX + "*");
        return keys != null && !keys.isEmpty();
    }

    /** 参与向量化的知识文本（管理端切片预览用，与 syncKnowledge 写入的文本完全一致） */
    public String knowledgeText(Long productId) {
        Product p = productMapper.selectById(productId);
        return p == null ? "" : buildProductText(p);
    }

    /** 向量索引中的商品 ID 集合（管理端展示同步状态，避免逐条 EXISTS） */
    public Set<Long> vectorizedIds() {
        Set<String> keys = redisTemplate.keys(EMBED_KEY_PREFIX + "*");
        if (keys == null || keys.isEmpty()) {
            return Collections.emptySet();
        }
        Set<Long> ids = new HashSet<>();
        for (String key : keys) {
            try {
                ids.add(Long.valueOf(key.substring(EMBED_KEY_PREFIX.length())));
            } catch (NumberFormatException ignored) {
                // 非本前缀的商品键，忽略
            }
        }
        return ids;
    }

    /** 读某商品向量维度（未同步返回 0） */
    public int vectorDim(Long productId) {
        String raw = redisTemplate.opsForValue().get(EMBED_KEY_PREFIX + productId);
        if (raw == null) {
            return 0;
        }
        try {
            return objectMapper.readValue(raw, float[].class).length;
        } catch (Exception e) {
            return 0;
        }
    }

    // ==================== 向量检索 ====================

    /**
     * 向量召回：先按结构化槽位做「硬约束过滤」，再按余弦相似度排序取 TopN。
     *
     * 为什么必须先过滤：余弦相似度只衡量语义接近程度，它不认识「预算 1000」「只要耳机」
     * 这类硬约束。若直接取全局 TopN，会出现 1000 元预算推 2499 元商品、问耳机返回笔记本
     * 的情况（实测预算越界率接近 100%）。过滤后若为空，视为「没有符合条件的商品」，
     * 交由上层如实告知，而不是凑满 5 条。
     */
    private List<ProductBriefVO> vectorRetrieve(List<Product> products, Map<String, Object> slots) {
        float[] queryVec = llmClient.embed(buildQuery(slots));
        if (queryVec == null) {
            return Collections.emptyList();
        }
        Set<String> keys = redisTemplate.keys(EMBED_KEY_PREFIX + "*");
        if (keys == null || keys.isEmpty()) {
            return Collections.emptyList();
        }
        String category = str(slots, "category");
        String brand = str(slots, "brand");
        double budget = slots != null && slots.get("budget") instanceof Number n ? n.doubleValue() : 0;
        Map<Long, String> categoryNames = categoryNameMap();
        Map<Long, String> brandNames = brandNameMap();
        // 品牌只有在知识库里确实存在时才作为硬约束，避免把「想要苹果」这类词误伤成空结果
        boolean brandKnown = !brand.isEmpty() && products.stream()
                .anyMatch(p -> brandNames.getOrDefault(p.getBrandId(), "").contains(brand));

        Map<Long, Product> byId = products.stream().collect(Collectors.toMap(Product::getId, p -> p));
        List<double[]> scored = new ArrayList<>();
        for (String key : keys) {
            try {
                Long pid = Long.valueOf(key.substring(EMBED_KEY_PREFIX.length()));
                Product p = byId.get(pid);
                if (p == null) {
                    continue;
                }
                // 硬约束前置：不满足品类/预算/品牌的候选不进入排序
                if (!matchCategory(p, category, categoryNames)
                        || !matchBudget(p, budget)
                        || (brandKnown && !brandNames.getOrDefault(p.getBrandId(), "").contains(brand))) {
                    continue;
                }
                String raw = redisTemplate.opsForValue().get(key);
                if (raw == null) {
                    continue;
                }
                float[] vec = objectMapper.readValue(raw, float[].class);
                scored.add(new double[]{pid, cosine(queryVec, vec)});
            } catch (Exception e) {
                log.debug("读取向量失败 {}: {}", key, e.getMessage());
            }
        }
        return scored.stream()
                .sorted((a, b) -> Double.compare(b[1], a[1]))
                .limit(TOP_N)
                .map(s -> toBrief(byId.get((long) s[0]), s[1]))
                .filter(Objects::nonNull)
                .collect(Collectors.toList());
    }

    /** 品类硬约束：类目名包含槽位品类（"手机"命中"手机通讯"），类目缺失时退回商品文本 */
    private boolean matchCategory(Product p, String category, Map<Long, String> categoryNames) {
        if (category == null || category.isBlank()) {
            return true;
        }
        String catName = categoryNames.getOrDefault(p.getCategoryId(), "");
        if (!catName.isEmpty()) {
            return catName.contains(category);
        }
        return productText(p).contains(category);
    }

    /** 预算硬约束：超过预算 20% 即淘汰，避免"差一点就超"的商品混进结果 */
    private boolean matchBudget(Product p, double budget) {
        if (budget <= 0) {
            return true;
        }
        return p.getPrice() != null && p.getPrice().doubleValue() <= budget * BUDGET_TOLERANCE;
    }

    private String buildQuery(Map<String, Object> slots) {
        StringBuilder sb = new StringBuilder();
        if (slots != null) {
            sb.append(slots.getOrDefault("category", "")).append(' ')
              .append(slots.getOrDefault("keyword", "")).append(' ')
              .append(slots.getOrDefault("brand", "")).append(' ');
            Object budget = slots.get("budget");
            if (budget instanceof Number n && n.doubleValue() > 0) {
                sb.append("预算").append(n.intValue()).append("元 ");
            }
        }
        return sb.toString().trim();
    }

    private String buildProductText(Product p) {
        StringBuilder sb = new StringBuilder();
        sb.append(p.getProductName()).append(' ');
        if (p.getProductTitle() != null) sb.append(p.getProductTitle()).append(' ');
        if (p.getTags() != null) sb.append(p.getTags()).append(' ');
        if (p.getKeywords() != null) sb.append(p.getKeywords()).append(' ');
        if (p.getBrief() != null) sb.append(p.getBrief()).append(' ');
        sb.append("价格").append(p.getPrice()).append("元 ");
        List<ProductAttr> attrs = productAttrMapper.selectList(Wrappers.<ProductAttr>lambdaQuery()
                .eq(ProductAttr::getProductId, p.getId())
                .orderByAsc(ProductAttr::getSortOrder));
        for (ProductAttr a : attrs) {
            sb.append(a.getAttrName()).append(':').append(a.getAttrValue()).append(' ');
        }
        return sb.toString().trim();
    }

    private double cosine(float[] a, float[] b) {
        if (a == null || b == null || a.length != b.length || a.length == 0) {
            return 0;
        }
        double dot = 0, na = 0, nb = 0;
        for (int i = 0; i < a.length; i++) {
            dot += a[i] * b[i];
            na += a[i] * a[i];
            nb += b[i] * b[i];
        }
        if (na == 0 || nb == 0) {
            return 0;
        }
        return dot / (Math.sqrt(na) * Math.sqrt(nb));
    }

    // ==================== 本地匹配 ====================

    private List<ProductBriefVO> localRetrieve(List<Product> products, Map<String, Object> slots) {
        Map<Long, String> categoryNames = categoryNameMap();
        Map<Long, String> brandNames = brandNameMap();
        String category = str(slots, "category");
        String keyword = str(slots, "keyword");
        String brand = str(slots, "brand");
        double budget = slots != null && slots.get("budget") instanceof Number n ? n.doubleValue() : 0;

        // 1. 硬约束过滤：品类/预算不满足的商品直接排除。
        //    旧实现是「命中不足 3 件就放开品类、不足 2 件就放开预算」，等于永远凑满 5 条、
        //    永远不承认"没有符合条件的商品"——这是评测中弃答准确率 0% 的直接原因。
        List<Product> pool = products.stream()
                .filter(p -> matchCategory(p, category, categoryNames))
                .filter(p -> matchBudget(p, budget))
                .collect(Collectors.toList());
        if (pool.isEmpty()) {
            log.info("无满足硬约束的商品：category={} budget={}", category, budget);
            return Collections.emptyList();
        }

        boolean brandKnown = !brand.isEmpty() && products.stream()
                .anyMatch(p -> brandNames.getOrDefault(p.getBrandId(), "").contains(brand));
        List<String> kwGroup = expandKeyword(keyword);
        List<double[]> scored = new ArrayList<>();
        for (Product p : pool) {
            double score = 0.5; // 基础分
            String text = productText(p);
            String catName = categoryNames.getOrDefault(p.getCategoryId(), "");
            boolean catHit = !category.isEmpty() && catName.contains(category);
            boolean brandHit = false;

            if (catHit) {
                score += 3;
            }
            if (!brand.isEmpty()
                    && (brandNames.getOrDefault(p.getBrandId(), "").contains(brand) || text.contains(brand))) {
                brandHit = true;
                score += 2;
            }
            long hits = kwGroup.stream().filter(text::contains).count();
            if (hits > 0) {
                score += 2 * Math.min(hits, 2);
            }
            if (budget > 0) {
                double price = p.getPrice() == null ? 0 : p.getPrice().doubleValue();
                score += price <= budget ? 2 : -1;
            }
            if (p.getSales() != null) {
                // 销量仅作微调，避免低价爆款压过用户真实需求
                score += Math.min(p.getSales() / 5000.0, 0.5);
            }
            // 2. 相关度门槛：用户明确提了关键词/品牌，却一条都没命中，不应占位凑数
            boolean relevant = catHit || brandHit || hits > 0;
            if ((!keyword.isEmpty() || brandKnown) && !relevant) {
                continue;
            }
            scored.add(new double[]{p.getId(), score});
        }
        if (scored.isEmpty()) {
            return Collections.emptyList();
        }
        Map<Long, Product> byId = products.stream().collect(Collectors.toMap(Product::getId, p -> p));
        double max = scored.stream().mapToDouble(s -> s[1]).max().orElse(1);
        return scored.stream()
                .sorted((a, b) -> Double.compare(b[1], a[1]))
                .limit(TOP_N)
                .map(s -> toBrief(byId.get((long) s[0]), max <= 0 ? 0.5 : Math.min(s[1] / max, 1.0)))
                .filter(Objects::nonNull)
                .collect(Collectors.toList());
    }

    /** 商品可检索文本（名称/标题/标签/关键词/简介） */
    private String productText(Product p) {
        return (p.getProductName() == null ? "" : p.getProductName())
                + " " + (p.getProductTitle() == null ? "" : p.getProductTitle())
                + " " + (p.getTags() == null ? "" : p.getTags())
                + " " + (p.getKeywords() == null ? "" : p.getKeywords())
                + " " + (p.getBrief() == null ? "" : p.getBrief());
    }

    private List<String> expandKeyword(String keyword) {
        if (keyword == null || keyword.isBlank()) {
            return List.of();
        }
        return SYNONYMS.getOrDefault(keyword, List.of(keyword));
    }

    private Map<Long, String> categoryNameMap() {
        List<Category> cats = categoryMapper.selectList(null);
        return cats.stream().filter(c -> c.getId() != null)
                .collect(Collectors.toMap(Category::getId, c -> c.getCategoryName() == null ? "" : c.getCategoryName()));
    }

    private Map<Long, String> brandNameMap() {
        List<Brand> brands = brandMapper.selectList(null);
        return brands.stream().filter(b -> b.getId() != null)
                .collect(Collectors.toMap(Brand::getId, b -> b.getBrandName() == null ? "" : b.getBrandName()));
    }

    private List<Product> onSaleProducts() {
        return productMapper.selectList(Wrappers.<Product>lambdaQuery()
                .eq(Product::getStatus, 1)
                .orderByDesc(Product::getSales));
    }

    private ProductBriefVO toBrief(Product p, double similarity) {
        if (p == null) {
            return null;
        }
        ProductBriefVO vo = new ProductBriefVO();
        vo.setId(p.getId());
        vo.setProductName(p.getProductName());
        vo.setPrice(p.getPrice());
        vo.setMainImage(p.getMainImage());
        vo.setSales(p.getSales());
        vo.setSimilarity(Math.round(similarity * 100) / 100.0);
        return vo;
    }

    private String str(Map<String, Object> slots, String key) {
        if (slots == null || slots.get(key) == null) {
            return "";
        }
        return String.valueOf(slots.get(key)).trim();
    }
}
