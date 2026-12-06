<template>
  <div class="order-page">
    <div class="page-header">
      <h1>我的订单</h1>
      <p>查看订单状态、金额与处理进度</p>
    </div>
    <el-card>
      <el-tabs v-model="activeStatus" @tab-change="load">
        <el-tab-pane label="全部" name="" />
        <el-tab-pane label="待付款" name="0" />
        <el-tab-pane label="待发货" name="1" />
        <el-tab-pane label="待收货" name="2" />
        <el-tab-pane label="已完成" name="3" />
        <el-tab-pane label="已取消" name="4" />
      </el-tabs>

      <el-empty v-if="!orders.length" description="暂无相关订单" :image-size="96" />

      <div class="order-card" v-for="o in orders" :key="o.id">
        <div class="oc-head">
          <span class="oc-shop">{{ o.shopName }}</span>
          <span class="oc-no">订单号：{{ o.orderNo }}</span>
          <span class="oc-right">
            <span v-if="o.status === 0 && o.payRemainingSeconds != null"
                  class="oc-cd"
                  :title="remainingOf(o) > 0 ? '超时未支付将自动关闭订单' : '已超时，等待系统关闭'"
                  :class="{ urgent: isUrgent(remainingOf(o)), expired: remainingOf(o) <= 0 }">
              <template v-if="remainingOf(o) > 0">{{ formatCountdown(remainingOf(o)) }}</template>
              <template v-else>已超时，等待系统关闭</template>
            </span>
            <StatusTag :status="o.status">{{ statusText(o.status) }}</StatusTag>
          </span>
        </div>
        <div class="oc-body" @click="$router.push(`/orders/${o.id}`)">
          <el-image :src="o.firstImage || placeholder" fit="contain" class="oc-img" />
          <span class="oc-count">共 {{ o.itemCount }} 件商品</span>
          <span class="oc-amount">实付 <b>¥{{ o.payAmount }}</b></span>
          <span class="oc-time">{{ o.createdTime?.replace('T', ' ') }}</span>
        </div>
        <div class="oc-ops">
          <el-button v-if="o.status === 0" link type="primary" @click="$router.push(`/orders/${o.id}?pay=1`)">去支付</el-button>
          <el-button v-if="o.status === 0" link type="danger" @click="cancel(o)">取消订单</el-button>
          <el-button v-if="o.status === 2" link type="primary" @click="confirm(o)">确认收货</el-button>
          <el-button v-if="o.status === 3 && !o.commented" link type="primary" @click="$router.push(`/orders/${o.id}?comment=1`)">去评价</el-button>
          <el-tag v-else-if="o.status === 3" size="small" type="info">已评价</el-tag>
          <el-button link class="op-quiet" @click="$router.push(`/orders/${o.id}`)">查看详情</el-button>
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
const placeholder = 'https://via.placeholder.com/120'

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
  const params = { pageNum: pageNum.value, pageSize, status: activeStatus.value || undefined }
  const data = await getOrderPage(params)
  orders.value = data.list || []
  total.value = data.total || 0
  // 倒计时基数变了，重置本地计时起点
  loadedAt.value = Date.now()
  tickNow.value = loadedAt.value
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
  await cancelOrder(o.id)
  ElMessage.success('订单已取消')
  load()
}

async function confirm(o) {
  await ElMessageBox.confirm('请确认已收到商品', '确认收货', { type: 'warning' })
  await confirmOrder(o.id)
  ElMessage.success('已确认收货')
  load()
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
.page-header h1 { margin: 0; color: var(--color-gray-950); font-size: var(--fs-h1); line-height: var(--lh-h1); }
.page-header p { margin: var(--space-1) 0 0; color: var(--color-gray-500); font-size: var(--fs-caption); }
.order-card { margin-bottom: var(--space-4); overflow: hidden; background: var(--color-surface); border: 1px solid var(--color-gray-200); border-radius: var(--radius-lg); box-shadow: var(--shadow-card); }
.oc-head { display: flex; align-items: center; flex-wrap: wrap; gap: var(--space-3); min-height: 48px; padding: var(--space-2) var(--space-4); background: var(--color-gray-50); font-size: var(--fs-caption); }
.oc-shop { color: var(--color-gray-950); font-weight: 600; }
.oc-no { color: var(--color-gray-400); font-variant-numeric: tabular-nums; }
.oc-right { display: inline-flex; align-items: center; gap: var(--space-3); margin-left: auto; }
.oc-cd { padding: 1px var(--space-2); color: var(--color-warning); background: var(--color-warning-bg); border-radius: var(--radius-pill); font-size: var(--fs-mini); font-variant-numeric: tabular-nums; white-space: nowrap; cursor: default; }
.oc-cd.urgent { color: var(--color-danger); background: var(--color-danger-bg); font-weight: 600; }
.oc-cd.expired { color: var(--color-info); background: var(--color-info-bg); }
.oc-body { display: flex; align-items: center; flex-wrap: wrap; gap: var(--space-4); padding: var(--space-4); cursor: pointer; }
.oc-img { width: 80px; height: 80px; flex: none; background: var(--color-gray-50); border-radius: var(--radius-md); }
.oc-count { color: var(--color-gray-500); }
.oc-amount { margin-left: auto; color: var(--color-gray-500); }
.oc-amount b { color: var(--color-price); font-size: var(--fs-h2); font-weight: 700; font-variant-numeric: tabular-nums; }
.oc-time { width: 160px; color: var(--color-gray-400); font-size: var(--fs-mini); text-align: right; }
.oc-ops { display: flex; align-items: center; justify-content: flex-end; flex-wrap: wrap; gap: var(--space-3); padding: 0 var(--space-4) var(--space-4); }
.oc-ops :deep(.el-button + .el-button) { margin-left: 0; }
.oc-ops .op-quiet { color: var(--color-gray-500); }
.oc-ops .op-quiet:hover { color: var(--color-gray-950); }
.pager { justify-content: flex-end; }
@media (max-width: 767px) {
  .oc-right { width: 100%; justify-content: space-between; margin-left: 0; }
  .oc-amount { margin-left: 0; }
  .oc-time { width: auto; margin-left: auto; }
}
</style>
