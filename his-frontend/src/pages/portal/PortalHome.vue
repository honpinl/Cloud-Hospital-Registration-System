<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { useI18n } from 'vue-i18n'
import { ElMessage } from 'element-plus'
import { getPublicDepartments, getPublicSchedules } from '../../api/schedule'
import { createPublicRegistration } from '../../api/registration'
import { listMyPatients } from '../../api/patient'
import { useAuthStore } from '../../stores/auth'

const { t, locale } = useI18n()
const router = useRouter()
const auth = useAuthStore()

const departments = ref<any[]>([])
const schedules = ref<any[]>([])
const loading = ref(false)
const filters = reactive({ departmentId: undefined as number | undefined, workDate: '' as string, period: '' as string })

const bookDialogVisible = ref(false)
const booking = ref(false)
const currentSchedule = ref<any>(null)
const myPatients = ref<any[]>([])
const selectedPatientId = ref<number | undefined>(undefined)
const bookedResult = ref<any>(null)

async function loadDepartments() {
  const res: any = await getPublicDepartments()
  departments.value = res.list || []
}

async function loadSchedules() {
  loading.value = true
  try {
    const params: any = {}
    if (filters.departmentId) params.departmentId = filters.departmentId
    if (filters.workDate) params.workDate = filters.workDate
    if (filters.period) params.period = filters.period
    const res: any = await getPublicSchedules(params)
    schedules.value = res.list || []
  } catch (e: any) {
    ElMessage.error(e.message || t('common.failed'))
  } finally {
    loading.value = false
  }
}

function resetFilters() {
  filters.departmentId = undefined
  filters.workDate = ''
  filters.period = ''
  loadSchedules()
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
    const res: any = await createPublicRegistration({
      patientId: selectedPatientId.value,
      scheduleId: currentSchedule.value.id,
      language: auth.publicAccount?.preference?.language || 'zh-CN'
    })
    bookedResult.value = res.list[0]
    ElMessage.success(res.msg || t('portal.home.bookSuccess'))
    loadSchedules()
  } catch (e: any) {
    ElMessage.error(e.message || t('common.failed'))
  } finally {
    booking.value = false
  }
}

function goMyRegistrations() {
  bookDialogVisible.value = false
  router.push('/my-registrations')
}

onMounted(async () => {
  try {
    await loadDepartments()
    await loadSchedules()
  } catch (e: any) {
    ElMessage.error(e.message || t('common.failed'))
  }
})
</script>

<template>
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

  <section id="schedule-list" class="page-card">
    <h1 class="page-title">{{ t('portal.home.title') }}</h1>
    <p class="page-subtitle">{{ t('portal.home.subtitle') }}</p>

    <div class="toolbar">
      <el-select v-model="filters.departmentId" :placeholder="t('portal.home.allDepartments')" clearable style="width: 200px">
        <el-option v-for="d in departments" :key="d.id" :label="`${d.nameZh} / ${d.nameEn}`" :value="d.id" />
      </el-select>
      <el-date-picker
        v-model="filters.workDate"
        type="date"
        value-format="YYYY-MM-DD"
        :placeholder="t('portal.home.date')"
        style="width: 170px"
      />
      <el-select v-model="filters.period" :placeholder="t('portal.home.allPeriods')" clearable style="width: 150px">
        <el-option :label="t('period.AM')" value="AM" />
        <el-option :label="t('period.PM')" value="PM" />
      </el-select>
      <el-button type="primary" @click="loadSchedules">{{ t('common.query') }}</el-button>
      <el-button @click="resetFilters">{{ t('common.reset') }}</el-button>
    </div>

    <div v-if="!loading && schedules.length === 0" class="hint">{{ t('portal.home.noSchedule') }}</div>

    <el-table :data="schedules" v-loading="loading" stripe style="width: 100%">
      <el-table-column :label="t('portal.home.date')" width="120">
        <template #default="{ row }">{{ row.workDate }}</template>
      </el-table-column>
      <el-table-column :label="t('portal.home.period')" width="90">
        <template #default="{ row }">{{ t(`period.${row.period}`) }}</template>
      </el-table-column>
      <el-table-column :label="t('portal.home.department')" min-width="150">
        <template #default="{ row }">{{ locale === 'en-US' ? row.departmentNameEn : row.departmentNameZh }}</template>
      </el-table-column>
      <el-table-column :label="t('portal.reg.doctor')" min-width="130">
        <template #default="{ row }">{{ locale === 'en-US' ? row.doctorNameEn : row.doctorNameZh }}</template>
      </el-table-column>
      <el-table-column :label="t('portal.home.remaining')" width="100">
        <template #default="{ row }">
          <span :class="{ 'sold-out': row.remainingSlots <= 0 }">{{ row.remainingSlots }} / {{ row.totalSlots }}</span>
        </template>
      </el-table-column>
      <el-table-column :label="t('portal.home.fee')" width="120">
        <template #default="{ row }">
          <span class="amount">{{ Number(row.registrationFee) > 0 ? `¥${Number(row.registrationFee).toFixed(2)}` : t('portal.home.free') }}</span>
        </template>
      </el-table-column>
      <el-table-column :label="t('common.actions')" width="130">
        <template #default="{ row }">
          <el-button type="primary" :disabled="row.remainingSlots <= 0" @click="openBook(row)">
            {{ row.remainingSlots <= 0 ? t('portal.home.soldOut') : t('portal.home.book') }}
          </el-button>
        </template>
      </el-table-column>
    </el-table>
  </section>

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
</template>

<style scoped>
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
</style>
