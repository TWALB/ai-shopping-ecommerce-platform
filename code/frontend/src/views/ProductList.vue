<template>
  <div class="list-page">
    <!-- 搜索与筛选栏 -->
    <el-card class="filter-card">
      <el-form inline class="filter-form">
        <el-form-item>
          <el-input v-model="query.keyword" placeholder="搜索商品 / 品牌 / 关键词" clearable class="keyword-input" @keyup.enter="search" />
        </el-form-item>
        <el-form-item>
          <el-select v-model="query.categoryId" placeholder="全部分类" clearable class="category-select">
            <el-option v-for="c in categories" :key="c.id" :label="c.categoryName" :value="c.id" />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-select v-model="query.brandId" placeholder="全部品牌" clearable class="brand-select">
            <el-option v-for="b in brands" :key="b.id" :label="b.brandName" :value="b.id" />
          </el-select>
        </el-form-item>
        <el-form-item>
          <div class="price-filter">
            <el-input-number v-model="query.minPrice" :min="0" placeholder="最低价" />
            <span class="price-separator">-</span>
            <el-input-number v-model="query.maxPrice" :min="0" placeholder="最高价" />
          </div>
        </el-form-item>
        <el-form-item><el-button type="primary" @click="search">查询</el-button></el-form-item>
        <el-form-item class="sort-item">
          <el-radio-group v-model="query.sortBy" class="sort-group" @change="search">
            <el-radio-button value="comprehensive">综合排序</el-radio-button>
            <el-radio-button value="sales">销量优先</el-radio-button>
            <el-radio-button value="price_asc">价格从低到高</el-radio-button>
            <el-radio-button value="price_desc">价格从高到低</el-radio-button>
          </el-radio-group>
        </el-form-item>
      </el-form>
    </el-card>

    <!-- 商品网格 -->
    <el-row :gutter="16">
      <el-col :xs="12" :sm="8" :md="6" v-for="p in products" :key="p.id">
        <ProductCard @click="$router.push(`/products/${p.id}`)">
          <template #media><el-image :src="p.mainImage || placeholder" fit="contain" /></template>
          <div class="p-name">{{ p.productName }}</div>
          <div class="p-subtitle">{{ p.productTitle || p.brief || `已售 ${p.sales} 件` }}</div>
          <div class="p-bottom">
            <div class="p-price"><span class="p-currency">¥</span><span class="p-value">{{ p.price }}</span></div>
            <el-button class="add-btn" type="primary" circle aria-label="查看商品并加购" @click.stop="$router.push(`/products/${p.id}`)">
              <el-icon><ShoppingCart /></el-icon>
            </el-button>
          </div>
        </ProductCard>
      </el-col>
    </el-row>
    <el-empty v-if="!products.length" description="没有找到符合条件的商品" :image-size="96" />

    <el-pagination v-if="total > 0" class="pager" background layout="total, prev, pager, next"
                   :total="total" :page-size="query.pageSize" v-model:current-page="query.pageNum"
                   @current-change="search" />
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { getProductPage, getCategoryTree, getBrandList } from '../api/product'

const products = ref([])
const categories = ref([])
const brands = ref([])
const total = ref(0)
const placeholder = 'https://via.placeholder.com/300'
const query = ref({ keyword: '', categoryId: null, brandId: null, minPrice: null, maxPrice: null, sortBy: 'comprehensive', pageNum: 1, pageSize: 12 })

async function search() {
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
  } catch (e) { /* 后端未实现时保持空 */ }
}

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
.filter-card { margin-bottom: var(--space-4); }
.filter-card :deep(.el-card__body) { padding: var(--space-4); }
.filter-form { display: flex; flex-wrap: wrap; gap: var(--space-3); }
.filter-form :deep(.el-form-item) { margin: 0; }
.keyword-input { width: 240px; }
.category-select { width: 150px; }
.brand-select { width: 140px; }
.price-filter { display: flex; align-items: center; gap: var(--space-2); }
.price-filter :deep(.el-input-number) { width: 110px; }
.price-separator { color: var(--color-gray-400); }
.sort-item { flex-basis: 100%; }
.sort-item :deep(.el-form-item__content) { justify-content: flex-end; }
.sort-group { max-width: 100%; overflow-x: auto; }
.pager { margin-top: var(--space-4); }
@media (max-width: 767px) {
  .keyword-input { width: 100%; }
  .filter-form > :deep(.el-form-item:first-child) { width: 100%; }
  .sort-item :deep(.el-form-item__content) { justify-content: flex-start; }
}
</style>
