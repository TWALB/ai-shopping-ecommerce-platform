<template>
  <div class="filter-bar"><slot /></div>
</template>

<style scoped>
.filter-bar { display: flex; align-items: center; flex-wrap: wrap; gap: var(--space-3); margin-bottom: var(--space-4); }
.filter-bar :deep(.el-input),
.filter-bar :deep(.el-select) { flex: none; }
.filter-bar :deep(.el-button + .el-button) { margin-left: 0; }
@media (max-width: 767px) {
  .filter-bar { align-items: stretch; }
}
</style>
