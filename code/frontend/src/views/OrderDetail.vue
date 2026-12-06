<template>
  <div class="detail-page" v-loading="loading">
    <div class="page-header">
      <router-link class="back-link" to="/orders">
        <el-icon><ArrowLeft /></el-icon>返回订单列表
      </router-link>
      <h1>订单详情</h1>
    </div>

    <div v-if="loadError" class="state-error">
      <p>{{ loadError }}</p>
      <el-button link type="primary" @click="$router.push('/orders')">返回订单列表</el-button>
    </div>

    <template v-else-if="detail">
    <div class="status-card">
      <div class="ss-left">
        <StatusTag :status="detail.status">{{ statusText(detail.status) }}</StatusTag>
        <span class="ss-hint">{{ statusHint }}</span>
      </div>
      <span v-if="detail.status === 0 && detail.payRemainingSeconds != null"
            class="pay-timer"
            role="timer"
            :class="{ urgent: isUrgent(remain), expired: remain <= 0 }">
        <template v-if="remain > 0">剩余 <b>{{ formatCountdown(remain) }}</b> 后自动取消</template>
        <template v-else>已超时，订单正在关闭</template>
      </span>
    </div>

    <div class="meta-row">
      <span>订单号 <b class="mono">{{ detail.orderNo }}</b></span>
      <span>下单时间 {{ fmtTime(detail.createdTime) }}</span>
      <div class="meta-ops">
        <el-button v-if="detail.status === 0" type="primary" @click="openPay">立即支付 ¥{{ money(detail.payAmount) }}</el-button>
        <el-button v-if="detail.status === 0" link type="danger" @click="cancel">取消订单</el-button>
        <el-button v-if="detail.status === 2" type="primary" :loading="confirming" @click="confirm">确认收货</el-button>
        <el-button v-if="detail.status === 3 && !commented" @click="openComment">评价商品</el-button>
        <span v-else-if="detail.status === 3" class="done-hint">已提交评价</span>
      </div>
    </div>

    <div class="cols">
      <div class="col-main">
        <el-card class="block">
          <template #header>
            <span class="block-title">商品清单</span>
            <span class="block-sub">{{ detail.shopName }}</span>
          </template>
          <div class="item" v-for="it in detail.items" :key="it.orderItemId">
            <FallbackImage :src="it.productImage" fit="contain" class="i-img" @click="$router.push(`/products/${it.productId}`)" />
            <div class="i-info">
              <div class="i-name">{{ it.productName }}</div>
              <div class="i-sku">{{ it.skuName }}</div>
            </div>
            <span class="i-price">¥{{ money(it.price) }}<span class="i-qty"> × {{ it.quantity }}</span></span>
            <span class="i-sub">¥{{ money(it.totalAmount) }}</span>
            <span class="i-ops">
              <el-tag v-if="runningAfterSale(it.orderItemId)" type="warning" size="small">售后处理中</el-tag>
              <el-button v-else-if="detail.status === 2 || detail.status === 3" link type="primary"
                         @click="openAfterSale(it)">申请售后</el-button>
            </span>
          </div>
          <div class="amount-box">
            <div class="am-row"><span>商品金额</span><b>¥{{ money(detail.totalAmount) }}</b></div>
            <div class="am-row"><span>运费</span><b>¥{{ money(detail.freightAmount) }}</b></div>
            <div class="am-row is-total"><span>实付金额</span><b>¥{{ money(detail.payAmount) }}</b></div>
            <div v-if="detail.remark" class="remark">备注：{{ detail.remark }}</div>
          </div>
        </el-card>

        <el-card v-if="afterSales.length" class="block">
          <template #header><span class="block-title">售后记录</span></template>
          <div v-for="a in afterSales" :key="a.id" class="as-row">
            <div class="as-top">
              <span class="as-no">No. {{ a.afterSaleNo }}</span>
              <StatusTag :type="asStatusTag(a.status)">{{ asStatusText(a.status) }}</StatusTag>
              <span class="as-time">{{ fmtTime(a.createdTime) }}</span>
              <el-button v-if="a.status === 0" link type="danger" class="as-op" @click="cancelAfterSaleItem(a)">撤销</el-button>
            </div>
            <div class="as-bottom">
              <span class="as-name">{{ a.productName }}</span>
              <span>{{ asTypeText(a.type) }}</span>
              <span class="as-amt">¥{{ money(a.amount) }}</span>
            </div>
          </div>
        </el-card>
      </div>

      <aside class="col-side">
        <el-card class="block">
          <template #header><span class="block-title">收货信息</span></template>
          <div class="recv">{{ detail.receiver.name }}</div>
          <div class="recv-phone">{{ detail.receiver.phone }}</div>
          <div class="recv-addr">{{ detail.receiver.address }}</div>
        </el-card>

        <el-card v-if="tracks.length" class="block">
          <template #header><span class="block-title">物流跟踪</span></template>
          <div v-if="detail.logistics" class="lg-line">
            <span>{{ detail.logistics.companyName }}</span>
            <b class="mono">{{ detail.logistics.logisticsNo }}</b>
          </div>
          <el-timeline class="lg-track">
            <el-timeline-item v-for="(t, i) in tracks" :key="i" :timestamp="fmtTime(t.trackTime)">
              {{ t.trackInfo }}
            </el-timeline-item>
          </el-timeline>
        </el-card>

        <el-card v-if="detail.payment" class="block">
          <template #header><span class="block-title">支付信息</span></template>
          <div class="kv"><span>流水号</span><b class="mono">{{ detail.payment.paymentNo }}</b></div>
          <div class="kv"><span>支付时间</span><b>{{ fmtTime(detail.payment.payTime) }}</b></div>
        </el-card>
      </aside>
    </div>

    </template>

    <!-- 支付弹窗 -->
    <el-dialog v-model="payDialog" title="支付订单" width="420px">
      <div class="pay-box">
        <div class="pay-amount-big">¥{{ money(detail?.payAmount) }}</div>
        <div v-if="remain > 0" class="pay-left">剩余支付时间 <b>{{ formatCountdown(remain) }}</b></div>
      </div>
      <template #footer>
        <el-button @click="payDialog = false">取消</el-button>
        <el-button type="primary" :loading="paying" @click="doPay">确认支付</el-button>
      </template>
    </el-dialog>

    <!-- 售后申请弹窗 -->
    <el-dialog v-model="afterSaleDialog" title="申请售后" width="520px">
      <el-form label-width="100px">
        <el-form-item label="商品">{{ asForm.productName }}</el-form-item>
        <el-form-item label="售后类型">
          <el-radio-group v-model="asForm.type">
            <el-radio :value="0">仅退款</el-radio>
            <el-radio :value="1">退货退款</el-radio>
            <el-radio :value="2">换货</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item v-if="asForm.type !== 2" label="退款金额">
          <el-input-number v-model="asForm.amount" :min="0.01" :max="asForm.maxAmount" :precision="2" />
          <span class="as-tip">该商品实付 ¥{{ money(asForm.maxAmount) }}</span>
        </el-form-item>
        <el-form-item label="申请原因">
          <el-input v-model="asForm.reason" type="textarea" :rows="3" maxlength="300" show-word-limit
                    placeholder="说明商品问题，便于商家判断" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="afterSaleDialog = false">取消</el-button>
        <el-button type="primary" :loading="applying" @click="submitAfterSale">提交申请</el-button>
      </template>
    </el-dialog>

    <!-- 评价弹窗 -->
    <el-dialog v-model="commentDialog" title="评价商品" width="640px">
      <div class="comment-item" v-for="it in detail.items" :key="it.orderItemId">
        <div class="ci-head">
          <span class="ci-name">{{ it.productName }}</span>
          <span class="ci-sku">{{ it.skuName }}</span>
        </div>
        <div class="ci-form">
          <span>商品评分</span>
          <el-rate v-model="commentForms[it.orderItemId].productScore" />
          <span>物流评分</span>
          <el-rate v-model="commentForms[it.orderItemId].logisticsScore" />
          <el-checkbox v-model="commentForms[it.orderItemId].isAnonymous" class="ci-anon">匿名</el-checkbox>
        </div>
        <el-input v-model="commentForms[it.orderItemId].content" type="textarea" :rows="2"
                  placeholder="使用感受（选填）" maxlength="500" show-word-limit />
      </div>
      <template #footer>
        <el-button @click="commentDialog = false">取消</el-button>
        <el-button type="primary" :loading="commenting" @click="submitComments">提交评价</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, computed, onMounted, onUnmounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { formatCountdown, isUrgent } from '../utils/countdown'
