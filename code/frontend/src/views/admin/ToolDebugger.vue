<template>
  <div class="ai-page">
    <div class="ai-head">
      <div>
        <h3>{{ domain === 'biz' ? '业务工具调试' : '商品工具调试' }}</h3>
        <p>
          直接执行工具本身，不经过模型——验证的是「这个工具拿到的数据对不对」，不是「模型会不会选它」。
          参数表单由工具登记时上的 JSON Schema 自动生成，不用为每个工具手写页面。
        </p>
      </div>
      <div class="head-actions">
        <el-button :loading="loading" @click="load">刷新工具</el-button>
      </div>
    </div>

    <div class="debug-layout">
      <el-card shadow="never" class="tool-list">
        <div class="list-head">工具（{{ tools.length }}）</div>
        <div v-for="t in tools" :key="t.id" class="tool-item" :class="{ active: current && current.toolCode === t.toolCode }" role="button" tabindex="0" @click="select(t)" @keyup.enter="select(t)" @keyup.space.prevent="select(t)">
          <div class="tool-name">
            <span>{{ t.toolName }}</span>
            <el-tag v-if="t.enabled !== 1" size="small" type="info" effect="plain">停用</el-tag>
          </div>
          <div class="tool-code mono">{{ t.toolCode }}</div>
        </div>
        <el-empty v-if="!tools.length && !loading" :image-size="96" description="该业务域暂无工具" />
      </el-card>

      <div class="debug-main">
        <el-card v-if="!current" shadow="never">
          <el-empty :image-size="96" description="从左侧选择一个工具开始调试" />
        </el-card>

        <template v-else>
          <el-card shadow="never">
            <div class="cur-head">
              <div>
                <div class="cur-title">
                  {{ current.toolName }}
                  <span class="mono cur-code">{{ current.toolCode }}</span>
                  <el-tag v-if="current.builtin === 1" size="small" type="info" effect="plain">内置</el-tag>
                  <el-tag v-if="current.enabled !== 1" size="small" type="warning" effect="plain">已停用</el-tag>
                </div>
                <div class="cur-desc">{{ current.description }}</div>
              </div>
              <div class="cur-actions">
                <el-switch :model-value="rawMode" size="small" active-text="原始 JSON" @change="toggleRaw" />
              </div>
            </div>

            <el-form v-if="!rawMode" label-width="96px" label-position="left" class="param-form">
              <el-form-item v-for="(spec, name) in schemaProps" :key="name">
                <template #label>
                  <span class="param-label">
                    {{ name }}
                    <span v-if="required.includes(name)" class="req">*</span>
                  </span>
                </template>
                <el-input-number v-if="spec.type === 'number' || spec.type === 'integer'"
                                 v-model="params[name]" :min="0" :controls="false" style="width: 200px" />
                <el-input v-else v-model="params[name]" placeholder="请输入" style="width: 320px" />
                <div class="param-desc">{{ spec.description || spec.type }}</div>
              </el-form-item>
              <div v-if="!Object.keys(schemaProps).length" class="muted">该工具未声明入参</div>
            </el-form>

            <el-input v-else v-model="rawText" type="textarea" :autosize="{ minRows: 6, maxRows: 14 }"
                      class="mono" />

            <div class="param-actions">
              <el-button type="primary" :loading="running" @click="run">发送请求</el-button>
              <el-button @click="fillSample">用示例填充</el-button>
              <el-button @click="resetParams">清空参数</el-button>
              <span class="spacer" />
              <span class="muted">{{ current.resultHint }}</span>
            </div>
          </el-card>

          <el-card shadow="never" class="result-card" v-loading="running">
            <template #header>
              <div class="res-head">
                <b>调用结果</b>
                <template v-if="result">
                  <el-tag :type="result.success ? 'success' : 'danger'" size="small" effect="plain">
                    {{ result.success ? '成功' : '失败' }}
                  </el-tag>
                  <span class="muted">{{ result.costMs }} ms · trace {{ result.traceId }}</span>
                </template>
                <span v-else class="muted">尚未调用</span>
              </div>
            </template>

            <el-empty v-if="!result && !running" :image-size="96" description="发送请求后可查看耗时、调用号和完整返回内容" />

            <el-tabs v-else v-model="resTab">
              <el-tab-pane label="响应" name="resp">
                <el-alert v-if="!result.success" type="error" :closable="false" show-icon :title="result.error" class="mb" />
                <pre class="mono block">{{ pretty(result.response) }}</pre>
              </el-tab-pane>
              <el-tab-pane label="请求参数" name="req">
                <pre class="mono block">{{ pretty(result.request) }}</pre>
              </el-tab-pane>
              <el-tab-pane label="返回结构说明" name="hint">
                <p class="hint-text">{{ current.resultHint || '该工具未填写返回结构说明' }}</p>
              </el-tab-pane>
            </el-tabs>
          </el-card>
        </template>
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed, reactive, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage } from 'element-plus'
import { getAiTools, debugAiTool } from '../../api/adminAi'

const route = useRoute()

const tools = ref([])
const current = ref(null)
const loading = ref(false)
const running = ref(false)

const rawMode = ref(false)
const rawText = ref('{}')
const params = reactive({})

const result = ref(null)
const resTab = ref('resp')

const domain = computed(() => route.meta.domain || 'product')

