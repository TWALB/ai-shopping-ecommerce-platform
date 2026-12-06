<template>
  <el-tag
    size="small"
    class="status-tag"
    :class="{ 'is-shipping': !$attrs.type && Number($attrs.status) === 2 }"
    :type="$attrs.type || (Number($attrs.status) === 0 ? 'warning' : Number($attrs.status) === 1 || Number($attrs.status) === 2 ? 'primary' : Number($attrs.status) === 3 ? 'success' : 'info')"
  >
    <slot />
  </el-tag>
</template>

<style scoped>
.status-tag.is-shipping {
  --el-tag-bg-color: var(--color-primary-light-9);
  --el-tag-text-color: var(--color-accent-cyan);
}
</style>
