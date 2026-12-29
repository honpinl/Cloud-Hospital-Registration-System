<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useI18n } from 'vue-i18n'
import { ElMessage } from 'element-plus'
import {
  getRealHospital,
  type RealHospital,
  type RealHospitalDepartment,
  type RealHospitalDetail
} from '../../api/realHospital'
import HospitalMap from '../../components/HospitalMap.vue'
import {
  amapNavigationUrl,
  localizedHospitalAddress,
  localizedHospitalIntro,
  localizedHospitalName
} from '../../utils/hospital'
import { setSelectedBookingHospitalId } from '../../utils/bookingHospital'

const { t, locale } = useI18n()
const route = useRoute()
const router = useRouter()

const detail = ref<RealHospitalDetail | null>(null)
const loading = ref(true)
const error = ref('')
const activeCategory = ref('ALL')
const searchQuery = ref('')
const guideVisible = ref(false)
const activeDept = ref<RealHospitalDepartment | null>(null)

const hospital = computed(() => detail.value?.hospital || null)
const departments = computed(() => detail.value?.departments || [])

const categories = computed(() => {
  const map = new Map<string, { zh: string; en: string; count: number }>()
  for (const d of departments.value) {
    const existing = map.get(d.categoryZh)
    if (existing) existing.count += 1
    else map.set(d.categoryZh, { zh: d.categoryZh, en: d.categoryEn, count: 1 })
  }
  return Array.from(map.values())
})

const filteredDepartments = computed(() => {
  const keyword = searchQuery.value.trim().toLowerCase()
  return departments.value.filter((d) => {
    if (activeCategory.value !== 'ALL' && d.categoryZh !== activeCategory.value) return false
    if (!keyword) return true
    const haystack = [d.nameZh, d.nameEn, d.categoryZh, d.categoryEn, d.buildingZh, d.areaZh]
      .filter(Boolean).join(' ').toLowerCase()
    return haystack.includes(keyword)
  })
})

function catLabel(zh: string | null | undefined, en: string | null | undefined): string {
  return locale.value === 'en-US' ? (en || zh || '') : (zh || en || '')
}

function gradeLabel(h: RealHospital): string {
  return locale.value === 'en-US' ? (h.gradeLabelEn || h.gradeLabelZh) : h.gradeLabelZh
}

function deptName(d: RealHospitalDepartment): string {
  return locale.value === 'en-US' ? (d.nameEn || d.nameZh) : d.nameZh
}

function locBuilding(d: RealHospitalDepartment): string {
  return locale.value === 'en-US' ? (d.buildingEn || d.buildingZh || '') : (d.buildingZh || d.buildingEn || '')
}

function locFloor(d: RealHospitalDepartment): string {
  return locale.value === 'en-US' ? (d.floorEn || d.floorZh || '') : (d.floorZh || d.floorEn || '')
}

function locArea(d: RealHospitalDepartment): string {
  return locale.value === 'en-US' ? (d.areaEn || d.areaZh || '') : (d.areaZh || d.areaEn || '')
}

function locNote(d: RealHospitalDepartment): string {
  return locale.value === 'en-US' ? (d.locationNoteEn || d.locationNoteZh || '') : (d.locationNoteZh || d.locationNoteEn || '')
}

function locationSummary(d: RealHospitalDepartment): string {
  if (!d.locationPublished) return t('portal.real.unpublishedShort')
  return [locBuilding(d), locFloor(d), locArea(d)].filter(Boolean).join(' · ') || t('portal.real.unpublishedShort')
}

function openGuide(d: RealHospitalDepartment): void {
  activeDept.value = d
  guideVisible.value = true
}

/** 进入首页预约挂号：记住所选医院，按该医院公开科室加载教学模拟号源。 */
function bookHospital(): void {
  if (!hospital.value) return
  setSelectedBookingHospitalId(hospital.value.id)
  router.push({ path: '/', query: { hospital: String(hospital.value.id) } })
}

