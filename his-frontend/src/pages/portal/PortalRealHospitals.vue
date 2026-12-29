<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { useI18n } from 'vue-i18n'
import { ElMessage } from 'element-plus'
import { listRealHospitals, type RealHospital } from '../../api/realHospital'
import type { Hospital } from '../../api/hospital'
import HospitalMap from '../../components/HospitalMap.vue'
import {
  localizedHospitalAddress,
  localizedHospitalIntro,
  localizedHospitalName
} from '../../utils/hospital'
import { setSelectedBookingHospitalId } from '../../utils/bookingHospital'

interface GeoPoint {
  lat: number
  lng: number
}

const { t, locale } = useI18n()
const router = useRouter()

const hospitals = ref<RealHospital[]>([])
const loading = ref(true)
const loadError = ref('')
const locating = ref(false)
const hasLocation = ref(false)
const userLocation = ref<GeoPoint | null>(null)
const locationNote = ref('')
const activeGrade = ref('ALL')

const gradeOptions = computed(() => {
  const order = ['TERTIARY_A', 'TERTIARY_B', 'TERTIARY', 'SECONDARY_A', 'SECONDARY_B']
  const map = new Map<string, { code: string; labelZh: string; labelEn: string; count: number }>()
  for (const h of hospitals.value) {
    const existing = map.get(h.gradeCode)
    if (existing) {
      existing.count += 1
    } else {
      map.set(h.gradeCode, { code: h.gradeCode, labelZh: h.gradeLabelZh, labelEn: h.gradeLabelEn, count: 1 })
    }
  }
  return Array.from(map.values()).sort((a, b) => order.indexOf(a.code) - order.indexOf(b.code))
})

const filteredHospitals = computed(() =>
  activeGrade.value === 'ALL'
    ? hospitals.value
    : hospitals.value.filter((h) => h.gradeCode === activeGrade.value)
)

const nearestId = computed(() =>
  hasLocation.value ? filteredHospitals.value[0]?.id ?? null : null
)

async function loadHospitals(coords: GeoPoint | null, silent = false): Promise<void> {
  loading.value = true
  loadError.value = ''
  try {
    const res: any = await listRealHospitals(coords ? { lat: coords.lat, lng: coords.lng } : undefined)
    hospitals.value = res.list || []
    if (!coords) hasLocation.value = false
  } catch (e: any) {
    loadError.value = e?.message || t('portal.real.loadFailed')
    if (!silent) ElMessage.error(loadError.value)
  } finally {
    loading.value = false
  }
}

function locate(): void {
  if (!navigator.geolocation) {
    locationNote.value = t('portal.real.locationUnsupported')
    return
  }
  locating.value = true
  locationNote.value = ''
  navigator.geolocation.getCurrentPosition(
    async (position) => {
      const coords: GeoPoint = { lat: position.coords.latitude, lng: position.coords.longitude }
      userLocation.value = coords
      hasLocation.value = true
      try {
        await loadHospitals(coords, true)
        if (hospitals.value.length) locationNote.value = t('portal.real.locationReady')
      } finally {
        locating.value = false
      }
    },
    () => {
      locating.value = false
      hasLocation.value = false
      locationNote.value = t('portal.real.locationDenied')
      if (!hospitals.value.length) void loadHospitals(null, true)
    },
    { enableHighAccuracy: false, timeout: 8000, maximumAge: 300000 }
  )
}

function distanceText(h: RealHospital): string {
  const km = Number(h.distanceKm)
  if (!Number.isFinite(km)) return ''
  return t('portal.hospital.distanceKm', { km: km < 0.1 ? '< 0.1' : km.toFixed(1) })
}

function openHospital(h: Hospital | RealHospital): void {
  router.push(`/real-hospitals/${h.id}`)
}

/** 记住所选医院并跳到首页预约挂号（按该医院公开科室加载教学模拟号源）。 */
function bookHospital(h: RealHospital): void {
  setSelectedBookingHospitalId(h.id)
  router.push({ path: '/', query: { hospital: String(h.id) } })
}

onMounted(async () => {
  await loadHospitals(null)
  locate()
})
</script>

