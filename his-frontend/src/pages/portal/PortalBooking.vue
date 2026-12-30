<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useI18n } from 'vue-i18n'
import { ElMessage } from 'element-plus'
import { getPublicDepartments, getPublicSchedules } from '../../api/schedule'
import { listRealHospitals, type RealHospital } from '../../api/realHospital'
import { createPublicRegistration } from '../../api/registration'
import { checkMyDuplicate, getMyCredits } from '../../api/p1b'
import { listMyPatients } from '../../api/patient'
import { useAuthStore } from '../../stores/auth'
import CancelDeadlineNotice from '../../components/CancelDeadlineNotice.vue'
import RegistrationExplorer from '../../components/RegistrationExplorer.vue'
import RuleInfoButton from '../../components/RuleInfoButton.vue'
import { loadP1bPolicy } from '../../utils/p1bRules'
import { setSelectedBookingHospitalId } from '../../utils/bookingHospital'
import { localizedHospitalAddress, localizedHospitalName } from '../../utils/hospital'

const { t, locale } = useI18n()
const route = useRoute()
const router = useRouter()
const auth = useAuthStore()

// 预约挂号页：路由 /booking/:hospitalId；只加载所选龙泉驿区真实医院公开科室对应的教学模拟号源。
const hospital = ref<RealHospital | null>(null)
const hospitalError = ref('')
const departments = ref<any[]>([])
const schedules = ref<any[]>([])
// 初始即视为加载中：在所选医院的科室与排班都返回前不渲染“无号/暂不可约”，避免冷启动误判。
const loading = ref(true)
const preferredRealDepartmentId = ref<number | null>(null)

const hospitalId = computed<number | null>(() => {
  const n = Number(route.params.hospitalId)
  return Number.isFinite(n) && n > 0 ? Math.trunc(n) : null
})
const hospitalName = computed(() => hospital.value ? localizedHospitalName(hospital.value, locale.value) : '')
function gradeLabel(h: RealHospital): string {
  return locale.value === 'en-US' ? (h.gradeLabelEn || h.gradeLabelZh) : h.gradeLabelZh
}
function readQueryRealDepartment(): number | null {
  const n = Number(route.query.realDepartment)
  return Number.isFinite(n) && n > 0 ? Math.trunc(n) : null
}

const bookDialogVisible = ref(false)
const booking = ref(false)
const currentSchedule = ref<any>(null)
const myPatients = ref<any[]>([])
const selectedPatientId = ref<number | undefined>(undefined)
const bookedResult = ref<any>(null)
const duplicateVisible = ref(false)
const duplicateWarnings = ref<any[]>([])
const credits = ref<any[]>([])

let requestSeq = 0
async function loadHospitalAndBooking() {
  const seq = ++requestSeq
  hospitalError.value = ''
  hospital.value = null
  departments.value = []
  schedules.value = []
  preferredRealDepartmentId.value = readQueryRealDepartment()
  const id = hospitalId.value
  if (id == null) {
    hospitalError.value = t('portal.booking.notFound')
    loading.value = false
    return
  }
  loading.value = true
  try {
    const res: any = await listRealHospitals()
    if (seq !== requestSeq) return
    const found = (res.list || []).find((h: RealHospital) => h.id === id) || null
    if (!found) {
      hospitalError.value = t('portal.booking.notFound')
      return
    }
    hospital.value = found
    setSelectedBookingHospitalId(found.id)
    const [d, s]: any = await Promise.all([
      getPublicDepartments({ realHospitalId: id }),
      getPublicSchedules({ realHospitalId: id }),
    ])
    if (seq !== requestSeq) return
    departments.value = d.list || []
    schedules.value = s.list || []
  } catch (e: any) {
    if (seq === requestSeq) hospitalError.value = e.message || t('portal.booking.loadFailed')
  } finally {
    if (seq === requestSeq) loading.value = false
  }
}

async function loadSchedules() {
  const id = hospitalId.value
  if (id == null) { schedules.value = []; return }
  loading.value = true
  try {
    const res: any = await getPublicSchedules({ realHospitalId: id })
    if (id === hospitalId.value) schedules.value = res.list || []
  } catch (e: any) {
    ElMessage.error(e.message || t('common.failed'))
  } finally {
    if (id === hospitalId.value) loading.value = false
  }
}

