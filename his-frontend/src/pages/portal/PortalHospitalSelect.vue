<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { useI18n } from 'vue-i18n'
import { ElMessage } from 'element-plus'
import { listPublicHospitals, type Hospital } from '../../api/hospital'
import { useHospitalStore } from '../../stores/hospital'
import HospitalMap from '../../components/HospitalMap.vue'
import {
  localizedHospitalAddress,
  localizedHospitalIntro,
  localizedHospitalName
} from '../../utils/hospital'

interface GeoPoint {
  lat: number
  lng: number
}

const { t, locale } = useI18n()
const router = useRouter()
const hospitalStore = useHospitalStore()

const hospitals = ref<Hospital[]>([])
const loading = ref(true)
const loadError = ref('')
const locating = ref(false)
const hasLocation = ref(false)
const userLocation = ref<GeoPoint | null>(null)
const locationNote = ref('')

const nearestId = computed(() => (hasLocation.value ? hospitals.value[0]?.id ?? null : null))
const currentId = computed(() => hospitalStore.selected?.id ?? null)

async function loadHospitals(coords: GeoPoint | null, silent = false): Promise<void> {
  loading.value = true
  loadError.value = ''
  try {
    const res: any = await listPublicHospitals(coords ? { lat: coords.lat, lng: coords.lng } : undefined)
    hospitals.value = res.list || []
    if (hospitals.value.length) hospitalStore.setList(hospitals.value)
    if (!coords) hasLocation.value = false
  } catch (e: any) {
    loadError.value = e?.message || t('portal.hospital.loadFailed')
    if (!silent) ElMessage.error(loadError.value)
  } finally {
    loading.value = false
  }
}

function locate(): void {
  if (!navigator.geolocation) {
    locationNote.value = t('portal.hospital.locationUnsupported')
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
        if (hospitals.value.length) locationNote.value = t('portal.hospital.locationReady')
      } finally {
        locating.value = false
      }
    },
    () => {
      locating.value = false
      hasLocation.value = false
      locationNote.value = t('portal.hospital.locationDenied')
      if (!hospitals.value.length) void loadHospitals(null, true)
    },
    { enableHighAccuracy: false, timeout: 8000, maximumAge: 300000 }
  )
}

function distanceText(h: Hospital): string {
  const km = Number(h.distanceKm)
  if (!Number.isFinite(km)) return ''
  return t('portal.hospital.distanceKm', { km: km < 0.1 ? '< 0.1' : km.toFixed(1) })
}

function openHospital(h: Hospital): void {
  hospitalStore.selectHospital(h)
  router.push(`/hospitals/${h.id}`)
}

onMounted(async () => {
  await loadHospitals(null)
  locate()
})
</script>