/** Schema 里的 properties 与 required，用来生成表单 */
const schemaProps = computed(() => parseJson(current.value?.paramsSchema)?.properties || {})
const required = computed(() => parseJson(current.value?.paramsSchema)?.required || [])

function parseJson(text) {
  if (!text) return {}
  try {
    return JSON.parse(text)
  } catch (e) {
    return {}
  }
}

async function load() {
  loading.value = true
  try {
    tools.value = (await getAiTools({ domain: domain.value })) || []
    const want = route.query.tool
    const hit = (want && tools.value.find((t) => t.toolCode === want)) || tools.value[0]
    if (hit) select(hit)
  } finally {
    loading.value = false
  }
}

function select(tool) {
  current.value = tool
  result.value = null
  resTab.value = 'resp'
  rawMode.value = false
  fillParams(parseJson(tool.sampleParams))
  rawText.value = tool.sampleParams || '{}'
}

function fillParams(obj) {
  Object.keys(params).forEach((k) => delete params[k])
  Object.entries(obj || {}).forEach(([k, v]) => {
    params[k] = v
  })
}

function fillSample() {
  const sample = parseJson(current.value?.sampleParams)
  fillParams(sample)
  rawText.value = current.value?.sampleParams || '{}'
  ElMessage.success('已填入示例参数')
}

function resetParams() {
  fillParams({})
  rawText.value = '{}'
  result.value = null
}

function toggleRaw(v) {
  rawMode.value = v
  if (v) {
    rawText.value = JSON.stringify(params, null, 2)
  } else {
    fillParams(parseJson(rawText.value))
  }
}

async function run() {
  let payload
  if (rawMode.value) {
    try {
      payload = JSON.parse(rawText.value || '{}')
    } catch (e) {
      ElMessage.error('参数不是合法 JSON：' + e.message)
      return
    }
  } else {
    payload = {}
    Object.entries(params).forEach(([k, v]) => {
      if (v !== '' && v !== null && v !== undefined) payload[k] = v
    })
  }

  running.value = true
  try {
    result.value = await debugAiTool(current.value.toolCode, payload)
  } finally {
    running.value = false
  }
}

function pretty(obj) {
  if (obj === undefined || obj === null) return '（空）'
  try {
    return JSON.stringify(obj, null, 2)
  } catch (e) {
    return String(obj)
  }
}

// 两个调试台复用同一组件，切路由时实例不会重建，需要手动重载
watch(() => route.meta.domain, () => load())
watch(() => route.query.tool, () => {
  const hit = tools.value.find((t) => t.toolCode === route.query.tool)
  if (hit) select(hit)
})

load()
</script>

<style scoped>
.debug-layout { display: grid; grid-template-columns: 236px minmax(0, 1fr); align-items: start; gap: var(--space-3); }
.tool-list { padding: var(--space-1); border-radius: var(--radius-lg); }
.list-head { padding: var(--space-2) 10px 6px; color: var(--color-gray-400); font-size: var(--fs-mini); }
.tool-item { margin-bottom: 2px; padding: var(--space-2) 10px; cursor: pointer; border: 1px solid transparent; border-radius: var(--radius-md); }
.tool-item:hover { background: var(--color-gray-50); }
.tool-item.active { background: var(--color-primary-light-9); border-color: var(--color-primary-light-8); }
.tool-name { display: flex; align-items: center; gap: var(--space-2); color: var(--color-gray-950); font-size: var(--fs-caption); font-weight: 500; }
.tool-code { margin-top: 2px; color: var(--color-gray-400); font-size: var(--fs-mini); }
.debug-main { display: flex; flex-direction: column; gap: var(--space-3); }
.cur-head { display: flex; align-items: flex-start; justify-content: space-between; gap: var(--space-3); margin-bottom: var(--space-4); }
.cur-title { display: flex; align-items: center; gap: var(--space-2); color: var(--color-gray-950); font-size: var(--fs-body-lg); font-weight: 600; }
.cur-code { padding: 1px 6px; color: var(--color-gray-500); font-size: var(--fs-mini); font-weight: 400; background: var(--color-gray-100); border-radius: var(--radius-xs); }
.cur-desc { max-width: 640px; margin-top: var(--space-2); color: var(--color-gray-500); font-size: var(--fs-mini); line-height: 1.7; }
.param-label { color: var(--color-gray-700); font-family: "SFMono-Regular", Consolas, monospace; font-size: var(--fs-mini); }
.req { margin-left: 2px; color: var(--color-danger); }
.param-desc { width: 100%; margin-top: 2px; color: var(--color-gray-400); font-size: var(--fs-mini); }
.param-form :deep(.el-form-item) { margin-bottom: var(--space-3); }
.param-actions { display: flex; align-items: center; gap: var(--space-2); margin-top: var(--space-2); }
.param-actions .spacer { flex: 1; }
.res-head { display: flex; align-items: center; gap: var(--space-3); font-size: var(--fs-body); }
.block { max-height: 460px; margin: 0; padding: var(--space-3); overflow: auto; background: var(--color-gray-50); border: 1px solid var(--color-gray-200); border-radius: var(--radius-md); line-height: 1.7; white-space: pre-wrap; }
.hint-text { margin: 0; color: var(--color-gray-600); font-size: var(--fs-caption); line-height: 1.8; }
.mb { margin-bottom: var(--space-3); }
.empty { padding: 10px; }
</style>
