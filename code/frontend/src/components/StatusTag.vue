<template>
  <el-tag size="small" class="status-tag" :type="typeOf">
    <slot />
  </el-tag>
</template>

<script setup>
import { computed } from 'vue'

const props = defineProps({
  /** 订单状态数字，用于自动取色；传了 type 时以 type 为准 */
  status: { type: [Number, String], default: null },
  type: { type: String, default: '' }
})

/** 订单状态只有一套语义：要人处理的用警示色，在途用主色，结束用成功/中性 */
const ORDER_STATE_COLOR = {
  0: 'warning', // 待付款：有时限，需要人动作
  1: 'primary', // 待发货：在途
  2: 'primary', // 待收货：在途
  3: 'success', // 已完成
  4: 'info', // 已取消
  5: 'warning' // 售后中：需关注
}

const typeOf = computed(() => props.type || ORDER_STATE_COLOR[Number(props.status)] || 'info')
</script>

<style scoped>
/* 标签只借语义色，不再自造配色；深浅由 element-override 统一 */
.status-tag { font-weight: 400; }
</style>