<template>
  <section class="real-page" data-testid="real-hospitals-page">
    <header class="real-hero">
      <div class="hero-copy">
        <span class="eyebrow">{{ t('portal.real.eyebrow') }}</span>
        <h1>{{ t('portal.real.title') }}</h1>
        <p>{{ t('portal.real.subtitle') }}</p>
      </div>
      <div class="hero-action">
        <el-button
          type="primary"
          size="large"
          round
          :loading="locating"
          data-testid="real-locate-btn"
          @click="locate"
        >
          {{ locating ? t('portal.hospital.locating') : (hasLocation ? t('portal.hospital.relocate') : t('portal.hospital.locate')) }}
        </el-button>
      </div>
    </header>

    <div class="reference-notice" role="note" data-testid="real-hospitals-disclaimer">
      <span class="notice-mark" aria-hidden="true">ⓘ</span>
      <span>{{ t('portal.real.disclaimer') }}</span>
    </div>

    <div class="location-strip" :class="{ ok: hasLocation, warn: !hasLocation && locationNote }">
      <span class="status-dot" aria-hidden="true"></span>
      <span>{{ hasLocation ? t('portal.real.locationReady') : (locationNote || t('portal.real.locateHint')) }}</span>
    </div>

    <div class="grade-bar" role="tablist" :aria-label="t('portal.real.gradeFilterLabel')">
      <button
        type="button"
        class="grade-chip"
        :class="{ active: activeGrade === 'ALL' }"
        data-testid="real-grade-ALL"
        @click="activeGrade = 'ALL'"
      >
        {{ t('common.all') }} <b>{{ hospitals.length }}</b>
      </button>
      <button
        v-for="g in gradeOptions"
        :key="g.code"
        type="button"
        class="grade-chip"
        :class="{ active: activeGrade === g.code }"
        :data-testid="`real-grade-${g.code}`"
        @click="activeGrade = g.code"
      >
        {{ locale === 'en-US' ? g.labelEn : g.labelZh }} <b>{{ g.count }}</b>
      </button>
      <router-link class="sim-link" to="/" data-testid="real-to-sim-link">
        {{ t('portal.real.toSimulated') }} →
      </router-link>
    </div>

    <div class="real-grid">
      <div class="map-panel">
        <HospitalMap
          :hospitals="filteredHospitals"
          :nearest-id="nearestId"
          :user-location="hasLocation ? userLocation : null"
          height="540px"
          @select="openHospital"
        />
      </div>

      <div v-loading="loading" class="real-list" data-testid="real-hospital-list">
        <div v-if="loadError && !hospitals.length && !loading" class="empty-state">
          <p>{{ loadError }}</p>
          <el-button type="primary" plain @click="loadHospitals(null)">{{ t('portal.hospital.retry') }}</el-button>
        </div>
        <div v-else-if="!loading && !filteredHospitals.length" class="empty-state">
          <p>{{ t('portal.real.empty') }}</p>
        </div>

        <article
          v-for="(h, index) in filteredHospitals"
          :key="h.id"
          class="real-card"
          :class="{ nearest: h.id === nearestId }"
          :data-testid="`real-hospital-card-${h.id}`"
          role="button"
          tabindex="0"
          @click="openHospital(h)"
          @keydown.enter="openHospital(h)"
        >
          <div class="card-top">
            <span class="rank">{{ String(index + 1).padStart(2, '0') }}</span>
            <div class="card-title">
              <strong>{{ localizedHospitalName(h, locale) }}</strong>
              <div class="tags">
                <span class="grade-tag" :class="`grade-${h.gradeCode}`">{{ locale === 'en-US' ? h.gradeLabelEn : h.gradeLabelZh }}</span>
                <span class="district">{{ h.district }}</span>
                <span v-if="h.id === nearestId" class="badge nearest" data-testid="real-nearest-badge">{{ t('portal.hospital.nearest') }}</span>
              </div>
            </div>
          </div>

          <p class="address">{{ localizedHospitalAddress(h, locale) }}</p>
          <p v-if="h.distanceKm != null" class="distance" data-testid="real-distance-text">{{ distanceText(h) }}</p>
          <p class="intro">{{ localizedHospitalIntro(h, locale) }}</p>

          <div class="card-foot">
            <span class="dept-count">{{ t('portal.real.deptCount', { count: h.departmentCount }) }}</span>
            <span class="card-actions">
              <button
                type="button"
                class="book-link"
                :data-testid="`real-book-hospital-${h.id}`"
                @click.stop="bookHospital(h)"
              >{{ t('portal.real.bookNow') }} →</button>
              <span class="cta">{{ t('portal.real.viewDetail') }} →</span>
            </span>
          </div>
        </article>
      </div>
    </div>

    <p class="demo-note">{{ t('portal.real.footerNote') }}</p>
  </section>
