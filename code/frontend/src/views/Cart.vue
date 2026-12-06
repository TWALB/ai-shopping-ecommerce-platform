<template>
  <div class="cart-page">
    <div class="page-header">
      <h1>我的购物车</h1>
      <p>核对商品与数量，选择需要结算的商品</p>
    </div>
    <el-card>
      <template #header><b>商品清单（{{ items.length }}）</b></template>

      <el-empty v-if="!items.length" description="购物车还是空的，去逛逛吧" :image-size="96">
        <el-button type="primary" @click="$router.push('/products')">去逛逛</el-button>
      </el-empty>

      <template v-else>
        <div class="cart-table">
          <div class="cart-head">
            <el-checkbox :model-value="allSelected" @change="toggleAll">全选</el-checkbox>
            <span class="h-item">商品信息</span>
            <span class="h-price">单价</span>
            <span class="h-qty">数量</span>
            <span class="h-sub">小计</span>
            <span class="h-op">操作</span>
          </div>

          <div class="cart-row" v-for="item in items" :key="item.id">
            <el-checkbox :model-value="item.isSelected" @change="(v) => toggleSelected(item, v)" />
            <div class="r-item" @click="$router.push(`/products/${item.productId}`)">
              <el-image :src="item.mainImage || placeholder" fit="contain" class="r-img" />
              <div>
                <div class="r-name">{{ item.productName }}</div>
                <div class="r-sku">{{ item.skuName }}</div>
              </div>
            </div>
            <span class="r-price">¥{{ item.price }}</span>
            <div class="r-qty">
              <el-input-number :model-value="item.quantity" :min="1" :max="item.stock" size="small"
                               @change="(v) => changeQty(item, v)" />
            </div>
            <span class="r-sub">¥{{ (item.price * item.quantity).toFixed(2) }}</span>
            <div class="r-op">
              <el-button link type="danger" @click="remove(item)">删除</el-button>
            </div>
          </div>
        </div>

        <div class="cart-footer">
          <span>已选 <b class="count">{{ selectedCount }}</b> 件，合计：</span>
          <span class="total">¥{{ totalAmount.toFixed(2) }}</span>
          <el-button type="primary" size="large" :disabled="!selectedCount" @click="checkout">去结算</el-button>
        </div>
      </template>
    </el-card>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { getCartList, updateCartQuantity, updateCartSelected, deleteCartItem } from '../api/cart'

const router = useRouter()
const items = ref([])
const placeholder = 'https://via.placeholder.com/80'

const selectedCount = computed(() => items.value.filter((i) => i.isSelected).reduce((s, i) => s + i.quantity, 0))
const totalAmount = computed(() =>
  items.value.filter((i) => i.isSelected).reduce((s, i) => s + i.price * i.quantity, 0)
)
const allSelected = computed(() => items.value.length > 0 && items.value.every((i) => i.isSelected))

async function load() {
  items.value = await getCartList()
}

function toggleAll(v) {
  items.value.forEach(async (item) => {
    item.isSelected = v
    await updateCartSelected(item.id, v)
  })
}

async function toggleSelected(item, v) {
  item.isSelected = v
  await updateCartSelected(item.id, v)
}

async function changeQty(item, v) {
  if (v === item.quantity) return
  item.quantity = v
  await updateCartQuantity(item.id, v)
}

async function remove(item) {
  await ElMessageBox.confirm('确定删除该商品吗？', '提示', { type: 'warning' })
  await deleteCartItem(item.id)
  ElMessage.success('已删除')
  load()
}

function checkout() {
  router.push('/checkout?from=cart')
}

onMounted(load)
</script>

<style scoped>
.cart-page { max-width: var(--content-max-mall); margin: 0 auto; }
.page-header { margin-bottom: var(--space-5); }
.page-header h1 { margin: 0; color: var(--color-gray-950); font-size: var(--fs-h1); line-height: var(--lh-h1); }
.page-header p { margin: var(--space-1) 0 0; color: var(--color-gray-500); font-size: var(--fs-caption); }
.cart-table { overflow-x: auto; }
.cart-head, .cart-row {
  display: grid;
  grid-template-columns: 64px minmax(260px, 1fr) 90px 150px 110px 60px;
  align-items: center;
  gap: var(--space-3);
  min-width: 760px;
  padding: 0 var(--space-3);
}
.cart-head { height: 44px; color: var(--color-gray-500); background: var(--color-gray-50); border-radius: var(--radius-md); font-size: var(--fs-caption); font-weight: 500; }
.cart-row { min-height: 88px; border-bottom: 1px solid var(--color-gray-100); }
.h-price, .r-price { text-align: right; }
.h-qty, .r-qty { text-align: center; }
.h-sub, .r-sub { text-align: right; }
.h-op, .r-op { text-align: center; }
.r-item { display: flex; align-items: center; gap: var(--space-3); min-width: 0; cursor: pointer; }
.r-img { width: 72px; height: 72px; flex: none; background: var(--color-gray-50); border-radius: var(--radius-md); }
.r-name { overflow: hidden; color: var(--color-gray-950); font-weight: 600; text-overflow: ellipsis; white-space: nowrap; }
.r-sku { margin-top: var(--space-1); overflow: hidden; color: var(--color-gray-400); font-size: var(--fs-mini); text-overflow: ellipsis; white-space: nowrap; }
.r-price, .r-sub, .total, .count { font-variant-numeric: tabular-nums; }
.r-sub { color: var(--color-price); font-weight: 600; }
.cart-footer { display: flex; align-items: center; justify-content: flex-end; gap: var(--space-4); padding-top: var(--space-4); }
.total { color: var(--color-price); font-size: var(--fs-h2); font-weight: 700; }
.count { color: var(--color-price); }
</style>
