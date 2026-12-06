<template>
  <el-card class="product-card" shadow="hover" v-bind="$attrs">
    <div class="p-media"><slot name="media" /></div>
    <div class="p-info"><slot /></div>
  </el-card>
</template>

<style scoped>
.product-card {
  margin-bottom: var(--space-4);
  overflow: hidden;
  cursor: pointer;
  transition: box-shadow var(--dur-base) var(--ease-standard), transform var(--dur-base) var(--ease-standard);
}
.product-card:hover { box-shadow: var(--shadow-hover); transform: translateY(-2px); }
.product-card :deep(.el-card__body) { padding: 0; }
.p-media {
  display: flex;
  align-items: center;
  justify-content: center;
  height: 200px;
  background: linear-gradient(180deg, var(--color-surface), var(--color-product-image-bg-end));
}
.p-media :deep(.el-image) { display: flex; align-items: center; justify-content: center; width: 100%; height: 100%; }
.p-media :deep(img) { object-fit: contain; }
.p-info { padding: var(--space-3); }
.p-info :deep(.p-name) { overflow: hidden; color: var(--color-gray-950); font-size: var(--fs-body); font-weight: 500; text-overflow: ellipsis; white-space: nowrap; }
.p-info :deep(.p-subtitle) { margin-top: var(--space-1); overflow: hidden; color: var(--color-gray-400); font-size: var(--fs-mini); text-overflow: ellipsis; white-space: nowrap; }
.p-info :deep(.p-bottom) { display: flex; align-items: center; justify-content: space-between; margin-top: var(--space-3); }
.p-info :deep(.p-price) { display: inline-flex; align-items: baseline; color: var(--color-price); }
.p-info :deep(.p-currency) { margin-right: 2px; font-size: var(--fs-mini); }
.p-info :deep(.p-value) { font-size: 18px; font-weight: 700; }
.p-info :deep(.add-btn) { width: 28px; min-height: 28px; height: 28px; padding: 0; font-size: 14px; }
@media (prefers-reduced-motion: reduce) {
  .product-card { transition: none; }
  .product-card:hover { transform: none; }
}
</style>
