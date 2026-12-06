<template>
  <div class="detail-page">
    <!-- 加载：骨架而不是白屏 -->
    <div v-if="loading" class="state-loading">
      <el-skeleton :rows="8" animated />
    </div>

    <!-- 失败：说清楚是加载失败，并给出两条出路 -->
    <div v-else-if="loadError" class="state-error">
      <p>{{ loadError }}</p>
      <div class="state-actions">
        <el-button @click="load">重新加载</el-button>
        <el-button link type="primary" @click="$router.push('/products')">浏览全部商品</el-button>
      </div>
    </div>

    <template v-else-if="detail">
    <el-button class="back-link" link @click="$router.push('/products')">
      <el-icon><ArrowLeft /></el-icon>返回商品列表
    </el-button>
    <el-row :gutter="24">
      <!-- 左：图片区 -->
      <el-col :span="10">
        <el-image v-if="activeImage" :src="activeImage" :alt="detail.product.productName" fit="contain" class="main-img">
          <template #error><div class="img-fallback"><el-icon><Picture /></el-icon></div></template>
        </el-image>
        <div v-else class="main-img img-fallback"><el-icon><Picture /></el-icon></div>

        <div class="thumb-row" v-if="gallery.length > 1">
          <button v-for="(u, i) in gallery" :key="u" type="button" class="thumb"
                  :class="{ on: u === activeImage }"
                  :aria-label="`查看第 ${i + 1} 张商品图`" :aria-pressed="u === activeImage"
                  @click="activeImage = u">
            <el-image :src="u" :alt="`${detail.product.productName} 第 ${i + 1} 张图`" fit="contain" />
          </button>
        </div>
      </el-col>

      <!-- 右：信息区 -->
      <el-col :span="14">
        <h1 class="p-title">{{ detail.product.productName }}</h1>
        <p class="p-brief">{{ detail.product.productTitle || detail.product.brief }}</p>
        <div class="price-box">
          <span class="price">¥{{ fmtPrice(currentPrice) }}</span>
          <span class="origin-price" v-if="detail.product.originalPrice">¥{{ fmtPrice(detail.product.originalPrice) }}</span>
          <el-tag v-for="t in tagList" :key="t" size="small" type="info">{{ t }}</el-tag>
        </div>
        <div class="meta-row">
          <span>已售 {{ fmtNum(detail.product.sales) }} 件</span>
          <span>浏览 {{ fmtNum(detail.product.viewCount) }} 次</span>
          <span>库存 {{ fmtNum(currentStock) }} 件</span>
        </div>

        <!-- 店铺信息 -->
        <div class="shop-box" v-if="detail.shop">
          <el-icon><Shop /></el-icon>
          <span class="shop-name">{{ detail.shop.shopName }}</span>
          <el-button class="shop-ask" link type="primary" @click="openComplaint">联系商家</el-button>
        </div>

        <!-- 规格选择 -->
        <div v-if="detail.skus.length" class="sku-box">
          <div class="sku-label">选择规格：</div>
          <el-radio-group v-model="selectedSkuId">
            <el-radio-button v-for="s in detail.skus" :key="s.id" :value="s.id">
              {{ s.skuName }}
            </el-radio-button>
          </el-radio-group>
        </div>

        <!-- 数量 -->
        <div class="qty-box">
          <span class="sku-label">数量：</span>
          <el-input-number v-model="quantity" :min="1" :max="maxStock" />
        </div>

        <div class="action-row">
          <el-button size="large" :loading="cartLoading" @click="addCart">加入购物车</el-button>
          <el-button type="primary" size="large" @click="buyNow">立即购买</el-button>
        </div>
      </el-col>
    </el-row>

    <!-- 一个容器三档内容：描述 / 参数 / 评价，竖着堆两张长卡没人找得到参数 -->
    <el-card class="block">
      <el-tabs v-model="detailTab">
        <el-tab-pane v-if="detail.product.description" label="商品描述" name="desc">
          <p class="desc-text">{{ detail.product.description }}</p>
        </el-tab-pane>

        <el-tab-pane v-if="detail.attrs.length" :label="`规格参数（${detail.attrs.length}）`" name="attrs">
          <table class="attr-table">
            <tr v-for="a in detail.attrs" :key="a.id">
              <td class="attr-name">{{ a.attrName }}</td>
              <td>{{ a.attrValue }}</td>
            </tr>
          </table>
        </el-tab-pane>

        <el-tab-pane :label="`评价（${detail.commentSummary.total}）`" name="comments">
          <div class="comment-summary">
            商品 <b>{{ score(detail.commentSummary.avgProductScore) }}</b>
            <span class="dot">·</span>
            物流 <b>{{ score(detail.commentSummary.avgLogisticsScore) }}</b>
          </div>

          <div v-if="commentsError" class="comments-error">
            <p>评价加载失败</p>
            <el-button link type="primary" @click="loadComments">重新加载</el-button>
          </div>
          <el-empty v-else-if="!comments.length" description="暂无评价" :image-size="96" />

          <div class="comment" v-for="c in comments" :key="c.id">
            <div class="c-head">
              <b class="c-nick">{{ c.nickname }}</b>
              <span class="c-score">商品 <b>{{ score(c.productScore) }}</b></span>
              <span class="c-score">物流 <b>{{ score(c.logisticsScore) }}</b></span>
              <span class="c-time">{{ fmtDate(c.createdTime) }}</span>
            </div>
            <div class="c-content" v-if="c.content">{{ c.content }}</div>
            <div class="c-imgs" v-if="c.imageUrls">
              <el-image v-for="(u, i) in c.imageUrls.split(',')" :key="i" :src="u" :alt="`评价图片 ${i + 1}`"
                        fit="cover" class="c-img" :preview-src-list="c.imageUrls.split(',')" preview-teleported />
            </div>
            <div v-if="c.replyContent" class="c-reply">
              商家回复：{{ c.replyContent }}
            </div>
          </div>

          <el-pagination v-if="commentTotal > 0" class="pager" background layout="total, prev, pager, next"
                         :total="commentTotal" :page-size="commentPageSize" v-model:current-page="commentPageNum"
                         @current-change="loadComments" />
        </el-tab-pane>
      </el-tabs>
    </el-card>

    <el-dialog v-model="complaintDialog" title="联系商家" width="460px">
      <el-form label-width="76px">
        <el-form-item label="店铺">{{ detail?.shop?.shopName }}</el-form-item>
        <el-form-item label="类型">
          <el-radio-group v-model="complaintForm.type">
            <el-radio :value="0">咨询</el-radio>
            <el-radio :value="1">投诉</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="内容" required>
          <el-input v-model="complaintForm.content" type="textarea" :rows="4" maxlength="1000" show-word-limit
                    placeholder="请描述你的问题，商家回复后可在「我的咨询」查看" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="complaintDialog = false">取消</el-button>
        <el-button type="primary" :loading="complaintLoading" @click="submitComplaint">提交</el-button>
      </template>
    </el-dialog>
    </template>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { getProductDetail } from '../api/product'
