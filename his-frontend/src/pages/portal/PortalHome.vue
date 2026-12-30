<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useI18n } from 'vue-i18n'
import { ElMessage } from 'element-plus'
import { listRealHospitals, type RealHospital } from '../../api/realHospital'
import HospitalMap from '../../components/HospitalMap.vue'
import {
  localizedHospitalAddress,
  localizedHospitalIntro,
  localizedHospitalName,
} from '../../utils/hospital'
import { setSelectedBookingHospitalId } from '../../utils/bookingHospital'

interface GeoPoint {
  lat: number
  lng: number
}

const { t, locale } = useI18n()
const route = useRoute()
const router = useRouter()

// 公众端首页 = “离你最近的医院”：定位后按直线距离排序，并在地图上标出用户自己的位置；
// 点击某家医院才进入该医院的预约挂号页 /booking/:hospitalId。
const hospitals = ref<RealHospital[]>([])
const loading = ref(true)
const loadError = ref('')
const locating = ref(false)
const hasLocation = ref(false)
const userLocation = ref<GeoPoint | null>(null)
const locationError = ref('')

const nearestId = computed<number | null>(() => (hasLocation.value ? (hospitals.value[0]?.id ?? null) : null))
const nearestHospital = computed<RealHospital | null>(() =>
  nearestId.value == null ? null : hospitals.value.find((h) => h.id === nearestId.value) || null
)

function gradeLabel(h: RealHospital): string {
  return locale.value === 'en-US' ? (h.gradeLabelEn || h.gradeLabelZh) : h.gradeLabelZh
}
function distanceText(h: RealHospital): string {
  const km = Number(h.distanceKm)
  if (!Number.isFinite(km)) return ''
  return t('portal.hospital.distanceKm', { km: km < 0.1 ? '< 0.1' : km.toFixed(1) })
}

async function loadHospitals(coords: GeoPoint | null, silent = false): Promise<void> {
  loading.value = true
  loadError.value = ''
  try {
    const res: any = await listRealHospitals(coords ? { lat: coords.lat, lng: coords.lng } : undefined)
    hospitals.value = res.list || []
  } catch (e: any) {
    loadError.value = e?.message || t('portal.real.loadFailed')
    if (!silent) ElMessage.error(loadError.value)
  } finally {
    loading.value = false
  }
}

function locate(): void {
  if (!navigator.geolocation) {
    locationError.value = t('portal.nearby.locationUnsupported')
    return
  }
  locating.value = true
  locationError.value = ''
  navigator.geolocation.getCurrentPosition(
    async (position) => {
      const coords: GeoPoint = { lat: position.coords.latitude, lng: position.coords.longitude }
      userLocation.value = coords
      hasLocation.value = true
      try {
        await loadHospitals(coords, true)
      } finally {
        locating.value = false
      }
    },
    () => {
      locating.value = false
      hasLocation.value = false
      userLocation.value = null
      locationError.value = t('portal.nearby.locationDenied')
      if (!hospitals.value.length) void loadHospitals(null, true)
    },
    { enableHighAccuracy: false, timeout: 8000, maximumAge: 300000 }
  )
}

function openHospital(h: RealHospital): void {
  setSelectedBookingHospitalId(h.id)
  router.push(`/booking/${h.id}`)
}
function openDetail(h: RealHospital): void {
  router.push(`/real-hospitals/${h.id}`)
}

onMounted(async () => {
  // 兼容旧链接 /?hospital=6&realDepartment=1：直接进入对应医院的预约挂号页
  const legacyId = Number(route.query.hospital)
  if (Number.isFinite(legacyId) && legacyId > 0) {
    const query: Record<string, string> = {}
    const dept = Number(route.query.realDepartment)
    if (Number.isFinite(dept) && dept > 0) query.realDepartment = String(Math.trunc(dept))
    router.replace({ path: `/booking/${Math.trunc(legacyId)}`, query })
    return
  }
  await loadHospitals(null)
  locate()
})
</script>