async function openBook(schedule: any) {
  if (!auth.isPublic) {
    ElMessage.warning(t('portal.home.loginToBook'))
    // 登录后回到当前预约挂号页（含已选医院与预选科室参数）
    router.push({ path: '/login', query: { redirect: route.fullPath } })
    return
  }
  if (schedule.remainingSlots <= 0) return
  currentSchedule.value = schedule
  bookedResult.value = null
  selectedPatientId.value = undefined
  bookDialogVisible.value = true
  try {
    const res: any = await listMyPatients()
    myPatients.value = res.list || []
    if (myPatients.value.length === 1) {
      selectedPatientId.value = myPatients.value[0].id
    }
  } catch (e: any) {
    ElMessage.error(e.message || t('common.failed'))
  }
}

async function confirmBook() {
  if (!selectedPatientId.value) {
    ElMessage.warning(t('portal.home.selectPatient'))
    return
  }
  booking.value = true
  try {
    const duplicate: any = await checkMyDuplicate(selectedPatientId.value, currentSchedule.value.id)
    const check = duplicate.list?.[0]
    if (check?.requiresConfirmation) {
      duplicateWarnings.value = check.warnings || []
      duplicateVisible.value = true
      return
    }
    await submitBook(false)
  } catch (e: any) {
    ElMessage.error(e.message || t('common.failed'))
  } finally {
    booking.value = false
  }
}

async function submitBook(confirmDuplicate: boolean) {
  const res: any = await createPublicRegistration({
    patientId: selectedPatientId.value,
    scheduleId: currentSchedule.value.id,
    language: auth.publicAccount?.preference?.language || 'zh-CN',
    confirmDuplicate
  })
  bookedResult.value = res.list[0]
  ElMessage.success(res.msg || t('portal.home.bookSuccess'))
  await loadSchedules()
  duplicateVisible.value = false
}

async function confirmDuplicateBooking() {
  booking.value = true
  try { await submitBook(true) } catch (e: any) { ElMessage.error(e.message || t('common.failed')) } finally { booking.value = false }
}

function goMyRegistrations() {
  bookDialogVisible.value = false
  router.push('/my-registrations')
}

watch(() => route.params.hospitalId, () => {
  void loadHospitalAndBooking()
})
watch(() => route.query.realDepartment, (val) => {
  const n = Number(val)
  preferredRealDepartmentId.value = Number.isFinite(n) && n > 0 ? Math.trunc(n) : null
})

onMounted(async () => {
  // 独立数据并行请求：政策/信誉与医院/科室/排班互不阻塞，显著降低冷启动窗口。
  const supporting = (async () => {
    await loadP1bPolicy()
    if (auth.isPublic) {
      try { const c: any = await getMyCredits(); credits.value = c.list || [] } catch { /* 信誉摘要不阻塞挂号 */ }
    }
  })()
  await Promise.all([loadHospitalAndBooking(), supporting])
})
</script>