import { addToCart } from '../api/cart'
import { getProductComments } from '../api/comment'
import { createComplaint } from '../api/complaint'

const route = useRoute()
const router = useRouter()
const detail = ref(null)
const loading = ref(true)
const loadError = ref('')
const activeImage = ref('')
const selectedSkuId = ref(null)
const quantity = ref(1)
const cartLoading = ref(false)
const comments = ref([])
const commentTotal = ref(0)
const commentPageNum = ref(1)
const commentPageSize = 5
const commentsError = ref(false)
const detailTab = ref('attrs')

/** 图集 = 主图 + 详情图，去重去空；第一张就是主图，点哪张都切到主位 */
const gallery = computed(() => {
  if (!detail.value) return []
  const list = [detail.value.product.mainImage, ...(detail.value.images || []).map((i) => i.imageUrl)]
  return [...new Set(list.filter(Boolean))]
})

const currentSku = computed(() => detail.value?.skus.find((s) => s.id === selectedSkuId.value) || null)
/** 价格与库存都跟着所选规格走：规格不同价格不同，库存也只算这一档 */
const currentPrice = computed(() => currentSku.value?.price ?? detail.value?.product.price ?? 0)
const currentStock = computed(() => (selectedSkuId.value ? currentSku.value?.stock ?? 0 : detail.value?.product.stock ?? 0))

const tagList = computed(() =>
  (detail.value?.product.tags || '')
    .split(/[,，]/)
    .map((t) => t.trim())
    .filter(Boolean)
)

