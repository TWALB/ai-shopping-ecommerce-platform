<template>
  <div class="checkout-page">
    <div class="page-header">
      <h1>确认订单</h1>
      <p>请核对收货地址与商品信息</p>
    </div>
    <el-card class="block">
      <template #header><b>收货地址</b></template>
      <div class="addr-grid">
        <div v-for="a in addresses" :key="a.id"
             class="addr-card" :class="{ active: selectedAddrId === a.id }"
             @click="selectedAddrId = a.id">
          <div class="addr-line1">
            <b>{{ a.receiverName }}</b>
            <el-tag v-if="a.isDefault === 1" size="small" type="primary">默认</el-tag>
          </div>
          <div class="addr-line2">{{ a.receiverPhone }}</div>
          <div class="addr-line3">{{ a.province }}{{ a.city }}{{ a.district }}{{ a.detailAddress }}</div>
          <el-button v-if="a.isDefault !== 1" link type="primary" size="small" @click.stop="makeDefault(a)">设为默认</el-button>
        </div>
        <div class="addr-add" @click="openAddrDialog">
          <el-icon size="28"><Plus /></el-icon>
          <div>新增地址</div>
        </div>
      </div>
    </el-card>

    <el-card class="block">
      <template #header><b>商品清单（{{ lines.length }} 件）</b></template>
      <div class="line" v-for="(l, idx) in lines" :key="idx">
        <el-image :src="l.image || placeholder" fit="contain" class="l-img" />
        <div class="l-info">
          <div class="l-name">{{ l.productName }}</div>
          <div class="l-sku">{{ l.skuName }}</div>
        </div>
        <span class="l-price">¥{{ l.price }}</span>
        <span class="l-qty">×{{ l.quantity }}</span>
        <span class="l-sub">¥{{ (l.price * l.quantity).toFixed(2) }}</span>
      </div>
      <div class="sum-row">合计：<span class="sum">¥{{ totalAmount.toFixed(2) }}</span></div>
    </el-card>

    <el-card class="block">
      <el-input v-model="remark" placeholder="订单备注（选填）" maxlength="200" />
      <div class="submit-row">
        <span class="pay-tip">下单后请前往订单列表完成支付</span>
        <el-button type="primary" size="large" :loading="submitting" :disabled="!selectedAddrId || !lines.length"
                   @click="submit">提交订单</el-button>
      </div>
    </el-card>

    <el-dialog v-model="addrDialog" title="新增收货地址" width="480px">
      <el-form :model="addrForm" label-width="80px">
        <el-form-item label="收货人"><el-input v-model="addrForm.receiverName" placeholder="姓名" /></el-form-item>
        <el-form-item label="电话"><el-input v-model="addrForm.receiverPhone" placeholder="手机号" /></el-form-item>
        <el-form-item label="省市区">
          <el-input v-model="addrForm.province" placeholder="省" style="width: 32%" />
          <el-input v-model="addrForm.city" placeholder="市" style="width: 32%; margin: 0 2%" />
          <el-input v-model="addrForm.district" placeholder="区/县" style="width: 32%" />
        </el-form-item>
        <el-form-item label="详细地址"><el-input v-model="addrForm.detailAddress" placeholder="街道、门牌号等" /></el-form-item>
        <el-form-item label="设为默认"><el-switch v-model="addrForm.isDefault" :active-value="1" :inactive-value="0" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="addrDialog = false">取消</el-button>
        <el-button type="primary" @click="saveAddress">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { getAddressList, addAddress, setDefaultAddress } from '../api/address'
import { getCartList } from '../api/cart'
import { getProductDetail } from '../api/product'
import { createOrder } from '../api/order'

const route = useRoute()
const router = useRouter()
const addresses = ref([])
const selectedAddrId = ref(null)
const lines = ref([])
const remark = ref('')
const submitting = ref(false)
const placeholder = 'https://via.placeholder.com/80'
const addrDialog = ref(false)
const addrForm = ref({ receiverName: '', receiverPhone: '', province: '', city: '', district: '', detailAddress: '', isDefault: 0 })

const totalAmount = computed(() => lines.value.reduce((s, l) => s + l.price * l.quantity, 0))

async function loadAddresses() {
  addresses.value = await getAddressList()
  const def = addresses.value.find((a) => a.isDefault === 1)
  if (def) selectedAddrId.value = def.id
  else if (addresses.value.length) selectedAddrId.value = addresses.value[0].id
}

async function loadLines() {
  if (route.query.from === 'cart') {
    const all = await getCartList()
    lines.value = all
      .filter((i) => i.isSelected)
      .map((i) => ({ productId: i.productId, skuId: i.skuId, productName: i.productName, skuName: i.skuName, price: i.price, quantity: i.quantity, image: i.mainImage }))
  } else {
    // 立即购买：productId + skuId + quantity 从商品详情页带入
    const detail = await getProductDetail(route.query.productId)
    const sku = detail.skus.find((s) => s.id === Number(route.query.skuId)) || detail.skus[0]
    lines.value = [{
      productId: detail.product.id,
      skuId: sku.id,
      productName: detail.product.productName,
      skuName: sku.skuName,
      price: sku.price,
      quantity: Number(route.query.quantity) || 1,
      image: detail.product.mainImage
    }]
  }
}