import { getOrderDetail, cancelOrder, confirmOrder, getOrderTrack, payOrder } from '../api/order'
import { submitComment } from '../api/comment'
import { applyAfterSale, getMyAfterSalePage, cancelAfterSale } from '../api/afterSale'

const route = useRoute()
const router = useRouter()
const detail = ref(null)
const tracks = ref([])
const loading = ref(true)
const loadError = ref('')
const confirming = ref(false)
const commented = ref(false)
const payDialog = ref(false)
const paying = ref(false)
const commentDialog = ref(false)
const commenting = ref(false)
const commentForms = ref({})

// —— 待付款倒计时（服务端下发基数，本地按停留时间递减）
const tickNow = ref(Date.now())
const loadedAt = ref(Date.now())
const zeroRefreshed = ref(false)
let timer = null
const remain = computed(() => {
  const base = detail.value?.payRemainingSeconds
  if (base == null) return 0
  const elapsed = Math.floor((tickNow.value - loadedAt.value) / 1000)
  return Math.max(0, base - elapsed)
})

// 售后
const afterSales = ref([])
const afterSaleDialog = ref(false)
const applying = ref(false)
const asForm = ref({ orderItemId: null, productName: '', type: 0, amount: 0, maxAmount: 0, reason: '' })
const asStatusMap = { 0: '待商家处理', 1: '商家同意', 2: '商家拒绝', 3: '平台介入', 4: '已完成', 5: '已撤销' }
const asTypeMap = { 0: '仅退款', 1: '退货退款', 2: '换货' }
const asStatusText = (s) => asStatusMap[s] || '未知'
const asTypeText = (t) => asTypeMap[t] || '售后'
const asStatusTag = (s) => (s === 0 ? 'warning' : s === 1 ? 'success' : s === 2 ? 'danger'
  : s === 3 ? 'primary' : s === 4 ? 'success' : 'info')