const fmtPrice = (v) => {
  const n = Number(v || 0)
  return n.toLocaleString('zh-CN', { maximumFractionDigits: Number.isInteger(n) ? 0 : 2 })
}
const fmtNum = (v) => Number(v || 0).toLocaleString('zh-CN')

/** 评分统一一位小数，缺失就写「—」，不要留一个空的 toFixed 结果 */
const score = (v) => (v === null || v === undefined ? '—' : Number(v).toFixed(1))
/** 中文界面里精确到秒没有意义，只留日期 */
const fmtDate = (s) => (s ? String(s).slice(0, 10) : '')

const maxStock = computed(() => Math.max(currentStock.value, 1))

async function load() {
  loading.value = true
  loadError.value = ''
  try {
    detail.value = await getProductDetail(route.params.id)
    if (detail.value.skus.length) selectedSkuId.value = detail.value.skus[0].id
    activeImage.value = gallery.value[0] || ''
    detailTab.value = detail.value.attrs.length ? 'attrs' : detail.value.product.description ? 'desc' : 'comments'
    loadComments()
  } catch (e) {
    detail.value = null
    loadError.value = '商品加载失败，可能已下架或链接失效'
  } finally {
    loading.value = false
  }
}

async function loadComments() {
  commentsError.value = false
  try {
    const data = await getProductComments(route.params.id, { pageNum: commentPageNum.value, pageSize: commentPageSize })
    comments.value = data.list || []
    commentTotal.value = data.total || 0
  } catch (e) {
    comments.value = []
    commentTotal.value = 0
    commentsError.value = true
  }
}

async function addCart() {
  if (!selectedSkuId.value) {
    ElMessage.warning('请先选择规格')
    return
  }
  cartLoading.value = true
  try {
    await addToCart(selectedSkuId.value, quantity.value)
    ElMessage.success('已加入购物车')
  } catch (e) {
    /* 错误提示已由请求拦截器统一给出，这里只负责收尾，不重复弹窗 */
  } finally {
    cartLoading.value = false
  }
}

function buyNow() {
  if (!selectedSkuId.value) {
    ElMessage.warning('请先选择规格')
    return
  }
  const p = detail.value.product
  router.push(`/checkout?from=buy&productId=${p.id}&skuId=${selectedSkuId.value}&quantity=${quantity.value}`)
}

// ===== 咨询/投诉商家 =====
const complaintDialog = ref(false)
const complaintLoading = ref(false)
const complaintForm = ref({ type: 0, content: '' })

function openComplaint() {
  if (!detail.value?.shop) return
  complaintForm.value = { type: 0, content: '' }
  complaintDialog.value = true
}

async function submitComplaint() {
  const content = complaintForm.value.content.trim()
  if (!content) {
    ElMessage.warning('请填写咨询内容')
    return
  }
  complaintLoading.value = true
  try {
    await createComplaint({
      shopId: detail.value.shop.id,
      type: complaintForm.value.type,
      content
    })
    ElMessage.success('已提交，商家回复后可在「我的咨询」查看')
    complaintDialog.value = false
  } catch (e) { /* 错误已统一提示 */ } finally {
    complaintLoading.value = false
  }
}

onMounted(load)
</script>

<style scoped>
.detail-page { max-width: var(--content-max-mall); margin: 0 auto; }

