<template>
  <el-card class="stat-card" shadow="never">
    <div class="stat-layout">
      <div class="stat-icon">
        <el-icon :size="18"><component :is="$attrs.icon || 'DataAnalysis'" /></el-icon>
      </div>
      <div class="stat-content">
        <div class="stat-label">{{ $attrs.label }}</div>
        <div class="stat-value">{{ Number($attrs.value || 0).toFixed(Number($attrs.precision || 0)) }}</div>
      </div>
    </div>
  </el-card>
</template>

<style scoped>
.stat-card { margin-bottom: var(--space-3); }
.stat-card :deep(.el-card__body) { padding: var(--space-4); }
.stat-layout { display: flex; align-items: center; gap: var(--space-3); min-width: 0; }
.stat-icon { display: flex; align-items: center; justify-content: center; width: 36px; height: 36px; flex: none; color: var(--color-primary); background: var(--color-primary-light-9); border-radius: 10px; }
.stat-content { min-width: 0; }
.stat-label { overflow: hidden; color: var(--color-gray-500); font-size: var(--fs-mini); text-overflow: ellipsis; white-space: nowrap; }
.stat-value { margin-top: var(--space-1); color: var(--color-gray-950); font-size: var(--fs-h2); font-weight: 600; line-height: var(--lh-h2); font-variant-numeric: tabular-nums; }
</style>
