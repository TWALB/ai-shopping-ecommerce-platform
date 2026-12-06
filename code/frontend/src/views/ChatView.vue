<template>
  <div class="chat-page">
    <el-card class="chat-card">
      <!-- 会话列表 + 聊天区 -->
      <div class="chat-layout">
        <div class="session-list">
          <el-button type="primary" class="new-session" @click="newSession"><el-icon><Plus /></el-icon>新会话</el-button>
          <div v-for="s in sessions" :key="s.id" class="session-item"
               :class="{ active: s.id === currentSessionId }" @click="switchSession(s.id)">
            {{ s.sessionTitle || `会话 ${s.id}` }}
          </div>
          <el-empty v-if="!sessions.length" description="暂无会话" :image-size="96" />
        </div>

        <div class="chat-main">
          <div class="messages" ref="msgBox">
            <div v-for="(m, i) in messages" :key="i" class="msg" :class="m.role === 0 ? 'user' : 'assistant'">
              <div class="bubble">
                <div v-if="m.role === 1 && m.intent" class="intent-tag">意图：{{ intentText(m.intent) }}</div>
                <div>{{ m.content }}</div>
                <!-- 推荐商品卡片 -->
                <div v-if="m.role === 1 && m.productCards && m.productCards.length" class="cards">
                  <div v-for="p in m.productCards" :key="p.id" class="mini-card" @click="$router.push(`/products/${p.id}`)">
                    <div class="mini-name">{{ p.productName }}</div>
                    <div class="mini-price">¥{{ p.price }}</div>
                  </div>
                </div>
              </div>
            </div>
            <div v-if="loading" class="msg assistant">
              <div class="bubble thinking">正在为你筛选<span class="thinking-dots"><span></span><span></span><span></span></span></div>
            </div>
          </div>

          <div class="quick">
            <el-tag v-for="q in hotQuestions" :key="q" class="quick-tag" @click="send(q)">{{ q }}</el-tag>
          </div>

          <div class="input-area">
            <el-input v-model="input" placeholder="描述您的需求，如：3000以内拍照好的手机" size="large"
                      @keyup.enter="send()" :disabled="loading" />
            <el-button type="primary" size="large" :loading="loading" @click="send()">发送</el-button>
          </div>
        </div>
      </div>
    </el-card>
  </div>
</template>

