<template>
  <div class="order-page">
    <div class="page-header">
      <h1>我的订单</h1>
      <p>待付款订单超时自动关闭；退款与售后在订单详情里发起</p>
    </div>
    <el-card>
      <el-tabs v-model="activeStatus" @tab-change="switchStatus">
        <el-tab-pane label="全部" name="" />
        <el-tab-pane label="待付款" name="0" />
        <el-tab-pane label="待发货" name="1" />
        <el-tab-pane label="待收货" name="2" />
        <el-tab-pane label="已完成" name="3" />
        <el-tab-pane label="已取消" name="4" />
        <el-tab-pane label="售后中" name="5" />
      </el-tabs>

      <div v-loading="loading" class="order-list">
        <div v-if="loadError" class="state-error">
          <p>{{ loadError }}</p>
          <el-button link type="primary" @click="load">重新加载</el-button>
        </div>

        <el-empty v-else-if="!orders.length && !loading" description="暂无相关订单" :image-size="96">
          <el-button @click="$router.push('/products')">去逛逛</el-button>
        </el-empty>

        <div class="order-card" v-for="o in orders" :key="o.id">
        <div class="oc-head">
          <span class="oc-shop">{{ o.shopName }}</span>
          <span class="oc-no">订单号 <b>{{ o.orderNo }}</b></span>
          <span class="oc-right">
            <span v-if="o.status === 0 && o.payRemainingSeconds != null"
                  class="oc-cd"
                  role="timer"
                  :title="remainingOf(o) > 0 ? '超时未支付将自动关闭订单' : '已超时，等待系统关闭'"
                  :aria-label="remainingOf(o) > 0 ? `剩余支付时间 ${formatCountdown(remainingOf(o))}，超时未支付将自动关闭订单` : '已超时，等待系统关闭'"
                  :class="{ urgent: isUrgent(remainingOf(o)), expired: remainingOf(o) <= 0 }">
              <template v-if="remainingOf(o) > 0">{{ formatCountdown(remainingOf(o)) }}</template>
              <template v-else>已超时，等待系统关闭</template>
            </span>
            <StatusTag :status="o.status">{{ statusText(o.status) }}</StatusTag>
          </span>
        </div>
        <div class="oc-body" @click="$router.push(`/orders/${o.id}`)">
          <el-image v-if="o.firstImage" :src="o.firstImage" fit="cover" class="oc-img" alt="" />
          <div v-else class="oc-img oc-img-fallback"><el-icon><Picture /></el-icon></div>
          <div class="oc-main">
            <p class="oc-name">{{ o.firstItemName || '商品快照缺失' }}</p>
            <p class="oc-sub">共 {{ o.itemCount }} 件</p>
          </div>
          <span class="oc-amount">实付 <b>¥{{ fmtAmount(o.payAmount) }}</b></span>
          <span class="oc-time">{{ fmtTime(o.createdTime) }}</span>
        </div>
        <div class="oc-ops">
          <el-button v-if="o.status === 0" link type="primary" :disabled="actingId === o.id" @click="$router.push(`/orders/${o.id}?pay=1`)">去支付</el-button>
          <el-button v-if="o.status === 0" link type="danger" :loading="actingId === o.id" :disabled="actingId !== null && actingId !== o.id" @click="cancel(o)">取消订单</el-button>
          <el-button v-if="o.status === 2" link type="primary" :loading="actingId === o.id" :disabled="actingId !== null && actingId !== o.id" @click="confirm(o)">确认收货</el-button>
          <el-button v-if="o.status === 3 && !o.commented" link type="primary" @click="$router.push(`/orders/${o.id}?comment=1`)">去评价</el-button>
          <el-tag v-else-if="o.status === 3" size="small" type="info">已评价</el-tag>
          <el-button link class="op-quiet" @click="$router.push(`/orders/${o.id}`)">查看详情</el-button>
        </div>
        </div>
      </div>

      <el-pagination v-if="total > 0" class="pager" background layout="prev, pager, next, total"
                     :total="total" :page-size="pageSize" v-model:current-page="pageNum"
                     @current-change="load" />
    </el-card>
  </div>
</template>

