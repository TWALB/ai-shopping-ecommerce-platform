<template>
  <div class="list-page">
    <!-- 筛选：一行收窄范围，排序不在这里 -->
    <el-card class="filter-card">
      <div class="filters">
        <el-input v-model="query.keyword" placeholder="搜索商品" clearable class="keyword-input" @keyup.enter="search" />
        <el-select v-model="query.categoryId" placeholder="全部分类" clearable class="category-select">
          <el-option v-for="c in categories" :key="c.id" :label="c.categoryName" :value="c.id" />
        </el-select>
        <el-select v-model="query.brandId" placeholder="全部品牌" clearable class="brand-select">
          <el-option v-for="b in brands" :key="b.id" :label="b.brandName" :value="b.id" />
        </el-select>
        <div class="price-range">
          <el-input-number v-model="query.minPrice" :min="0" :controls="false" placeholder="最低价" class="price-input" />
          <span class="price-sep">–</span>
          <el-input-number v-model="query.maxPrice" :min="0" :controls="false" placeholder="最高价" class="price-input" />
        </div>
        <el-button type="primary" @click="search">查询</el-button>
        <el-button @click="resetFilters">重置</el-button>
      </div>
    </el-card>

    <!-- 结果条：数量与排序同一条，排序是看结果的方式，不是筛选条件 -->
    <div class="result-bar">
      <span class="result-count">共 <b>{{ total }}</b> 件</span>
      <div class="sort-switch">
        <button type="button" class="sort-item" :class="{ on: sortMode === 'comprehensive' }"
                @click="changeSort('comprehensive')">综合</button>
        <button type="button" class="sort-item" :class="{ on: sortMode === 'sales' }"
                @click="changeSort('sales')">销量</button>
        <button type="button" class="sort-item" :class="{ on: sortMode === 'price' }"
                @click="changeSort('price')">
          价格
          <el-icon v-if="sortMode === 'price'" class="sort-caret">
            <CaretTop v-if="priceAsc" />
            <CaretBottom v-else />
          </el-icon>
        </button>
      </div>
    </div>

    <!-- 商品网格 -->
    <div class="grid-wrap" v-loading="loading">
      <el-row :gutter="16">
        <el-col :xs="12" :sm="8" :md="6" v-for="p in products" :key="p.id">
          <ProductCard @click="$router.push(`/products/${p.id}`)">
            <template #media>
              <el-image v-if="p.mainImage" :src="p.mainImage" fit="contain">
                <template #error><div class="img-fallback"><el-icon><Picture /></el-icon></div></template>
              </el-image>
              <div v-else class="img-fallback"><el-icon><Picture /></el-icon></div>
            </template>
            <div class="p-name">{{ p.productName }}</div>
            <div class="p-subtitle">{{ p.productTitle || p.brief }}</div>
            <div class="p-bottom">
              <div class="p-price"><span class="p-currency">¥</span><span class="p-value">{{ fmtPrice(p.price) }}</span></div>
              <div class="p-side">
                <span class="p-sales">已售 {{ p.sales }} 件</span>
                <el-button class="add-btn" type="primary" circle aria-label="查看商品详情" @click.stop="$router.push(`/products/${p.id}`)">
                  <el-icon><ArrowRight /></el-icon>
                </el-button>
              </div>
            </div>
          </ProductCard>
        </el-col>
      </el-row>

      <!-- 空态：只在加载结束、且没有出错时出现，给一个回到全量的出口 -->
      <el-empty v-if="empty" description="没有找到符合条件的商品" :image-size="96">
        <el-button @click="resetFilters">清空筛选条件</el-button>
      </el-empty>

      <!-- 错误态：说清楚是加载失败，不要冒充「没有商品」 -->
      <div v-if="loadError" class="state-error">
        <p>{{ loadError }}</p>
        <el-button link type="primary" @click="load">重新加载</el-button>
      </div>
    </div>

    <el-pagination v-if="total > 0 && !loadError" class="pager" background layout="total, prev, pager, next"
                   :total="total" :page-size="query.pageSize" v-model:current-page="query.pageNum"
                   @current-change="load" />
  </div>
</template>

<script setup>
import { computed, ref, onMounted } from 'vue'
import { getProductPage, getCategoryTree, getBrandList } from '../api/product'

const products = ref([])
const categories = ref([])
const brands = ref([])
const total = ref(0)
const loading = ref(false)
const loadError = ref('')
const query = ref({ keyword: '', categoryId: null, brandId: null, minPrice: null, maxPrice: null, sortBy: 'comprehensive', pageNum: 1, pageSize: 12 })

/** 一份价格一种写法：整数不带小数，带小数才留两位；配合 tabular-nums 让价格列对得齐 */
const fmtPrice = (v) => {
  const n = Number(v || 0)
  return n.toLocaleString('zh-CN', { maximumFractionDigits: Number.isInteger(n) ? 0 : 2 })
}

const sortMode = computed(() => {
  const s = query.value.sortBy
  if (s === 'sales') return 'sales'
  return s.startsWith('price') ? 'price' : 'comprehensive'
})
const priceAsc = computed(() => query.value.sortBy === 'price_asc')