/* 三态：骨架 / 失败 / 内容 */
.state-loading { padding: var(--space-6); background: var(--color-surface); border-radius: var(--radius-lg); }
.state-error { min-height: 320px; padding: 96px var(--space-6); text-align: center; }
.state-error p { margin: 0 0 var(--space-4); color: var(--color-gray-500); font-size: var(--fs-body); }
.state-actions { display: flex; align-items: center; justify-content: center; gap: var(--space-3); }
.comments-error { padding: var(--space-8) 0; text-align: center; }
.comments-error p { margin: 0 0 var(--space-2); color: var(--color-gray-500); font-size: var(--fs-caption); }
.main-img { width: 100%; height: 380px; background: linear-gradient(180deg, var(--color-surface), var(--color-product-image-bg-end)); border: 1px solid var(--color-gray-100); border-radius: var(--radius-lg); }
.thumb-row { display: flex; flex-wrap: wrap; gap: var(--space-2); margin-top: var(--space-3); }
/* 缩略图是真的能点：点哪张，主图换成哪张，选中态用主色描边而不是填色 */
.thumb {
  width: 64px;
  height: 64px;
  padding: 0;
  overflow: hidden;
  background: var(--color-surface);
  border: 1px solid var(--color-gray-200);
  border-radius: var(--radius-sm);
  cursor: pointer;
  transition: border-color var(--dur-fast) var(--ease-standard);
}
.thumb :deep(.el-image) { width: 100%; height: 100%; }
.thumb.on { border-color: var(--color-primary); box-shadow: 0 0 0 1px var(--color-primary); }
.thumb:focus-visible { outline: 2px solid var(--color-primary); outline-offset: 2px; }
.img-fallback { display: flex; align-items: center; justify-content: center; color: var(--color-gray-300); font-size: 40px; }
.p-title { margin-bottom: var(--space-2); color: var(--color-gray-950); font-size: var(--fs-h1); line-height: var(--lh-h1); font-weight: var(--fw-h1); }
.p-brief { margin-bottom: var(--space-3); color: var(--color-gray-500); line-height: var(--lh-body-lg); }
.price-box { display: flex; align-items: center; gap: var(--space-3); margin-bottom: var(--space-3); padding: var(--space-3) var(--space-4); background: var(--color-price-bg); border-radius: var(--radius-md); }
.price { color: var(--color-price); font-size: 24px; font-weight: 600; font-variant-numeric: tabular-nums; }
.origin-price { color: var(--color-gray-400); font-size: var(--fs-caption); font-variant-numeric: tabular-nums; text-decoration: line-through; }
.meta-row { display: flex; gap: var(--space-5); margin-bottom: var(--space-3); color: var(--color-gray-500); font-size: var(--fs-caption); font-variant-numeric: tabular-nums; }
.shop-box { display: flex; align-items: center; gap: 6px; margin-bottom: var(--space-3); padding: 10px 0; border-top: 1px dashed var(--color-gray-200); border-bottom: 1px dashed var(--color-gray-200); }
.shop-name { font-weight: 600; }
.shop-ask { margin-left: auto; }
.sku-box { margin-bottom: var(--space-3); }
.sku-label { margin-bottom: 6px; color: var(--color-gray-600); font-size: var(--fs-body); }
.qty-box { margin-bottom: var(--space-4); }
.action-row { display: flex; flex-wrap: wrap; gap: var(--space-3); }
.block { margin-top: var(--space-5); }
.desc-text { margin: 0; color: var(--color-gray-700); font-size: var(--fs-body); line-height: 1.8; white-space: pre-wrap; }
.comment-summary { margin-bottom: var(--space-3); color: var(--color-gray-500); font-size: var(--fs-caption); }
.comment-summary b { color: var(--color-gray-950); font-weight: 500; font-variant-numeric: tabular-nums; }
.comment-summary .dot { margin: 0 6px; color: var(--color-gray-300); }
.attr-table { width: 100%; border-collapse: collapse; font-size: var(--fs-body); }
.attr-table td { padding: var(--space-2) var(--space-3); border-bottom: 1px solid var(--color-gray-100); }
.attr-name { width: 140px; color: var(--color-gray-500); background: var(--color-gray-50); }
.comment { padding: var(--space-3) 0; border-bottom: 1px solid var(--color-gray-100); }
.c-head { display: flex; align-items: center; gap: var(--space-3); }
.c-nick { font-weight: 600; }
.c-score { color: var(--color-gray-500); font-size: var(--fs-mini); font-variant-numeric: tabular-nums; }
.c-score b { color: var(--color-gray-700); font-weight: 500; }
.c-time { margin-left: auto; color: var(--color-gray-400); font-size: var(--fs-mini); }
.c-content { margin-top: 6px; color: var(--color-gray-600); line-height: 1.6; }
.c-imgs { display: flex; flex-wrap: wrap; gap: var(--space-2); margin-top: var(--space-2); }
.c-img { width: 84px; height: 84px; border-radius: var(--radius-sm); }
.c-reply { margin-top: var(--space-2); padding: var(--space-2) var(--space-3); color: var(--color-primary); background: var(--color-primary-light-9); border-radius: var(--radius-sm); font-size: var(--fs-caption); }
.pager { margin-top: var(--space-4); justify-content: flex-end; }
.back-link { margin-bottom: var(--space-3); padding: 0; color: var(--color-gray-500); font-size: var(--fs-caption); }
.back-link:hover { color: var(--color-gray-950); }
</style>