<script setup>
import { ref, nextTick, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { createSession, getSessionPage, getMessagePage, getHotQuestions, sendChatStream } from '../api/chat'

const sessions = ref([])
const currentSessionId = ref(null)
const messages = ref([])
const input = ref('')
const loading = ref(false)
const hotQuestions = ref([])
const msgBox = ref(null)

function intentText(intent) {
  const map = { find_product: '找商品', compare: '参数对比', recommend: '选购建议', chat: '闲聊' }
  return map[intent] || intent
}

async function newSession() {
  const data = await createSession('')
  currentSessionId.value = data.id
  messages.value = []
  loadSessions()
  scrollBottom()
}

async function loadSessions() {
  try {
    sessions.value = await getSessionPage()
    if (!currentSessionId.value && sessions.value.length) {
      currentSessionId.value = sessions.value[0].id
      loadMessages()
    }
  } catch (e) { /* 后端未实现 */ }
}

async function switchSession(id) {
  currentSessionId.value = id
  await loadMessages()
}

async function loadMessages() {
  if (!currentSessionId.value) return
  try {
    const list = await getMessagePage(currentSessionId.value)
    messages.value = list.map((m) => ({
      role: m.role,
      content: m.content,
      intent: m.intent,
      productCards: (m.products && m.products.length)
        ? m.products.map((p) => ({ id: p.id, productName: p.productName, price: p.price }))
        : (m.productIds ? m.productIds.map((id) => ({ id, productName: `商品 #${id}`, price: '--' })) : [])
    }))
    scrollBottom()
  } catch (e) { /* 后端未实现 */ }
}

async function send(text) {
  const content = (text || input.value).trim()
  if (!content || loading.value) return
  if (!currentSessionId.value) await newSession()
  input.value = ''
  messages.value.push({ role: 0, content })
  loading.value = true
  scrollBottom()
  try {
    // SSE 流式：增量拼接回答
    let answer = ''
    messages.value.push({ role: 1, content: '', intent: '', productCards: [] })
    const aiMsg = messages.value[messages.value.length - 1]
    await sendChatStream({
      sessionId: currentSessionId.value,
      content,
      onIntent: (d) => { aiMsg.intent = d.intent },
      onProducts: (list) => {
        aiMsg.productCards = (list || []).map((p) => ({ id: p.id, productName: p.productName, price: p.price }))
      },
      onAnswer: (d) => {
        // 若后端按增量 delta 返回则追加；若整段返回则覆盖
        aiMsg.content = d.delta ? aiMsg.content + d.content : d.content
        scrollBottom()
      },
      onDone: () => { aiMsg.content = aiMsg.content || '（导购暂未返回内容）' }
    })
  } catch (e) {
    ElMessage.error('导购服务暂不可用，请确认后端已启动')
    messages.value.pop()
  } finally {
    loading.value = false
    scrollBottom()
  }
}

function scrollBottom() {
  nextTick(() => {
    if (msgBox.value) msgBox.value.scrollTop = msgBox.value.scrollHeight
  })
}

onMounted(async () => {
  loadSessions()
  try { hotQuestions.value = await getHotQuestions() } catch (e) { /* 忽略 */ }
})
</script>

<style scoped>
.chat-page { max-width: var(--content-max-mall); margin: 0 auto; }
.chat-card { height: calc(100vh - 128px); min-height: 560px; }
.chat-card :deep(.el-card__body) { height: calc(100% - 2px); padding: 0; }
.chat-layout { display: flex; height: 100%; }
.session-list { width: 220px; padding: var(--space-5) var(--space-3); overflow-y: auto; border-right: 1px solid var(--color-gray-200); }
.new-session { width: 100%; margin-bottom: var(--space-3); }
.session-item { position: relative; display: flex; align-items: center; height: 40px; margin-bottom: var(--space-1); padding: 0 var(--space-3); overflow: hidden; color: var(--color-gray-600); border-radius: var(--radius-md); cursor: pointer; font-size: var(--fs-caption); text-overflow: ellipsis; white-space: nowrap; }
.session-item:hover { background: var(--color-gray-50); }
.session-item.active { color: var(--color-primary); background: var(--color-primary-light-9); }
.session-item.active::before { position: absolute; top: 10px; left: 0; width: 2px; height: 20px; background: var(--color-primary); border-radius: var(--radius-pill); content: ''; }
.chat-main { display: flex; flex: 1; flex-direction: column; min-width: 0; padding: var(--space-5); }
.messages { flex: 1; overflow-y: auto; padding: 0 var(--space-1) var(--space-3); }
.msg { display: flex; margin-bottom: var(--space-3); }
.msg.user { justify-content: flex-end; }
.msg.assistant { justify-content: flex-start; }
.bubble { max-width: 78%; padding: 10px 14px; border-radius: var(--radius-lg); font-size: var(--fs-caption); line-height: 1.7; white-space: pre-wrap; }
.msg.user .bubble { color: var(--color-nav-text-active); background: var(--color-primary); border-bottom-right-radius: var(--radius-xs); }
.msg.assistant .bubble { color: var(--color-gray-700); background: var(--color-gray-100); border-bottom-left-radius: var(--radius-xs); }
.intent-tag { display: inline-flex; margin-bottom: 6px; padding: 1px var(--space-2); color: var(--color-gray-500); background: var(--color-gray-100); border-radius: var(--radius-pill); font-size: var(--fs-mini); }
.cards { display: flex; flex-wrap: wrap; gap: var(--space-2); margin-top: var(--space-2); }
.mini-card { width: 160px; padding: var(--space-2) 10px; background: var(--color-surface); border: 1px solid var(--color-gray-200); border-radius: var(--radius-md); cursor: pointer; }
.mini-name { display: -webkit-box; overflow: hidden; color: var(--color-gray-700); font-size: var(--fs-caption); line-height: 20px; -webkit-box-orient: vertical; -webkit-line-clamp: 2; }
.mini-price { margin-top: var(--space-1); color: var(--color-price); font-size: var(--fs-body); font-weight: 600; }
.quick { display: flex; flex-wrap: wrap; gap: var(--space-2); padding: var(--space-2) 0; }
.quick-tag { height: 28px; padding: 0 var(--space-3); color: var(--color-gray-600); background: var(--color-gray-100); border: 0; border-radius: var(--radius-pill); line-height: 26px; cursor: pointer; }
.quick-tag:hover { color: var(--color-primary); background: var(--color-primary-light-9); }
.input-area { display: flex; gap: var(--space-2); padding-top: var(--space-3); border-top: 1px solid var(--color-gray-200); }
.input-area :deep(.el-input__wrapper),
.input-area :deep(.el-button) { min-height: 40px; }
.thinking { display: inline-flex; align-items: center; }
.thinking-dots { display: inline-flex; gap: var(--space-1); margin-left: var(--space-2); }
.thinking-dots span { width: 4px; height: 4px; background: currentColor; border-radius: 50%; animation: thinking-pulse 1.2s infinite; }
.thinking-dots span:nth-child(2) { animation-delay: 120ms; }
.thinking-dots span:nth-child(3) { animation-delay: 240ms; }
@keyframes thinking-pulse { 0%, 60%, 100% { opacity: 0.25; } 30% { opacity: 1; } }
@media (max-width: 767px) {
  .session-list { width: 160px; }
  .bubble { max-width: 88%; }
}
@media (prefers-reduced-motion: reduce) {
  .thinking-dots span { animation: none; }
}
</style>
