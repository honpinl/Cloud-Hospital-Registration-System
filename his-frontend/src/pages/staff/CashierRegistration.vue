<script setup lang="ts">
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { useI18n } from 'vue-i18n'
import { ElMessage, ElMessageBox } from 'element-plus'
import { getStaffSchedules } from '../../api/schedule'
import { searchStaffPatients } from '../../api/patient'
import MedicalCardDemoReader from '../../components/MedicalCardDemoReader.vue'
import { fuzzyFilter } from '../../utils/fuzzySearch'
import { checkStaffDuplicate, recordStaffAttendance } from '../../api/p1b'
import RuleInfoButton from '../../components/RuleInfoButton.vue'
import { loadP1bPolicy } from '../../utils/p1bRules'
import {
  arriveRegistration,
  cancelStaffRegistration,
  createStaffRegistration,
  listStaffRegistrations
} from '../../api/registration'

const { t } = useI18n()
const router = useRouter()

const activeTab = ref('window')
const patients = ref<any[]>([])
const schedules = ref<any[]>([])
const selectedPatientId = ref<number | undefined>(undefined)
const selectedScheduleId = ref<number | undefined>(undefined)
const registering = ref(false)

const resultVisible = ref(false)
const registerResult = ref<any>(null)

const filters = reactive({ status: '', channel: '', keyword: '' })
const registrations = ref<any[]>([])
const loadingList = ref(false)
const patientSearchQuery = ref('')
const scheduleSearchQuery = ref('')
const filteredPatients = computed(() => {
  const rows = fuzzyFilter(patients.value, patientSearchQuery.value, (p) => [patientLabel(p), p.name, p.documentNoMasked, p.patientNo, p.phone])
  const selected = patients.value.find((p) => p.id === selectedPatientId.value)
  return selected && !rows.includes(selected) ? [selected, ...rows] : rows
})
const filteredSchedules = computed(() => {
  const rows = fuzzyFilter(schedules.value, scheduleSearchQuery.value, (s) => [
    scheduleLabel(s), s.departmentNameZh, s.departmentNameEn, s.doctorNameZh, s.doctorNameEn, s.workDate, s.period === 'AM' ? '上午 AM' : '下午 PM',
  ])
  const selected = schedules.value.find((s) => s.id === selectedScheduleId.value)
  return selected && !rows.includes(selected) ? [selected, ...rows] : rows
})
const filteredRegistrations = computed(() => fuzzyFilter(registrations.value, filters.keyword, (row) => row))
const attendanceBusy = ref('')
const todayKey = (() => { const d = new Date(); return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}` })()

const arriveVisible = ref(false)
const arriveTarget = ref<any>(null)
const arriveMethod = ref('SIMULATED_CASH')
const arriving = ref(false)
const medicalToken = ref('')
const medicalReader = ref<InstanceType<typeof MedicalCardDemoReader> | null>(null)

const cancelVisible = ref(false)
const cancelTarget = ref<any>(null)
const cancelReason = ref('')
const cancelling = ref(false)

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

function patientLabel(p: any) {
  return `${p.name}（${p.patientNo} · ${p.documentNoMasked}）`
}

function scheduleLabel(s: any) {
  const fee = Number(s.registrationFee) > 0 ? `¥${Number(s.registrationFee).toFixed(2)}` : t('portal.home.free')
  const hospital = s.realHospitalNameZh ? `【${s.realHospitalNameZh}·教学模拟】` : ''
  return `${hospital}${s.workDate} ${t(`period.${s.period}`)} · ${s.departmentNameZh} · ${s.doctorNameZh} · ${t('portal.home.remaining')} ${s.remainingSlots} · ${fee}`
}

async function loadPatients() {
  try {
    const res: any = await searchStaffPatients({})
    patients.value = res.list || []
  } catch (e: any) {
    ElMessage.error(e.message || t('common.failed'))
  }
}

async function loadSchedules() {
  try {
    const res: any = await getStaffSchedules({})
    schedules.value = res.list || []
  } catch (e: any) {
    ElMessage.error(e.message || t('common.failed'))
  }
}

async function loadRegistrations() {
  loadingList.value = true
  try {
    const params: any = {}
    if (filters.status) params.status = filters.status
    if (filters.channel) params.channel = filters.channel
    const res: any = await listStaffRegistrations(params)
    registrations.value = res.list || []
  } catch (e: any) {
    ElMessage.error(e.message || t('common.failed'))
  } finally {
    loadingList.value = false
  }
}

function onPatientFilter(query: string) { patientSearchQuery.value = query }
function onPatientVisible(visible: boolean) { if (!visible) patientSearchQuery.value = '' }
function onScheduleFilter(query: string) { scheduleSearchQuery.value = query }
function onScheduleVisible(visible: boolean) { if (!visible) scheduleSearchQuery.value = '' }

function resetFilters() {
  filters.status = ''
  filters.channel = ''
  filters.keyword = ''
  loadRegistrations()
}

async function submitRegister() {
  if (!selectedPatientId.value) {
    ElMessage.warning(t('staff.registration.selectPatientRequired'))
    return
  }
  if (!selectedScheduleId.value) {
    ElMessage.warning(t('staff.registration.selectScheduleRequired'))
    return
  }
  registering.value = true
  try {
    const checkRes: any = await checkStaffDuplicate(Number(selectedPatientId.value), Number(selectedScheduleId.value))
    const check = checkRes.list?.[0]
    if (check?.requiresConfirmation) {
      const details = (check.warnings || []).map((w: any) => `${w.registrationNo} ${w.departmentNameZh}/${w.doctorNameZh} ${w.workDate} ${w.period} ${w.status}`).join('；')
      try {
        await ElMessageBox.confirm(`同一实际就诊人当天已有有效挂号：${details}。继续可能重复就诊/占用号源，并按教学规则影响爽约信誉；当前仅提示，确认后可继续。`, '同日重复挂号提示（P1-B教学候选）', {
          confirmButtonText: '已知晓，仍继续挂号', cancelButtonText: '返回修改', type: 'warning'
        })
      } catch { registering.value = false; return }
    }
    const res: any = await createStaffRegistration({
      patientId: selectedPatientId.value,
      scheduleId: selectedScheduleId.value,
      confirmDuplicate: Boolean(check?.requiresConfirmation)
    })
    registerResult.value = res.list[0]
    resultVisible.value = true
    ElMessage.success(res.msg || t('staff.registration.created'))
    selectedScheduleId.value = undefined
    await Promise.all([loadSchedules(), loadRegistrations()])
  } catch (e: any) {
    ElMessage.error(e.message || t('common.failed'))
  } finally {
    registering.value = false
  }
}

async function doAttendance(row: any, action: 'PICKUP' | 'CHECKIN') {
  attendanceBusy.value = `${row.id}-${action}`
  try {
    const res: any = await recordStaffAttendance(row.id, action)
    ElMessage.success(res.msg || (action === 'PICKUP' ? '取号已记录' : '签到已记录'))
    await loadRegistrations()
  } catch (e: any) { ElMessage.error(e.message || t('common.failed')) } finally { attendanceBusy.value = '' }
}

function goPay(row: any) {
  router.push({ path: '/staff/cashier/settlements', query: { registrationId: String(row.registrationId || row.id), autoOpen: '1' } })
}

function openArrive(row: any) {
  arriveTarget.value = row
  arriveMethod.value = 'SIMULATED_CASH'
  medicalReader.value?.reset()
  arriveVisible.value = true
}

watch(arriveMethod, (method) => {
  if (method !== 'MEDICAL_INSURANCE_CARD_DEMO') {
    medicalReader.value?.reset()
    medicalToken.value = ''
  }
})

async function confirmArrive() {
  if (Number(arriveTarget.value.registrationFee) > 0 && arriveMethod.value === 'MEDICAL_INSURANCE_CARD_DEMO' && !medicalToken.value) {
    ElMessage.warning(t('demo.medicalCard.mustRead'))
    return
  }
  arriving.value = true
  try {
    const payload = Number(arriveTarget.value.registrationFee) > 0 ? {
      paymentMethod: arriveMethod.value,
      demoMedicalCardToken: arriveMethod.value === 'MEDICAL_INSURANCE_CARD_DEMO' ? medicalToken.value : null
    } : {}
    const res: any = await arriveRegistration(arriveTarget.value.id, payload)
    ElMessage.success(res.msg || t('staff.registration.arriveSuccess'))
    arriveVisible.value = false
    medicalReader.value?.reset()
    await loadRegistrations()
  } catch (e: any) {
    ElMessage.error(e.message || t('common.failed'))
  } finally {
    arriving.value = false
  }
}

function openCancel(row: any) {
  cancelTarget.value = row
  cancelReason.value = ''
  cancelVisible.value = true
}

async function confirmCancel() {
  cancelling.value = true
  try {
    await cancelStaffRegistration(cancelTarget.value.id, { reason: cancelReason.value })
    ElMessage.success(t('staff.registration.cancelSuccess'))
    cancelVisible.value = false
    await Promise.all([loadRegistrations(), loadSchedules()])
  } catch (e: any) {
    ElMessage.error(e.message || t('common.failed'))
  } finally {
    cancelling.value = false
  }
}

onMounted(async () => {
  await loadP1bPolicy()
  await Promise.all([loadPatients(), loadSchedules(), loadRegistrations()])
})
</script>

<template>
  <section class="page-card">
    <h1 class="page-title">{{ t('staff.registration.title') }}</h1>
    <div class="rule-buttons" style="display:flex;align-items:center;flex-wrap:wrap;gap:8px;margin:6px 0 10px;color:var(--color-text-2);font-size:.88em">
      <span>操作规则（点击查看）</span>
      <RuleInfoButton kind="duplicate" label="同日重复挂号提示" test-id="rule-duplicate-cashier" />
      <RuleInfoButton kind="attendance" label="取号与签到" test-id="rule-attendance-cashier" />
      <RuleInfoButton kind="credit" label="爽约与信誉" test-id="rule-credit-cashier" />
      <RuleInfoButton kind="replacement" label="替诊规则" test-id="rule-replacement-cashier" />
    </div>
    <el-tabs v-model="activeTab">
      <el-tab-pane :label="t('staff.registration.windowTab')" name="window">
        <div class="rule-box">{{ t('staff.registration.feeHint') }}</div>
        <el-form label-position="top" class="register-form">
          <el-form-item :label="t('staff.registration.selectPatient')">
            <div class="inline-box">
              <el-select v-model="selectedPatientId" filterable :filter-method="onPatientFilter" @visible-change="onPatientVisible" data-testid="cashier-patient-select" :placeholder="t('staff.registration.searchPatientPlaceholder')" style="flex: 1">
                <el-option v-for="p in filteredPatients" :key="p.id" :label="patientLabel(p)" :value="p.id" />
              </el-select>
              <el-button @click="loadPatients">{{ t('common.refresh') }}</el-button>
              <el-button link type="primary" @click="router.push('/staff/cashier/patients')">{{ t('staff.menu.cashier.patients') }}</el-button>
            </div>
          </el-form-item>
          <el-form-item :label="t('staff.registration.selectSchedule')">
            <div class="inline-box">
              <el-select v-model="selectedScheduleId" filterable :filter-method="onScheduleFilter" @visible-change="onScheduleVisible" data-testid="cashier-schedule-select" :placeholder="t('staff.registration.searchSchedulePlaceholder')" style="flex: 1">
                <el-option v-for="s in filteredSchedules" :key="s.id" :label="scheduleLabel(s)" :value="s.id" :disabled="s.remainingSlots <= 0" />
              </el-select>
              <el-button @click="loadSchedules">{{ t('common.refresh') }}</el-button>
            </div>
          </el-form-item>
          <el-button type="primary" :loading="registering" @click="submitRegister">{{ t('staff.registration.submit') }}</el-button>
        </el-form>
      </el-tab-pane>

      <el-tab-pane :label="t('staff.registration.listTab')" name="list">
        <div class="toolbar">
          <el-select v-model="filters.status" :placeholder="t('common.status')" clearable style="width: 180px">
            <el-option v-for="s in ['RESERVED', 'WAIT_PAY', 'WAIT_CONSULTATION', 'IN_CONSULTATION', 'COMPLETED', 'CANCELLED']" :key="s" :label="t(`enum.registrationStatus.${s}`)" :value="s" />
          </el-select>
          <el-select v-model="filters.channel" :placeholder="t('portal.reg.channel')" clearable style="width: 150px">
            <el-option :label="t('enum.channel.WINDOW')" value="WINDOW" />
            <el-option :label="t('enum.channel.PUBLIC_SELF_SERVICE')" value="PUBLIC_SELF_SERVICE" />
          </el-select>
          <el-input v-model="filters.keyword" data-testid="cashier-registration-keyword" :placeholder="t('staff.registration.searchPlaceholder')" :title="t('search.fuzzyHint')" clearable style="width: 260px" @keyup.enter="loadRegistrations" />
          <el-button type="primary" @click="loadRegistrations">{{ t('common.query') }}</el-button>
          <el-button @click="resetFilters">{{ t('common.reset') }}</el-button>
        </div>

        <p class="search-hint">{{ t('search.fuzzyHint') }}<template v-if="filters.keyword.trim()"> · {{ t('search.matched', { count: filteredRegistrations.length }) }}</template></p>
        <el-table :data="filteredRegistrations" v-loading="loadingList" stripe>
          <el-table-column :label="t('portal.reg.registrationNo')" min-width="170">
            <template #default="{ row }">{{ row.registrationNo }}</template>
          </el-table-column>
          <el-table-column :label="t('common.patient')" min-width="100">
            <template #default="{ row }">{{ row.patientName }}</template>
          </el-table-column>
          <el-table-column :label="t('portal.reg.dept')" min-width="120">
            <template #default="{ row }">{{ row.departmentNameZh }}</template>
          </el-table-column>
          <el-table-column :label="t('portal.reg.doctor')" min-width="100">
            <template #default="{ row }">{{ row.doctorNameZh }}</template>
          </el-table-column>
          <el-table-column :label="t('portal.reg.visitTime')" min-width="150">
            <template #default="{ row }">{{ row.workDate }} {{ t(`period.${row.period}`) }}</template>
          </el-table-column>
          <el-table-column :label="t('portal.reg.queueNo')" width="90" prop="queueNo" />
          <el-table-column :label="t('portal.reg.channel')" width="100">
            <template #default="{ row }">{{ t(`enum.channel.${row.channel}`) }}</template>
          </el-table-column>
          <el-table-column :label="t('common.status')" width="160">
            <template #default="{ row }">
              <el-tag :type="statusType(row.status)" effect="plain">{{ t(`enum.registrationStatus.${row.status}`) }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column :label="t('portal.reg.fee')" width="100">
            <template #default="{ row }">
              <span class="amount">{{ Number(row.registrationFee) > 0 ? `¥${Number(row.registrationFee).toFixed(2)}` : t('portal.home.free') }}</span>
            </template>
          </el-table-column>
          <el-table-column :label="t('common.actions')" min-width="360">
            <template #default="{ row }">
              <div class="action-cell">
                <template v-if="row.status === 'WAIT_CONSULTATION'">
                  <el-tag v-if="row.pickupAt" type="success" size="small" effect="plain">已取号 {{ String(row.pickupAt).slice(11, 16) }}</el-tag>
                  <el-button v-else-if="row.workDate === todayKey" type="primary" plain size="small" :loading="attendanceBusy === `${row.id}-PICKUP`" data-testid="staff-attendance-pickup" @click="doAttendance(row, 'PICKUP')">取号</el-button>
                  <el-tag v-if="row.checkinAt" type="success" size="small" effect="plain">已签到 {{ String(row.checkinAt).slice(11, 16) }}</el-tag>
                  <el-button v-else-if="row.workDate === todayKey" type="success" plain size="small" :loading="attendanceBusy === `${row.id}-CHECKIN`" data-testid="staff-attendance-checkin" @click="doAttendance(row, 'CHECKIN')">签到</el-button>
                  <el-tag v-if="row.noShow" type="danger" size="small">已认定爽约</el-tag>
                  <el-tag v-if="row.hasReplacementOffer" type="warning" size="small">替诊告知中</el-tag>
                </template>
                <el-button v-if="row.status === 'RESERVED'" type="primary" size="small" @click="openArrive(row)">
                  {{ t('staff.registration.arrive') }}
                </el-button>
                <el-button v-if="row.status === 'WAIT_PAY' && row.settlementId" type="warning" size="small" @click="goPay({ registrationId: row.id })">
                  {{ t('staff.registration.goPay') }}
                </el-button>
                <el-button v-if="row.canCancel" type="danger" plain size="small" @click="openCancel(row)">
                  {{ t('staff.registration.cancel') }}
                </el-button>
              </div>
            </template>
          </el-table-column>
        </el-table>
      </el-tab-pane>
    </el-tabs>
  </section>

  <el-dialog v-model="resultVisible" :title="t('staff.registration.created')" width="540px">
    <template v-if="registerResult">
      <div class="success-box">
        <div>{{ t('portal.reg.registrationNo') }}：{{ registerResult.registrationNo }}</div>
        <div>{{ t('portal.reg.queueNo') }}：{{ registerResult.queueNo }}</div>
        <div>{{ t('common.patient') }}：{{ registerResult.patientName }}</div>
        <div>{{ t('portal.reg.dept') }} / {{ t('portal.reg.doctor') }}：{{ registerResult.departmentNameZh }} · {{ registerResult.doctorNameZh }}</div>
        <div>{{ t('portal.reg.visitTime') }}：{{ registerResult.workDate }} {{ t(`period.${registerResult.period}`) }}</div>
        <div>{{ t('common.status') }}：{{ t(`enum.registrationStatus.${registerResult.status}`) }}</div>
        <div>{{ t('portal.reg.fee') }}：¥{{ Number(registerResult.registrationFee).toFixed(2) }}</div>
      </div>
      <div v-if="registerResult.status === 'WAIT_PAY'" class="rule-box">{{ t('staff.registration.feeHint') }}</div>
    </template>
    <template #footer>
      <el-button @click="resultVisible = false">{{ t('common.close') }}</el-button>
      <el-button v-if="registerResult?.status === 'WAIT_PAY' && registerResult?.settlementId" type="primary" @click="resultVisible = false; goPay({ registrationId: registerResult.id })">
        {{ t('staff.registration.goPay') }}
      </el-button>
    </template>
  </el-dialog>

  <el-dialog v-model="arriveVisible" :title="t('staff.registration.arriveTitle')" width="540px">
    <template v-if="arriveTarget">
      <div class="success-box">
        <div>{{ arriveTarget.registrationNo }} · {{ arriveTarget.patientName }}</div>
        <div>{{ arriveTarget.departmentNameZh }} · {{ arriveTarget.doctorNameZh }} · {{ arriveTarget.workDate }} {{ t(`period.${arriveTarget.period}`) }}</div>
        <div>{{ t('portal.reg.fee') }}：¥{{ Number(arriveTarget.registrationFee).toFixed(2) }}</div>
      </div>
      <div class="rule-box">{{ t('staff.registration.arriveHint') }}</div>
      <el-form v-if="Number(arriveTarget.registrationFee) > 0" label-position="top">
        <el-form-item :label="t('staff.settlement.payMethod')">
          <el-radio-group v-model="arriveMethod">
            <el-radio-button value="SIMULATED_CASH">{{ t('enum.paymentMethod.SIMULATED_CASH') }}</el-radio-button>
            <el-radio-button value="SIMULATED_ONLINE">{{ t('enum.paymentMethod.SIMULATED_ONLINE') }}</el-radio-button>
            <el-radio-button value="MEDICAL_INSURANCE_CARD_DEMO">{{ t('enum.paymentMethod.MEDICAL_INSURANCE_CARD_DEMO') }}</el-radio-button>
          </el-radio-group>
        </el-form-item>
        <MedicalCardDemoReader
          v-if="arriveMethod === 'MEDICAL_INSURANCE_CARD_DEMO'"
          ref="medicalReader"
          v-model:token="medicalToken"
          :disabled="arriving"
        />
      </el-form>
    </template>
    <template #footer>
      <el-button @click="arriveVisible = false">{{ t('common.cancel') }}</el-button>
      <el-button type="primary" :loading="arriving" @click="confirmArrive">{{ t('staff.registration.arriveConfirm') }}</el-button>
    </template>
  </el-dialog>

  <el-dialog v-model="cancelVisible" :title="t('portal.reg.cancelTitle')" width="520px">
    <template v-if="cancelTarget">
      <div class="rule-box">
        <div>{{ cancelTarget.registrationNo }} · {{ cancelTarget.patientName }} · {{ cancelTarget.status }}</div>
        <div>{{ cancelTarget.workDate }} {{ t(`period.${cancelTarget.period}`) }}</div>
      </div>
      <div class="rule-box">{{ t('portal.reg.cancelRule') }}</div>
      <el-form label-position="top">
        <el-form-item :label="t('portal.reg.cancelReason')">
          <el-input v-model="cancelReason" type="textarea" :rows="2" />
        </el-form-item>
      </el-form>
    </template>
    <template #footer>
      <el-button @click="cancelVisible = false">{{ t('common.cancel') }}</el-button>
      <el-button type="danger" :loading="cancelling" @click="confirmCancel">{{ t('common.confirm') }}</el-button>
    </template>
  </el-dialog>
</template>

<style scoped>
.register-form { max-width: 760px; }
.inline-box { display: flex; gap: 8px; align-items: center; width: 100%; }
.action-cell { display: flex; flex-wrap: wrap; gap: 6px; }
</style>
