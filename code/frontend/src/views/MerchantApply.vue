<template>
  <div class="apply-page" v-loading="loading">
    <div class="page-header">
      <h1>商家入驻</h1>
      <p>提交资料后由平台审核，通过即开通店铺与商家后台</p>
    </div>

    <div v-if="loadError" class="state-error">
      <p>{{ loadError }}</p>
      <el-button link type="primary" @click="load">重新加载</el-button>
    </div>

    <el-card v-else-if="!loading && !status" class="apply-card">
      <el-alert type="info" :closable="false" show-icon class="apply-tip"
                title="提交后由平台管理员审核；通过后自动开店，并开放商家中心" />
      <el-form :model="form" label-width="100px" style="max-width: 520px">
        <el-form-item label="真实姓名" required>
          <el-input v-model="form.realName" placeholder="与身份证姓名一致" />
        </el-form-item>
        <el-form-item label="身份证号">
          <el-input v-model="form.idCard" placeholder="选填，用于实名审核" />
          <div class="field-hint">仅平台管理员可见，可先不填</div>
        </el-form-item>
        <el-form-item label="联系电话" required>
          <el-input v-model="form.contactPhone" placeholder="11 位手机号，审核时联系你" />
        </el-form-item>
        <el-form-item label="店铺名称" required>
          <el-input v-model="form.shopName" placeholder="如：星野数码旗舰店" maxlength="50" />
        </el-form-item>
        <el-form-item label="店铺简介">
          <el-input v-model="form.shopIntro" type="textarea" :rows="3" placeholder="店铺简介（选填）" maxlength="500" />
        </el-form-item>
        <el-form-item label="资质材料">
          <el-input v-model="form.qualificationUrl" placeholder="营业执照等材料的图片链接（选填）" />
          <div class="field-hint">选填；有图片链接就贴这里，没有可先不填</div>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" :loading="submitting" @click="submit">提交申请</el-button>
        </el-form-item>
      </el-form>
    </el-card>

    <el-card v-else-if="status" class="apply-card">
      <el-result :icon="resultIcon" :title="resultTitle" :sub-title="resultSub">
        <template #extra>
          <div class="receipt">
            <div class="rc-row"><span>申请编号</span><b class="rc-mono">#{{ status.applyId }}</b></div>
            <div class="rc-row"><span>店铺名称</span><b>{{ status.shopName || '—' }}</b></div>
            <div class="rc-row"><span>申请人与电话</span><b>{{ status.realName || '—' }}{{ status.contactPhone ? ` · ${status.contactPhone}` : '' }}</b></div>
            <div class="rc-row"><span>提交时间</span><b>{{ fmtTime(status.createdTime) }}</b></div>
            <div v-if="status.status === 2 && status.rejectReason" class="rc-reject">
              <span>拒绝原因</span>
              <p>{{ status.rejectReason }}</p>
            </div>
            <div class="rc-actions">
              <el-button v-if="status.status === 1" type="primary" @click="$router.push('/merchant')">进入商家中心</el-button>
              <el-button v-if="status.status === 2" type="primary" @click="reapply">重新申请</el-button>
              <el-button v-if="status.status === 2" link @click="$router.push('/home')">返回首页</el-button>
            </div>
          </div>
        </template>
      </el-result>
    </el-card>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { submitMerchantApply, getMerchantApplyStatus } from '../api/merchant'

const form = ref({ realName: '', idCard: '', contactPhone: '', shopName: '', shopIntro: '', qualificationUrl: '' })
const submitting = ref(false)
const status = ref(null)
const loading = ref(true)
const loadError = ref('')

const resultIcon = computed(() => (status.value?.status === 1 ? 'success' : status.value?.status === 2 ? 'error' : 'info'))
const resultTitle = computed(() => {
  if (!status.value) return ''
  if (status.value.status === 1) return '入驻申请已通过'
  if (status.value.status === 2) return '入驻申请未通过'
  return '入驻申请审核中'
})
const resultSub = computed(() => {
  if (!status.value) return ''
  if (status.value.status === 1) return '已开通店铺与商家后台，可以发布商品了'
  if (status.value.status === 2) return '资料未通过审核，可按拒绝原因修改后重新提交'
  return '平台正在审核，结果会显示在本页'
})