/** 排序是视图控制：点价格在两向之间来回切，其余两种直接落到对应值 */
function changeSort(mode) {
  if (mode === 'price') {
    query.value.sortBy = query.value.sortBy === 'price_asc' ? 'price_desc' : 'price_asc'
  } else {
    query.value.sortBy = mode
  }
  search()
}

function resetFilters() {
  Object.assign(query.value, {
    keyword: '',
    categoryId: null,
    brandId: null,
    minPrice: null,
    maxPrice: null,
    sortBy: 'comprehensive',
    pageNum: 1
  })
  search()
}

/** 重新查条件：任何改变筛选/排序的动作都从第一页开始，避免停在不存在的页码 */
function search() {
  query.value.pageNum = 1
  load()
}

async function load() {
  loading.value = true
  loadError.value = ''
  try {
    const params = {
      keyword: query.value.keyword || undefined,
      categoryId: query.value.categoryId || undefined,
      brandId: query.value.brandId || undefined,
      minPrice: query.value.minPrice ?? undefined,
      maxPrice: query.value.maxPrice ?? undefined,
      pageNum: query.value.pageNum,
      pageSize: query.value.pageSize
    }
    // 排序映射：综合/销量/价格
    if (query.value.sortBy === 'price_asc') { params.sortBy = 'price'; params.order = 'asc' }
    else if (query.value.sortBy === 'price_desc') { params.sortBy = 'price'; params.order = 'desc' }
    else if (query.value.sortBy === 'sales') { params.sortBy = 'sales'; params.order = 'desc' }
    const data = await getProductPage(params)
    products.value = data.list || []
    total.value = data.total || 0
  } catch (e) {
    products.value = []
    total.value = 0
    loadError.value = '商品加载失败，请检查网络后重试'
  } finally {
    loading.value = false
  }
}

/** 空态只在「加载完、没出错、真的没有数据」时成立，首次进入不会先闪一下空 */
const empty = computed(() => !loading.value && !loadError.value && products.value.length === 0)

onMounted(async () => {
  search()
  try {
    categories.value = await getCategoryTree()
    brands.value = await getBrandList()
  } catch (e) { /* 忽略 */ }
})
</script>

<style scoped>
.list-page { max-width: var(--content-max-mall); margin: 0 auto; }
.filter-card { margin-bottom: var(--space-3); }
.filter-card :deep(.el-card__body) { padding: var(--space-4); }

/* 筛选条：一行收窄范围；排序不在其中 */
.filters { display: flex; flex-wrap: wrap; align-items: center; gap: var(--space-3); }
.filters :deep(.el-button + .el-button) { margin-left: 0; }
.keyword-input { width: 240px; }
.category-select { width: 150px; }
.brand-select { width: 140px; }
.price-range { display: flex; align-items: center; gap: var(--space-2); }
.price-input { width: 96px; }
.price-sep { color: var(--color-gray-300); }

/* 结果条：数量在左，排序在右，与商品网格同宽同起点 */
.result-bar {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: var(--space-3);
  margin: 0 2px var(--space-3);
}
.result-count { color: var(--color-gray-500); font-size: var(--fs-caption); }
.result-count b { color: var(--color-gray-950); font-weight: 500; font-variant-numeric: tabular-nums; }
.sort-switch { display: flex; align-items: center; gap: var(--space-5); }
.sort-item {
  display: inline-flex;
  align-items: center;
  gap: 2px;
  padding: 0;
  color: var(--color-gray-500);
  font: inherit;
  font-size: var(--fs-caption);
  background: none;
  border: 0;
  cursor: pointer;
  transition: color var(--dur-fast) var(--ease-standard);
}
.sort-item:hover { color: var(--color-gray-950); }
.sort-item.on { color: var(--color-gray-950); font-weight: 500; }
.sort-item:focus-visible { outline: 2px solid var(--color-primary); outline-offset: 2px; border-radius: var(--radius-xs); }
.sort-caret { font-size: 12px; }

/* 卡片内：图兜底、副行等高、价格右侧的销量与入口 */
.img-fallback {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 100%;
  height: 100%;
  color: var(--color-gray-300);
  font-size: 32px;
}
.p-subtitle { min-height: 18px; }
.p-side { display: flex; align-items: center; gap: var(--space-2); }
.p-sales { color: var(--color-gray-400); font-size: var(--fs-mini); font-variant-numeric: tabular-nums; }

.pager { margin-top: var(--space-4); }

/* 网格容器留出最小高度：加载时页面不塌，空态与错误态也有地方落 */
.grid-wrap { min-height: 420px; }
.state-error { padding: 64px 0; text-align: center; }
.state-error p { margin: 0 0 var(--space-2); color: var(--color-gray-500); font-size: var(--fs-caption); }

@media (max-width: 767px) {
  .keyword-input { flex: 1 1 100%; width: 100%; }
  .price-input { width: 84px; }
  .result-bar { flex-wrap: wrap; }
}
</style>