<template>
  <section class="campus-page" data-testid="hospital-select-page">
    <header class="campus-hero">
      <div class="hero-copy">
        <span class="eyebrow">CHENGDU · 成都多院区</span>
        <h1>{{ t('portal.hospital.selectTitle') }}</h1>
        <p>{{ t('portal.hospital.selectSub') }}</p>
      </div>
      <div class="hero-action">
        <el-button
          type="primary"
          size="large"
          round
          :loading="locating"
          data-testid="locate-btn"
          @click="locate"
        >
          {{ locating ? t('portal.hospital.locating') : (hasLocation ? t('portal.hospital.relocate') : t('portal.hospital.locate')) }}
        </el-button>
      </div>
    </header>

    <div class="location-strip" :class="{ ok: hasLocation, warn: !hasLocation && locationNote }" data-testid="location-status">
      <span class="status-dot" aria-hidden="true"></span>
      <span>{{ hasLocation ? t('portal.hospital.locationReady') : (locationNote || t('portal.hospital.locateHint')) }}</span>
    </div>

    <div class="campus-grid">
      <div class="map-panel">
        <HospitalMap
          :hospitals="hospitals"
          :selected-id="currentId"
          :nearest-id="nearestId"
          :user-location="hasLocation ? userLocation : null"
          height="540px"
          @select="openHospital"
        />
      </div>

      <div v-loading="loading" class="campus-list" data-testid="hospital-list">
        <div v-if="loadError && !hospitals.length && !loading" class="empty-state">
          <p>{{ loadError }}</p>
          <el-button type="primary" plain @click="loadHospitals(null)">{{ t('portal.hospital.retry') }}</el-button>
        </div>
        <div v-else-if="!loading && !hospitals.length" class="empty-state">
          <p>{{ t('portal.hospital.empty') }}</p>
        </div>

        <article
          v-for="(h, index) in hospitals"
          :key="h.id"
          class="campus-card"
          :class="{ selected: h.id === currentId, nearest: h.id === nearestId }"
          :data-testid="`hospital-card-${h.id}`"
          role="button"
          tabindex="0"
          @click="openHospital(h)"
          @keydown.enter="openHospital(h)"
        >
          <div class="card-top">
            <span class="rank">{{ String(index + 1).padStart(2, '0') }}</span>
            <div class="card-title">
              <strong>{{ localizedHospitalName(h, locale) }}</strong>
              <span class="district">{{ h.district }}</span>
            </div>
            <div class="badges">
              <span v-if="h.id === nearestId" class="badge nearest" data-testid="nearest-badge">{{ t('portal.hospital.nearest') }}</span>
              <span v-if="h.id === currentId" class="badge current">{{ t('portal.hospital.currentCampus') }}</span>
            </div>
          </div>

          <p class="address">{{ localizedHospitalAddress(h, locale) }}</p>
          <p v-if="h.distanceKm != null" class="distance" data-testid="distance-text">{{ distanceText(h) }}</p>
          <p class="intro">{{ localizedHospitalIntro(h, locale) }}</p>

          <div class="card-foot">
            <span class="phone">☎ {{ h.phone }}</span>
            <span class="cta">{{ t('portal.hospital.viewDetail') }} →</span>
          </div>
        </article>
      </div>
    </div>

    <p class="demo-note">{{ t('portal.hospital.demoNote') }}</p>
    <div class="real-crosslink">
      <span>{{ t('portal.real.crossLinkHint') }}</span>
      <router-link to="/real-hospitals" data-testid="select-to-real-hospitals">{{ t('portal.real.entry') }} →</router-link>
    </div>
  </section>
</template>

