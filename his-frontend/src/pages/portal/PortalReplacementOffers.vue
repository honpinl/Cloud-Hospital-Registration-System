<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { useI18n } from 'vue-i18n'
import { listMyReplacementOffers, respondReplacementOffer } from '../../api/p1b'
import RuleInfoButton from '../../components/RuleInfoButton.vue'
import { loadP1bPolicy } from '../../utils/p1bRules'
import { doctorLevelLabel, replacementStatusLabel } from '../../utils/p1bLabels'

const { t, locale } = useI18n()
const isEn = computed(() => locale.value === 'en-US')
const rows = ref<any[]>([])
const loading = ref(false)
const busyId = ref<number | null>(null)

async function load() {
  loading.value = true
  try { const res: any = await listMyReplacementOffers(); rows.value = res.list || [] }
  catch (e: any) { ElMessage.error(e.message || t('portal.replacement.loadFailed')) } finally { loading.value = false }
}
async function respond(row: any, accept: boolean) {
  busyId.value = row.id
  try {
    const res: any = await respondReplacementOffer(row.id, accept)
    const updated = res.list?.[0]
    if (updated?.status === 'INVALIDATED') ElMessage.warning(updated.followUpNote || t('portal.replacement.invalidatedFallback'))
    else ElMessage.success(accept ? t('portal.replacement.acceptSuccess') : t('portal.replacement.rejectSuccess'))
    await load()
  } catch (e: any) { ElMessage.error(e.message || t('portal.replacement.actionFailed')) } finally { busyId.value = null }
}
onMounted(async () => { await loadP1bPolicy(); await load() })
</script>

<template>
  <section class="page-card">
    <div style="display:flex;align-items:center;flex-wrap:wrap;gap:10px">
      <h1 class="page-title" style="margin-right:auto">{{ t('portal.replacement.title') }}</h1>
      <RuleInfoButton kind="replacement" :label="t('portal.replacement.ruleLabel')" test-id="rule-replacement-public" />
    </div>
    <p class="hint">{{ t('portal.replacement.intro') }}</p>
    <div class="toolbar"><el-button @click="load">{{ t('portal.replacement.refresh') }}</el-button></div>
    <div v-if="!loading && rows.length === 0" class="hint">{{ t('portal.replacement.empty') }}</div>
    <div v-for="row in rows" :key="row.id" class="rule-box" style="margin-top:12px" :data-offer-status="row.status">
      <div style="display:flex;gap:10px;align-items:center;flex-wrap:wrap">
        <strong>{{ row.offerNo }}</strong><el-tag :type="row.status === 'PENDING_PATIENT' ? 'warning' : row.status === 'ACCEPTED' ? 'success' : row.status === 'REJECTED' ? 'danger' : 'info'">{{ replacementStatusLabel(row.status, isEn) }}</el-tag>
        <span>{{ t('portal.replacement.patient', { name: row.patientName }) }}</span>
        <span>{{ t('portal.replacement.original', { no: row.registrationNo, doctor: row.originalDoctorName, level: doctorLevelLabel(row.originalDoctorLevel, isEn) }) }}</span>
      </div>
      <p>{{ t('portal.replacement.reason', { reason: row.reason }) }}</p>
      <p>{{ t('portal.replacement.proposed', { doctor: row.proposedDoctorName, level: doctorLevelLabel(row.proposedDoctorLevel, isEn), department: row.proposedDepartmentName, date: row.proposedWorkDate, period: t(`period.${row.proposedPeriod}`), fee: Number(row.originalFee).toFixed(2) }) }}</p>
      <div v-if="row.status === 'PENDING_PATIENT'">
        <el-button type="primary" :loading="busyId === row.id" @click="respond(row, true)">{{ t('portal.replacement.accept') }}</el-button>
        <el-button type="danger" plain :loading="busyId === row.id" @click="respond(row, false)">{{ t('portal.replacement.reject') }}</el-button>
      </div>
      <p v-else-if="row.status === 'REJECTED'">{{ t('portal.replacement.rejected') }}</p>
      <p v-else-if="row.status === 'MANUAL_CLOSED'">{{ t('portal.replacement.manualClosed', { note: row.followUpNote }) }}</p>
      <p v-else-if="row.status === 'INVALIDATED'">{{ t('portal.replacement.invalidated', { note: row.followUpNote }) }}</p>
      <p v-else>{{ t('portal.replacement.accepted') }}</p>
    </div>
  </section>
</template>