<script setup>
import { ref, onMounted, onUnmounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { getOrderPage, cancelOrder, confirmOrder } from '../api/order'
import { formatCountdown, isUrgent } from '../utils/countdown'

const orders = ref([])
const activeStatus = ref('')
const pageNum = ref(1)
const pageSize = 10
const total = ref(0)
const loading = ref(false)
const loadError = ref('')
/** 正在提交动作的订单 id：取消/确认收货期间只锁这一张卡，不锁整页 */
const actingId = ref(null)

/** 金额：两位小数、千分位，靠 tabular-nums 对齐成列 */
const fmtAmount = (v) => Number(v || 0).toFixed(2)
/** 时间：2026-12-06T10:20:30 → 2026-12-06 10:20 */
function fmtTime(t) {
  if (!t) return ''
  return String(t).replace('T', ' ').slice(0, 16)
}

// —— 待付款倒计时：服务端下发剩余秒数，这里只按页面停留时间本地递减
const tickNow = ref(Date.now())
const loadedAt = ref(Date.now())
const zeroRefreshed = new Set()
let timer = null

/** 某订单当前剩余秒数（本地递减后的值） */
function remainingOf(o) {
  if (o.payRemainingSeconds == null) return 0
  const elapsed = Math.floor((tickNow.value - loadedAt.value) / 1000)
  return Math.max(0, o.payRemainingSeconds - elapsed)
}

const statusMap = { 0: '待付款', 1: '待发货', 2: '待收货', 3: '已完成', 4: '已取消', 5: '售后中' }
const statusText = (s) => statusMap[s] || '未知'

async function load() {
  loading.value = true
  loadError.value = ''
  try {
    const params = { pageNum: pageNum.value, pageSize, status: activeStatus.value || undefined }
    const data = await getOrderPage(params)
    orders.value = data.list || []
    total.value = data.total || 0
    // 倒计时基数变了，重置本地计时起点
    loadedAt.value = Date.now()
    tickNow.value = loadedAt.value
    // 只保留本页仍在的订单，避免脏 id 一直占着集合
    const alive = new Set(orders.value.map((o) => o.id))
    zeroRefreshed.forEach((id) => { if (!alive.has(id)) zeroRefreshed.delete(id) })
  } catch {
    // 错误提示由 request.js 拦截器统一弹出，这里只负责把页面从假空态里拉出来
    orders.value = []
    total.value = 0
    loadError.value = '订单没能加载出来，可能是网络或服务异常'
  } finally {
    loading.value = false
  }
}

/** 切 tab 回到第 1 页再取数，否则会拿着上一组的页码去查新状态（多半是空列表） */
function switchStatus() {
  pageNum.value = 1
  load()
}

async function cancel(o) {
  try {
    await ElMessageBox.confirm(
      '取消后无法恢复，如需购买请重新下单。',
      '确定取消该订单吗？',
      {
        type: 'warning',
        confirmButtonText: '确定取消',
        cancelButtonText: '暂不取消',
        confirmButtonClass: 'el-button--danger'
      }
    )
  } catch {
    return // 用户选择「暂不取消」
  }
  try {
    actingId.value = o.id
    await cancelOrder(o.id)
    ElMessage.success('订单已取消')
    await load()
  } finally {
    actingId.value = null
  }
}

async function confirm(o) {
  try {
    await ElMessageBox.confirm('请确认已收到商品，确认后订单完成，无法撤销。', '确认收货', {
      type: 'warning',
      confirmButtonText: '确认收货',
      cancelButtonText: '再等等'
    })
  } catch {
    return // 用户点了「再等等」
  }
  try {
    actingId.value = o.id
    await confirmOrder(o.id)
    ElMessage.success('已确认收货')
    await load()
  } finally {
    actingId.value = null
  }
}

onMounted(() => {
  load()
  timer = setInterval(() => {
    tickNow.value = Date.now()
    // 归零后与后端同步一次：订单可能刚被定时任务关掉，此时应显示「已取消」而不是继续停在待付款
    orders.value.forEach((o) => {
      if (o.status === 0 && o.payRemainingSeconds != null
          && remainingOf(o) <= 0 && !zeroRefreshed.has(o.id)) {
        zeroRefreshed.add(o.id)
        load()
      }
    })
  }, 1000)
})

onUnmounted(() => {
  if (timer) clearInterval(timer)
})
</script>

<style scoped>
.order-page { max-width: var(--content-max-mall); margin: 0 auto; }
.page-header { margin-bottom: var(--space-5); }
.page-header h1 { margin: 0; color: var(--color-gray-950); font-size: var(--fs-h1); line-height: var(--lh-h1); font-weight: var(--fw-h1); }
.page-header p { margin: var(--space-1) 0 0; color: var(--color-gray-500); font-size: var(--fs-caption); }
.order-card { margin-bottom: var(--space-4); overflow: hidden; background: var(--color-surface); border: 1px solid var(--color-gray-200); border-radius: var(--radius-lg); }
.oc-head { display: flex; align-items: center; flex-wrap: wrap; gap: var(--space-3); min-height: 48px; padding: var(--space-2) var(--space-4); background: var(--color-gray-50); font-size: var(--fs-caption); }
.oc-shop { color: var(--color-gray-950); font-weight: 600; }
.oc-no { color: var(--color-gray-400); }
.oc-no b { color: var(--color-gray-700); font-weight: 500; font-variant-numeric: tabular-nums; letter-spacing: 0.2px; }
.oc-right { display: inline-flex; align-items: center; gap: var(--space-3); margin-left: auto; }
.oc-cd { padding: 1px var(--space-2); color: var(--color-warning); background: var(--color-warning-bg); border-radius: var(--radius-pill); font-size: var(--fs-mini); font-variant-numeric: tabular-nums; white-space: nowrap; cursor: default; }
.oc-cd.urgent { color: var(--color-danger); background: var(--color-danger-bg); font-weight: 600; }
.oc-cd.expired { color: var(--color-info); background: var(--color-info-bg); }
.oc-body { display: flex; align-items: center; gap: var(--space-4); padding: var(--space-4); cursor: pointer; transition: background-color var(--dur-fast) var(--ease-standard); }
.oc-body:hover { background: var(--color-gray-50); }
.oc-img { width: 80px; height: 80px; flex: none; background: var(--color-gray-50); border-radius: var(--radius-md); overflow: hidden; }
.oc-img-fallback { display: grid; place-items: center; color: var(--color-gray-400); font-size: 24px; }
.oc-main { flex: 1; min-width: 0; }
.oc-name { margin: 0; color: var(--color-gray-950); font-size: var(--fs-body); line-height: var(--lh-body); display: -webkit-box; -webkit-line-clamp: 2; -webkit-box-orient: vertical; overflow: hidden; }
.oc-sub { margin: var(--space-1) 0 0; color: var(--color-gray-500); font-size: var(--fs-caption); }
.oc-amount { color: var(--color-gray-500); font-size: var(--fs-caption); white-space: nowrap; }
.oc-amount b { color: var(--color-price); font-size: var(--fs-h3); font-weight: 600; font-variant-numeric: tabular-nums; }
.oc-time { color: var(--color-gray-400); font-size: var(--fs-mini); font-variant-numeric: tabular-nums; white-space: nowrap; }
.oc-ops { display: flex; align-items: center; justify-content: flex-end; flex-wrap: wrap; gap: var(--space-3); padding: 0 var(--space-4) var(--space-4); }
.oc-ops :deep(.el-button + .el-button) { margin-left: 0; }
.oc-ops .op-quiet { color: var(--color-gray-500); }
.oc-ops .op-quiet:hover { color: var(--color-gray-950); }
.pager { justify-content: flex-end; }
.state-error { display: flex; flex-direction: column; align-items: center; gap: var(--space-2); padding: var(--space-8) 0; color: var(--color-gray-500); font-size: var(--fs-caption); }
.state-error p { margin: 0; }
@media (max-width: 767px) {
  .oc-right { width: 100%; justify-content: space-between; margin-left: 0; }
  .oc-body { flex-wrap: wrap; }
  .oc-main { flex-basis: calc(100% - 96px); }
  .oc-amount { margin-left: 96px; }
  .oc-time { margin-left: auto; }
}
</style>