/** 该明细是否有进行中的售后 */
function runningAfterSale(orderItemId) {
  return afterSales.value.some((a) => a.orderItemId === orderItemId && [0, 1, 3].includes(a.status))
}

async function loadAfterSales() {
  if (!detail.value) return
  try {
    const data = await getMyAfterSalePage({ orderId: detail.value.id, pageNum: 1, pageSize: 20 })
    afterSales.value = (data && data.list) || []
  } catch (e) {
    afterSales.value = []
  }
}

function openAfterSale(item) {
  const amount = Number(item.totalAmount || 0)
  asForm.value = {
    orderItemId: item.orderItemId,
    productName: item.productName,
    type: 0,
    amount,
    maxAmount: amount,
    reason: ''
  }
  afterSaleDialog.value = true
}

async function submitAfterSale() {
  if (!asForm.value.reason.trim()) {
    ElMessage.warning('请填写申请原因')
    return
  }
  applying.value = true
  try {
    await applyAfterSale({
      orderId: detail.value.id,
      orderItemId: asForm.value.orderItemId,
      type: asForm.value.type,
      reason: asForm.value.reason.trim(),
      amount: asForm.value.type === 2 ? 0 : asForm.value.amount
    })
    ElMessage.success('售后申请已提交，等待商家处理')
    afterSaleDialog.value = false
    load()
  } catch (e) {
    /* 错误已统一提示 */
  } finally {
    applying.value = false
  }
}

async function cancelAfterSaleItem(row) {
  try {
    await ElMessageBox.confirm('撤销后该售后单关闭，如需处理要重新申请。', `撤销售后单 ${row.afterSaleNo}`, {
      type: 'warning',
      confirmButtonText: '确定撤销',
      cancelButtonText: '保留'
    })
  } catch {
    return // 用户选择「保留」
  }
  await cancelAfterSale(row.id)
  ElMessage.success('售后单已撤销')
  await load()
}

