<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useI18n } from 'vue-i18n'
import { ElMessage } from 'element-plus'
import { getPublicDepartments, getPublicSchedules } from '../../api/schedule'
import { listRealHospitals, type RealHospital } from '../../api/realHospital'
import { createPublicRegistration } from '../../api/registration'
import { checkMyDuplicate } from '../../api/p1b'
import { getMyCredits } from '../../api/p1b'
import { listMyPatients } from '../../api/patient'
import { useAuthStore } from '../../stores/auth'
import CancelDeadlineNotice from '../../components/CancelDeadlineNotice.vue'
import RegistrationExplorer from '../../components/RegistrationExplorer.vue'
import RuleInfoButton from '../../components/RuleInfoButton.vue'
import { loadP1bPolicy } from '../../utils/p1bRules'
import { getSelectedBookingHospitalId, setSelectedBookingHospitalId } from '../../utils/bookingHospital'
import { localizedHospitalAddress, localizedHospitalName } from '../../utils/hospital'

const { t, locale } = useI18n()
const route = useRoute()
const router = useRouter()
const auth = useAuthStore()

// 预约挂号范围：龙泉驿区二乙及以上真实医院（6 家）；先选医院，再加载该医院公开科室对应的教学模拟号源。
const hospitals = ref<RealHospital[]>([])
const selectedHospitalId = ref<number | null>(null)
const preferredRealDepartmentId = ref<number | null>(null)
const selectedHospital = computed(() => hospitals.value.find((h) => h.id === selectedHospitalId.value) || null)
const selectedHospitalName = computed(() => selectedHospital.value ? localizedHospitalName(selectedHospital.value, locale.value) : '')

const departments = ref<any[]>([])
const schedules = ref<any[]>([])
// 初始即视为加载中：在所选医院的科室与排班都返回前不渲染“无号/暂不可约”，避免冷启动误判。
const loading = ref(true)

const bookDialogVisible = ref(false)
const booking = ref(false)
const currentSchedule = ref<any>(null)
const myPatients = ref<any[]>([])
const selectedPatientId = ref<number | undefined>(undefined)
const bookedResult = ref<any>(null)
const duplicateVisible = ref(false)
const duplicateWarnings = ref<any[]>([])
const credits = ref<any[]>([])

function gradeLabel(h: RealHospital): string {
  return locale.value === 'en-US' ? (h.gradeLabelEn || h.gradeLabelZh) : h.gradeLabelZh
}

let bookingRequestSeq = 0
async function loadHospitalBooking(hospitalId: number | null) {
  const seq = ++bookingRequestSeq
  departments.value = []
  schedules.value = []
  if (hospitalId == null) {
    loading.value = false
    return
  }
  loading.value = true
  try {
    const [d, s]: any = await Promise.all([
      getPublicDepartments({ realHospitalId: hospitalId }),
      getPublicSchedules({ realHospitalId: hospitalId }),
    ])
    if (seq !== bookingRequestSeq) return
    departments.value = d.list || []
    schedules.value = s.list || []
  } catch (e: any) {
    if (seq === bookingRequestSeq) ElMessage.error(e.message || t('common.failed'))
  } finally {
    if (seq === bookingRequestSeq) loading.value = false
  }
}

async function loadSchedules() {
  const hospitalId = selectedHospitalId.value
  if (hospitalId == null) { schedules.value = []; return }
  loading.value = true
  try {
    const res: any = await getPublicSchedules({ realHospitalId: hospitalId })
    if (hospitalId === selectedHospitalId.value) schedules.value = res.list || []
  } catch (e: any) {
    ElMessage.error(e.message || t('common.failed'))
  } finally {
    if (hospitalId === selectedHospitalId.value) loading.value = false
  }
}

async function selectHospital(id: number) {
  if (selectedHospitalId.value === id) return
  selectedHospitalId.value = id
  preferredRealDepartmentId.value = null
  setSelectedBookingHospitalId(id)
  router.replace({ path: '/', query: { hospital: String(id) } })
  await loadHospitalBooking(id)
}

