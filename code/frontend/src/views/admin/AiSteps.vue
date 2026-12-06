<template>
  <div class="ai-page">
    <div class="ai-head">
      <div>
        <h3>Agent Step 执行步骤</h3>
        <p>把一次运行拆成四步回放：用户提问 → 意图识别 → 商品召回 → 回答生成。步骤由运行记录反推，用于答辩演示"导购到底做了什么"。</p>
      </div>
      <div class="head-actions">
        <el-button :loading="loading" @click="load">刷新</el-button>
      </div>
    </div>

    <div class="steps-layout">
      <el-card shadow="never" class="run-list">
        <template #header><b>最近运行</b></template>
        <div v-loading="loading">
          <div v-for="r in rows" :key="r.id" class="run-item" :class="{ active: current?.id === r.id }" role="button" tabindex="0" @click="selectRun(r)" @keyup.enter="selectRun(r)" @keyup.space.prevent="selectRun(r)">
            <div class="run-q">{{ r.question || '（未找到提问）' }}</div>
            <div class="run-meta">
              <span class="mono">#{{ r.id }}</span>
              <span>{{ intentLabel(r.intent) }}</span>
              <span>{{ r.productCount }} 件</span>
              <span>{{ fmt(r.createdTime) }}</span>
            </div>
          </div>
          <el-empty v-if="!rows.length && !loading" :image-size="96" description="暂无运行记录，可先在商城端发起一次导购对话" />
        </div>
      </el-card>

      <el-card shadow="never" class="step-detail">
        <template #header>
          <div class="detail-head">
            <b>执行步骤</b>
            <span v-if="detail" class="muted">Run #{{ detail.runId }} · {{ fmt(detail.createdTime) }}</span>
          </div>
        </template>
        <div v-loading="stepLoading">
          <el-empty v-if="!detail && !stepLoading" :image-size="96" description="选择左侧任意一条运行记录查看步骤" />
          <el-timeline v-else>
            <el-timeline-item v-for="s in detail.steps" :key="s.index" :timestamp="`Step ${s.index}`"
                              placement="top" type="primary" size="large">
              <div class="step-name">{{ s.name }}</div>
              <div class="step-summary">{{ s.summary }}</div>
              <div class="muted" style="margin-top: 4px">{{ s.detail }}</div>
            </el-timeline-item>
          </el-timeline>
        </div>
      </el-card>
    </div>
  </div>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import { getAiRunPage, getAiRunSteps } from '../../api/adminAi'

const rows = ref([])
const current = ref(null)
const detail = ref(null)
const loading = ref(false)
const stepLoading = ref(false)

const INTENTS = { find_product: '找商品', compare: '参数对比', recommend: '选购建议', chat: '闲聊' }
const intentLabel = (v) => INTENTS[v] || v || '-'

function fmt(v) {
  return v ? String(v).replace('T', ' ').slice(5, 16) : '-'
}

async function load() {
  loading.value = true
  try {
    const data = await getAiRunPage({ pageNum: 1, pageSize: 15 })
    rows.value = data.list
    if (rows.value.length && !current.value) {
      await selectRun(rows.value[0])
    }
  } finally {
    loading.value = false
  }
}

async function selectRun(run) {
  current.value = run
  stepLoading.value = true
  try {
    detail.value = await getAiRunSteps(run.id)
  } finally {
    stepLoading.value = false
  }
}

onMounted(load)
</script>

<style scoped>
.steps-layout { display: flex; align-items: flex-start; gap: var(--space-3); }
.run-list { width: 400px; flex-shrink: 0; }
.step-detail { flex: 1; min-height: 420px; }
.run-item { padding: 10px; cursor: pointer; border-bottom: 1px solid var(--color-gray-100); border-radius: var(--radius-md); }
.run-item:hover { background: var(--color-gray-50); }
.run-item.active { background: var(--color-primary-light-9); box-shadow: inset 2px 0 0 var(--color-primary); }
.run-q { display: -webkit-box; margin-bottom: var(--space-2); overflow: hidden; color: var(--color-gray-950); font-size: var(--fs-caption); line-height: 1.6; -webkit-box-orient: vertical; -webkit-line-clamp: 2; }
.run-meta { display: flex; flex-wrap: wrap; gap: var(--space-3); color: var(--color-gray-400); font-size: var(--fs-mini); }
.detail-head { display: flex; align-items: baseline; gap: var(--space-3); }
.step-name { margin-bottom: var(--space-1); color: var(--color-gray-950); font-size: var(--fs-body); font-weight: 500; }
.step-summary { margin-top: var(--space-1); color: var(--color-gray-700); font-size: var(--fs-caption); line-height: 1.7; }
</style>
