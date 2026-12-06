<template>
  <div class="fi">
    <el-image v-if="src" :src="src" :fit="fit" :alt="alt">
      <template #error>
        <span class="fi-ph" role="img" :aria-label="alt || '图片加载失败'">
          <el-icon><Picture /></el-icon>
        </span>
      </template>
    </el-image>
    <span v-else class="fi-ph" role="img" :aria-label="alt || '暂无图片'">
      <el-icon><Picture /></el-icon>
    </span>
  </div>
</template>

<script setup>
/**
 * 缩略图：有图才发请求，没图/加载失败一律落在灰底图标上。
 * 尺寸交给调用方的 class（如 .prod-img），这里只负责兜底观感。
 */
defineProps({
  src: { type: String, default: '' },
  fit: { type: String, default: 'cover' },
  alt: { type: String, default: '' }
})
</script>

<style scoped>
.fi { overflow: hidden; background: var(--color-gray-50); }
.fi :deep(.el-image) { display: block; width: 100%; height: 100%; }
.fi-ph { display: grid; place-items: center; width: 100%; height: 100%; color: var(--color-gray-400); font-size: 20px; }
</style>
