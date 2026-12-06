<template>
  <el-container class="admin-layout">
    <el-aside width="228px" class="aside">
      <div class="logo">
        <span class="logo-mark"><el-icon><ShoppingBag /></el-icon></span>
        <div class="logo-text">
          <b>数码商城</b>
          <span>平台管理后台</span>
        </div>
      </div>

      <el-scrollbar class="menu-scroll">
        <el-menu :default-active="activeMenu" :default-openeds="openeds" router class="menu"
                 @open="onOpen" @close="onClose">
          <el-sub-menu v-for="group in adminMenu" :key="group.key" :index="group.key">
            <template #title>
              <el-icon><component :is="group.icon" /></el-icon>
              <span>{{ group.title }}</span>
            </template>
            <el-menu-item v-for="item in group.children" :key="item.path" :index="item.path">
              <el-icon><component :is="item.icon" /></el-icon>
              <span>{{ item.title }}</span>
            </el-menu-item>
          </el-sub-menu>
        </el-menu>
      </el-scrollbar>
    </el-aside>

    <el-container>
      <el-header class="header">
        <div class="crumb">
          <template v-for="(seg, i) in chain" :key="i">
            <el-icon v-if="i > 0" class="sep"><ArrowRight /></el-icon>
            <span :class="i === chain.length - 1 ? 'cur' : 'root'">{{ seg }}</span>
          </template>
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
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useUserStore } from '../stores/user'
import { getMe, logout as logoutApi } from '../api/auth'
import { adminMenu, DEFAULT_OPENED, resolveMenuPath, resolveChain } from './menuConfig'

const OPEN_KEY = 'admin_menu_opened'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()

/** 展开态持久化：刷新后保持上次的样子，侧栏不会每次全展开 */
const openeds = ref(readOpened())

function readOpened() {
  try {
    const saved = JSON.parse(localStorage.getItem(OPEN_KEY) || 'null')
    return Array.isArray(saved) ? saved : [...DEFAULT_OPENED]
  } catch (e) {
    return [...DEFAULT_OPENED]
  }
}

function persistOpened(list) {
  openeds.value = list
  localStorage.setItem(OPEN_KEY, JSON.stringify(list))
}

function onOpen(index) {
  if (!openeds.value.includes(index)) persistOpened([...openeds.value, index])
}

function onClose(index) {
  persistOpened(openeds.value.filter((k) => k !== index))
}

const activeMenu = computed(() => resolveMenuPath(route.path, route.query))

const chain = computed(() => resolveChain(activeMenu.value))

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
.admin-layout { min-height: 100vh; }
.admin-layout > .el-container { min-width: 0; }

.aside {
  position: sticky;
  top: 0;
  display: flex;
  flex: 0 0 var(--aside-w-platform);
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

.menu-scroll { flex: 1; min-height: 0; }
.menu { padding: 6px var(--space-2) var(--space-5); border-right: 0; background: transparent; }
.menu :deep(.el-sub-menu + .el-sub-menu) { margin-top: var(--space-2); }
.menu :deep(.el-sub-menu__title) {
  height: 40px;
  line-height: 40px;
  color: var(--color-nav-text);
  border-radius: var(--radius-md);
  font-size: var(--fs-caption);
  font-weight: 500;
}
.menu :deep(.el-sub-menu__title:hover) { color: var(--color-nav-text-active); background: var(--color-nav-item-hover-bg); }
.menu :deep(.el-sub-menu .el-menu-item) {
  height: 40px;
  min-width: 0;
  padding-left: 46px !important;
  color: var(--color-nav-text);
  border-radius: var(--radius-md);
  font-size: var(--fs-caption);
  line-height: 40px;
}
.menu :deep(.el-menu-item .el-icon) { margin-right: var(--space-2); font-size: 15px; }
.menu :deep(.el-menu-item:hover) { color: var(--color-nav-text-active); background: var(--color-nav-item-hover-bg); }
.menu :deep(.el-menu-item.is-active) {
  color: var(--color-nav-text-active);
  background: var(--color-nav-item-active-bg);
  box-shadow: none;
  font-weight: 500;
}
.menu :deep(.el-sub-menu.is-active > .el-sub-menu__title) { color: var(--color-nav-text-active); }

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
.crumb { display: flex; align-items: center; gap: 6px; font-size: var(--fs-caption); }
.crumb .root { color: var(--color-gray-400); }
.crumb .sep { color: var(--color-gray-300); font-size: 11px; }
.crumb .cur { color: var(--color-gray-950); font-weight: 500; }

.user-area { display: flex; align-items: center; gap: var(--space-3); }
.user-name { color: var(--color-gray-600); font-size: var(--fs-caption); }
.main { padding: var(--space-5) var(--space-6); background: var(--color-page-bg); }
</style>