<template>
  <section class="booking-page" data-testid="booking-page">
    <div class="booking-top">
      <button type="button" class="back-link" data-testid="booking-back-home" @click="router.push('/')">
        ← {{ t('portal.booking.back') }}
      </button>
      <router-link v-if="hospital" class="detail-link" :to="`/real-hospitals/${hospital.id}`" data-testid="booking-hospital-detail-link">
        {{ t('portal.booking.hospitalInfo') }} →
      </router-link>
    </div>

    <div v-if="loading && !hospital" class="state-card" v-loading="true" data-testid="booking-loading">
      <p>{{ t('portal.booking.loading') }}</p>
    </div>

    <div v-else-if="!hospital" class="state-card" data-testid="booking-not-found">
      <h1>{{ t('portal.booking.notFound') }}</h1>
      <p>{{ hospitalError }}</p>
      <div class="state-actions">
        <el-button type="primary" @click="router.push('/')">{{ t('portal.booking.back') }}</el-button>
        <el-button @click="loadHospitalAndBooking">{{ t('portal.hospital.retry') }}</el-button>
      </div>
    </div>

    <template v-else>
      <header class="booking-hero">
        <div class="hero-main">
          <span class="eyebrow">{{ t('portal.booking.eyebrow') }}</span>
          <h1 data-testid="booking-hospital-name">
            {{ localizedHospitalName(hospital, locale) }}
            <em class="grade-tag" :class="`grade-${hospital.gradeCode}`">{{ gradeLabel(hospital) }}</em>
          </h1>
          <p class="hero-address">{{ localizedHospitalAddress(hospital, locale) }} · {{ hospital.phone }}</p>
          <p class="hero-boundary" data-testid="booking-simulation-notice">
            {{ t('portal.booking.simulationNotice', { hospital: localizedHospitalName(hospital, locale) }) }}
          </p>
        </div>
        <div class="hero-actions">
          <el-button round class="hero-btn" data-testid="booking-switch-hospital" @click="router.push('/')">
            {{ t('portal.booking.switchHospital') }}
          </el-button>
          <el-button round class="hero-btn" data-testid="booking-hospital-info" @click="router.push(`/real-hospitals/${hospital.id}`)">
            {{ t('portal.booking.hospitalInfo') }}
          </el-button>
        </div>
      </header>

      <section class="p1b-home-rules" :aria-label="t('portal.credit.title')">
        <div v-if="auth.isPublic" class="home-credit-bar" data-testid="home-credit-summary">
          <strong>{{ t('portal.credit.title') }}</strong>
          <span v-for="c in credits" :key="c.patientId" :class="['credit-pill', { restricted: c.restricted }]">{{ c.patientName }} <b>{{ c.score }}</b>/100{{ c.restricted ? ` · ${t('portal.credit.restrictedShort')}` : ` · ${t('portal.credit.normalShort')}` }}</span>
          <span class="credit-explain">{{ t('portal.credit.noteShort') }}</span>
          <RuleInfoButton kind="credit" :label="t('portal.credit.ruleLabelShort')" test-id="rule-credit-home" />
          <router-link to="/account" class="credit-link">{{ t('portal.credit.link') }}</router-link>
        </div>
        <div class="rule-buttons">
          <span>{{ t('portal.booking.rules.title') }}</span>
          <RuleInfoButton kind="duplicate" :label="t('portal.booking.rules.duplicate')" test-id="rule-duplicate-home" />
          <RuleInfoButton kind="attendance" :label="t('portal.booking.rules.attendance')" test-id="rule-attendance-home" />
          <RuleInfoButton kind="credit" :label="t('portal.booking.rules.credit')" test-id="rule-credit-public-home" />
          <RuleInfoButton kind="replacement" :label="t('portal.booking.rules.replacement')" test-id="rule-replacement-home" />
        </div>
      </section>

      <RegistrationExplorer
        :key="hospitalId ?? 'none'"
        :hospital-id="hospitalId"
        :hospital-name="hospitalName"
        :departments="departments"
        :schedules="schedules"
        :loading="loading"
        :preferred-real-department-id="preferredRealDepartmentId"
        @book="openBook"
        @refresh="loadSchedules"
      />
    </template>

    <el-dialog v-model="bookDialogVisible" :title="bookedResult ? t('portal.home.bookSuccess') : t('portal.home.bookTitle')" width="560px">
      <template v-if="!bookedResult">
        <div class="book-info">
          <div><strong>{{ t('portal.booking.hospitalLabel') }}：</strong>{{ locale === 'en-US' ? (currentSchedule?.realHospitalNameEn || currentSchedule?.realHospitalNameZh || hospitalName) : (currentSchedule?.realHospitalNameZh || hospitalName) }} <span class="sim-tag">{{ t('portal.booking.simulatedOnly') }}</span></div>
          <div><strong>{{ locale === 'en-US' ? (currentSchedule?.departmentNameEn || currentSchedule?.departmentNameZh) : currentSchedule?.departmentNameZh }}</strong> · {{ locale === 'en-US' ? (currentSchedule?.doctorNameEn || currentSchedule?.doctorNameZh) : currentSchedule?.doctorNameZh }}</div>
          <div>{{ currentSchedule?.workDate }} {{ t(`period.${currentSchedule?.period}`) }}</div>
          <div>{{ t('portal.home.fee') }}：
            <span class="amount">{{ Number(currentSchedule?.registrationFee) > 0 ? `¥${Number(currentSchedule?.registrationFee).toFixed(2)}` : t('portal.home.free') }}</span>
          </div>
        </div>
        <div class="rule-box">{{ t('portal.home.bookNotice') }}</div>
        <div v-if="myPatients.length === 0" class="hint">
          {{ t('portal.home.noPatients') }}
          <el-button link type="primary" @click="router.push('/patients')">{{ t('portal.nav.patients') }}</el-button>
        </div>
        <el-form v-else label-position="top">
          <el-form-item :label="t('portal.home.selectPatient')">
            <el-select v-model="selectedPatientId" style="width: 100%">
              <el-option v-for="p in myPatients" :key="p.id" :label="`${p.name}（${p.documentType} ${p.documentNoMasked}）`" :value="p.id" />
            </el-select>
          </el-form-item>
        </el-form>
      </template>
      <template v-else>
        <div class="success-box">
          <div><strong>{{ t('portal.home.bookSuccess') }}</strong></div>
          <div v-if="bookedResult.realHospitalNameZh">{{ t('portal.booking.hospitalLabel') }}：{{ locale === 'en-US' ? (bookedResult.realHospitalNameEn || bookedResult.realHospitalNameZh) : bookedResult.realHospitalNameZh }} <span class="sim-tag">{{ t('portal.booking.simulatedOnly') }}</span></div>
          <div>{{ t('portal.reg.registrationNo') }}：{{ bookedResult.registrationNo }}</div>
          <div>{{ t('portal.reg.queueNo') }}：{{ bookedResult.queueNo }}</div>
          <div>{{ t('portal.reg.status') }}：{{ t(`enum.registrationStatus.${bookedResult.status}`) }}</div>
          <div>{{ t('portal.reg.visitTime') }}：{{ bookedResult.workDate }} {{ t(`period.${bookedResult.period}`) }}</div>
        </div>
        <CancelDeadlineNotice :registration="bookedResult" />
        <div class="rule-box">{{ t('portal.home.bookNotice') }}</div>
      </template>
      <template #footer>
        <template v-if="!bookedResult">
          <el-button @click="bookDialogVisible = false">{{ t('common.cancel') }}</el-button>
          <el-button type="primary" :loading="booking" :disabled="myPatients.length === 0" @click="confirmBook">
            {{ t('portal.home.bookConfirm') }}
          </el-button>
        </template>
        <template v-else>
          <el-button @click="bookDialogVisible = false">{{ t('portal.home.continueBook') }}</el-button>
          <el-button type="primary" @click="goMyRegistrations">{{ t('portal.home.goMyRegistrations') }}</el-button>
        </template>
      </template>
    </el-dialog>
    <el-dialog v-model="duplicateVisible" :title="t('portal.booking.duplicate.title')" width="620px" data-testid="duplicate-warning-dialog">
      <div class="rule-box">{{ t('portal.booking.duplicate.notice') }}</div>
      <el-table :data="duplicateWarnings" size="small" data-testid="duplicate-warning-table">
        <el-table-column prop="registrationNo" :label="t('portal.booking.duplicate.registrationNo')" min-width="140" />
        <el-table-column prop="patientName" :label="t('portal.booking.duplicate.patient')" min-width="85" />
        <el-table-column prop="departmentNameZh" :label="t('portal.booking.duplicate.department')" min-width="100" />
        <el-table-column prop="doctorNameZh" :label="t('portal.booking.duplicate.doctor')" min-width="80" />
        <el-table-column :label="t('portal.booking.duplicate.datePeriod')" min-width="120"><template #default="{ row }">{{ row.workDate }} {{ t(`period.${row.period}`) }}</template></el-table-column>
        <el-table-column prop="status" :label="t('portal.booking.duplicate.status')" min-width="125"><template #default="{ row }">{{ t(`enum.registrationStatus.${row.status}`) }}</template></el-table-column>
      </el-table>
      <template #footer>
        <el-button @click="duplicateVisible = false">{{ t('portal.booking.duplicate.back') }}</el-button>
        <el-button type="warning" :loading="booking" data-testid="duplicate-confirm-continue" @click="confirmDuplicateBooking">{{ t('portal.booking.duplicate.continue') }}</el-button>
      </template>
    </el-dialog>
  </section>