/** 时间统一到分钟：2026-12-06T10:20:30 → 2026-12-06 10:20 */
function fmtTime(t) {
  if (!t) return ''
  return String(t).replace('T', ' ').slice(0, 16)
}

async function submit() {
  const problem = validate()
  if (problem) {
    ElMessage.warning(problem)
    return
  }
  submitting.value = true
  try {
    await submitMerchantApply(form.value)
    ElMessage.success('申请已提交，等待平台审核')
    await load()
  } catch (e) {
    /* 错误已统一提示 */
  } finally {
    submitting.value = false
  }
}

/** 逐项校验，指出到底哪一项不对，而不是笼统的「请填写完整」 */
function validate() {
  const f = form.value
  if (!f.realName.trim()) return '请填写真实姓名'
  if (!/^1\d{10}$/.test(f.contactPhone.trim())) return '联系电话请填 11 位手机号'
  if (!f.shopName.trim()) return '请填写店铺名称'
  if (f.idCard.trim() && !/^\d{17}[\dXx]$/.test(f.idCard.trim())) return '身份证号填 18 位'
  return ''
}

function reapply() {
  const prev = status.value
  status.value = null
  if (prev) {
    // 把上一次提交过的内容带回表单，改掉被拒的那一项即可，不用整表重填
    form.value = {
      realName: prev.realName || form.value.realName,
      idCard: form.value.idCard,
      contactPhone: prev.contactPhone || form.value.contactPhone,
      shopName: prev.shopName || form.value.shopName,
      shopIntro: prev.shopIntro || form.value.shopIntro,
      qualificationUrl: form.value.qualificationUrl
    }
  }
}

async function load() {
  loading.value = true
  loadError.value = ''
  try {
    status.value = (await getMerchantApplyStatus()) || null
  } catch (e) {
    // 读不到状态时不能落到「申请表单」，否则已提交的人会重复提交
    loadError.value = '入驻状态没加载出来，请重新加载'
  } finally {
    loading.value = false
  }
}

onMounted(load)
</script>

<style scoped>
.apply-page { max-width: 720px; margin: 0 auto; }
.page-header { margin-bottom: var(--space-4); }
.page-header h1 { margin: 0; color: var(--color-gray-950); font-size: var(--fs-h1); line-height: var(--lh-h1); font-weight: var(--fw-h1); }
.page-header p { margin: var(--space-1) 0 0; color: var(--color-gray-500); font-size: var(--fs-caption); }
.apply-tip { margin-bottom: var(--space-4); }
.field-hint { margin-top: var(--space-1); color: var(--color-gray-400); font-size: var(--fs-mini); line-height: 1.5; }
.receipt { width: 100%; max-width: 420px; margin: 0 auto; text-align: left; }
.rc-row { display: flex; justify-content: space-between; gap: var(--space-3); padding: var(--space-2) 0; color: var(--color-gray-500); font-size: var(--fs-caption); border-bottom: 1px solid var(--color-gray-100); }
.rc-row b { color: var(--color-gray-950); font-weight: 500; }
.rc-mono { font-variant-numeric: tabular-nums; }
.rc-reject { margin-top: var(--space-3); padding: var(--space-3); background: var(--color-danger-bg); border-radius: var(--radius-md); color: var(--color-gray-600); font-size: var(--fs-caption); }
.rc-reject span { color: var(--color-danger); }
.rc-reject p { margin: var(--space-1) 0 0; line-height: 1.6; }
.rc-actions { display: flex; align-items: center; justify-content: center; gap: var(--space-3); margin-top: var(--space-4); }
.state-error { display: flex; flex-direction: column; align-items: center; gap: var(--space-2); padding: var(--space-8) 0; color: var(--color-gray-500); font-size: var(--fs-caption); }
.state-error p { margin: 0; }
</style>