<template>
  <section class="nearby-page" data-testid="nearby-hospitals-page">
    <header class="nearby-hero">
      <div class="hero-copy">
        <span class="eyebrow">{{ t('portal.nearby.eyebrow') }}</span>
        <h1>{{ t('portal.nearby.title') }}</h1>
        <p>{{ t('portal.nearby.subtitle') }}</p>
      </div>
      <div class="hero-actions">
        <el-button
          type="primary"
          size="large"
          round
          :loading="locating"
          data-testid="nearby-locate-btn"
          @click="locate"
        >
          {{ locating ? t('portal.hospital.locating') : (hasLocation ? t('portal.hospital.relocate') : t('portal.hospital.locate')) }}
        </el-button>
        <router-link class="hero-link" to="/real-hospitals" data-testid="nearby-real-link">
          {{ t('portal.real.entry') }} →
        </router-link>
      </div>
    </header>

    <div class="reference-notice" role="note" data-testid="nearby-disclaimer">
      <span class="notice-mark" aria-hidden="true">ⓘ</span>
      <span>{{ t('portal.nearby.disclaimer') }}</span>
    </div>

    <div class="location-strip" :class="{ ok: hasLocation, warn: !hasLocation && !locating && locationError }" data-testid="nearby-location-strip">
      <span class="status-dot" aria-hidden="true"></span>
      <span v-if="locating">{{ t('portal.hospital.locating') }}</span>
      <span v-else-if="hasLocation">{{ t('portal.nearby.locationReady') }}</span>
      <span v-else>{{ locationError || t('portal.nearby.locationHint') }}</span>
      <span v-if="hasLocation" class="user-legend">
        <i class="user-dot" aria-hidden="true"></i>{{ t('portal.hospital.you') }}
      </span>
    </div>

    <section v-if="nearestHospital" class="nearest-banner" data-testid="nearest-hospital-banner">
      <div class="nearest-copy">
        <span class="nearest-tag">{{ t('portal.nearby.nearestLabel') }}</span>
        <strong data-testid="nearest-hospital-name">{{ localizedHospitalName(nearestHospital, locale) }}</strong>
        <span class="nearest-meta">
          {{ gradeLabel(nearestHospital) }} · {{ distanceText(nearestHospital) }} · {{ localizedHospitalAddress(nearestHospital, locale) }}
        </span>
      </div>
      <div class="nearest-actions">
        <el-button type="primary" round data-testid="nearest-book-btn" @click="openHospital(nearestHospital)">
          {{ t('portal.nearby.enterBooking') }} →
        </el-button>
        <el-button round plain data-testid="nearest-detail-btn" @click="openDetail(nearestHospital)">
          {{ t('portal.nearby.viewHospital') }}
        </el-button>
      </div>
    </section>

    <div class="nearby-grid">
      <div class="map-panel">
        <div class="map-head">
          <h2>{{ t('portal.nearby.mapTitle') }}</h2>
          <span>{{ hasLocation ? t('portal.nearby.mapUserNote') : t('portal.hospital.locateHint') }}</span>
        </div>
        <HospitalMap
          :hospitals="hospitals"
          :nearest-id="nearestId"
          :user-location="hasLocation ? userLocation : null"
          height="520px"
          @select="openHospital"
        />
      </div>

      <div v-loading="loading" class="nearby-list" data-testid="nearby-hospital-list">
        <h2 class="list-title">{{ hasLocation ? t('portal.nearby.allHospitals') : t('portal.nearby.fallbackOrder') }}</h2>
        <div v-if="loadError && !hospitals.length && !loading" class="empty-state">
          <p>{{ loadError }}</p>
          <el-button type="primary" plain @click="loadHospitals(null)">{{ t('portal.hospital.retry') }}</el-button>
        </div>
        <div v-else-if="!loading && !hospitals.length" class="empty-state">
          <p>{{ t('portal.real.empty') }}</p>
        </div>
        <article
          v-for="(h, index) in hospitals"
          :key="h.id"
          class="nearby-card"
          :class="{ nearest: h.id === nearestId }"
          :data-testid="`nearby-hospital-card-${h.id}`"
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
                <span class="grade-tag" :class="`grade-${h.gradeCode}`">{{ gradeLabel(h) }}</span>
                <span class="district">{{ h.district }}</span>
                <span v-if="h.id === nearestId" class="nearest-badge" data-testid="nearby-nearest-badge">{{ t('portal.nearby.nearestLabel') }}</span>
              </div>
            </div>
            <span v-if="h.distanceKm != null" class="distance" data-testid="nearby-distance-text">{{ distanceText(h) }}</span>
          </div>
          <p class="address">{{ localizedHospitalAddress(h, locale) }}</p>
          <p class="intro">{{ localizedHospitalIntro(h, locale) }}</p>
          <div class="card-foot">
            <span class="dept-count">{{ t('portal.real.deptCount', { count: h.departmentCount }) }}</span>
            <span class="card-actions">
              <button type="button" class="detail-link" @click.stop="openDetail(h)">{{ t('portal.nearby.viewHospital') }}</button>
              <button
                type="button"
                class="book-link"
                :data-testid="`nearby-book-hospital-${h.id}`"
                @click.stop="openHospital(h)"
              >{{ t('portal.nearby.enterBooking') }} →</button>
            </span>
          </div>
        </article>
      </div>
    </div>

    <p class="footnote">{{ t('portal.nearby.footnote') }}</p>
  </section>