<style scoped>
.campus-page {
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.campus-hero {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 18px;
  flex-wrap: wrap;
  padding: 26px 28px;
  border-radius: 26px;
  background:
    radial-gradient(circle at 88% 12%, rgba(125, 211, 252, 0.28), transparent 34%),
    linear-gradient(126deg, #073f4d 0%, #0a6268 56%, #0d887e 100%);
  color: #fff;
  box-shadow: 0 18px 40px rgba(7, 75, 80, 0.18);
}

.eyebrow {
  display: inline-block;
  font-size: 0.72em;
  font-weight: 800;
  letter-spacing: 0.14em;
  color: #b7f5e9;
  margin-bottom: 6px;
}

.campus-hero h1 {
  margin: 0 0 6px;
  font-size: clamp(1.5em, 2.7vw, 2.05em);
  line-height: 1.25;
}

.campus-hero p {
  margin: 0;
  max-width: 40em;
  color: #d8f3ee;
  font-size: 0.92em;
  line-height: 1.7;
}

.hero-action :deep(.el-button) {
  --el-button-bg-color: #f8fffd;
  --el-button-border-color: #f8fffd;
  --el-button-text-color: #0b5f5c;
  --el-button-hover-bg-color: #e8fbf6;
  --el-button-hover-border-color: #e8fbf6;
  --el-button-hover-text-color: #084a48;
  font-weight: 800;
}

.location-strip {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 9px 14px;
  border-radius: 12px;
  border: 1px solid var(--color-border);
  background: var(--color-surface);
  color: var(--color-text-2);
  font-size: 0.84em;
  line-height: 1.5;
}

.location-strip.ok {
  border-color: rgba(13, 148, 136, 0.35);
  background: rgba(13, 148, 136, 0.08);
  color: var(--color-brand-ink);
}

.location-strip.warn {
  border-color: rgba(217, 119, 6, 0.35);
  background: rgba(245, 158, 11, 0.08);
  color: #92400e;
}

.status-dot {
  width: 8px;
  height: 8px;
  border-radius: 50%;
  background: currentColor;
  flex: 0 0 auto;
}

.campus-grid {
  display: grid;
  grid-template-columns: minmax(0, 1.08fr) minmax(0, 0.92fr);
  gap: 16px;
  align-items: start;
}

.map-panel {
  position: sticky;
  top: 86px;
}

.campus-list {
  display: flex;
  flex-direction: column;
  gap: 12px;
  min-height: 220px;
}

.campus-card {
  position: relative;
  padding: 16px 18px;
  border-radius: 18px;
  border: 1.5px solid var(--color-border);
  background: var(--color-surface);
  box-shadow: 0 6px 18px rgba(15, 61, 58, 0.05);
  cursor: pointer;
  transition: border-color 0.16s ease, transform 0.16s ease, box-shadow 0.16s ease;
}

.campus-card:hover,
.campus-card:focus-visible {
  outline: none;
  border-color: var(--color-brand-2);
  transform: translateY(-2px);
  box-shadow: 0 12px 26px rgba(15, 61, 58, 0.1);
}

.campus-card.selected {
  border-color: var(--color-brand);
  box-shadow: 0 10px 26px rgba(13, 148, 136, 0.14);
}

.campus-card.nearest::before {
  content: "";
  position: absolute;
  left: 0;
  top: 16px;
  bottom: 16px;
  width: 4px;
  border-radius: 0 4px 4px 0;
  background: #d97706;
}

.card-top {
  display: flex;
  align-items: flex-start;
  gap: 10px;
}

.rank {
  flex: 0 0 auto;
  width: 30px;
  height: 30px;
  display: grid;
  place-items: center;
  border-radius: 10px;
  background: var(--color-bg-soft);
  color: var(--color-brand-ink);
  font-size: 0.76em;
  font-weight: 800;
  letter-spacing: 0.02em;
}

.card-title {
  min-width: 0;
  flex: 1;
  display: flex;
  flex-wrap: wrap;
  align-items: baseline;
  gap: 4px 8px;
}

.card-title strong {
  font-size: 1.02em;
  line-height: 1.4;
  color: var(--color-text);
}

.district {
  font-size: 0.74em;
  font-weight: 700;
  color: var(--color-text-2);
  background: var(--color-bg-soft);
  border-radius: 6px;
  padding: 1px 6px;
}

.badges {
  display: flex;
  flex-wrap: wrap;
  gap: 5px;
  justify-content: flex-end;
}

.badge {
  border-radius: 999px;
  padding: 2px 8px;
  font-size: 0.7em;
  font-weight: 800;
  white-space: nowrap;
}

.badge.nearest {
  background: #fef3c7;
  color: #b45309;
}

.badge.current {
  background: rgba(13, 148, 136, 0.12);
  color: var(--color-brand-ink);
}

.address {
  margin: 10px 0 0;
  color: var(--color-text);
  font-size: 0.86em;
  line-height: 1.65;
}

.distance {
  margin: 6px 0 0;
  display: inline-flex;
  align-items: center;
  padding: 2px 8px;
  border-radius: 8px;
  background: rgba(37, 99, 235, 0.08);
  color: #1d4ed8;
  font-size: 0.78em;
  font-weight: 800;
}

.intro {
  margin: 8px 0 0;
  color: var(--color-text-2);
  font-size: 0.8em;
  line-height: 1.65;
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
}

.card-foot {
  margin-top: 12px;
  padding-top: 10px;
  border-top: 1px dashed var(--color-border);
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  flex-wrap: wrap;
  font-size: 0.78em;
}

.phone {
  color: var(--color-text-2);
  font-weight: 650;
}

.cta {
  color: var(--color-brand-ink);
  font-weight: 800;
}

.empty-state {
  padding: 28px 18px;
  border-radius: 18px;
  border: 1px dashed var(--color-border);
  background: var(--color-surface);
  text-align: center;
  color: var(--color-text-2);
}

.demo-note {
  margin: 0;
  color: var(--color-text-2);
  font-size: 0.76em;
  line-height: 1.6;
  text-align: center;
}

.real-crosslink {
  display: flex;
  align-items: center;
  justify-content: center;
  flex-wrap: wrap;
  gap: 8px 12px;
  padding: 10px 14px;
  border-radius: 14px;
  border: 1px dashed var(--color-border);
  background: var(--color-surface);
  color: var(--color-text-2);
  font-size: 0.8em;
}

.real-crosslink a {
  color: var(--color-brand-ink);
  font-weight: 800;
  text-decoration: none;
}

@media (max-width: 980px) {
  .campus-grid {
    grid-template-columns: 1fr;
  }
  .map-panel {
    position: static;
  }
}

@media (max-width: 640px) {
  .campus-hero {
    padding: 20px 18px;
    border-radius: 20px;
  }
  .campus-card {
    padding: 14px;
  }
  .badges {
    justify-content: flex-start;
  }
  .card-top {
    flex-wrap: wrap;
  }
}
</style>
