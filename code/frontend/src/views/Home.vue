<template>
  <div class="home-page">
    <el-card class="banner">
      <h1>欢迎来到数码商城</h1>
      <p>大模型智能导购 · 帮您快速找到合适的数码产品</p>
      <div class="banner-actions">
        <el-button type="primary" size="large" @click="$router.push('/chat')">开始智能导购 →</el-button>
        <el-button size="large" @click="$router.push('/products')">浏览商品</el-button>
      </div>
    </el-card>

    <h2 class="section-title">热门商品</h2>
    <el-row :gutter="16">
      <el-col :xs="12" :sm="8" :md="6" v-for="p in hotProducts" :key="p.id">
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
    <el-empty v-if="!hotProducts.length" description="暂无推荐商品，换个分类看看" :image-size="96" />
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { getHotProducts } from '../api/product'

const hotProducts = ref([])
const placeholder = 'https://via.placeholder.com/300'

onMounted(async () => {
  try {
    hotProducts.value = await getHotProducts()
  } catch (e) { /* 后端未实现时保持空 */ }
})
</script>

<style scoped>
.home-page { max-width: var(--content-max-mall); margin: 0 auto; }
.banner { margin-bottom: var(--space-6); border: 0; background: linear-gradient(135deg, var(--color-banner-bg-start), var(--color-banner-bg-end)); text-align: center; }
.banner :deep(.el-card__body) { padding: 48px var(--space-6); }
.banner h1 { margin-bottom: var(--space-2); color: var(--color-nav-text-active); font-size: var(--fs-display); line-height: var(--lh-display); font-weight: var(--fw-display); }
.banner p { margin: 0; color: var(--color-nav-text); font-size: var(--fs-body-lg); }
.banner-actions { display: flex; justify-content: center; gap: var(--space-3); margin-top: var(--space-6); }
.banner-actions .el-button--primary { color: var(--color-primary); background: var(--color-surface); border-color: var(--color-surface); }
.banner-actions .el-button--primary:hover { background: var(--color-primary-light-9); border-color: var(--color-primary-light-9); }
.banner-actions .el-button:not(.el-button--primary) { color: var(--color-nav-text-active); background: transparent; border-color: var(--color-nav-text-active); }
.banner-actions .el-button:not(.el-button--primary):hover { background: var(--color-nav-item-hover-bg); }
.section-title { margin: 0 0 var(--space-4); color: var(--color-gray-950); font-size: var(--fs-h1); line-height: var(--lh-h1); font-weight: var(--fw-h1); }
</style>
