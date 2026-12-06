<template>
  <el-container class="layout">
    <el-header class="header">
      <div class="header-inner">
        <div class="logo">
          <span class="logo-mark"><el-icon><ShoppingBag /></el-icon></span>
          <div class="logo-text">
            <b>数码商城</b>
            <span>探索科技 · 智能生活</span>
          </div>
        </div>
        <el-menu mode="horizontal" :default-active="$route.path" router class="menu" :ellipsis="false">
          <el-menu-item index="/home">首页</el-menu-item>
          <el-menu-item index="/products">商品</el-menu-item>
          <el-menu-item index="/chat">智能导购</el-menu-item>
          <el-menu-item index="/cart">购物车</el-menu-item>
          <el-menu-item index="/orders">我的订单</el-menu-item>
          <el-menu-item index="/after-sales">我的售后</el-menu-item>
          <el-menu-item index="/merchant/apply">商家入驻</el-menu-item>
        </el-menu>
        <div class="user-area">
          <el-dropdown @command="handleCommand">
            <span class="user-name">
              <span class="avatar"><el-icon><UserFilled /></el-icon></span>
              <span>{{ userStore.userInfo?.nickname || userStore.userInfo?.username || '未登录' }}</span>
              <el-icon><ArrowDown /></el-icon>
            </span>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item command="complaints">我的咨询与投诉</el-dropdown-item>
                <el-dropdown-item command="password">修改密码</el-dropdown-item>
                <el-dropdown-item command="logout">退出登录</el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
        </div>
      </div>
    </el-header>
    <el-main class="main">
      <router-view />
    </el-main>

    <!-- 修改密码 -->
    <el-dialog v-model="pwdDialog" title="修改密码" width="420px">
      <el-form label-width="96px">
        <el-form-item label="原密码" required>
          <el-input v-model="pwdForm.oldPassword" type="password" show-password placeholder="当前登录密码" />
        </el-form-item>
        <el-form-item label="新密码" required>
          <el-input v-model="pwdForm.newPassword" type="password" show-password placeholder="6-20 位" />
        </el-form-item>
        <el-form-item label="确认新密码" required>
          <el-input v-model="pwdForm.confirm" type="password" show-password placeholder="再次输入新密码" />
        </el-form-item>
      </el-form>
      <div class="pwd-tip">修改成功后当前登录会失效，需要重新登录。</div>
      <template #footer>
        <el-button @click="pwdDialog = false">取消</el-button>
        <el-button type="primary" :loading="pwdLoading" @click="submitPassword">确认修改</el-button>
      </template>
    </el-dialog>
  </el-container>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { useUserStore } from '../stores/user'
import { getMe, logout as logoutApi, changePassword } from '../api/auth'

const router = useRouter()
const userStore = useUserStore()

const pwdDialog = ref(false)
const pwdLoading = ref(false)
const pwdForm = ref({ oldPassword: '', newPassword: '', confirm: '' })

onMounted(async () => {
  try {
    // 每次进入刷新用户信息（角色/状态以服务端为准，审核通过、角色调整后即时生效）
    userStore.setUserInfo(await getMe())
  } catch (e) { /* 未登录已由守卫处理 */ }
})

async function handleCommand(command) {
  if (command === 'logout') {
    try { await logoutApi() } catch (e) { /* 后端不可用时也允许本地退出 */ }
    userStore.logout()
    router.push('/login')
  } else if (command === 'complaints') {
    router.push('/complaints')
  } else if (command === 'password') {
    pwdForm.value = { oldPassword: '', newPassword: '', confirm: '' }
    pwdDialog.value = true
  }
}

async function submitPassword() {
  const f = pwdForm.value
  if (!f.oldPassword) { ElMessage.warning('请输入原密码'); return }
  if (!f.newPassword || f.newPassword.length < 6 || f.newPassword.length > 20) {
    ElMessage.warning('新密码长度需为 6-20 位'); return
  }
  if (f.newPassword !== f.confirm) { ElMessage.warning('两次输入的新密码不一致'); return }
  pwdLoading.value = true
  try {
    await changePassword(f.oldPassword, f.newPassword)
    ElMessage.success('密码已修改，请重新登录')
    pwdDialog.value = false
    userStore.logout()
    router.push('/login')
  } catch (e) { /* 错误已统一提示 */ } finally {
    pwdLoading.value = false
  }
}
</script>

<style scoped>
.layout { min-height: 100vh; }
.header {
  position: sticky;
  top: 0;
  z-index: var(--z-sticky);
  height: var(--header-h-mall);
  padding: 0;
  background: var(--color-surface);
  border-bottom: 1px solid var(--color-gray-200);
}
.header-inner {
  display: flex;
  align-items: center;
  width: 100%;
  height: 100%;
  max-width: var(--content-max-mall);
  margin: 0 auto;
  padding: 0 var(--space-6);
}
.logo { display: flex; align-items: center; gap: 10px; margin-right: 24px; white-space: nowrap; }
.logo-mark {
  display: flex;
  align-items: center;
  justify-content: center;
  flex: 0 0 28px;
  width: 28px;
  height: 28px;
  color: var(--color-nav-text-active);
  background: var(--color-primary);
  border-radius: var(--radius-md);
  font-size: 16px;
}
.logo-text { display: flex; flex-direction: column; line-height: 1.25; }
.logo-text b { color: var(--color-gray-950); font-size: 18px; font-weight: 700; }
.logo-text span { color: var(--color-gray-500); font-size: 11px; }
.menu { flex: 1; min-width: 0; height: var(--header-h-mall); border-bottom: 0; }
.menu :deep(.el-menu-item) {
  height: var(--header-h-mall);
  line-height: var(--header-h-mall);
  padding: 0 var(--space-3);
  color: var(--color-gray-600);
  border-bottom: 2px solid transparent;
  font-size: var(--fs-body);
  font-weight: 500;
}
.menu :deep(.el-menu-item:hover) { color: var(--color-gray-600); background: var(--color-primary-light-9); }
.menu :deep(.el-menu-item.is-active) { color: var(--color-primary); background: transparent; border-bottom-color: var(--color-primary); }
.menu :deep(.el-menu-item.is-active:hover) { color: var(--color-primary); background: var(--color-primary-light-9); }
.user-area { margin-left: auto; padding-left: var(--space-4); }
.user-name { display: flex; align-items: center; gap: var(--space-2); color: var(--color-gray-600); cursor: pointer; font-size: var(--fs-body); }
.avatar {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 28px;
  height: 28px;
  color: var(--color-primary);
  background: var(--color-primary-light-9);
  border-radius: 50%;
}
.main { background: var(--color-page-bg); }
.pwd-tip { padding-left: var(--space-3); color: var(--color-gray-400); font-size: var(--fs-mini); }
</style>
