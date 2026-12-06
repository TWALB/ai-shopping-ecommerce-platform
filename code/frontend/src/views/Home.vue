<template>
  <div class="home-page">
    <el-card class="banner">
      <h1>说清需求，我替你选型号</h1>
      <p>按预算和用途比对参数，直接给到能下单的那一款</p>
      <div class="banner-actions">
        <el-button class="cta cta-primary" size="large" @click="$router.push('/chat')">开始智能导购</el-button>
        <el-button class="cta cta-ghost" size="large" @click="$router.push('/products')">浏览商品</el-button>
      </div>
    </el-card>

    <h2 class="section-title">热门商品</h2>
    <div class="grid-wrap" v-loading="loading">
      <el-row :gutter="16">
        <el-col :xs="12" :sm="8" :md="6" v-for="p in hotProducts" :key="p.id">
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
                <span v-if="p.sales > 0" class="p-sales">已售 {{ p.sales }} 件</span>
                <span class="p-go" aria-hidden="true"><el-icon><ArrowRight /></el-icon></span>
              </div>
            </div>
          </ProductCard>
        </el-col>
      </el-row>
      <el-empty v-if="empty" description="暂无热门商品" :image-size="96">
        <el-button @click="$router.push('/products')">浏览全部商品</el-button>
      </el-empty>
      <div v-if="loadError" class="state-error">
        <p>{{ loadError }}</p>
        <el-button link type="primary" @click="loadHot">重新加载</el-button>
      </div>
      <div v-if="!empty && !loadError" class="more">
        <el-button link type="primary" @click="$router.push('/products')">
          查看全部商品<el-icon class="more-icon"><ArrowRight /></el-icon>
        </el-button>
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed, ref, onMounted } from 'vue'
import { getHotProducts } from '../api/product'

const hotProducts = ref([])
const loading = ref(false)
const loadError = ref('')

/** 与商品列表同一份价格写法，两个页面的价签才是同一种 */
const fmtPrice = (v) => {
  const n = Number(v || 0)
  return n.toLocaleString('zh-CN', { maximumFractionDigits: Number.isInteger(n) ? 0 : 2 })
}

/** 空态只在加载结束、没出错、确实没有数据时成立 */
const empty = computed(() => !loading.value && !loadError.value && hotProducts.value.length === 0)

async function loadHot() {
  loading.value = true
  loadError.value = ''
  try {
    hotProducts.value = await getHotProducts()
  } catch (e) {
    hotProducts.value = []
    loadError.value = '推荐商品加载失败，请检查网络后重试'
  } finally {
    loading.value = false
  }
}

onMounted(loadHot)
</script>

<style scoped>
.home-page { max-width: var(--content-max-mall); margin: 0 auto; }
.banner { margin-bottom: var(--space-6); border: 0; background: linear-gradient(135deg, var(--color-banner-bg-start), var(--color-banner-bg-end)); border-radius: var(--radius-lg); text-align: center; }
.banner :deep(.el-card__body) { padding: 48px var(--space-6); }
.banner h1 { margin-bottom: var(--space-2); color: var(--color-on-brand); font-size: var(--fs-display); line-height: var(--lh-display); font-weight: var(--fw-display); }
.banner p { margin: 0; color: var(--color-on-brand-muted); font-size: var(--fs-body-lg); }
.banner-actions { display: flex; justify-content: center; gap: var(--space-3); margin-top: var(--space-6); }
/* 横幅上的两个按钮自带外观，不继承 EP 的 primary 语义，避免「标签是主色、看到的是白色」 */
.banner-actions .cta { height: 44px; padding: 0 var(--space-6); border-radius: var(--radius-md); font-size: var(--fs-sub); }
.banner-actions .cta-primary { color: var(--color-primary); background: var(--color-on-brand); border: 1px solid var(--color-on-brand); }
.banner-actions .cta-primary:hover,
.banner-actions .cta-primary:focus { color: var(--color-primary); background: var(--color-primary-light-9); border-color: var(--color-primary-light-9); }
.banner-actions .cta-ghost { color: var(--color-on-brand); background: transparent; border: 1px solid var(--color-on-brand-muted); }
.banner-actions .cta-ghost:hover,
.banner-actions .cta-ghost:focus { color: var(--color-on-brand); background: var(--color-on-brand-hover); border-color: var(--color-on-brand); }
.section-title { margin: 0 0 var(--space-4); color: var(--color-gray-950); font-size: var(--fs-h1); line-height: var(--lh-h1); font-weight: var(--fw-h1); }
.grid-wrap { min-height: 420px; }
.more { margin-top: var(--space-5); text-align: center; }
.more-icon { margin-left: var(--space-1); }
.state-error { padding: 64px 0; text-align: center; }
.state-error p { margin: 0 0 var(--space-2); color: var(--color-gray-500); font-size: var(--fs-caption); }
</style>