function openAddrDialog() {
  addrForm.value = { receiverName: '', receiverPhone: '', province: '', city: '', district: '', detailAddress: '', isDefault: 0 }
  addrDialog.value = true
}

async function saveAddress() {
  const f = addrForm.value
  if (!f.receiverName || !f.receiverPhone || !f.detailAddress) {
    ElMessage.warning('请填写收货人、电话和详细地址')
    return
  }
  const id = await addAddress(f)
  ElMessage.success('地址已保存')
  addrDialog.value = false
  await loadAddresses()
  selectedAddrId.value = id
}

async function makeDefault(a) {
  await setDefaultAddress(a.id)
  await loadAddresses()
}

async function submit() {
  submitting.value = true
  try {
    const payload = {
      addressId: selectedAddrId.value,
      fromCart: route.query.from === 'cart',
      remark: remark.value
    }
    if (payload.fromCart) {
      payload.itemList = null
    } else {
      payload.itemList = lines.value.map((l) => ({ skuId: l.skuId, quantity: l.quantity }))
    }
    const orders = await createOrder(payload)
    const count = Array.isArray(orders) ? orders.length : 1
    ElMessage.success(`下单成功，共 ${count} 笔订单（已按店铺分单），请尽快支付`)
    router.push('/orders')
  } catch (e) {
    /* 错误已统一提示 */
  } finally {
    submitting.value = false
  }
}

onMounted(async () => {
  await Promise.all([loadAddresses(), loadLines()])
})
</script>

<style scoped>
.checkout-page { max-width: var(--content-max-mall); margin: 0 auto; }
.page-header { margin-bottom: var(--space-5); }
.page-header h1 { margin: 0; color: var(--color-gray-950); font-size: var(--fs-h1); line-height: var(--lh-h1); }
.page-header p { margin: var(--space-1) 0 0; color: var(--color-gray-500); font-size: var(--fs-caption); }
.block { margin-bottom: var(--space-4); }
.addr-grid { display: grid; grid-template-columns: repeat(3, minmax(0, 1fr)); gap: var(--space-3); }
.addr-card { min-height: 118px; padding: var(--space-3); border: 1px solid var(--color-gray-200); border-radius: var(--radius-lg); cursor: pointer; transition: border-color var(--dur-fast) var(--ease-standard), background var(--dur-fast) var(--ease-standard); }
.addr-card:hover { border-color: var(--color-primary-light-7); }
.addr-card.active { border-color: var(--color-primary); background: var(--color-primary-light-9); box-shadow: 0 0 0 1px var(--color-primary); }
.addr-line1 { display: flex; align-items: center; gap: var(--space-2); margin-bottom: var(--space-2); color: var(--color-gray-950); }
.addr-line2 { margin-bottom: var(--space-1); color: var(--color-gray-500); font-size: var(--fs-caption); }
.addr-line3 { color: var(--color-gray-400); font-size: var(--fs-mini); line-height: var(--lh-mini); }
.addr-add { display: flex; flex-direction: column; align-items: center; justify-content: center; min-height: 118px; color: var(--color-gray-400); border: 1px dashed var(--color-gray-300); border-radius: var(--radius-lg); cursor: pointer; }
.addr-add:hover { color: var(--color-primary); border-color: var(--color-primary); background: var(--color-primary-bg); }
.line { display: flex; align-items: center; gap: var(--space-3); min-height: 80px; padding: var(--space-2) 0; border-bottom: 1px solid var(--color-gray-100); }
.l-img { width: 64px; height: 64px; flex: none; background: var(--color-gray-50); border-radius: var(--radius-md); }
.l-info { flex: 1; min-width: 0; }
.l-name { overflow: hidden; color: var(--color-gray-950); font-weight: 600; text-overflow: ellipsis; white-space: nowrap; }
.l-sku { margin-top: var(--space-1); color: var(--color-gray-400); font-size: var(--fs-mini); }
.l-price { width: 80px; color: var(--color-gray-500); text-align: right; }
.l-qty { width: 60px; color: var(--color-gray-500); text-align: center; }
.l-sub { width: 100px; color: var(--color-gray-950); font-weight: 600; text-align: right; }
.l-price, .l-qty, .l-sub, .sum { font-variant-numeric: tabular-nums; }
.sum-row { padding-top: var(--space-3); font-weight: 600; text-align: right; }
.sum { color: var(--color-price); font-size: var(--fs-h2); font-weight: 700; }
.submit-row { display: flex; align-items: center; justify-content: space-between; gap: var(--space-4); margin-top: var(--space-4); }
.pay-tip { color: var(--color-gray-400); font-size: var(--fs-caption); }
@media (max-width: 991px) {
  .addr-grid { grid-template-columns: repeat(2, minmax(0, 1fr)); }
}
@media (max-width: 767px) {
  .addr-grid { grid-template-columns: 1fr; }
  .line { flex-wrap: wrap; }
  .l-info { min-width: calc(100% - 80px); }
  .submit-row { align-items: flex-end; }
}
@media (prefers-reduced-motion: reduce) {
  .addr-card { transition: none; }
}
</style>