/** 进入首页预约挂号并预选该科室；医生/排班/号源均为教学模拟。 */
function bookDepartment(d: RealHospitalDepartment): void {
  if (!hospital.value || !d.bookingDepartmentId) return
  setSelectedBookingHospitalId(hospital.value.id)
  router.push({ path: '/', query: { hospital: String(hospital.value.id), realDepartment: String(d.id) } })
}

const guideSteps = computed<string[]>(() => {
  const d = activeDept.value
  const h = hospital.value
  if (!d || !h) return []
  if (!d.locationPublished) return [t('portal.real.fallbackStep')]
  const building = locBuilding(d) || t('portal.real.unspecified')
  const place = [locFloor(d), locArea(d)].filter(Boolean).join(' · ') || t('portal.real.unspecified')
  return [
    t('portal.real.step1', { hospital: localizedHospitalName(h, locale.value), address: localizedHospitalAddress(h, locale.value) }),
    t('portal.real.step2', { building, place }),
    t('portal.real.step3', { place })
  ]
})

const guideSourceUrl = computed(() => activeDept.value?.sourceUrl || hospital.value?.sourceUrl || '')
const guideVerifiedAt = computed(() => activeDept.value?.verifiedAt || hospital.value?.verifiedAt || '')

async function load(): Promise<void> {
  loading.value = true
  error.value = ''
  detail.value = null
  activeCategory.value = 'ALL'
  searchQuery.value = ''
  try {
    const res: any = await getRealHospital(String(route.params.id))
    const item = (res.list || [])[0] as RealHospitalDetail | undefined
    if (!item || !item.hospital) {
      error.value = t('portal.real.notFound')
      return
    }
    detail.value = item
  } catch (e: any) {
    error.value = e?.message || t('portal.real.loadFailed')
    ElMessage.error(error.value)
  } finally {
    loading.value = false
  }
}

onMounted(load)
watch(() => route.params.id, () => {
  void load()
})
</script>