function readQueryHospital(): number | null {
  const qh = Number(route.query.hospital)
  return Number.isFinite(qh) && qh > 0 ? qh : null
}
function readQueryRealDepartment(): number | null {
  const qd = Number(route.query.realDepartment)
  return Number.isFinite(qd) && qd > 0 ? qd : null
}

async function init() {
  try {
    const res: any = await listRealHospitals()
    hospitals.value = res.list || []
  } catch (e: any) {
    ElMessage.error(e.message || t('common.failed'))
  }
  const qh = readQueryHospital()
  preferredRealDepartmentId.value = readQueryRealDepartment()
  const fromQuery = qh != null && hospitals.value.some((h) => h.id === qh) ? qh : null
  const stored = getSelectedBookingHospitalId()
  const pick = fromQuery ?? hospitals.value.find((h) => h.id === stored)?.id ?? hospitals.value[0]?.id ?? null
  selectedHospitalId.value = pick
  if (pick != null) {
    setSelectedBookingHospitalId(pick)
    if (fromQuery == null) router.replace({ path: '/', query: { ...route.query, hospital: String(pick) } })
    await loadHospitalBooking(pick)
  } else {
    loading.value = false
  }
}

async function openBook(schedule: any) {
  if (!auth.isPublic) {
    ElMessage.warning(t('portal.home.loginToBook'))
    router.push({ path: '/login', query: { redirect: '/' } })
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

watch(() => route.query.hospital, async (val) => {
  const id = Number(val)
  if (!Number.isFinite(id) || id <= 0 || id === selectedHospitalId.value) return
  if (!hospitals.value.some((h) => h.id === id)) return
  selectedHospitalId.value = id
  setSelectedBookingHospitalId(id)
  preferredRealDepartmentId.value = readQueryRealDepartment()
  await loadHospitalBooking(id)
})
watch(() => route.query.realDepartment, (val) => {
  const id = Number(val)
  if (Number.isFinite(id) && id > 0) preferredRealDepartmentId.value = id
})

onMounted(async () => {
  // 独立数据并行请求：政策/信誉与医院/科室/排班互不阻塞，显著降低冷启动窗口。
  const supporting = (async () => {
    await loadP1bPolicy()
    if (auth.isPublic) {
      try { const c: any = await getMyCredits(); credits.value = c.list || [] } catch { /* 信誉摘要不阻塞挂号 */ }
    }
  })()
  await Promise.all([init(), supporting])
})
</script>

<template>
  <section class="campus-banner real-reference-banner" data-testid="home-real-banner">
    <div class="campus-banner-main">
      <span class="campus-badge">{{ t('portal.real.entry') }}</span>
      <strong>{{ t('portal.home.realReferenceTitle') }}</strong>
      <span class="campus-address">{{ t('portal.home.realReferenceSub') }}</span>
    </div>
    <div class="campus-banner-actions">
      <router-link class="campus-pill primary" to="/real-hospitals" data-testid="home-real-hospitals">
        {{ t('portal.real.viewDetail') }} →
      </router-link>
    </div>
  </section>
  <div class="simulation-notice" data-testid="home-simulation-notice">{{ t('portal.home.simulationNotice') }}</div>

  <section class="hero">
    <div class="hero-copy">
      <span class="eyebrow">{{ auth.isPublic ? t('portal.home.eyebrowLogged', { name: auth.publicAccount?.name || '' }) : t('portal.home.eyebrowGuest') }}</span>
      <h1 v-if="auth.isPublic">{{ t('portal.home.heroTitleLogged1') }}<br /><em>{{ t('portal.home.heroTitleLogged2') }}</em></h1>
      <h1 v-else>{{ t('portal.home.heroTitleGuest1') }}<br /><em>{{ t('portal.home.heroTitleGuest2') }}</em></h1>
      <p>{{ auth.isPublic ? t('portal.home.heroSubLogged') : t('portal.home.heroSubGuest') }}</p>
      <div class="hero-actions">
        <a class="hero-btn" href="#schedule-list">{{ t('portal.home.heroCta') }} →</a>
      </div>
    </div>
    <div class="hero-side">
      <div class="hero-card">
        <small>{{ t('portal.home.journeyTitle') }}</small>
        <div class="journey">
          <div v-for="n in 5" :key="n" class="journey-row">
            <span class="jn">0{{ n }}</span>
            <span>{{ t(`portal.home.journey${n}`) }}</span>
            <span>{{ t(`portal.home.journey${n}Note`) }}</span>
          </div>
        </div>
      </div>
    </div>
  </section>

  <section class="hospital-picker" data-testid="booking-hospital-selector" aria-label="选择预约挂号医院">
    <div class="picker-head">
      <div>
        <span class="picker-eyebrow">{{ t('portal.booking.scopeEyebrow') }}</span>
        <h2>{{ t('portal.booking.pickTitle') }}</h2>
        <p>{{ t('portal.booking.pickSub') }}</p>
      </div>
      <router-link class="picker-more" to="/real-hospitals">{{ t('portal.real.viewDetail') }} →</router-link>
    </div>
    <div v-if="hospitals.length" class="hospital-chips" role="tablist" aria-label="龙泉驿区二乙及以上医院">
      <button
        v-for="h in hospitals"
        :key="h.id"
        type="button"
        class="hospital-chip"
        :class="{ active: selectedHospitalId === h.id }"
        role="tab"
        :aria-selected="selectedHospitalId === h.id"
        :data-testid="`booking-hospital-${h.id}`"
        @click="selectHospital(h.id)"
      >
        <span class="chip-top">
          <strong>{{ localizedHospitalName(h, locale) }}</strong>
          <em class="chip-grade" :class="`grade-${h.gradeCode}`">{{ gradeLabel(h) }}</em>
        </span>
        <small>{{ localizedHospitalAddress(h, locale) }}</small>
      </button>
    </div>
    <div class="picker-current" data-testid="home-current-hospital">
      <span>{{ t('portal.booking.currentHospital') }}：<b>{{ selectedHospitalName || '—' }}</b></span>
      <span v-if="selectedHospital" class="current-meta">{{ gradeLabel(selectedHospital) }} · {{ t('portal.booking.simulatedSlots', { count: departments.length }) }}</span>
    </div>
    <p class="picker-hint">{{ t('portal.booking.selectHint') }}</p>
  </section>

  <section class="p1b-home-rules" aria-label="就医规则说明">
    <div v-if="auth.isPublic" class="home-credit-bar" data-testid="home-credit-summary">
      <strong>我的就医信誉</strong>
      <span v-for="c in credits" :key="c.patientId" :class="['credit-pill', { restricted: c.restricted }]">{{ c.patientName }} <b>{{ c.score }}</b>/100{{ c.restricted ? ' · 线上预约受限' : ' · 正常' }}</span>
      <span class="credit-explain">按实际就诊人分别计算；完成就诊可恢复。</span>
      <RuleInfoButton kind="credit" label="信誉规则" test-id="rule-credit-home" />
      <router-link to="/account" class="credit-link">查看个人信誉与流水 →</router-link>
    </div>
    <div class="rule-buttons">
      <span>就医规则（点击查看）</span>
      <RuleInfoButton kind="duplicate" label="重复挂号" test-id="rule-duplicate-home" />
      <RuleInfoButton kind="attendance" label="取号签到" test-id="rule-attendance-home" />
      <RuleInfoButton kind="credit" label="爽约信誉" test-id="rule-credit-public-home" />
      <RuleInfoButton kind="replacement" label="替诊安排" test-id="rule-replacement-home" />
    </div>
  </section>

  <div id="schedule-list">
    <RegistrationExplorer
      :key="selectedHospitalId ?? 'none'"
      :hospital-id="selectedHospitalId"
      :hospital-name="selectedHospitalName"
      :departments="departments"
      :schedules="schedules"
      :loading="loading"
      :preferred-real-department-id="preferredRealDepartmentId"
      @book="openBook"
      @refresh="loadSchedules"
    />
  </div>

  <el-dialog v-model="bookDialogVisible" :title="bookedResult ? t('portal.home.bookSuccess') : t('portal.home.bookTitle')" width="560px">
    <template v-if="!bookedResult">
      <div class="book-info">
        <div><strong>{{ t('portal.booking.hospitalLabel') }}：</strong>{{ currentSchedule?.realHospitalNameZh || selectedHospitalName }} <span class="sim-tag">{{ t('portal.booking.simulatedOnly') }}</span></div>
        <div><strong>{{ currentSchedule?.departmentNameZh }}</strong> · {{ currentSchedule?.doctorNameZh }}</div>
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
        <div v-if="bookedResult.realHospitalNameZh">{{ t('portal.booking.hospitalLabel') }}：{{ bookedResult.realHospitalNameZh }} <span class="sim-tag">{{ t('portal.booking.simulatedOnly') }}</span></div>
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
  <el-dialog v-model="duplicateVisible" title="同日重复挂号提示（P1-B教学候选）" width="620px" data-testid="duplicate-warning-dialog">
    <div class="rule-box">同一实际就诊人同一天已有有效挂号。请核对下列记录；继续预约可能造成重复就诊/占用号源，并按教学规则影响爽约信誉。规则为待确认候选：当前仅提示，确认后仍允许提交。</div>
    <el-table :data="duplicateWarnings" size="small" data-testid="duplicate-warning-table">
      <el-table-column prop="registrationNo" label="挂号单号" min-width="140" />
      <el-table-column prop="patientName" label="实际就诊人" min-width="85" />
      <el-table-column prop="departmentNameZh" label="科室" min-width="100" />
      <el-table-column prop="doctorNameZh" label="医生" min-width="80" />
      <el-table-column label="日期/时段" min-width="120"><template #default="{ row }">{{ row.workDate }} {{ row.period }}</template></el-table-column>
      <el-table-column prop="status" label="状态" min-width="125" />
    </el-table>
    <template #footer>
      <el-button @click="duplicateVisible = false">返回修改</el-button>
      <el-button type="warning" :loading="booking" data-testid="duplicate-confirm-continue" @click="confirmDuplicateBooking">已知晓，仍继续预约</el-button>
    </template>
  </el-dialog>
</template>

<style scoped>
.campus-banner {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px 18px;
  flex-wrap: wrap;
  margin-bottom: 12px;
  padding: 11px 16px;
  border-radius: 16px;
  border: 1px solid var(--color-border);
  background: var(--color-surface);
  box-shadow: 0 6px 18px rgba(15, 61, 58, 0.05);
}
.campus-banner-main {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 5px 10px;
  min-width: 0;
}
.campus-badge {
  display: inline-flex;
  align-items: center;
  padding: 2px 9px;
  border-radius: 999px;
  background: var(--color-bg-soft);
  color: var(--color-brand-ink);
  font-size: 0.74em;
  font-weight: 800;
  white-space: nowrap;
}
.campus-banner-main strong {
  color: var(--color-text);
  font-size: 0.94em;
}
.campus-address {
  color: var(--color-text-2);
  font-size: 0.8em;
  line-height: 1.5;
}
.campus-banner-actions {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}
.campus-pill {
  display: inline-flex;
  align-items: center;
  padding: 6px 11px;
  border-radius: 999px;
  border: 1px solid var(--color-border);
  color: var(--color-text-2);
  text-decoration: none;
  font-size: 0.78em;
  font-weight: 700;
  white-space: nowrap;
  transition: border-color 0.15s ease, color 0.15s ease, background 0.15s ease;
}
.campus-pill:hover {
  border-color: var(--color-brand-2);
  color: var(--color-brand-ink);
}
.campus-pill.primary {
  background: var(--color-brand);
  border-color: var(--color-brand);
  color: #fff;
}
.campus-pill.primary:hover {
  background: var(--color-brand-ink);
  border-color: var(--color-brand-ink);
  color: #fff;
}
.simulation-notice {
  margin: -4px 0 12px;
  padding: 9px 14px;
  border-radius: 12px;
  border: 1px solid rgba(217, 119, 6, 0.32);
  background: rgba(254, 243, 199, 0.55);
  color: #7c4a03;
  font-size: 0.8em;
  line-height: 1.6;
}
.hero {
  position: relative;
  overflow: hidden;
  border-radius: 1.9em;
  background: linear-gradient(128deg, #073f4d 0%, #0a6268 55%, #0d887e 100%);
  color: #fff;
  padding: 2.3em 2.5em;
  display: grid;
  grid-template-columns: 1.35fr 0.65fr;
  gap: 1.5em;
  box-shadow: 0 20px 45px rgba(7, 75, 80, 0.2);
  margin-bottom: 1.4em;
}
.hero::before {
  content: "";
  position: absolute;
  right: -90px;
  top: -120px;
  width: 360px;
  height: 360px;
  border-radius: 50%;
  background: radial-gradient(circle, rgba(117, 238, 215, 0.28), rgba(117, 238, 215, 0) 68%);
}
.hero::after {
  content: "";
  position: absolute;
  right: 24%;
  bottom: -160px;
  width: 300px;
  height: 300px;
  border-radius: 50%;
  background: radial-gradient(circle, rgba(255, 203, 130, 0.2), rgba(255, 203, 130, 0) 68%);
}
.hero-copy, .hero-side { position: relative; z-index: 1; }
.eyebrow {
  display: inline-flex;
  gap: 0.5em;
  align-items: center;
  font-weight: 700;
  font-size: 0.78em;
  letter-spacing: 0.13em;
  color: #a5e5de;
  text-transform: uppercase;
}
.eyebrow::before { content: ""; width: 1.7em; height: 2px; background: #ffcd86; border-radius: 2px; }
.hero h1 { margin: 0.34em 0 0.32em; font-size: 2.25em; line-height: 1.34; font-weight: 800; letter-spacing: 0.005em; }
.hero h1 em { font-style: normal; color: #ffd493; }
.hero p { margin: 0; color: #d2efea; line-height: 1.85; max-width: 34em; font-size: 0.96em; }
.hero-actions { display: flex; flex-wrap: wrap; gap: 0.65em; margin-top: 1.25em; }
.hero-btn {
  display: inline-flex;
  align-items: center;
  gap: 0.35em;
  background: #fff;
  color: #075e62;
  border-radius: 12px;
  padding: 0.7em 1.15em;
  font-weight: 800;
  font-size: 0.95em;
  box-shadow: 0 9px 22px rgba(0, 0, 0, 0.14);
}
.hero-side { display: flex; align-items: center; justify-content: center; }
.hero-card {
  width: 100%;
  max-width: 315px;
  background: rgba(255, 255, 255, 0.11);
  border: 1px solid rgba(255, 255, 255, 0.21);
  border-radius: 1.3em;
  padding: 1.15em 1.2em;
  backdrop-filter: blur(7px);
}
.hero-card small { display: block; color: #b6e8e2; font-size: 0.73em; letter-spacing: 0.1em; margin-bottom: 0.65em; }
.journey { display: flex; flex-direction: column; gap: 0.55em; }
.journey-row { display: flex; align-items: center; gap: 0.65em; font-size: 0.84em; color: #effffb; font-weight: 650; }
.journey-row .jn {
  width: 1.75em;
  height: 1.75em;
  border-radius: 50%;
  display: grid;
  place-items: center;
  background: rgba(255, 255, 255, 0.16);
  font-size: 0.76em;
  font-weight: 800;
  color: #ffe0ac;
  flex: 0 0 auto;
}
.journey-row span:last-child { margin-left: auto; color: #a6dcd6; font-size: 0.76em; font-weight: 500; white-space: nowrap; }

.hospital-picker {
  margin: 0 0 14px;
  padding: 18px 20px 14px;
  border-radius: 20px;
  border: 1px solid var(--color-border);
  background: var(--color-surface);
  box-shadow: 0 8px 22px rgba(15, 61, 58, 0.05);
}
.picker-head { display: flex; align-items: flex-start; justify-content: space-between; gap: 12px 18px; flex-wrap: wrap; margin-bottom: 12px; }
.picker-eyebrow { display: inline-block; color: var(--color-brand-ink); font-size: 0.74em; font-weight: 800; letter-spacing: 0.08em; margin-bottom: 4px; }
.picker-head h2 { margin: 0 0 4px; font-size: 1.12em; color: var(--color-text); }
.picker-head p { margin: 0; max-width: 60em; color: var(--color-text-2); font-size: 0.84em; line-height: 1.65; }
.picker-more { flex: 0 0 auto; color: var(--color-brand-ink); font-size: 0.82em; font-weight: 800; text-decoration: none; white-space: nowrap; }
.hospital-chips { display: grid; grid-template-columns: repeat(auto-fit, minmax(255px, 1fr)); gap: 10px; }
.hospital-chip {
  display: flex; flex-direction: column; gap: 5px; text-align: left; padding: 11px 13px;
  border-radius: 14px; border: 1.5px solid var(--color-border); background: var(--color-surface-2);
  color: var(--color-text); cursor: pointer; font-family: inherit; transition: all 0.15s ease;
}
.hospital-chip:hover { border-color: var(--color-brand-2); transform: translateY(-1px); }
.hospital-chip.active { border-color: var(--color-brand); background: var(--color-bg-soft); box-shadow: 0 0 0 2px color-mix(in srgb, var(--color-brand) 20%, transparent); }
.chip-top { display: flex; align-items: flex-start; justify-content: space-between; gap: 8px; }
.chip-top strong { font-size: 0.9em; line-height: 1.45; }
.chip-grade { flex: 0 0 auto; border-radius: 6px; padding: 1px 7px; font-size: 0.68em; font-weight: 800; font-style: normal; background: rgba(13, 148, 136, 0.12); color: var(--color-brand-ink); white-space: nowrap; }
.chip-grade.grade-TERTIARY_A { background: rgba(37, 99, 235, 0.12); color: #1d4ed8; }
.chip-grade.grade-TERTIARY_B { background: rgba(14, 116, 144, 0.14); color: #0e7490; }
.chip-grade.grade-TERTIARY { background: rgba(124, 58, 237, 0.12); color: #6d28d9; }
.chip-grade.grade-SECONDARY_A { background: rgba(217, 119, 6, 0.14); color: #b45309; }
.chip-grade.grade-SECONDARY_B { background: rgba(180, 83, 9, 0.14); color: #92400e; }
.hospital-chip small { color: var(--color-text-2); font-size: 0.76em; line-height: 1.5; }
.picker-current { display: flex; align-items: center; flex-wrap: wrap; gap: 6px 14px; margin-top: 12px; padding-top: 10px; border-top: 1px dashed var(--color-border); font-size: 0.86em; color: var(--color-text); }
.picker-current b { color: var(--color-brand-ink); }
.current-meta { color: var(--color-text-2); font-size: 0.9em; }
.picker-hint { margin: 6px 0 0; color: var(--color-text-2); font-size: 0.76em; line-height: 1.55; }
.sim-tag { display: inline-block; padding: 1px 7px; border-radius: 999px; background: rgba(217, 119, 6, 0.14); color: #92400e; font-size: 0.74em; font-weight: 700; }

@media (max-width: 860px) {
  .hero { grid-template-columns: 1fr; padding: 1.6em 1.3em; border-radius: 1.4em; }
  .hero h1 { font-size: 1.8em; }
  .hero-side { display: none; }
}
.book-info { display: flex; flex-direction: column; gap: 6px; margin-bottom: 10px; }
.sold-out { color: var(--color-danger); font-weight: 600; }
.p1b-home-rules { margin: 14px 0 2px; display: flex; flex-direction: column; gap: 8px; }
.rule-buttons { display: flex; align-items: center; flex-wrap: wrap; gap: 8px; color: var(--color-text-2); font-size: .88em; }
.home-credit-bar { display: flex; align-items: center; flex-wrap: wrap; gap: 8px; padding: 10px 14px; border: 1px solid var(--color-border); border-radius: 12px; background: var(--color-surface); color: var(--color-text); }
.credit-pill { padding: 3px 9px; border-radius: 7px; background: var(--color-success-soft, #e7f6ef); color: var(--color-success, #087f5b); font-size: .88em; }
.credit-pill.restricted { background: var(--color-warning-soft); color: var(--color-warn); font-weight: 700; }
.credit-explain { color: var(--color-text-2); font-size: .82em; }
.credit-link { margin-left: auto; color: var(--color-brand-ink); font-size: .84em; font-weight: 700; text-decoration: none; }
</style>