const statusMap = { 0: '待付款', 1: '待发货', 2: '待收货', 3: '已完成', 4: '已取消', 5: '售后中' }
const statusText = (s) => statusMap[s] || '未知'
/** 金额统一两位小数，配 tabular-nums 成列 */
const money = (v) => Number(v || 0).toFixed(2)
/** 时间统一到分钟：2026-12-06T10:20:30 → 2026-12-06 10:20 */
function fmtTime(t) {
  if (!t) return ''
  return String(t).replace('T', ' ').slice(0, 16)
}
const statusHintMap = {
  0: '完成支付后，商家开始备货',
  1: '商家正在备货，发出后可在这里看物流',
  2: '商品已发出，收到货请确认收货',
  3: '交易已完成，可评价商品或申请售后',
  4: '订单已取消，如需商品请重新下单',
  5: '售后处理中，进度见下方售后记录'
}
const statusHint = computed(() => statusHintMap[detail.value?.status] || '')

async function load() {
  loading.value = true
  loadError.value = ''
  try {
    detail.value = await getOrderDetail(route.params.id)
    loadedAt.value = Date.now()
    tickNow.value = loadedAt.value
    if (detail.value.logistics) {
      tracks.value = await getOrderTrack(route.params.id)
    } else {
      tracks.value = []
    }
    await loadAfterSales()
  } catch (e) {
    // 错误提示由 request.js 拦截器统一弹出，这里保证页面不会永久白屏
    detail.value = null
    tracks.value = []
    afterSales.value = []
    loadError.value = '订单没能加载出来，可能链接已失效或无权查看'
  } finally {
    loading.value = false
  }
}

function openPay() {
  payDialog.value = true
}

async function doPay() {
  paying.value = true
  try {
    await payOrder(detail.value.id)
    ElMessage.success('支付成功')
    payDialog.value = false
    load()
  } catch (e) {
    /* 错误已统一提示 */
  } finally {
    paying.value = false
  }
}

async function cancel() {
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
  await cancelOrder(detail.value.id)
  ElMessage.success('订单已取消')
  load()
}

async function confirm() {
  try {
    await ElMessageBox.confirm('请确认已收到商品，确认后订单完成，无法撤销。', '确认收货', {
      type: 'warning',
      confirmButtonText: '确认收货',
      cancelButtonText: '再等等'
    })
  } catch {
    return // 用户点了「再等等」
  }
  confirming.value = true
  try {
    await confirmOrder(detail.value.id)
    ElMessage.success('已确认收货')
    await load()
  } finally {
    confirming.value = false
  }
}

function openComment() {
  if (!detail.value?.items?.length) return
  const forms = {}
  detail.value.items.forEach((it) => {
    forms[it.orderItemId] = { productScore: 5, logisticsScore: 5, content: '', isAnonymous: false }
  })
  commentForms.value = forms
  commentDialog.value = true
}

async function submitComments() {
  commenting.value = true
  let done = 0
  try {
    for (const it of detail.value.items) {
      const f = commentForms.value[it.orderItemId]
      if (!f || !f.productScore) continue
      await submitComment({
        orderId: detail.value.id,
        orderItemId: it.orderItemId,
        productScore: f.productScore,
        logisticsScore: f.logisticsScore,
        content: f.content,
        isAnonymous: f.isAnonymous
      })
      done += 1
    }
    if (done) {
      ElMessage.success(`已提交 ${done} 条评价`)
      commented.value = true
      commentDialog.value = false
    }
  } catch (e) {
    // 中途失败时前面几条已经入库，如实说明，避免用户以为整批没提交
    if (done) {
      commented.value = true
      commentDialog.value = false
      ElMessage.warning(`已提交 ${done} 条，剩余的请重新提交`)
    }
  } finally {
    commenting.value = false
  }
}