<template>
  <section class="real-detail-page" data-testid="real-hospital-detail-page">
    <div class="top-row">
      <button type="button" class="back-link" data-testid="back-to-real-hospitals" @click="router.push('/real-hospitals')">
        ← {{ t('portal.real.back') }}
      </button>
      <router-link class="sim-link" to="/" data-testid="detail-to-sim-link">
        {{ t('portal.real.toSimulated') }} →
      </router-link>
    </div>

    <div v-if="loading" class="state-card" v-loading="true">
      <p>{{ t('portal.real.loading') }}</p>
    </div>

    <div v-else-if="error || !hospital" class="state-card" data-testid="real-hospital-detail-error">
      <h1>{{ t('portal.real.loadFailed') }}</h1>
      <p>{{ error || t('portal.real.notFound') }}</p>
      <div class="state-actions">
        <el-button type="primary" @click="load">{{ t('portal.hospital.retry') }}</el-button>
        <el-button @click="router.push('/real-hospitals')">{{ t('portal.real.back') }}</el-button>
      </div>
    </div>

    <template v-else>
      <header class="detail-hero">
        <div class="hero-main">
          <div class="hero-tags">
            <span class="grade-tag" :class="`grade-${hospital.gradeCode}`">{{ gradeLabel(hospital) }}</span>
            <span class="district-tag">{{ hospital.district }}</span>
            <span class="verified-tag">{{ t('portal.real.verifiedAt') }} {{ hospital.verifiedAt }}</span>
          </div>
          <h1 data-testid="real-hospital-detail-name">{{ localizedHospitalName(hospital, locale) }}</h1>
          <p class="intro">{{ localizedHospitalIntro(hospital, locale) }}</p>
          <div class="facts">
            <div class="fact">
              <span class="fact-label">{{ t('portal.hospital.address') }}</span>
              <span class="fact-value">{{ localizedHospitalAddress(hospital, locale) }}</span>
            </div>
            <div class="fact">
              <span class="fact-label">{{ t('portal.hospital.phone') }}</span>
              <span class="fact-value">{{ hospital.phone }}</span>
            </div>
          </div>
        </div>
        <div class="hero-actions">
          <button type="button" class="book-btn" data-testid="real-book-hospital" @click="bookHospital">
            {{ t('portal.real.bookNow') }} →
          </button>
          <a class="nav-btn" :href="amapNavigationUrl(hospital)" target="_blank" rel="noopener noreferrer" data-testid="real-open-amap">
            {{ t('portal.hospital.openAmap') }} ↗
          </a>
          <a
            v-if="hospital.officialWebsite"
            class="site-btn"
            :href="hospital.officialWebsite"
            target="_blank"
            rel="noopener noreferrer"
            data-testid="real-official-website"
          >
            {{ t('portal.real.officialSite') }} ↗
          </a>
        </div>
      </header>

      <div class="reference-notice" role="note" data-testid="real-detail-disclaimer">
        <span class="notice-mark" aria-hidden="true">ⓘ</span>
        <span>
          {{ t('portal.real.disclaimer') }}
          <strong class="notice-sub">{{ t('portal.real.bookHint') }}</strong>
        </span>
      </div>

      <div class="detail-grid">
        <div class="map-wrap">
          <HospitalMap :hospitals="[hospital]" :selected-id="hospital.id" height="320px" @select="() => {}" />
        </div>
        <aside class="source-panel">
          <h2>{{ t('portal.real.sourcePanelTitle') }}</h2>
          <dl>
            <div>
              <dt>{{ t('portal.real.source') }}</dt>
              <dd>
                <a :href="hospital.sourceUrl" target="_blank" rel="noopener noreferrer" data-testid="real-source-link">
                  {{ hospital.sourceName }} ↗
                </a>
              </dd>
            </div>
            <div>
              <dt>{{ t('portal.real.verifiedAt') }}</dt>
              <dd>{{ hospital.verifiedAt }}</dd>
            </div>
            <div>
              <dt>{{ t('portal.real.departmentCoverage') }}</dt>
              <dd>{{ t('portal.real.deptCount', { count: departments.length }) }}</dd>
            </div>
          </dl>
          <p class="source-note">{{ t('portal.real.sourceNote') }}</p>
        </aside>
      </div>

      <section class="dept-section" data-testid="real-departments-section">
        <div class="dept-head">
          <div>
            <h2>{{ t('portal.real.deptTitle') }}</h2>
            <p>{{ t('portal.real.deptSubtitle') }}</p>
          </div>
          <span class="dept-total">{{ t('portal.real.deptCount', { count: departments.length }) }}</span>
        </div>

        <div class="dept-tools">
          <el-input
            v-model="searchQuery"
            clearable
            :placeholder="t('portal.real.searchPlaceholder')"
            data-testid="real-dept-search"
            style="max-width: 300px"
          />
          <div class="cat-chips" role="tablist" :aria-label="t('portal.real.categoryLabel')">
            <button
              type="button"
              class="cat-chip"
              :class="{ active: activeCategory === 'ALL' }"
              data-testid="real-category-ALL"
              @click="activeCategory = 'ALL'"
            >
              {{ t('common.all') }} <b>{{ departments.length }}</b>
            </button>
            <button
              v-for="c in categories"
              :key="c.zh"
              type="button"
              class="cat-chip"
              :class="{ active: activeCategory === c.zh }"
              @click="activeCategory = c.zh"
            >
              {{ catLabel(c.zh, c.en) }} <b>{{ c.count }}</b>
            </button>
          </div>
        </div>

        <div v-if="!filteredDepartments.length" class="dept-empty" data-testid="real-dept-empty">
          {{ t('portal.real.deptEmpty') }}
        </div>

        <div v-else class="dept-grid">
          <article
            v-for="d in filteredDepartments"
            :key="d.id"
            class="dept-card"
            :class="{ 'has-location': d.locationPublished }"
          >
            <div class="dept-card-top">
              <h3>{{ deptName(d) }}</h3>
              <span class="dept-tags">
                <span v-if="d.bookingDepartmentId" class="book-tag" :data-testid="`dept-bookable-${d.id}`">{{ t('portal.real.bookableTag') }}</span>
                <span class="cat-tag">{{ catLabel(d.categoryZh, d.categoryEn) }}</span>
              </span>
            </div>
            <p class="dept-location" :class="{ muted: !d.locationPublished }">
              <span aria-hidden="true">{{ d.locationPublished ? '📍' : 'ℹ' }}</span>
              {{ locationSummary(d) }}
            </p>
            <p class="dept-note">{{ locNote(d) }}</p>
            <div class="dept-foot">
              <span class="loc-state" :class="{ on: d.locationPublished }">
                {{ d.locationPublished ? t('portal.real.locationPublished') : t('portal.real.locationUnpublished') }}
              </span>
              <span class="dept-actions">
                <el-button
                  v-if="d.bookingDepartmentId"
                  type="primary"
                  size="small"
                  :data-testid="`dept-book-${d.id}`"
                  @click="bookDepartment(d)"
                >
                  {{ t('portal.real.bookDept') }} →
                </el-button>
                <span v-else class="ref-only">{{ t('portal.real.referenceOnly') }}</span>
                <el-button
                  type="primary"
                  plain
                  size="small"
                  :data-testid="`dept-guide-${d.id}`"
                  @click="openGuide(d)"
                >
                  {{ t('portal.real.viewGuide') }} →
                </el-button>
              </span>
            </div>
          </article>
        </div>
      </section>
    </template>

    <el-dialog
      v-model="guideVisible"
      :title="t('portal.real.guideTitle')"
      width="760px"
      class="real-guide-dialog"
      append-to-body
    >
      <div v-if="activeDept && hospital" data-testid="real-guide-dialog">
        <el-alert
          type="warning"
          :closable="false"
          show-icon
          :title="t('portal.real.guideNotice', { date: guideVerifiedAt })"
        />

        <div class="guide-headline">
          <strong>{{ localizedHospitalName(hospital, locale) }} · {{ deptName(activeDept) }}</strong>
          <span>{{ gradeLabel(hospital) }} · {{ catLabel(activeDept.categoryZh, activeDept.categoryEn) }} · {{ t('portal.real.guideReference') }}</span>
        </div>

        <el-descriptions :column="2" border>
          <el-descriptions-item :label="t('portal.real.hospitalField')" :span="2">
            {{ localizedHospitalName(hospital, locale) }}（{{ localizedHospitalAddress(hospital, locale) }}）
          </el-descriptions-item>
          <el-descriptions-item :label="t('portal.real.building')">
            <span data-testid="guide-building">{{ activeDept.locationPublished ? (locBuilding(activeDept) || '—') : t('portal.real.unpublishedField') }}</span>
          </el-descriptions-item>
          <el-descriptions-item :label="t('portal.real.floor')">
            <span data-testid="guide-floor">{{ activeDept.locationPublished ? (locFloor(activeDept) || t('portal.real.unspecified')) : t('portal.real.unpublishedField') }}</span>
          </el-descriptions-item>
          <el-descriptions-item :label="t('portal.real.area')">
            <span data-testid="guide-area">{{ activeDept.locationPublished ? (locArea(activeDept) || t('portal.real.unspecified')) : t('portal.real.unpublishedField') }}</span>
          </el-descriptions-item>
          <el-descriptions-item :label="t('portal.real.category')">
            {{ catLabel(activeDept.categoryZh, activeDept.categoryEn) }}
          </el-descriptions-item>
          <el-descriptions-item :label="t('portal.real.roomNote')" :span="2">
            <span data-testid="guide-note">{{ locNote(activeDept) }}</span>
          </el-descriptions-item>
        </el-descriptions>

        <h3 class="guide-steps-title">{{ t('portal.real.stepsTitle') }}</h3>
        <ol class="guide-steps" data-testid="guide-steps">
          <li v-for="(step, index) in guideSteps" :key="index">{{ step }}</li>
        </ol>

        <p class="guide-source">
          {{ t('portal.real.source') }}：
          <a :href="guideSourceUrl" target="_blank" rel="noopener noreferrer">{{ hospital.sourceName }} ↗</a>
          · {{ t('portal.real.verifiedAt') }} {{ guideVerifiedAt }}
        </p>
        <p class="guide-disclaimer">{{ t('portal.real.guideDisclaimer') }}</p>
      </div>

      <template #footer>
        <el-button @click="guideVisible = false">{{ t('portal.real.close') }}</el-button>
        <a
          v-if="hospital"
          class="el-button el-button--primary"
          :href="amapNavigationUrl(hospital)"
          target="_blank"
          rel="noopener noreferrer"
          data-testid="guide-open-amap"
        >
          {{ t('portal.hospital.openAmap') }} ↗
        </a>
      </template>
    </el-dialog>
  </section>
