<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { useI18n } from 'vue-i18n'
import { ElMessage } from 'element-plus'
import { getPublicDepartments, getPublicSchedules, getPublicSpecialtyCategories } from '../../api/schedule'
import { createPublicRegistration } from '../../api/registration'
import { checkMyDuplicate } from '../../api/p1b'
import { getMyCredits } from '../../api/p1b'
import { listMyPatients } from '../../api/patient'
import { useAuthStore } from '../../stores/auth'
import { useHospitalStore } from '../../stores/hospital'
import { localizedHospitalAddress, localizedHospitalName } from '../../utils/hospital'
import CancelDeadlineNotice from '../../components/CancelDeadlineNotice.vue'
import RegistrationExplorer from '../../components/RegistrationExplorer.vue'
import RuleInfoButton from '../../components/RuleInfoButton.vue'
import { loadP1bPolicy } from '../../utils/p1bRules'

const { t, locale } = useI18n()
const router = useRouter()
const auth = useAuthStore()
const hospitalStore = useHospitalStore()
const currentHospital = computed(() => hospitalStore.selected)

const departments = ref<any[]>([])
const specialtyCategories = ref<any[]>([])
// 挂号导航只从真实启用排班读取/汇总；公众页不再提供按全表逐条找号的旧入口。
const schedules = ref<any[]>([])
// 初始即视为加载中：在目录和真实排班都返回前不渲染“无号/暂不可约”，避免冷启动误判。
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

async function loadDepartments() {
  const hospitalId = hospitalStore.selected?.id
  const res: any = await getPublicDepartments(hospitalId ? { hospitalId } : undefined)
  departments.value = res.list || []
}

async function loadSpecialtyCategories() {
  const res: any = await getPublicSpecialtyCategories()
  specialtyCategories.value = res.list || []
}

async function loadSchedules() {
  loading.value = true
  try {
    const hospitalId = hospitalStore.selected?.id
    const res: any = await getPublicSchedules(hospitalId ? { hospitalId } : {})
    schedules.value = res.list || []
  } catch (e: any) {
    ElMessage.error(e.message || t('common.failed'))
  } finally {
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

onMounted(async () => {
  try {
    await hospitalStore.ensureLoaded()
  } catch {
    // 院区列表不可用时回退到旧版全量号源查询，不阻塞挂号主流程
  }
  // 独立数据并行请求：政策/信誉/科室/目录/排班互不阻塞，显著降低冷启动窗口。
  const supporting = (async () => {
    await loadP1bPolicy()
    if (auth.isPublic) {
      try { const c: any = await getMyCredits(); credits.value = c.list || [] } catch { /* 信誉摘要不阻塞挂号 */ }
    }
  })()
  try {
    await Promise.all([loadDepartments(), loadSpecialtyCategories(), loadSchedules(), supporting])
  } catch (e: any) {
    ElMessage.error(e.message || t('common.failed'))
  }
})
</script>

<template>
  <section v-if="currentHospital" class="campus-banner" data-testid="home-campus-banner">
    <div class="campus-banner-main">
      <span class="campus-badge">{{ t('portal.hospital.currentCampus') }}</span>
      <strong data-testid="home-campus-name">{{ localizedHospitalName(currentHospital, locale) }}</strong>
      <span class="campus-address">{{ localizedHospitalAddress(currentHospital, locale) }}</span>
    </div>
    <div class="campus-banner-actions">
      <router-link class="campus-pill primary" to="/hospitals" data-testid="home-choose-campus">
        {{ t('portal.hospital.chooseNearest') }} →
      </router-link>
      <router-link class="campus-pill" :to="`/hospitals/${currentHospital.id}`" data-testid="home-campus-messages">
        {{ t('portal.hospital.campusMessages') }} →
      </router-link>
      <router-link class="campus-pill" to="/real-hospitals" data-testid="home-real-hospitals">
        {{ t('portal.real.entry') }} →
      </router-link>
    </div>
  </section>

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
      :departments="departments"
      :schedules="schedules"
      :categories="specialtyCategories"
      :loading="loading"
      @book="openBook"
      @refresh="loadSchedules"
    />
  </div>

  <el-dialog v-model="bookDialogVisible" :title="bookedResult ? t('portal.home.bookSuccess') : t('portal.home.bookTitle')" width="560px">
    <template v-if="!bookedResult">
      <div class="book-info">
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