onMounted(async () => {
  await load()
  if (route.query.pay === '1' && detail.value?.status === 0) openPay()
  if (route.query.comment === '1' && detail.value?.status === 3) openComment()
  timer = setInterval(() => {
    tickNow.value = Date.now()
    // 归零后同步一次后端：订单可能已被定时任务关闭，页面要跟着变
    if (detail.value?.status === 0 && remain.value <= 0 && !zeroRefreshed.value) {
      zeroRefreshed.value = true
      load()
    }
  }, 1000)
})

onUnmounted(() => {
  if (timer) clearInterval(timer)
})
</script>

<style scoped>
.detail-page { max-width: var(--content-max-mall); margin: 0 auto; }
.page-header { margin-bottom: var(--space-4); }
.back-link { display: inline-flex; align-items: center; gap: var(--space-1); margin-bottom: var(--space-2); color: var(--color-gray-500); font-size: var(--fs-caption); text-decoration: none; }
.back-link:hover { color: var(--color-primary); }
.page-header h1 { margin: 0; color: var(--color-gray-950); font-size: var(--fs-h1); line-height: var(--lh-h1); font-weight: var(--fw-h1); }
.block-title { color: var(--color-gray-950); font-size: var(--fs-sub); font-weight: var(--fw-sub); }
.block-sub { margin-left: var(--space-2); color: var(--color-gray-400); font-size: var(--fs-caption); }
.status-card { display: flex; align-items: center; justify-content: space-between; flex-wrap: wrap; gap: var(--space-3); padding: var(--space-3) var(--space-4); background: var(--color-gray-50); border: 1px solid var(--color-gray-200); border-radius: var(--radius-lg); }
.ss-left { display: flex; align-items: center; gap: var(--space-3); min-width: 0; }
.ss-hint { color: var(--color-gray-600); font-size: var(--fs-caption); }
.meta-row { display: flex; align-items: center; flex-wrap: wrap; gap: var(--space-4); margin: var(--space-3) 0 0; color: var(--color-gray-500); font-size: var(--fs-caption); }
.mono { color: var(--color-gray-700); font-weight: 500; font-variant-numeric: tabular-nums; letter-spacing: 0.2px; }
.meta-ops { display: flex; align-items: center; gap: var(--space-3); margin-left: auto; }
.done-hint { color: var(--color-gray-400); font-size: var(--fs-caption); }
.state-error { display: flex; flex-direction: column; align-items: center; gap: var(--space-2); padding: var(--space-8) 0; color: var(--color-gray-500); font-size: var(--fs-caption); }
.state-error p { margin: 0; }
.pay-timer { padding: var(--space-1) var(--space-3); color: var(--color-warning); background: var(--color-warning-bg); border-left: 3px solid var(--color-warning); border-radius: var(--radius-sm); font-size: var(--fs-caption); white-space: nowrap; }
.pay-timer b { font-size: var(--fs-body); font-weight: 600; font-variant-numeric: tabular-nums; }
.pay-timer.urgent { color: var(--color-danger); background: var(--color-danger-bg); border-left-color: var(--color-danger); }
.pay-timer.expired { color: var(--color-info); background: var(--color-info-bg); border-left-color: var(--color-gray-300); }
.pay-left { margin-top: var(--space-3); color: var(--color-warning); font-size: var(--fs-caption); }
.pay-left b { font-variant-numeric: tabular-nums; }
.cols { display: grid; grid-template-columns: minmax(0, 1fr) 320px; gap: var(--space-4); margin-top: var(--space-4); align-items: start; }
.block + .block { margin-top: var(--space-4); }
.block { margin-top: 0; }
.recv { color: var(--color-gray-950); }
.recv-phone { margin-top: 2px; color: var(--color-gray-600); font-size: var(--fs-caption); font-variant-numeric: tabular-nums; }
.recv-addr { margin-top: var(--space-2); color: var(--color-gray-500); font-size: var(--fs-caption); line-height: 1.6; }
.item { display: flex; align-items: center; gap: var(--space-3); padding: var(--space-3) 0; border-bottom: 1px solid var(--color-gray-100); }
.item:last-of-type { border-bottom: none; }
.i-img { width: 64px; height: 64px; flex: none; border-radius: var(--radius-md); cursor: pointer; }
.i-info { flex: 1; min-width: 0; }
.i-name { color: var(--color-gray-950); font-size: var(--fs-body); }
.i-sku { margin-top: var(--space-1); color: var(--color-gray-400); font-size: var(--fs-mini); }
.i-price { color: var(--color-gray-500); font-size: var(--fs-caption); text-align: right; white-space: nowrap; font-variant-numeric: tabular-nums; }
.i-qty { color: var(--color-gray-400); }
.i-sub { width: 96px; color: var(--color-gray-950); font-weight: 600; text-align: right; white-space: nowrap; font-variant-numeric: tabular-nums; }
.i-ops { width: 96px; text-align: right; }
.as-row { padding: var(--space-3) 0; border-bottom: 1px solid var(--color-gray-100); }
.as-row:last-child { border-bottom: none; }
.as-top { display: flex; align-items: center; gap: var(--space-3); }
.as-no { color: var(--color-gray-400); font-size: var(--fs-mini); font-variant-numeric: tabular-nums; }
.as-time { margin-left: auto; color: var(--color-gray-400); font-size: var(--fs-mini); font-variant-numeric: tabular-nums; }
.as-op { margin-left: var(--space-1); }
.as-bottom { display: flex; align-items: baseline; gap: var(--space-3); margin-top: var(--space-1); color: var(--color-gray-600); font-size: var(--fs-caption); }
.as-name { flex: 1; min-width: 0; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.as-amt { color: var(--color-gray-950); font-variant-numeric: tabular-nums; }
.as-tip { margin-left: var(--space-3); color: var(--color-gray-400); font-size: var(--fs-mini); }
.amount-box { padding-top: var(--space-3); }
.am-row { display: flex; justify-content: space-between; padding: 2px 0; color: var(--color-gray-500); font-size: var(--fs-caption); }
.am-row b { color: var(--color-gray-700); font-weight: 500; font-variant-numeric: tabular-nums; }
.am-row.is-total { margin-top: var(--space-2); padding-top: var(--space-2); border-top: 1px solid var(--color-gray-100); color: var(--color-gray-950); font-size: var(--fs-body); }
.am-row.is-total b { color: var(--color-price); font-size: var(--fs-h2); font-weight: 600; }
.lg-line { display: flex; justify-content: space-between; gap: var(--space-2); padding-bottom: var(--space-3); margin-bottom: var(--space-3); border-bottom: 1px solid var(--color-gray-100); color: var(--color-gray-500); font-size: var(--fs-caption); }
.lg-track { padding-left: 2px; }
.kv { display: flex; justify-content: space-between; gap: var(--space-2); padding: 2px 0; color: var(--color-gray-500); font-size: var(--fs-caption); }
.kv b { color: var(--color-gray-700); font-weight: 500; }
.remark { color: var(--color-gray-400); }
.pay-box { padding: var(--space-5) 0; text-align: center; }
.pay-amount-big { color: var(--color-price); font-size: var(--fs-title); font-weight: 600; font-variant-numeric: tabular-nums; }
.comment-item { margin-bottom: var(--space-3); padding: var(--space-3); border: 1px solid var(--color-gray-100); border-radius: var(--radius-md); }
.ci-head { display: flex; align-items: baseline; gap: var(--space-2); margin-bottom: var(--space-2); }
.ci-name { color: var(--color-gray-950); font-size: var(--fs-body); }
.ci-sku { color: var(--color-gray-400); font-size: var(--fs-mini); }
.ci-form { display: flex; align-items: center; flex-wrap: wrap; gap: var(--space-3); margin-bottom: var(--space-2); color: var(--color-gray-500); font-size: var(--fs-caption); }
.ci-anon { margin-left: auto; }

@media (max-width: 992px) {
  .cols { grid-template-columns: minmax(0, 1fr); }
}
@media (max-width: 767px) {
  .meta-ops { width: 100%; margin-left: 0; }
  .i-price, .i-sub, .i-ops { width: auto; }
  .i-info { flex-basis: calc(100% - 76px); }
}
</style>
