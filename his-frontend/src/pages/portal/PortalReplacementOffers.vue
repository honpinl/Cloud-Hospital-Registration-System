<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { useI18n } from 'vue-i18n'
import { listMyReplacementOffers, respondReplacementOffer } from '../../api/p1b'
import RuleInfoButton from '../../components/RuleInfoButton.vue'
import { loadP1bPolicy } from '../../utils/p1bRules'
import { doctorLevelLabel, replacementStatusLabel } from '../../utils/p1bLabels'

const { locale } = useI18n()
const isEn = computed(() => locale.value === 'en-US')
const rows = ref<any[]>([])
const loading = ref(false)
const busyId = ref<number | null>(null)

async function load() {
  loading.value = true
  try { const res: any = await listMyReplacementOffers(); rows.value = res.list || [] }
  catch (e: any) { ElMessage.error(e.message || '加载失败') } finally { loading.value = false }
}
async function respond(row: any, accept: boolean) {
  busyId.value = row.id
  try {
    const res: any = await respondReplacementOffer(row.id, accept)
    const updated = res.list?.[0]
    if (updated?.status === 'INVALIDATED') ElMessage.warning(updated.followUpNote || '原挂号状态已变化，替诊告知已失效，不占号源')
    else ElMessage.success(accept ? '已接受替诊；按原挂号价格安排，不记爽约、不扣信誉' : '已拒绝替诊；将转工作人员人工跟进，不记爽约')
    await load()
  } catch (e: any) { ElMessage.error(e.message || '操作失败') } finally { busyId.value = null }
}
onMounted(async () => { await loadP1bPolicy(); await load() })
</script>

<template>
  <section class="page-card">
    <div style="display:flex;align-items:center;flex-wrap:wrap;gap:10px"><h1 class="page-title" style="margin-right:auto">替诊安排（P1-B教学候选）</h1><RuleInfoButton kind="replacement" label="替诊规则" test-id="rule-replacement-public" /></div>
    <p class="hint">因非患者原因原预约医生无法接诊时，可在这里查看更高等级医生的替诊安排。接受后按原挂号价格、原挂号单就诊，不记爽约；拒绝后工作人员会人工跟进并留痕。所有通知均为站内模拟短信。</p>
    <div class="toolbar"><el-button @click="load">刷新</el-button></div>
    <div v-if="!loading && rows.length === 0" class="hint">暂无替诊安排。</div>
    <div v-for="row in rows" :key="row.id" class="rule-box" style="margin-top:12px" :data-offer-status="row.status">
      <div style="display:flex;gap:10px;align-items:center;flex-wrap:wrap">
        <strong>{{ row.offerNo }}</strong><el-tag :type="row.status === 'PENDING_PATIENT' ? 'warning' : row.status === 'ACCEPTED' ? 'success' : row.status === 'REJECTED' ? 'danger' : 'info'">{{ replacementStatusLabel(row.status, isEn) }}</el-tag>
        <span>患者：{{ row.patientName }}</span><span>原挂号：{{ row.registrationNo }}（{{ row.originalDoctorName }} · {{ doctorLevelLabel(row.originalDoctorLevel, isEn) }}）</span>
      </div>
      <p>原因：{{ row.reason }}</p>
      <p>替诊：<strong>{{ row.proposedDoctorName }} · {{ doctorLevelLabel(row.proposedDoctorLevel, isEn) }} · {{ row.proposedDepartmentName }}</strong>，{{ row.proposedWorkDate }} {{ row.proposedPeriod === 'AM' ? '上午' : '下午' }}；<strong>仍按原挂号价格 ¥{{ Number(row.originalFee).toFixed(2) }}</strong>。非患者原因，不记爽约、不扣信誉。</p>
      <div v-if="row.status === 'PENDING_PATIENT'">
        <el-button type="primary" :loading="busyId === row.id" @click="respond(row, true)">接受替诊</el-button>
        <el-button type="danger" plain :loading="busyId === row.id" @click="respond(row, false)">拒绝并转人工</el-button>
      </div>
      <p v-else-if="row.status === 'REJECTED'">已拒绝，等待工作人员人工跟进（未记爽约）。</p>
      <p v-else-if="row.status === 'MANUAL_CLOSED'">已拒绝，工作人员跟进记录：{{ row.followUpNote }}</p>
      <p v-else-if="row.status === 'INVALIDATED'">原挂号状态已变化或原预约日期已过，替诊告知已自动失效，不占号源。{{ row.followUpNote }}</p>
      <p v-else>已接受替诊，原挂号单已改为替诊医生排班，原费用不变。</p>
    </div>
  </section>
</template>
