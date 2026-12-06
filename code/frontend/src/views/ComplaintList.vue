<template>
  <div class="as-page">
    <div class="page-header">
      <div>
        <h1>我的咨询与投诉</h1>
        <p>商家回复后会出现在这里；有订单问题也可以从这里发起</p>
      </div>
      <el-button type="primary" @click="openCreate">发起咨询</el-button>
    </div>
    <el-card>
      <template #header>
        <div class="head">
          <span class="head-note">共 {{ total }} 条</span>
          <div class="head-right">
            <el-select v-model="status" placeholder="全部状态" clearable style="width: 150px" @change="search">
              <el-option :value="0" label="待处理" />
              <el-option :value="1" label="已回复" />
              <el-option :value="2" label="已关闭" />
            </el-select>
            <el-button @click="load">刷新</el-button>
          </div>
        </div>
      </template>

      <div v-if="loadError" class="state-error">
        <p>{{ loadError }}</p>
        <el-button link type="primary" @click="load">重新加载</el-button>
      </div>
      <el-table v-else :data="list" v-loading="loading">
        <el-table-column prop="shopName" label="店铺" min-width="120" show-overflow-tooltip />
        <el-table-column label="类型" width="80">
          <template #default="{ row }">{{ typeText(row.type) }}</template>
        </el-table-column>
        <el-table-column prop="content" label="内容" min-width="200" show-overflow-tooltip />
        <el-table-column label="关联订单" min-width="150" show-overflow-tooltip>
          <template #default="{ row }">{{ row.orderNo || '—' }}</template>
        </el-table-column>
        <el-table-column label="状态" width="90">
          <template #default="{ row }">
            <el-tag :type="row.status === 1 ? 'success' : 'warning'" size="small">{{ statusText(row.status) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="提交时间" width="140">
          <template #default="{ row }">{{ fmtTime(row.createdTime) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="80" fixed="right">
          <template #default="{ row }">
            <el-button size="small" link type="primary" @click="openDetail(row)">详情</el-button>
          </template>
        </el-table-column>
        <template #empty>
          <el-empty description="还没有咨询或投诉" :image-size="96" />
        </template>
      </el-table>
      <el-pagination v-if="total > 0 && !loadError" class="pager" background layout="prev, pager, next, total"
                     :total="total" :page-size="pageSize" v-model:current-page="pageNum" @current-change="load" />
    </el-card>

    <!-- 发起咨询：从自己的订单里选一单，店铺由订单带出 -->
    <el-dialog v-model="createDialog" title="发起咨询" width="520px">
      <el-form :model="createForm" label-width="100px">
        <el-form-item label="关联订单" required>
          <el-select v-model="createForm.orderId" placeholder="选择要咨询的订单" style="width: 100%"
                     :loading="ordersLoading" filterable>
            <el-option v-for="o in orders" :key="o.id" :value="o.id"
                       :label="`${o.orderNo} · ${o.shopName}${o.firstItemName ? ' · ' + o.firstItemName : ''}`" />
          </el-select>
          <div v-if="!ordersLoading && !orders.length" class="field-hint">暂无可咨询的订单，可先在商品页「联系商家」</div>
        </el-form-item>
        <el-form-item label="类型" required>
          <el-radio-group v-model="createForm.type">
            <el-radio :value="0">咨询</el-radio>
            <el-radio :value="1">投诉</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="内容" required>
          <el-input v-model="createForm.content" type="textarea" :rows="5" maxlength="1000" show-word-limit
                    placeholder="说明遇到的问题，越具体商家越容易处理" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="createDialog = false">取消</el-button>
        <el-button type="primary" :loading="creating" @click="submitCreate">提交</el-button>
      </template>
    </el-dialog>

    <!-- 详情抽屉：规格与售后列表一致（el-drawer + el-descriptions） -->
    <el-drawer v-model="detailDialog" :title="current?.type === 1 ? '投诉详情' : '咨询详情'" size="480px">
      <div v-if="current" class="detail">
        <el-descriptions :column="1" border>
          <el-descriptions-item label="店铺">{{ current.shopName }}</el-descriptions-item>
          <el-descriptions-item label="类型">{{ typeText(current.type) }}</el-descriptions-item>
          <el-descriptions-item label="关联订单">{{ current.orderNo || '—' }}</el-descriptions-item>
          <el-descriptions-item label="提交时间">{{ fmtTime(current.createdTime) }}</el-descriptions-item>
          <el-descriptions-item label="当前状态">
            <el-tag :type="statusTag(current.status)" size="small">{{ statusText(current.status) }}</el-tag>
          </el-descriptions-item>
        </el-descriptions>

        <div class="block-title">我的内容</div>
        <div class="block-body">{{ current.content }}</div>

        <div class="block-title">商家回复</div>
        <div v-if="current.replyContent" class="block-body reply">
          {{ current.replyContent }}
          <span class="reply-time">{{ fmtTime(current.replyTime) }}</span>
        </div>
        <div v-else class="block-body empty">商家暂未回复，回复后会显示在这里</div>
      </div>
    </el-drawer>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { createComplaint, getMyComplaintPage } from '../api/complaint'
import { getOrderPage } from '../api/order'

const list = ref([])
const total = ref(0)
const loading = ref(false)
const loadError = ref('')
const status = ref(null)
const pageNum = ref(1)
const pageSize = 10
const detailDialog = ref(false)
const current = ref(null)

const typeText = (t) => (t === 1 ? '投诉' : '咨询')
const statusText = (s) => (s === 1 ? '已回复' : s === 2 ? '已关闭' : '待处理')
const statusTag = (s) => (s === 1 ? 'success' : s === 2 ? 'info' : 'warning')
/** 时间到分钟：全站统一，不再把秒和 T 抛给用户 */
const fmtTime = (t) => (t ? String(t).replace('T', ' ').slice(0, 16) : '—')

async function load() {
  loading.value = true
  loadError.value = ''
  try {
    const data = await getMyComplaintPage({
      pageNum: pageNum.value,
      pageSize,
      status: status.value === null ? undefined : status.value
    })
    list.value = data.list || []
    total.value = data.total || 0
  } catch (e) {
    // 失败不能落成空表：否则看起来像「我从没提过」
    list.value = []
    total.value = 0
    loadError.value = '记录加载失败，请检查网络后重试'
  } finally {
    loading.value = false
  }
}

function search() {
  pageNum.value = 1
  load()
}

function openDetail(row) {
  current.value = row
  detailDialog.value = true
}

// ===== 发起咨询 =====
const orders = ref([])
const ordersLoading = ref(false)
const createDialog = ref(false)
const creating = ref(false)
const createForm = ref({ orderId: null, type: 0, content: '' })

async function openCreate() {
  createForm.value = { orderId: null, type: 0, content: '' }
  createDialog.value = true
  if (orders.value.length || ordersLoading.value) return
  ordersLoading.value = true
  try {
    const data = await getOrderPage({ pageNum: 1, pageSize: 50 })
    orders.value = data.list || []
  } catch (e) {
    orders.value = []
  } finally {
    ordersLoading.value = false
  }
}

async function submitCreate() {
  const f = createForm.value
  const order = orders.value.find((o) => o.id === f.orderId)
  if (!order) {
    ElMessage.warning('请选择要咨询的订单')
    return
  }
  if (!f.content.trim()) {
    ElMessage.warning('请填写咨询内容')
    return
  }
  creating.value = true
  try {
    await createComplaint({
      shopId: order.shopId,
      orderId: order.id,
      type: f.type,
      content: f.content.trim()
    })
    ElMessage.success('已提交，商家回复后会显示在列表里')
    createDialog.value = false
    pageNum.value = 1
    load()
  } catch (e) { /* 错误已统一提示 */ } finally {
    creating.value = false
  }
}

onMounted(load)
</script>

<style scoped>
.as-page { max-width: var(--content-max-mall); margin: 0 auto; }
.page-header { display: flex; align-items: flex-start; justify-content: space-between; gap: var(--space-4); margin-bottom: var(--space-5); }
.page-header h1 { margin: 0; color: var(--color-gray-950); font-size: var(--fs-h1); line-height: var(--lh-h1); }
.page-header p { margin: var(--space-1) 0 0; color: var(--color-gray-500); font-size: var(--fs-caption); }
.field-hint { margin-top: var(--space-1); color: var(--color-gray-400); font-size: var(--fs-mini); line-height: 1.6; }
.head { display: flex; align-items: center; justify-content: space-between; gap: var(--space-3); }
.head-note { color: var(--color-gray-500); font-size: var(--fs-caption); font-variant-numeric: tabular-nums; }
.head-right { display: flex; gap: var(--space-3); }
.pager { display: flex; justify-content: flex-end; margin-top: var(--space-4); }
.state-error { padding: 64px 0; text-align: center; }
.state-error p { margin: 0 0 var(--space-2); color: var(--color-gray-500); font-size: var(--fs-caption); }
.block-title { margin: var(--space-6) 0 var(--space-2); color: var(--color-gray-950); font-weight: 600; }
.block-body { padding: var(--space-3); color: var(--color-gray-700); background: var(--color-gray-50); border-radius: var(--radius-sm); font-size: var(--fs-body); line-height: 1.7; white-space: pre-wrap; word-break: break-word; }
.block-body.empty { color: var(--color-gray-400); }
.reply-time { display: block; margin-top: var(--space-2); color: var(--color-gray-400); font-size: var(--fs-mini); }
</style>