</template>

<style scoped>
.real-detail-page { display: flex; flex-direction: column; gap: 14px; }
.top-row { display: flex; align-items: center; justify-content: space-between; gap: 10px; flex-wrap: wrap; }
.back-link {
  border: 1px solid var(--color-border); background: var(--color-surface); color: var(--color-text-2);
  border-radius: 10px; padding: 7px 12px; font-family: inherit; font-size: 0.82em; font-weight: 700; cursor: pointer;
}
.back-link:hover { color: var(--color-brand-ink); border-color: var(--color-brand-2); }
.sim-link { color: var(--color-text-2); font-size: 0.8em; font-weight: 700; text-decoration: none; }
.sim-link:hover { color: var(--color-brand-ink); }
.state-card {
  min-height: 240px; display: flex; flex-direction: column; align-items: center; justify-content: center; gap: 10px;
  padding: 28px; text-align: center; border-radius: 22px; border: 1px solid var(--color-border); background: var(--color-surface); color: var(--color-text-2);
}
.state-card h1 { margin: 0; font-size: 1.15em; color: var(--color-text); }
.state-actions { display: flex; gap: 8px; flex-wrap: wrap; justify-content: center; }
.detail-hero {
  display: flex; justify-content: space-between; align-items: flex-start; gap: 20px; flex-wrap: wrap;
  padding: 26px 28px; border-radius: 26px; color: #fff;
  background:
    radial-gradient(circle at 90% 18%, rgba(253, 230, 138, 0.22), transparent 34%),
    linear-gradient(128deg, #083f4d 0%, #0a6268 58%, #0e857f 100%);
  box-shadow: 0 18px 40px rgba(7, 75, 80, 0.18);
}
.hero-main { flex: 1 1 460px; min-width: 0; }
.hero-tags { display: flex; flex-wrap: wrap; gap: 6px; margin-bottom: 8px; }
.grade-tag, .district-tag, .verified-tag { display: inline-flex; align-items: center; padding: 3px 9px; border-radius: 999px; font-size: 0.74em; font-weight: 800; }
.grade-tag { background: #ffe9b0; color: #6b4300; }
.district-tag { background: rgba(255, 255, 255, 0.15); color: #e2fffa; }
.verified-tag { background: rgba(255, 255, 255, 0.12); color: #d8f3ee; }
.detail-hero h1 { margin: 0 0 8px; font-size: clamp(1.5em, 2.8vw, 2.05em); line-height: 1.3; }
.intro { margin: 0; max-width: 48em; color: #d8f3ee; font-size: 0.9em; line-height: 1.75; }
.facts { display: grid; grid-template-columns: repeat(auto-fit, minmax(220px, 1fr)); gap: 8px 18px; margin-top: 16px; }
.fact { display: flex; flex-direction: column; gap: 2px; }
.fact-label { font-size: 0.72em; font-weight: 700; letter-spacing: 0.06em; color: #9eddd4; }
.fact-value { font-size: 0.88em; line-height: 1.55; color: #fff; }
.hero-actions { flex: 0 0 auto; display: flex; flex-direction: column; gap: 8px; min-width: 190px; }
.nav-btn, .site-btn, .book-btn {
  display: inline-flex; align-items: center; justify-content: center; padding: 10px 16px; border-radius: 999px;
  text-decoration: none; font-size: 0.86em; font-weight: 800; transition: background 0.15s ease;
}
.book-btn {
  border: 0; background: #ffd166; color: #5b3600; font-family: inherit; cursor: pointer;
  box-shadow: 0 8px 18px rgba(0, 0, 0, 0.16);
}
.book-btn:hover { background: #ffdf8a; }
.nav-btn { background: #f8fffd; color: #0b5f5c; }
.nav-btn:hover { background: #e8fbf6; }
.site-btn { border: 1px solid rgba(255, 255, 255, 0.5); color: #fff; }
.site-btn:hover { background: rgba(255, 255, 255, 0.14); }
.reference-notice {
  display: flex; gap: 9px; align-items: flex-start; padding: 11px 14px; border-radius: 14px;
  border: 1px solid rgba(217, 119, 6, 0.35); background: rgba(254, 243, 199, 0.65); color: #7c4a03; font-size: 0.84em; line-height: 1.65;
}
.notice-mark { font-size: 1.05em; line-height: 1.4; }
.notice-sub { display: block; margin-top: 5px; font-weight: 700; }
.detail-grid { display: grid; grid-template-columns: minmax(0, 1fr) minmax(0, 0.9fr); gap: 16px; align-items: stretch; }
.source-panel { border-radius: 20px; border: 1px solid var(--color-border); background: var(--color-surface); padding: 18px 20px; }
.source-panel h2 { margin: 0 0 10px; font-size: 1.02em; }
.source-panel dl { margin: 0; display: flex; flex-direction: column; gap: 9px; }
.source-panel dl > div { display: flex; gap: 8px; flex-wrap: wrap; align-items: baseline; }
.source-panel dt { flex: 0 0 90px; color: var(--color-text-2); font-size: 0.8em; font-weight: 700; }
.source-panel dd { margin: 0; flex: 1; min-width: 0; font-size: 0.86em; line-height: 1.6; }
.source-panel dd a { color: var(--color-brand-ink); font-weight: 700; text-decoration: none; word-break: break-all; }
.source-note { margin: 12px 0 0; padding-top: 10px; border-top: 1px dashed var(--color-border); color: var(--color-text-2); font-size: 0.79em; line-height: 1.7; }
.dept-section { border-radius: 22px; border: 1px solid var(--color-border); background: var(--color-surface); padding: 18px 20px 22px; box-shadow: 0 8px 22px rgba(15, 61, 58, 0.05); }
.dept-head { display: flex; justify-content: space-between; align-items: flex-start; gap: 12px; flex-wrap: wrap; margin-bottom: 12px; }
.dept-head h2 { margin: 0 0 4px; font-size: 1.15em; }
.dept-head p { margin: 0; max-width: 52em; color: var(--color-text-2); font-size: 0.82em; line-height: 1.65; }
.dept-total { padding: 4px 10px; border-radius: 999px; background: var(--color-bg-soft); color: var(--color-brand-ink); font-size: 0.76em; font-weight: 800; white-space: nowrap; }
.dept-tools { display: flex; align-items: center; flex-wrap: wrap; gap: 10px 14px; margin-bottom: 14px; }
.cat-chips { display: flex; flex-wrap: wrap; gap: 6px; }
.cat-chip {
  display: inline-flex; align-items: center; gap: 5px; padding: 5px 10px; border-radius: 999px;
  border: 1px solid var(--color-border); background: var(--color-surface); color: var(--color-text-2);
  font-family: inherit; font-size: 0.78em; font-weight: 700; cursor: pointer;
}
.cat-chip b { font-size: 0.85em; opacity: 0.75; }
.cat-chip.active { border-color: var(--color-brand); background: var(--color-brand); color: #fff; }
.dept-empty { padding: 26px; text-align: center; color: var(--color-text-2); font-size: 0.88em; }
.dept-grid { display: grid; grid-template-columns: repeat(auto-fill, minmax(280px, 1fr)); gap: 12px; }
.dept-card { display: flex; flex-direction: column; gap: 7px; padding: 14px 15px; border-radius: 16px; border: 1px solid var(--color-border); background: var(--color-surface-2); }
.dept-card.has-location { border-color: rgba(13, 148, 136, 0.32); }
.dept-card-top { display: flex; align-items: flex-start; justify-content: space-between; gap: 8px; }
.dept-card-top h3 { margin: 0; font-size: 0.95em; line-height: 1.45; color: var(--color-text); }
.dept-tags { flex: 0 0 auto; display: flex; align-items: center; flex-wrap: wrap; justify-content: flex-end; gap: 4px; }
.cat-tag { flex: 0 0 auto; border-radius: 6px; padding: 1px 7px; background: var(--color-bg-soft); color: var(--color-text-2); font-size: 0.68em; font-weight: 700; white-space: nowrap; }
.book-tag { border-radius: 6px; padding: 1px 7px; background: rgba(13, 148, 136, 0.14); color: var(--color-brand-ink); font-size: 0.68em; font-weight: 800; white-space: nowrap; }
.dept-location { margin: 0; color: var(--color-brand-ink); font-size: 0.83em; font-weight: 700; line-height: 1.55; }
.dept-location.muted { color: var(--color-text-2); font-weight: 600; }
.dept-note {
  margin: 0; color: var(--color-text-2); font-size: 0.76em; line-height: 1.6;
  display: -webkit-box; -webkit-line-clamp: 3; -webkit-box-orient: vertical; overflow: hidden;
}
.dept-foot { margin-top: auto; padding-top: 8px; display: flex; align-items: center; justify-content: space-between; gap: 8px; flex-wrap: wrap; }
.dept-actions { display: inline-flex; align-items: center; flex-wrap: wrap; gap: 6px; }
.ref-only { font-size: 0.72em; font-weight: 700; color: var(--color-text-2); }
.loc-state { font-size: 0.68em; font-weight: 800; color: var(--color-text-2); }
.loc-state.on { color: #b45309; }
.guide-headline { margin: 14px 0 12px; padding: 12px 14px; border-radius: 12px; border: 1px solid rgba(13, 148, 136, 0.25); background: var(--color-bg-soft); }
.guide-headline strong { display: block; font-size: 1em; color: var(--color-text); line-height: 1.5; }
.guide-headline span { display: block; margin-top: 3px; color: var(--color-text-2); font-size: 0.8em; }
.guide-steps-title { margin: 16px 0 6px; font-size: 0.95em; color: var(--color-text); }
.guide-steps { margin: 0; padding-left: 1.4em; color: var(--color-text); font-size: 0.88em; line-height: 1.85; }
.guide-source { margin: 12px 0 0; color: var(--color-text-2); font-size: 0.78em; line-height: 1.6; word-break: break-all; }
.guide-source a { color: var(--color-brand-ink); font-weight: 700; }
.guide-disclaimer { margin: 8px 0 0; padding-top: 8px; border-top: 1px dashed var(--color-border); color: var(--color-text-2); font-size: 0.76em; line-height: 1.65; }
@media (max-width: 980px) { .detail-grid { grid-template-columns: 1fr; } .detail-hero { padding: 20px 18px; border-radius: 20px; } .hero-actions { flex: 1 1 100%; flex-direction: row; flex-wrap: wrap; align-items: center; min-width: 0; } }
@media (max-width: 640px) { .dept-grid { grid-template-columns: 1fr; } }
</style>