</template>

<style scoped>
.booking-page { display: flex; flex-direction: column; gap: 14px; }
.booking-top { display: flex; align-items: center; justify-content: space-between; gap: 10px; flex-wrap: wrap; }
.back-link {
  border: 1px solid var(--color-border); background: var(--color-surface); color: var(--color-text-2);
  border-radius: 10px; padding: 7px 12px; font-family: inherit; font-size: 0.82em; font-weight: 700; cursor: pointer;
}
.back-link:hover { color: var(--color-brand-ink); border-color: var(--color-brand-2); }
.detail-link { color: var(--color-brand-ink); font-size: 0.82em; font-weight: 800; text-decoration: none; }
.detail-link:hover { text-decoration: underline; }
.state-card {
  min-height: 220px; display: flex; flex-direction: column; align-items: center; justify-content: center; gap: 10px;
  padding: 28px; text-align: center; border-radius: 22px; border: 1px solid var(--color-border); background: var(--color-surface); color: var(--color-text-2);
}
.state-card h1 { margin: 0; font-size: 1.15em; color: var(--color-text); }
.state-actions { display: flex; gap: 8px; flex-wrap: wrap; justify-content: center; }
.booking-hero {
  display: flex; align-items: flex-start; justify-content: space-between; gap: 18px; flex-wrap: wrap;
  padding: 22px 26px; border-radius: 24px; color: #fff;
  background:
    radial-gradient(circle at 90% 16%, rgba(253, 230, 138, 0.22), transparent 34%),
    linear-gradient(128deg, #083f4d 0%, #0a6268 58%, #0e857f 100%);
  box-shadow: 0 16px 36px rgba(7, 75, 80, 0.16);
}
.hero-main { flex: 1 1 520px; min-width: 0; }
.eyebrow { display: inline-block; font-size: 0.74em; font-weight: 800; letter-spacing: 0.1em; color: #ffe9b0; margin-bottom: 6px; }
.booking-hero h1 { margin: 0 0 8px; font-size: clamp(1.35em, 2.5vw, 1.9em); line-height: 1.35; display: flex; align-items: center; flex-wrap: wrap; gap: 8px; }
.grade-tag { display: inline-flex; align-items: center; padding: 2px 9px; border-radius: 999px; font-size: 0.5em; font-weight: 800; background: #ffe9b0; color: #6b4300; white-space: nowrap; }
.hero-address { margin: 0 0 8px; color: #d8f3ee; font-size: 0.88em; line-height: 1.6; }
.hero-boundary { margin: 0; max-width: 56em; color: #ffe9b0; font-size: 0.82em; line-height: 1.65; }
.hero-actions { flex: 0 0 auto; display: flex; flex-wrap: wrap; gap: 8px; align-items: center; }
.hero-actions :deep(.el-button) {
  --el-button-bg-color: rgba(255, 255, 255, 0.12); --el-button-border-color: rgba(255, 255, 255, 0.45); --el-button-text-color: #fff;
  --el-button-hover-bg-color: rgba(255, 255, 255, 0.22); --el-button-hover-border-color: rgba(255, 255, 255, 0.7); --el-button-hover-text-color: #fff;
  font-weight: 800;
}
.p1b-home-rules { display: flex; flex-direction: column; gap: 8px; }
.rule-buttons { display: flex; align-items: center; flex-wrap: wrap; gap: 8px; color: var(--color-text-2); font-size: .88em; }
.home-credit-bar { display: flex; align-items: center; flex-wrap: wrap; gap: 8px; padding: 10px 14px; border: 1px solid var(--color-border); border-radius: 12px; background: var(--color-surface); color: var(--color-text); }
.credit-pill { padding: 3px 9px; border-radius: 7px; background: var(--color-success-soft, #e7f6ef); color: var(--color-success, #087f5b); font-size: .88em; }
.credit-pill.restricted { background: var(--color-warning-soft); color: var(--color-warn); font-weight: 700; }
.credit-explain { color: var(--color-text-2); font-size: .82em; }
.credit-link { margin-left: auto; color: var(--color-brand-ink); font-size: .84em; font-weight: 700; text-decoration: none; }
.book-info { display: flex; flex-direction: column; gap: 6px; margin-bottom: 10px; }
.sim-tag { display: inline-block; padding: 1px 7px; border-radius: 999px; background: rgba(217, 119, 6, 0.14); color: #92400e; font-size: 0.74em; font-weight: 700; }
@media (max-width: 760px) {
  .booking-hero { padding: 18px 16px; border-radius: 20px; }
  .hero-actions { width: 100%; }
}
</style>
