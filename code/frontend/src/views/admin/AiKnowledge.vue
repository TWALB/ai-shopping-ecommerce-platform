<template>
  <div class="ai-page">
    <div class="ai-head">
      <div>
        <h3>商品知识库</h3>
        <p>导购回答时检索的知识全部来自这里：商品名称、标签、简介与参数属性；改过这些字段要重建对应商品的向量</p>
      </div>
      <div class="head-actions">
        <el-button :loading="refreshing" @click="refreshAll">刷新</el-button>
        <el-button :loading="rebuilding" @click="syncAll">全量重建向量</el-button>
      </div>
    </div>

    <div class="coverage">
      <div class="coverage-row">
        <span class="coverage-item"><span class="k">在售商品</span><span class="v">{{ knowledgeTotal }}<i>件</i></span></span>
        <span class="coverage-item"><span class="k">已建向量</span><span class="v">{{ vectorizedCount }}<i>件</i></span></span>
        <span class="coverage-item"><span class="k">待同步</span><span class="v">{{ pendingCount }}<i>件</i></span></span>
        <span class="coverage-item"><span class="k">切片总数</span><span class="v">{{ chunkCount }}<i>条</i></span></span>
      </div>
      <div class="coverage-bar"><i :style="{ width: `${coveragePct}%` }" /></div>
      <div class="coverage-note">按在售商品统计，不受上方筛选影响 · 待同步指尚无向量键</div>
    </div>

    <el-card shadow="never">
      <div class="tool-row">
        <el-input v-model="keyword" placeholder="商品名称" clearable style="width: 220px"
                  @keyup.enter="search" @clear="search" />
        <el-select v-model="vectorized" placeholder="向量状态" clearable style="width: 140px" @change="search">
          <el-option label="已同步" :value="true" />
          <el-option label="未同步" :value="false" />
        </el-select>
        <el-button type="primary" @click="search">查询</el-button>
        <el-button @click="reset">重置</el-button>
        <span class="spacer" />
        <span v-if="vectorizedCount === 0" class="vector-state is-empty">
          <i class="dot" />向量库为空 · 尚未建库或 Key 未配置
        </span>
      </div>

      <el-table :data="rows" v-loading="loading">
        <el-table-column label="商品" min-width="248">
          <template #default="{ row }">
            <div class="prod">
              <div class="prod-name">{{ row.productName }}</div>
              <div class="prod-meta">
                {{ row.categoryName || '未分类' }} · {{ row.brandName || '无品牌' }} · {{ money(row.price) }}
                <span class="prod-id">#{{ row.id }}</span>
              </div>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="知识量" width="136">
          <template #default="{ row }">
            <span class="mono">{{ row.chunkCount }} 条 · {{ row.textLength }} 字</span>
          </template>
        </el-table-column>
        <el-table-column label="向量" width="112">
          <template #default="{ row }">
            <div class="vec-cell">
              <el-tag v-if="row.vectorized" type="success" size="small">已同步</el-tag>
              <el-tag v-else type="info" size="small">未同步</el-tag>
              <span v-if="row.vectorDim" class="vec-dim">{{ row.vectorDim }} 维</span>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="知识预览" min-width="360">
          <template #default="{ row }">
            <div class="preview-cell" :title="row.preview">{{ row.preview }}</div>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="170" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openChunks(row)">切片明细</el-button>
            <el-button link type="primary" :loading="row._syncing" @click="syncOne(row)">重建</el-button>
          </template>
        </el-table-column>
        <template #empty><el-empty :image-size="96" description="暂无知识库商品" /></template>
      </el-table>

      <el-pagination v-if="total > 0" class="pager" background layout="prev, pager, next, total"
                     :total="total" :page-size="pageSize" v-model:current-page="pageNum" @current-change="load" />
    </el-card>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { getKnowledgeProducts, getChunkSummary, syncAiKnowledge } from '../../api/adminAi'

const router = useRouter()
const rows = ref([])
const total = ref(0)
const pageNum = ref(1)
const pageSize = 10
const keyword = ref('')
const vectorized = ref(null)
const loading = ref(false)
const refreshing = ref(false)
const rebuilding = ref(false)
const knowledgeTotal = ref(0)
const vectorizedCount = ref(0)
const chunkCount = ref(0)

/** 台账三数同源：都来自 chunkSummary（全部在售商品），不随列表筛选变化 */
const pendingCount = computed(() => Math.max(0, knowledgeTotal.value - vectorizedCount.value))
const coveragePct = computed(() => {
  if (!knowledgeTotal.value) return 0
  return Math.min(100, Math.round((vectorizedCount.value / knowledgeTotal.value) * 100))
})

/** 一份价格一种写法：整数不带小数，非整数保留两位 */
const money = (v) => {
  const n = Number(v || 0)
  return `¥${n.toLocaleString('zh-CN', { maximumFractionDigits: Number.isInteger(n) ? 0 : 2 })}`
}

async function load() {
  loading.value = true
  try {
    const data = await getKnowledgeProducts({
      keyword: keyword.value || undefined,
      vectorized: vectorized.value === null ? undefined : vectorized.value,
      pageNum: pageNum.value,
      pageSize
    })
    rows.value = data.list.map((r) => ({ ...r, _syncing: false }))
    total.value = data.total
  } finally {
    loading.value = false
  }
}

async function loadSummary() {
  const list = await getChunkSummary()
  knowledgeTotal.value = list.length
  chunkCount.value = list.reduce((s, i) => s + (i.chunkCount || 0), 0)
  vectorizedCount.value = list.filter((i) => i.vectorized).length
}

function search() {
  pageNum.value = 1
  load()
}

function reset() {
  keyword.value = ''
  vectorized.value = null
  search()
}

async function refreshAll() {
  refreshing.value = true
  try {
    await Promise.all([load(), loadSummary()])
  } finally {
    refreshing.value = false
  }
}

async function syncAll() {
  await ElMessageBox.confirm(
    '将先清空全部向量键，再按在售商品逐条调用 Embedding 重建。无并发锁，重复点击会重复调用模型、额度翻倍；未配置 api-key 会整批失败。仅在更换向量模型、商品文本改动或清理下架残留时执行，新增商品 6 小时内由巡检自动补建。',
    '全量重建向量',
    { type: 'warning', confirmButtonText: '开始重建', cancelButtonText: '取消' }
  )
  rebuilding.value = true
  try {
    const r = await syncAiKnowledge({ full: true })
    if (r.synced > 0) {
      ElMessage.success(`重建完成：本次同步 ${r.synced} 条，库中共 ${r.total} 条向量`)
    } else {
      ElMessage.warning('未生成任何向量，请确认 api-key 配置')
    }
    await refreshAll()
  } finally {
    rebuilding.value = false
  }
}

async function syncOne(row) {
  row._syncing = true
  try {
    const r = await syncAiKnowledge({ productId: row.id })
    if (r.synced) {
      ElMessage.success('向量已更新')
    } else {
      ElMessage.warning('未生成向量，请确认 api-key 配置')
    }
    await refreshAll()
  } finally {
    row._syncing = false
  }
}

function openChunks(row) {
  router.push({ path: '/admin/ai/knowledge/chunks', query: { productId: row.id } })
}

onMounted(refreshAll)
</script>
