<template>
  <el-card
    class="product-card"
    role="link"
    tabindex="0"
    v-bind="$attrs"
    @keyup.enter="activate"
  >
    <div class="p-media"><slot name="media" /></div>
    <div class="p-info"><slot /></div>
  </el-card>
</template>

<script setup>
/** 整卡是一个跳转目标，键盘 Enter 时把点击转给同一个监听，不再需要第二个按钮 */
function activate(e) {
  e.currentTarget.click()
}
</script>

<style scoped>
.product-card {
  margin-bottom: var(--space-4);
  overflow: hidden;
  cursor: pointer;
  transition: box-shadow var(--dur-base) var(--ease-standard);
}
/* hover 只加一层阴影，不位移：卡片在网格里跳动会让人对不齐下一行 */
.product-card:hover { box-shadow: var(--shadow-hover); }
.product-card:focus-visible { outline: 2px solid var(--color-primary); outline-offset: 2px; }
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
/* 无图 / 图挂了时的兜底：灰底 + 一个图标，顶住 200px 的高度，不留破图 */
.p-media :deep(.img-fallback) {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 100%;
  height: 100%;
  color: var(--color-gray-300);
  font-size: 32px;
}
.p-info { padding: var(--space-3); }
.p-info :deep(.p-name) { overflow: hidden; color: var(--color-gray-950); font-size: var(--fs-body); font-weight: 500; text-overflow: ellipsis; white-space: nowrap; }
/* 副行没有卖点文案时也占住高度，同一行卡片底边才对得齐 */
.p-info :deep(.p-subtitle) { min-height: 18px; margin-top: var(--space-1); overflow: hidden; color: var(--color-gray-400); font-size: var(--fs-mini); text-overflow: ellipsis; white-space: nowrap; }
.p-info :deep(.p-bottom) { display: flex; align-items: center; justify-content: space-between; margin-top: var(--space-3); }
.p-info :deep(.p-price) { display: inline-flex; align-items: baseline; color: var(--color-price); }
.p-info :deep(.p-currency) { margin-right: 2px; font-size: var(--fs-mini); }
.p-info :deep(.p-value) { font-size: 18px; font-weight: 600; font-variant-numeric: tabular-nums; }
.p-info :deep(.p-side) { display: flex; align-items: center; gap: var(--space-2); }
.p-info :deep(.p-sales) { color: var(--color-gray-400); font-size: var(--fs-mini); font-variant-numeric: tabular-nums; }
/* 箭头只是「整卡可点」的视觉提示，不是第二个按钮：hover 时点亮即可 */
.p-info :deep(.p-go) {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 28px;
  height: 28px;
  color: var(--color-gray-400);
  background: var(--color-gray-100);
  border-radius: 50%;
  transition: color var(--dur-fast) var(--ease-standard), background var(--dur-fast) var(--ease-standard);
}
.product-card:hover :deep(.p-go) { color: var(--color-primary); background: var(--color-primary-light-9); }
@media (prefers-reduced-motion: reduce) {
  .product-card { transition: none; }
}
</style>