</template>

<style scoped>
.nearby-page { display: flex; flex-direction: column; gap: 14px; }
.nearby-hero {
  display: flex; align-items: flex-end; justify-content: space-between; gap: 18px; flex-wrap: wrap;
  padding: 26px 28px; border-radius: 26px; color: #fff;
  background:
    radial-gradient(circle at 88% 12%, rgba(253, 230, 138, 0.26), transparent 34%),
    linear-gradient(126deg, #073f4d 0%, #0a6268 56%, #0d887e 100%);
  box-shadow: 0 18px 40px rgba(7, 75, 80, 0.18);
}
.eyebrow { display: inline-block; font-size: 0.72em; font-weight: 800; letter-spacing: 0.14em; color: #ffe9b0; margin-bottom: 6px; }
.nearby-hero h1 { margin: 0 0 6px; font-size: clamp(1.5em, 2.7vw, 2.05em); line-height: 1.25; }
.nearby-hero p { margin: 0; max-width: 48em; color: #d8f3ee; font-size: 0.92em; line-height: 1.7; }
.hero-actions { display: flex; align-items: center; flex-wrap: wrap; gap: 10px; }
.hero-actions :deep(.el-button) {
  --el-button-bg-color: #f8fffd; --el-button-border-color: #f8fffd; --el-button-text-color: #0b5f5c;
  --el-button-hover-bg-color: #e8fbf6; --el-button-hover-border-color: #e8fbf6; --el-button-hover-text-color: #084a48;
  font-weight: 800;
}
.hero-link { color: #fff; font-size: 0.82em; font-weight: 800; text-decoration: none; white-space: nowrap; }
.hero-link:hover { text-decoration: underline; }
.reference-notice {
  display: flex; gap: 9px; align-items: flex-start; padding: 11px 14px; border-radius: 14px;
  border: 1px solid rgba(217, 119, 6, 0.35); background: rgba(254, 243, 199, 0.65); color: #7c4a03;
  font-size: 0.84em; line-height: 1.65;
}
.notice-mark { font-size: 1.05em; line-height: 1.4; }
.location-strip {
  display: flex; align-items: center; gap: 8px; flex-wrap: wrap; padding: 9px 14px; border-radius: 12px;
  border: 1px solid var(--color-border); background: var(--color-surface); color: var(--color-text-2); font-size: 0.84em; line-height: 1.5;
}
.location-strip.ok { border-color: rgba(13, 148, 136, 0.35); background: rgba(13, 148, 136, 0.08); color: var(--color-brand-ink); }
.location-strip.warn { border-color: rgba(217, 119, 6, 0.35); background: rgba(245, 158, 11, 0.08); color: #92400e; }
.status-dot { width: 8px; height: 8px; border-radius: 50%; background: currentColor; flex: 0 0 auto; }
.user-legend { margin-left: auto; display: inline-flex; align-items: center; gap: 5px; font-weight: 700; white-space: nowrap; }
.user-legend .user-dot { width: 10px; height: 10px; border-radius: 50%; background: #2563eb; border: 2px solid #fff; box-shadow: 0 2px 6px rgba(37, 99, 235, 0.45); display: inline-block; }
.nearest-banner {
  display: flex; align-items: center; justify-content: space-between; gap: 12px 18px; flex-wrap: wrap;
  padding: 14px 18px; border-radius: 18px; border: 1.5px solid rgba(217, 119, 6, 0.45);
  background: linear-gradient(120deg, rgba(254, 243, 199, 0.85), rgba(255, 255, 255, 0.9));
  box-shadow: 0 8px 22px rgba(217, 119, 6, 0.1);
}
.nearest-copy { display: flex; align-items: center; flex-wrap: wrap; gap: 6px 10px; min-width: 0; }
.nearest-tag { padding: 2px 10px; border-radius: 999px; background: #d97706; color: #fff; font-size: 0.76em; font-weight: 800; white-space: nowrap; }
.nearest-copy strong { font-size: 1.05em; color: var(--color-text); }
.nearest-meta { color: var(--color-text-2); font-size: 0.82em; line-height: 1.5; }
.nearest-actions { display: flex; align-items: center; gap: 8px; flex-wrap: wrap; }
.nearby-grid { display: grid; grid-template-columns: minmax(0, 1.05fr) minmax(0, 0.95fr); gap: 16px; align-items: start; }
.map-panel {
  position: sticky; top: 86px; padding: 14px 14px 12px; border-radius: 22px;
  border: 1px solid var(--color-border); background: var(--color-surface); box-shadow: 0 8px 22px rgba(15, 61, 58, 0.05);
}
.map-head { display: flex; align-items: baseline; justify-content: space-between; gap: 8px 14px; flex-wrap: wrap; margin: 0 4px 10px; }
.map-head h2 { margin: 0; font-size: 0.98em; color: var(--color-text); }
.map-head span { color: var(--color-text-2); font-size: 0.76em; line-height: 1.5; }
.nearby-list { display: flex; flex-direction: column; gap: 12px; min-height: 220px; }
.list-title { margin: 2px 2px 0; font-size: 0.92em; color: var(--color-text); }
.nearby-card {
  position: relative; padding: 15px 16px; border-radius: 18px; border: 1.5px solid var(--color-border);
  background: var(--color-surface); box-shadow: 0 6px 18px rgba(15, 61, 58, 0.05); cursor: pointer;
  transition: border-color 0.16s ease, transform 0.16s ease, box-shadow 0.16s ease;
}
.nearby-card:hover, .nearby-card:focus-visible {
  outline: none; border-color: var(--color-brand-2); transform: translateY(-2px); box-shadow: 0 12px 26px rgba(15, 61, 58, 0.1);
}
.nearby-card.nearest { border-color: rgba(217, 119, 6, 0.5); background: linear-gradient(180deg, rgba(255, 251, 235, 0.95), var(--color-surface) 46%); }
.nearby-card.nearest::before {
  content: ""; position: absolute; left: 0; top: 16px; bottom: 16px; width: 4px; border-radius: 0 4px 4px 0; background: #d97706;
}
.card-top { display: flex; align-items: flex-start; gap: 10px; }
.rank {
  flex: 0 0 auto; width: 30px; height: 30px; display: grid; place-items: center; border-radius: 10px;
  background: var(--color-bg-soft); color: var(--color-brand-ink); font-size: 0.76em; font-weight: 800;
}
.card-title { min-width: 0; flex: 1; }
.card-title strong { display: block; font-size: 0.98em; line-height: 1.45; color: var(--color-text); }
.tags { display: flex; flex-wrap: wrap; align-items: center; gap: 5px; margin-top: 5px; }
.grade-tag { border-radius: 6px; padding: 1px 7px; font-size: 0.7em; font-weight: 800; background: rgba(13, 148, 136, 0.12); color: var(--color-brand-ink); }
.grade-tag.grade-TERTIARY_A { background: rgba(37, 99, 235, 0.12); color: #1d4ed8; }
.grade-tag.grade-TERTIARY_B { background: rgba(14, 116, 144, 0.14); color: #0e7490; }
.grade-tag.grade-TERTIARY { background: rgba(124, 58, 237, 0.12); color: #6d28d9; }
.grade-tag.grade-SECONDARY_A { background: rgba(217, 119, 6, 0.14); color: #b45309; }
.grade-tag.grade-SECONDARY_B { background: rgba(180, 83, 9, 0.14); color: #92400e; }
.district { font-size: 0.72em; font-weight: 700; color: var(--color-text-2); background: var(--color-bg-soft); border-radius: 6px; padding: 1px 6px; }
.nearest-badge { border-radius: 999px; padding: 1px 8px; font-size: 0.7em; font-weight: 800; white-space: nowrap; background: #fef3c7; color: #b45309; }
.distance { flex: 0 0 auto; border-radius: 8px; padding: 3px 8px; background: rgba(37, 99, 235, 0.08); color: #1d4ed8; font-size: 0.76em; font-weight: 800; white-space: nowrap; }
.address { margin: 9px 0 0; color: var(--color-text); font-size: 0.85em; line-height: 1.6; }
.intro {
  margin: 7px 0 0; color: var(--color-text-2); font-size: 0.79em; line-height: 1.65;
  display: -webkit-box; -webkit-line-clamp: 2; -webkit-box-orient: vertical; overflow: hidden;
}
.card-foot {
  margin-top: 11px; padding-top: 9px; border-top: 1px dashed var(--color-border); display: flex;
  align-items: center; justify-content: space-between; gap: 10px; flex-wrap: wrap; font-size: 0.78em;
}
.dept-count { color: var(--color-text-2); font-weight: 650; }
.card-actions { display: inline-flex; align-items: center; flex-wrap: wrap; gap: 8px 10px; }
.detail-link { border: 0; background: transparent; color: var(--color-text-2); font-family: inherit; font-size: 0.95em; font-weight: 700; cursor: pointer; padding: 0; }
.detail-link:hover { color: var(--color-brand-ink); text-decoration: underline; }
.book-link {
  border: 1px solid var(--color-brand); background: var(--color-brand); color: #fff; border-radius: 999px;
  padding: 4px 11px; font-family: inherit; font-size: 0.95em; font-weight: 800; cursor: pointer; transition: background 0.15s ease;
}
.book-link:hover { background: var(--color-brand-ink); border-color: var(--color-brand-ink); }
.empty-state { padding: 28px 18px; border-radius: 18px; border: 1px dashed var(--color-border); background: var(--color-surface); text-align: center; color: var(--color-text-2); }
.footnote { margin: 0; color: var(--color-text-2); font-size: 0.76em; line-height: 1.6; text-align: center; }
@media (max-width: 980px) {
  .nearby-grid { grid-template-columns: 1fr; }
  .map-panel { position: static; }
}
@media (max-width: 640px) {
  .nearby-hero { padding: 20px 18px; border-radius: 20px; }
  .nearby-card { padding: 13px; }
  .user-legend { margin-left: 0; }
}
</style>
