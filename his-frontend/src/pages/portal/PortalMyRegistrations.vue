<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { ElMessage } from 'element-plus'
import { cancelMyRegistration, listMyRegistrations } from '../../api/registration'
import CancelDeadlineNotice from '../../components/CancelDeadlineNotice.vue'
import { getMyVisitGuide } from '../../api/p1'
import { getMyCredits, recordMyAttendance } from '../../api/p1b'
import RuleInfoButton from '../../components/RuleInfoButton.vue'
import { loadP1bPolicy } from '../../utils/p1bRules'

const { t, locale } = useI18n()
const list = ref<any[]>([])
const loading = ref(false)
const statusFilter = ref('')
const showRule = ref(false)

const cancelVisible = ref(false)
const cancelTarget = ref<any>(null)
const cancelReason = ref('')
const cancelling = ref(false)
const guideVisible = ref(false)
const guideLoading = ref(false)
const guide = ref<any>(null)
const guideRegistrationNo = ref('')
const credits = ref<any[]>([])
const attendanceBusy = ref('')
const todayKey = (() => { const d = new Date(); return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}` })()

function localizedPair(zh: string | null, en: string | null): string {
  return (locale.value === 'en-US' ? en || zh : zh || en) || '-'
}

async function openGuide(row: any) {
  guideRegistrationNo.value = row.registrationNo
  guide.value = null
  guideVisible.value = true
  guideLoading.value = true
  try {
    const res: any = await getMyVisitGuide(row.id)
    guide.value = res.list[0]
  } catch (e: any) {
    ElMessage.error(e.message || t('common.failed'))
    guideVisible.value = false
  } finally {
    guideLoading.value = false
  }
}

function statusType(status: string) {
  switch (status) {
    case 'RESERVED': return 'info'
    case 'WAIT_PAY': return 'warning'
    case 'WAIT_CONSULTATION': return 'success'
    case 'IN_CONSULTATION': return 'primary'
    case 'COMPLETED': return 'success'
    case 'CANCELLED': return 'danger'
    default: return 'info'
  }
}

async function load() {
  loading.value = true
  try {
    const params: any = {}
    if (statusFilter.value) params.status = statusFilter.value
    const res: any = await listMyRegistrations(params)
    list.value = res.list || []
    try { const c: any = await getMyCredits(); credits.value = c.list || [] } catch { /* 信誉摘要不阻塞挂号列表 */ }
  } catch (e: any) {
    ElMessage.error(e.message || t('common.failed'))
  } finally {
    loading.value = false
  }
}

async function doAttendance(row: any, action: 'PICKUP' | 'CHECKIN') {
  attendanceBusy.value = `${row.id}-${action}`
  try {
    const res: any = await recordMyAttendance(row.id, action)
    ElMessage.success(res.msg || (action === 'PICKUP' ? '取号已记录' : '签到已记录'))
    await load()
  } catch (e: any) { ElMessage.error(e.message || t('common.failed')) } finally { attendanceBusy.value = '' }
}

function openCancel(row: any) {
  cancelTarget.value = row
  cancelReason.value = ''
  cancelVisible.value = true
}

async function confirmCancel() {
  cancelling.value = true
  try {
    const res: any = await cancelMyRegistration(cancelTarget.value.id, { reason: cancelReason.value })
    ElMessage.success(t('portal.reg.cancelSuccess'))
    cancelVisible.value = false
    await load()
  } catch (e: any) {
    ElMessage.error(e.message || t('common.failed'))
  } finally {
    cancelling.value = false
  }
}

onMounted(async () => { await loadP1bPolicy(); await load() })
</script>

<template>
  <section class="page-card">
    <h1 class="page-title">{{ t('portal.reg.title') }}</h1>
    <div class="toolbar">
      <el-select v-model="statusFilter" :placeholder="t('common.all')" clearable style="width: 200px" @change="load">
        <el-option v-for="s in ['RESERVED', 'WAIT_PAY', 'WAIT_CONSULTATION', 'IN_CONSULTATION', 'COMPLETED', 'CANCELLED']" :key="s" :label="t(`enum.registrationStatus.${s}`)" :value="s" />
      </el-select>
      <el-button @click="load">{{ t('common.refresh') }}</el-button>
      <el-button link type="primary" @click="showRule = !showRule">{{ t('portal.reg.showRule') }}</el-button>
    </div>
    <div v-if="showRule" class="rule-box">{{ t('portal.reg.cancelRule') }}</div>
    <div class="rule-buttons" style="display:flex;align-items:center;flex-wrap:wrap;gap:8px;margin:10px 0;color:var(--color-text-2);font-size:.88em">
      <span>相关规则（点击查看）</span>
      <RuleInfoButton kind="attendance" label="取号与签到" test-id="rule-attendance-registrations" />
      <RuleInfoButton kind="credit" label="爽约与信誉" test-id="rule-credit-registrations" />
      <RuleInfoButton kind="duplicate" label="重复挂号提示" test-id="rule-duplicate-registrations" />
      <RuleInfoButton kind="replacement" label="替诊规则" test-id="rule-replacement-registrations" />
    </div>
    <div v-if="credits.length" class="credit-summary" data-testid="my-credit-summary" style="display:flex;flex-wrap:wrap;gap:10px;margin:10px 0">
      <el-tag v-for="c in credits" :key="c.patientId" :type="c.restricted ? 'danger' : 'success'" effect="plain">
        {{ c.patientName }} · 信誉 {{ c.score }}/100{{ c.restricted ? ` · 线上预约受限至 ${c.restrictedUntil}` : '' }}（教学规则）
      </el-tag>
      <span v-if="credits.some((c:any) => c.restricted)" style="color:var(--color-warn);font-size:.85em">信誉低于限制阈值：仅限制公众线上预约，可到窗口办理；完成就诊可恢复。规则为教学待确认默认。</span>
    </div>

    <div v-if="!loading && list.length === 0" class="hint">{{ t('portal.reg.empty') }}</div>

    <el-table :data="list" v-loading="loading" stripe style="width: 100%">
      <el-table-column :label="t('portal.reg.registrationNo')" min-width="170">
        <template #default="{ row }">{{ row.registrationNo }}</template>
      </el-table-column>
      <el-table-column :label="t('portal.reg.hospital')" min-width="190">
        <template #default="{ row }">
          <template v-if="row.realHospitalNameZh">
            <div class="hospital-cell">{{ locale === 'en-US' ? (row.realHospitalNameEn || row.realHospitalNameZh) : row.realHospitalNameZh }}</div>
            <small class="sim-tag-small">{{ t('portal.reg.simulatedTag') }}</small>
          </template>
          <span v-else class="hint">{{ t('portal.reg.legacyNoHospital') }}</span>
        </template>
      </el-table-column>
      <el-table-column :label="t('portal.reg.dept')" min-width="130">
        <template #default="{ row }">{{ locale === 'en-US' ? row.departmentNameEn : row.departmentNameZh }}</template>
      </el-table-column>
      <el-table-column :label="t('portal.reg.doctor')" min-width="110">
        <template #default="{ row }">{{ locale === 'en-US' ? row.doctorNameEn : row.doctorNameZh }}</template>
      </el-table-column>
      <el-table-column :label="t('portal.reg.visitTime')" min-width="150">
        <template #default="{ row }">{{ row.workDate }} {{ t(`period.${row.period}`) }}</template>
      </el-table-column>
      <el-table-column :label="t('portal.reg.queueNo')" width="90">
        <template #default="{ row }">
          <span :style="row.queueVoided ? 'text-decoration: line-through; color: var(--color-text-secondary)' : ''">{{ row.queueNo }}</span>
        </template>
      </el-table-column>
      <el-table-column :label="t('common.status')" width="170">
        <template #default="{ row }">
          <el-tag :type="statusType(row.status)" effect="plain">{{ t(`enum.registrationStatus.${row.status}`) }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column :label="t('portal.reg.fee')" width="110">
        <template #default="{ row }">
          <span class="amount">{{ Number(row.registrationFee) > 0 ? `¥${Number(row.registrationFee).toFixed(2)}` : t('portal.home.free') }}</span>
        </template>
      </el-table-column>
      <el-table-column :label="t('guide.column')" min-width="130">
        <template #default="{ row }">
          <el-button link type="primary" @click="openGuide(row)">{{ t('guide.open') }}</el-button>
        </template>
      </el-table-column>
      <el-table-column label="到院取号 / 签到（P1-B）" min-width="235">
        <template #default="{ row }">
          <div v-if="row.status === 'WAIT_CONSULTATION'" class="attendance-cell">
            <el-tag v-if="row.pickupAt" type="success" size="small" effect="plain">已取号 {{ String(row.pickupAt).slice(11, 16) }}</el-tag>
            <el-button v-else-if="row.workDate === todayKey" size="small" :loading="attendanceBusy === `${row.id}-PICKUP`" data-testid="my-attendance-pickup" @click="doAttendance(row, 'PICKUP')">到院取号</el-button>
            <el-tag v-if="row.checkinAt" type="success" size="small" effect="plain">已签到 {{ String(row.checkinAt).slice(11, 16) }}</el-tag>
            <el-button v-else-if="row.workDate === todayKey" size="small" type="primary" plain :loading="attendanceBusy === `${row.id}-CHECKIN`" data-testid="my-attendance-checkin" @click="doAttendance(row, 'CHECKIN')">就诊签到</el-button>
            <small v-if="row.workDate !== todayKey">仅就诊当天可操作</small>
          </div>
          <span v-else class="hint">{{ row.noShow ? '已认定爽约' : '到院确认/缴费后可取号签到' }}</span>
        </template>
      </el-table-column>
      <el-table-column :label="t('portal.reg.cancel')" min-width="220">
        <template #default="{ row }">
          <div v-if="row.canCancel" class="cancel-cell">
            <CancelDeadlineNotice :registration="row" @expired="load" />
            <el-button type="danger" plain size="small" @click="openCancel(row)">{{ t('portal.reg.cancel') }}</el-button>
          </div>
          <div v-else-if="row.status === 'RESERVED' && Number(row.registrationFee) > 0" class="hint">
            {{ t('portal.reg.payAtWindow') }}
          </div>
          <span v-else class="hint">{{ t('portal.reg.cannotCancel') }}</span>
        </template>
      </el-table-column>
    </el-table>
  </section>

  <el-dialog v-model="cancelVisible" :title="t('portal.reg.cancelTitle')" width="520px">
    <div v-if="cancelTarget" class="rule-box">
      <div v-if="cancelTarget.realHospitalNameZh">{{ cancelTarget.realHospitalNameZh }}（{{ t('portal.reg.simulatedTag') }}）</div>
      <div>{{ cancelTarget.registrationNo }} · {{ cancelTarget.departmentNameZh }} · {{ cancelTarget.doctorNameZh }}</div>
      <div>{{ cancelTarget.workDate }} {{ t(`period.${cancelTarget.period}`) }}</div>
    </div>
    <div class="rule-box">{{ t('portal.reg.cancelRule') }}</div>
    <CancelDeadlineNotice v-if="cancelTarget" :registration="cancelTarget" @expired="load" />
    <el-form label-position="top">
      <el-form-item :label="t('portal.reg.cancelReason')">
        <el-input v-model="cancelReason" type="textarea" :rows="2" />
      </el-form-item>
    </el-form>
    <template #footer>
      <el-button @click="cancelVisible = false">{{ t('common.cancel') }}</el-button>
      <el-button type="danger" :loading="cancelling" @click="confirmCancel">{{ t('common.confirm') }}</el-button>
    </template>
  </el-dialog>

  <el-dialog v-model="guideVisible" :title="t('guide.title')" width="660px">
    <div v-loading="guideLoading" data-testid="visit-guide-dialog">
      <el-alert type="warning" :closable="false" show-icon :title="t('guide.demoNotice')" style="margin-bottom: 14px" />
      <template v-if="guide">
        <div class="rule-box">
          <div><strong>{{ guideRegistrationNo }}</strong> · {{ localizedPair(guide.departmentNameZh, guide.departmentNameEn) }}</div>
          <div>{{ localizedPair(guide.doctorNameZh, guide.doctorNameEn) }} · {{ guide.workDate }} {{ t(`period.${guide.period}`) }}</div>
        </div>
        <template v-if="guide.locationAvailable">
          <el-descriptions :column="2" border>
            <el-descriptions-item :label="t('guide.campus')">{{ localizedPair(guide.campusZh, guide.campusEn) }}</el-descriptions-item>
            <el-descriptions-item :label="t('guide.building')">{{ localizedPair(guide.buildingZh, guide.buildingEn) }}</el-descriptions-item>
            <el-descriptions-item :label="t('guide.floor')">{{ localizedPair(guide.floorZh, guide.floorEn) }}</el-descriptions-item>
            <el-descriptions-item :label="t('guide.area')">{{ localizedPair(guide.areaZh, guide.areaEn) }}</el-descriptions-item>
            <el-descriptions-item :label="t('guide.room')" :span="2"><strong>{{ localizedPair(guide.roomZh, guide.roomEn) }}</strong></el-descriptions-item>
          </el-descriptions>
          <h3 class="guide-steps-title">{{ t('guide.stepsTitle') }}</h3>
          <ol class="guide-steps">
            <li v-for="step in guide.steps" :key="step.order">{{ locale === 'en-US' ? step.en : step.zh }}</li>
          </ol>
        </template>
        <el-alert v-else type="info" :closable="false" show-icon :title="t(guide.fallbackMessageKey || 'guide.locationUnavailable')" />
        <p class="hint">{{ t('guide.boundary') }}</p>
      </template>
    </div>
  </el-dialog>
</template>

<style scoped>
.hospital-cell { line-height: 1.45; font-weight: 650; }
.sim-tag-small { display: inline-block; margin-top: 2px; color: #92400e; font-size: 0.78em; line-height: 1.4; }
.cancel-cell { display: flex; flex-direction: column; gap: 6px; align-items: flex-start; }
.guide-steps-title { margin: 16px 0 6px; font-size: var(--font-size-body); }
.guide-steps { margin: 0; padding-left: 1.4em; line-height: 1.8; }
</style>
