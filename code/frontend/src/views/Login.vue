<template>
  <div class="login-page">
    <el-card class="login-card">
      <div class="login-brand">
        <span class="brand-mark"><el-icon><ShoppingBag /></el-icon></span>
        <h1 class="title">数码商城</h1>
      </div>
      <el-tabs v-model="activeTab" stretch>
        <el-tab-pane label="登录" name="login">
          <el-form ref="loginFormRef" :model="loginForm" :rules="loginRules" label-width="0" @submit.prevent="handleLogin" @keyup.enter="handleLogin">
            <el-form-item prop="username"><el-input v-model="loginForm.username" name="username" autocomplete="username" placeholder="用户名" size="large" /></el-form-item>
            <el-form-item prop="password"><el-input v-model="loginForm.password" name="password" autocomplete="current-password" type="password" placeholder="密码" size="large" show-password /></el-form-item>
            <el-button type="primary" size="large" class="submit" :loading="loginLoading" @click="handleLogin">登录</el-button>
            <div class="forgot-link">
              <el-link type="primary" :underline="false" @click="openForgot">忘记密码</el-link>
            </div>
          </el-form>
        </el-tab-pane>
        <el-tab-pane label="注册" name="register">
          <el-form ref="regFormRef" :model="regForm" :rules="regRules" label-width="0" @submit.prevent="handleRegister" @keyup.enter="handleRegister">
            <el-form-item prop="username"><el-input v-model="regForm.username" name="username" autocomplete="username" placeholder="用户名" size="large" /></el-form-item>
            <el-form-item prop="password"><el-input v-model="regForm.password" name="new-password" autocomplete="new-password" type="password" placeholder="密码" size="large" show-password /></el-form-item>
            <el-form-item><el-input v-model="regForm.nickname" name="nickname" autocomplete="nickname" placeholder="昵称（选填）" size="large" /></el-form-item>
            <el-form-item prop="phone"><el-input v-model="regForm.phone" name="tel" autocomplete="tel" placeholder="手机号（选填）" size="large" /></el-form-item>
            <el-button type="primary" size="large" class="submit" :loading="regLoading" @click="handleRegister">注册</el-button>
          </el-form>
        </el-tab-pane>
      </el-tabs>
    </el-card>

    <div class="back-home">
      <el-link :underline="false" @click="$router.push('/home')">先逛逛，返回商城</el-link>
    </div>

    <!-- 找回密码：手机号 + 验证码 -->
    <el-dialog v-model="forgotDialog" title="找回密码" width="430px" @closed="stopCountdown">
      <el-form label-width="100px">
        <el-form-item label="手机号" required>
          <el-input v-model="forgotForm.phone" maxlength="11" placeholder="账号绑定的手机号" />
        </el-form-item>
        <el-form-item label="验证码" required>
          <div class="code-row">
            <el-input v-model="forgotForm.code" maxlength="6" placeholder="6 位验证码" />
            <el-button :disabled="countdown > 0" @click="sendCode">
              {{ countdown > 0 ? `${countdown}s` : '获取验证码' }}
            </el-button>
          </div>
        </el-form-item>
        <el-form-item label="新密码" required>
          <el-input v-model="forgotForm.newPassword" type="password" show-password placeholder="6-20 位" />
        </el-form-item>
      </el-form>
      <div v-if="isDev" class="tip">开发环境不发短信，验证码在后端控制台。</div>
      <template #footer>
        <el-button @click="forgotDialog = false">取消</el-button>
        <el-button type="primary" :loading="forgotLoading" @click="submitForgot">重置密码</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { onUnmounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { login as loginApi, register as registerApi, sendSmsCode, forgotPassword } from '../api/auth'
import { useUserStore } from '../stores/user'

const router = useRouter()
const userStore = useUserStore()
const activeTab = ref('login')
const isDev = import.meta.env.DEV
const loginLoading = ref(false)
const regLoading = ref(false)
const loginFormRef = ref(null)
const regFormRef = ref(null)
const loginForm = ref({ username: '', password: '' })
const regForm = ref({ username: '', password: '', nickname: '', phone: '' })
const forgotDialog = ref(false)
const forgotLoading = ref(false)
const countdown = ref(0)
const forgotForm = ref({ phone: '', code: '', newPassword: '' })
let timer = null
const loginRules = {
  username: [{ required: true, message: '请输入用户名', trigger: 'blur' }],
  password: [{ required: true, message: '请输入密码', trigger: 'blur' }]
}
const regRules = {
  username: [
    { required: true, message: '请输入用户名', trigger: 'blur' },
    { min: 3, max: 20, message: '用户名 3-20 位', trigger: 'blur' }
  ],
  password: [
    { required: true, message: '请输入密码', trigger: 'blur' },
    { min: 6, max: 20, message: '密码 6-20 位', trigger: 'blur' }
  ],
  phone: [
    {
      validator: (rule, value, callback) => {
        const v = (value || '').trim()
        if (!v || /^1\d{10}$/.test(v)) callback()
        else callback(new Error('手机号需为 11 位'))
      },
      trigger: 'blur'
    }
  ]
}

/** 各角色端首页 */
function homeOf(role) {
  if (role === 1) return '/merchant'
  if (role === 2) return '/admin'
  return '/home'
}

async function handleLogin() {
  if (!loginFormRef.value) return
  try {
    await loginFormRef.value.validate()
  } catch (e) {
    return
  }
  loginLoading.value = true
  try {
    const data = await loginApi(loginForm.value)
    userStore.setToken(data.token)
    userStore.setUserInfo(data.user)
    ElMessage.success('登录成功')
    router.push(homeOf(data.user.role))
  } catch (e) { /* 错误已统一提示 */ } finally {
    loginLoading.value = false
  }
}

async function handleRegister() {
  if (!regFormRef.value) return
  try {
    await regFormRef.value.validate()
  } catch (e) {
    return
  }
  regLoading.value = true
  try {
    const data = await registerApi(regForm.value)
    userStore.setToken(data.token)
    userStore.setUserInfo(data.user)
    ElMessage.success('注册成功')
    router.push(homeOf(data.user.role))
  } catch (e) { /* 错误已统一提示 */ } finally {
    regLoading.value = false
  }
}

function stopCountdown() {
  if (timer) {
    clearInterval(timer)
    timer = null
  }
  countdown.value = 0
}

// ===== 找回密码 =====
function openForgot() {
  stopCountdown()
  forgotForm.value = { phone: '', code: '', newPassword: '' }
  forgotDialog.value = true
}

async function sendCode() {
  const phone = forgotForm.value.phone.trim()
  if (!/^1\d{10}$/.test(phone)) {
    ElMessage.warning('请输入正确的 11 位手机号')
    return
  }
  try {
    await sendSmsCode(phone, 'forgot')
    ElMessage.success('验证码已发送')
    countdown.value = 60
    timer = setInterval(() => {
      countdown.value -= 1
      if (countdown.value <= 0) {
        clearInterval(timer)
        timer = null
      }
    }, 1000)
  } catch (e) { /* 错误已统一提示 */ }
}

async function submitForgot() {
  const f = forgotForm.value
  if (!/^1\d{10}$/.test(f.phone.trim())) { ElMessage.warning('请输入正确的手机号'); return }
  if (!f.code || f.code.trim().length !== 6) { ElMessage.warning('请输入 6 位验证码'); return }
  if (!f.newPassword || f.newPassword.length < 6 || f.newPassword.length > 20) {
    ElMessage.warning('新密码长度需为 6-20 位'); return
  }
  forgotLoading.value = true
  try {
    await forgotPassword(f.phone.trim(), f.code.trim(), f.newPassword)
    ElMessage.success('密码已重置，请用原用户名和新密码登录')
    forgotDialog.value = false
    loginForm.value.password = f.newPassword
    activeTab.value = 'login'
  } catch (e) { /* 错误已统一提示 */ } finally {
    forgotLoading.value = false
  }
}

onUnmounted(() => {
  if (timer) clearInterval(timer)
})
</script>

<style scoped>
.login-page { display: flex; align-items: center; justify-content: center; min-height: 100vh; background: linear-gradient(135deg, var(--color-login-gradient-start), var(--color-login-gradient-end)); }
.login-card { width: 420px; border-radius: var(--radius-xl); }
.login-brand { display: flex; flex-direction: column; align-items: center; margin-bottom: var(--space-4); }
.brand-mark {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 28px;
  height: 28px;
  margin-bottom: var(--space-3);
  color: var(--color-nav-text-active);
  background: var(--color-primary);
  border-radius: var(--radius-md);
  font-size: 16px;
}
.title { margin: 0 0 var(--space-2); color: var(--color-gray-950); font-size: 22px; line-height: 30px; font-weight: 700; text-align: center; }
.submit { width: 100%; }
.back-home { margin-top: var(--space-4); text-align: center; }
.back-home :deep(.el-link) { color: rgba(255, 255, 255, 0.82); font-size: var(--fs-caption); }
.back-home :deep(.el-link:hover) { color: #fff; }
.forgot-link { margin-top: var(--space-2); text-align: right; }
.code-row { display: flex; gap: var(--space-2); width: 100%; }
.code-row .el-button { flex: 0 0 auto; }
.tip { color: var(--color-gray-400); font-size: var(--fs-mini); line-height: 1.6; }
</style>
