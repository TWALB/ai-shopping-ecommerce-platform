<template>
  <el-container class="merchant-layout">
    <el-aside width="210px" class="aside">
      <div class="logo">
        <span class="logo-mark"><el-icon><ShoppingBag /></el-icon></span>
        <div class="logo-text">
          <b>数码商城</b>
          <span>商家中心</span>
        </div>
      </div>
      <el-menu :default-active="activeMenu" router class="menu">
        <el-menu-item index="/merchant?tab=shop">店铺信息</el-menu-item>
        <el-menu-item index="/merchant?tab=products">商品管理</el-menu-item>
        <el-menu-item index="/merchant?tab=orders">订单发货</el-menu-item>
        <el-menu-item index="/merchant?tab=aftersales">售后处理</el-menu-item>
        <el-menu-item index="/merchant?tab=complaints">客户咨询</el-menu-item>
        <el-menu-item index="/merchant?tab=stats">经营统计</el-menu-item>
      </el-menu>
    </el-aside>
    <el-container>
      <el-header class="header">
        <div class="crumb">
          <span class="root">商家中心</span>
          <span class="sep">/</span>
          <span class="cur">{{ ({ shop: '店铺信息', products: '商品管理', orders: '订单发货', aftersales: '售后处理', complaints: '客户咨询', stats: '经营统计' })[$route.query.tab || 'shop'] }}</span>
        </div>
        <div class="user-area">
          <span class="user-name">{{ userStore.userInfo?.nickname || userStore.userInfo?.username }}</span>
          <el-button size="small" text @click="logout">退出登录</el-button>
        </div>
      </el-header>
      <el-main class="main">
        <router-view />
      </el-main>
    </el-container>
  </el-container>
</template>

<script setup>
import { computed, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useUserStore } from '../stores/user'
import { getMe, logout as logoutApi } from '../api/auth'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()

const activeMenu = computed(() => {
  const tab = route.query.tab || 'shop'
  return `/merchant?tab=${tab}`
})

onMounted(async () => {
  try {
    userStore.setUserInfo(await getMe())
  } catch (e) { /* 未登录已由守卫处理 */ }
})

async function logout() {
  try { await logoutApi() } catch (e) { /* 后端不可用时也允许本地退出 */ }
  userStore.logout()
  router.push('/login')
}
</script>

<style scoped>
.merchant-layout { min-height: 100vh; }
.merchant-layout > .el-container { min-width: 0; }
.aside {
  position: sticky;
  top: 0;
  display: flex;
  flex: 0 0 var(--aside-w-merchant);
  flex-direction: column;
  height: 100vh;
  overflow: hidden;
  background: var(--color-nav-bg);
  border-right: 1px solid var(--color-nav-divider);
}
.logo {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: var(--space-4) 18px;
  border-bottom: 1px solid var(--color-nav-divider);
  white-space: nowrap;
}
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
.logo-text b { color: var(--color-nav-text-active); font-size: 18px; font-weight: 700; }
.logo-text span { color: var(--color-nav-text-muted); font-size: 11px; }
.menu { flex: 1; padding: 6px var(--space-2) var(--space-5); border-right: 0; background: transparent; }
.menu :deep(.el-menu-item) {
  height: 40px;
  padding: 0 var(--space-3);
  color: var(--color-nav-text);
  border-radius: var(--radius-md);
  font-size: var(--fs-caption);
  line-height: 40px;
}
.menu :deep(.el-menu-item:hover) { color: var(--color-nav-text-active); background: var(--color-nav-item-hover-bg); }
.menu :deep(.el-menu-item.is-active) { color: var(--color-nav-text-active); background: var(--color-nav-item-active-bg); box-shadow: none; }
.header {
  position: sticky;
  top: 0;
  z-index: var(--z-sticky);
  display: flex;
  flex: 0 0 var(--header-h-console);
  align-items: center;
  justify-content: space-between;
  height: var(--header-h-console);
  padding: 0 var(--space-6);
  background: var(--color-surface);
  border-bottom: 1px solid var(--color-gray-200);
}
.crumb { display: flex; align-items: center; gap: var(--space-2); font-size: var(--fs-caption); }
.crumb .root { color: var(--color-gray-400); }
.crumb .sep { color: var(--color-gray-300); }
.crumb .cur { color: var(--color-gray-950); font-weight: 500; }
.user-area { display: flex; align-items: center; gap: var(--space-3); }
.user-name { color: var(--color-gray-600); font-size: var(--fs-caption); }
.main { padding: var(--space-5); background: var(--color-page-bg); }
</style>