</template>

<style scoped>
.real-page { display: flex; flex-direction: column; gap: 14px; }
.real-hero {
  display: flex; align-items: flex-end; justify-content: space-between; gap: 18px; flex-wrap: wrap;
  padding: 26px 28px; border-radius: 26px; color: #fff;
  background:
    radial-gradient(circle at 88% 12%, rgba(253, 230, 138, 0.26), transparent 34%),
    linear-gradient(126deg, #073f4d 0%, #0a6268 56%, #0d887e 100%);
  box-shadow: 0 18px 40px rgba(7, 75, 80, 0.18);
}
.eyebrow { display: inline-block; font-size: 0.72em; font-weight: 800; letter-spacing: 0.14em; color: #ffe9b0; margin-bottom: 6px; }
.real-hero h1 { margin: 0 0 6px; font-size: clamp(1.5em, 2.7vw, 2.05em); line-height: 1.25; }
.real-hero p { margin: 0; max-width: 46em; color: #d8f3ee; font-size: 0.92em; line-height: 1.7; }
.hero-action :deep(.el-button) {
  --el-button-bg-color: #f8fffd; --el-button-border-color: #f8fffd; --el-button-text-color: #0b5f5c;
  --el-button-hover-bg-color: #e8fbf6; --el-button-hover-border-color: #e8fbf6; --el-button-hover-text-color: #084a48;
  font-weight: 800;
}
.reference-notice {
  display: flex; gap: 9px; align-items: flex-start; padding: 11px 14px; border-radius: 14px;
  border: 1px solid rgba(217, 119, 6, 0.35); background: rgba(254, 243, 199, 0.65); color: #7c4a03;
  font-size: 0.84em; line-height: 1.65;
}
.notice-mark { font-size: 1.05em; line-height: 1.4; }
.location-strip {
  display: flex; align-items: center; gap: 8px; padding: 9px 14px; border-radius: 12px;
  border: 1px solid var(--color-border); background: var(--color-surface); color: var(--color-text-2); font-size: 0.84em; line-height: 1.5;
}
.location-strip.ok { border-color: rgba(13, 148, 136, 0.35); background: rgba(13, 148, 136, 0.08); color: var(--color-brand-ink); }
.location-strip.warn { border-color: rgba(217, 119, 6, 0.35); background: rgba(245, 158, 11, 0.08); color: #92400e; }
.status-dot { width: 8px; height: 8px; border-radius: 50%; background: currentColor; flex: 0 0 auto; }
.grade-bar { display: flex; align-items: center; flex-wrap: wrap; gap: 8px; }
.grade-chip {
  display: inline-flex; align-items: center; gap: 6px; padding: 7px 13px; border-radius: 999px;
  border: 1px solid var(--color-border); background: var(--color-surface); color: var(--color-text-2);
  font-family: inherit; font-size: 0.82em; font-weight: 700; cursor: pointer; transition: all 0.15s ease;
}
.grade-chip b { font-size: 0.86em; opacity: 0.75; }
.grade-chip.active { border-color: var(--color-brand); background: var(--color-brand); color: #fff; }
.grade-chip.active b { opacity: 0.95; }
.sim-link { margin-left: auto; color: var(--color-text-2); font-size: 0.8em; font-weight: 700; text-decoration: none; }
.sim-link:hover { color: var(--color-brand-ink); }
.real-grid { display: grid; grid-template-columns: minmax(0, 1.08fr) minmax(0, 0.92fr); gap: 16px; align-items: start; }
.map-panel { position: sticky; top: 86px; }
.real-list { display: flex; flex-direction: column; gap: 12px; min-height: 220px; }
.real-card {
  position: relative; padding: 16px 18px; border-radius: 18px; border: 1.5px solid var(--color-border);
  background: var(--color-surface); box-shadow: 0 6px 18px rgba(15, 61, 58, 0.05); cursor: pointer;
  transition: border-color 0.16s ease, transform 0.16s ease, box-shadow 0.16s ease;
}
.real-card:hover, .real-card:focus-visible {
  outline: none; border-color: var(--color-brand-2); transform: translateY(-2px); box-shadow: 0 12px 26px rgba(15, 61, 58, 0.1);
}
.real-card.nearest::before {
  content: ""; position: absolute; left: 0; top: 16px; bottom: 16px; width: 4px; border-radius: 0 4px 4px 0; background: #d97706;
}
.card-top { display: flex; align-items: flex-start; gap: 10px; }
.rank {
  flex: 0 0 auto; width: 30px; height: 30px; display: grid; place-items: center; border-radius: 10px;
  background: var(--color-bg-soft); color: var(--color-brand-ink); font-size: 0.76em; font-weight: 800;
}
.card-title { min-width: 0; flex: 1; }
.card-title strong { display: block; font-size: 1em; line-height: 1.45; color: var(--color-text); }
.tags { display: flex; flex-wrap: wrap; align-items: center; gap: 5px; margin-top: 5px; }
.grade-tag { border-radius: 6px; padding: 1px 7px; font-size: 0.7em; font-weight: 800; background: rgba(13, 148, 136, 0.12); color: var(--color-brand-ink); }
.grade-tag.grade-TERTIARY_A { background: rgba(37, 99, 235, 0.12); color: #1d4ed8; }
.grade-tag.grade-TERTIARY_B { background: rgba(14, 116, 144, 0.14); color: #0e7490; }
.grade-tag.grade-TERTIARY { background: rgba(124, 58, 237, 0.12); color: #6d28d9; }
.grade-tag.grade-SECONDARY_A { background: rgba(217, 119, 6, 0.14); color: #b45309; }
.grade-tag.grade-SECONDARY_B { background: rgba(180, 83, 9, 0.14); color: #92400e; }
.district { font-size: 0.72em; font-weight: 700; color: var(--color-text-2); background: var(--color-bg-soft); border-radius: 6px; padding: 1px 6px; }
.badge.nearest { border-radius: 999px; padding: 1px 8px; font-size: 0.7em; font-weight: 800; white-space: nowrap; background: #fef3c7; color: #b45309; }
.address { margin: 10px 0 0; color: var(--color-text); font-size: 0.86em; line-height: 1.6; }
.distance { margin: 6px 0 0; display: inline-flex; align-items: center; padding: 2px 8px; border-radius: 8px; background: rgba(37, 99, 235, 0.08); color: #1d4ed8; font-size: 0.78em; font-weight: 800; }
.intro {
  margin: 8px 0 0; color: var(--color-text-2); font-size: 0.8em; line-height: 1.65;
  display: -webkit-box; -webkit-line-clamp: 2; -webkit-box-orient: vertical; overflow: hidden;
}
.card-foot {
  margin-top: 12px; padding-top: 10px; border-top: 1px dashed var(--color-border); display: flex;
  align-items: center; justify-content: space-between; gap: 10px; flex-wrap: wrap; font-size: 0.78em;
}
.dept-count { color: var(--color-text-2); font-weight: 650; }
.card-actions { display: inline-flex; align-items: center; flex-wrap: wrap; gap: 8px 12px; }
.book-link {
  border: 1px solid var(--color-brand); background: var(--color-brand); color: #fff; border-radius: 999px;
  padding: 4px 11px; font-family: inherit; font-size: 0.95em; font-weight: 800; cursor: pointer; transition: background 0.15s ease;
}
.book-link:hover { background: var(--color-brand-ink); border-color: var(--color-brand-ink); }
.cta { color: var(--color-brand-ink); font-weight: 800; }
.empty-state { padding: 28px 18px; border-radius: 18px; border: 1px dashed var(--color-border); background: var(--color-surface); text-align: center; color: var(--color-text-2); }
.demo-note { margin: 0; color: var(--color-text-2); font-size: 0.76em; line-height: 1.6; text-align: center; }
@media (max-width: 980px) { .real-grid { grid-template-columns: 1fr; } .map-panel { position: static; } }
@media (max-width: 640px) { .real-hero { padding: 20px 18px; border-radius: 20px; } .real-card { padding: 14px; } .sim-link { margin-left: 0; flex: 1 1 100%; } }
</style>
