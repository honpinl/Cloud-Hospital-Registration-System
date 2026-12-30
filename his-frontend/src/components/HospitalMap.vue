<script setup lang="ts">
import { computed, nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import type { Hospital } from '../api/hospital'
import { localizedHospitalName, shortHospitalName } from '../utils/hospital'

interface GeoPoint {
  lat: number
  lng: number
}

const props = withDefaults(defineProps<{
  hospitals: Hospital[]
  selectedId?: number | null
  nearestId?: number | null
  userLocation?: GeoPoint | null
  height?: string
}>(), {
  selectedId: null,
  nearestId: null,
  userLocation: null,
  height: '460px'
})

const emit = defineEmits<{
  (e: 'select', hospital: Hospital): void
}>()

const { t, locale } = useI18n()
const AMAP_KEY = String((import.meta as any).env?.VITE_AMAP_KEY || '').trim()
const AMAP_SECURITY = String((import.meta as any).env?.VITE_AMAP_SECURITY_CODE || '').trim()
const mapEl = ref<HTMLElement | null>(null)
const mapMode = ref<'loading' | 'amap' | 'fallback'>(AMAP_KEY ? 'loading' : 'fallback')
let amap: any = null
let map: any = null
let markers: any[] = []

let amapPromise: Promise<any> | null = null

function loadAmap(): Promise<any> {
  if (!AMAP_KEY) return Promise.reject(new Error('missing Amap key'))
  const existing = (window as any).AMap
  if (existing) return Promise.resolve(existing)
  if (amapPromise) return amapPromise
  amapPromise = new Promise((resolve, reject) => {
    if (AMAP_SECURITY) {
      (window as any)._AMapSecurityConfig = { securityJsCode: AMAP_SECURITY }
    }
    const script = document.createElement('script')
    script.src = `https://webapi.amap.com/maps?v=2.0&key=${encodeURIComponent(AMAP_KEY)}`
    script.async = true
    script.dataset.hisAmap = '1'
    const timer = window.setTimeout(() => {
      script.remove()
      amapPromise = null
      reject(new Error('Amap load timeout'))
    }, 9000)
    script.onload = () => {
      window.clearTimeout(timer)
      if ((window as any).AMap) {
        resolve((window as any).AMap)
      } else {
        script.remove()
        amapPromise = null
        reject(new Error('Amap unavailable'))
      }
    }
    script.onerror = () => {
      window.clearTimeout(timer)
      script.remove()
      amapPromise = null
      reject(new Error('Amap load failed'))
    }
    document.head.appendChild(script)
  })
  return amapPromise
}

async function initAmap(): Promise<void> {
  if (!AMAP_KEY) {
    mapMode.value = 'fallback'
    return
  }
  try {
    amap = await loadAmap()
    if (!mapEl.value) return
    map = new amap.Map(mapEl.value, {
      viewMode: '2d',
      zoom: 11,
      center: [104.212, 30.602],
      resizeEnable: true
    })
    mapMode.value = 'amap'
    await nextTick()
    map?.resize?.()
    renderAmapOverlay(true)
  } catch {
    amap = null
    map = null
    mapMode.value = 'fallback'
  }
}

function markerElement(h: Hospital, selected: boolean, nearest: boolean): HTMLElement {
  const el = document.createElement('button')
  el.type = 'button'
  el.className = 'his-amap-marker'
  el.setAttribute('aria-label', localizedHospitalName(h, locale.value))
  const border = selected ? '#0c7c76' : nearest ? '#d97706' : '#0c7c76'
  const bg = selected ? '#0c7c76' : '#ffffff'
  const color = selected ? '#ffffff' : '#0f3d3a'
  el.style.cssText = [
    'display:inline-flex', 'align-items:center', 'gap:5px', `border:2px solid ${border}`, `background:${bg}`,
    `color:${color}`, 'border-radius:999px', 'padding:5px 10px', 'font-size:12px', 'font-weight:800',
    'line-height:1.2', 'white-space:nowrap', 'box-shadow:0 6px 16px rgba(15,61,58,.24)',
    'cursor:pointer', 'font-family:inherit'
  ].join(';')
  const dot = document.createElement('span')
  dot.textContent = '●'
  dot.style.cssText = `color:${selected ? '#b7f5e9' : nearest ? '#d97706' : '#0c7c76'};font-size:10px;`
  const label = document.createElement('span')
  label.textContent = shortHospitalName(h, locale.value)
  el.append(dot, label)
  el.addEventListener('click', (event) => {
    event.stopPropagation()
    emit('select', h)
  })
  return el
}

function userElement(): HTMLElement {
  const wrap = document.createElement('div')
  wrap.dataset.testid = 'map-user-marker'
  wrap.setAttribute('aria-label', t('portal.hospital.you'))
  wrap.style.cssText = 'display:flex;flex-direction:column;align-items:center;gap:2px;pointer-events:none;'
  const dot = document.createElement('span')
  dot.textContent = '●'
  dot.style.cssText = 'width:18px;height:18px;line-height:18px;text-align:center;border-radius:50%;background:#2563eb;color:#fff;border:3px solid #fff;box-shadow:0 4px 12px rgba(37,99,235,.4);font-size:9px;'
  const label = document.createElement('span')
  label.textContent = t('portal.hospital.you')
  label.style.cssText = 'background:#1d4ed8;color:#fff;border-radius:6px;padding:1px 6px;font-size:11px;font-weight:700;white-space:nowrap;'
  wrap.append(dot, label)
  return wrap
}

function renderAmapOverlay(fit: boolean): void {
  if (mapMode.value !== 'amap' || !map || !amap) return
  if (markers.length) {
    map.remove(markers)
    markers = []
  }
  for (const h of props.hospitals) {
    const selected = h.id === props.selectedId
    const nearest = h.id === props.nearestId
    const marker = new amap.Marker({
      position: [h.longitude, h.latitude],
      content: markerElement(h, selected, nearest),
      title: localizedHospitalName(h, locale.value),
      zIndex: selected ? 130 : nearest ? 125 : 110,
      anchor: 'bottom-center'
    })
    map.add(marker)
    markers.push(marker)
  }
  if (props.userLocation) {
    const userMarker = new amap.Marker({
      position: [props.userLocation.lng, props.userLocation.lat],
      content: userElement(),
      zIndex: 140,
      anchor: 'center'
    })
    map.add(userMarker)
    markers.push(userMarker)
  }
  if (fit && markers.length) {
    map.setFitView(markers, false, [60, 60, 60, 60], 13)
  }
}

watch(
  () => [props.hospitals.map((h) => h.id).join(','), props.userLocation?.lat, props.userLocation?.lng],
  () => {
    if (mapMode.value === 'amap') renderAmapOverlay(true)
  }
)

watch(
  () => [props.selectedId, props.nearestId, locale.value],
  () => {
    if (mapMode.value === 'amap') renderAmapOverlay(false)
  }
)

// ---------- 无 Key / 加载失败时的院区分布示意图（可交互、可测试，不伪装成高德底图） ----------
const bounds = computed(() => {
  const points: GeoPoint[] = props.hospitals.map((h) => ({ lat: h.latitude, lng: h.longitude }))
  if (props.userLocation) points.push(props.userLocation)
  if (!points.length) {
    return { minLat: 30.52, maxLat: 30.68, minLng: 104.14, maxLng: 104.29 }
  }
  const lats = points.map((p) => p.lat)
  const lngs = points.map((p) => p.lng)
  let minLat = Math.min(...lats)
  let maxLat = Math.max(...lats)
  let minLng = Math.min(...lngs)
  let maxLng = Math.max(...lngs)
  const padLat = Math.max((maxLat - minLat) * 0.28, 0.018)
  const padLng = Math.max((maxLng - minLng) * 0.28, 0.018)
  minLat -= padLat; maxLat += padLat; minLng -= padLng; maxLng += padLng
  return { minLat, maxLat, minLng, maxLng }
})

function clamp(value: number, min: number, max: number): number {
  return Math.min(max, Math.max(min, value))
}

function pointStyle(point: GeoPoint, xRange = [8, 92], yRange = [13, 86]): Record<string, string> {
  const b = bounds.value
  const xRatio = (point.lng - b.minLng) / Math.max(b.maxLng - b.minLng, 0.0001)
  const yRatio = (point.lat - b.minLat) / Math.max(b.maxLat - b.minLat, 0.0001)
  return {
    left: `${clamp(xRange[0] + xRatio * (xRange[1] - xRange[0]), xRange[0], xRange[1])}%`,
    top: `${clamp(yRange[1] - yRatio * (yRange[1] - yRange[0]), yRange[0], yRange[1])}%`
  }
}

function markerStyle(h: Hospital): Record<string, string> {
  return pointStyle({ lat: h.latitude, lng: h.longitude })
}

function onFallbackMarker(h: Hospital): void {
  emit('select', h)
}

onMounted(() => {
  void initAmap()
})

onBeforeUnmount(() => {
  if (map) {
    map.destroy?.()
  }
  map = null
  amap = null
  markers = []
})
</script>

<template>
  <div class="hospital-map" :style="{ height }" data-testid="hospital-map">
    <div
      ref="mapEl"
      class="amap-canvas"
      :class="{ 'is-visible': mapMode === 'amap' }"
      data-testid="amap-canvas"
      :aria-label="t('portal.hospital.mapAria')"
    ></div>

    <div v-if="mapMode === 'loading'" class="map-state" data-testid="amap-loading">
      <span class="state-dot"></span>
      <span>{{ t('portal.hospital.mapLoading') }}</span>
    </div>

    <div v-else-if="mapMode === 'fallback'" class="fallback-map" role="group" :aria-label="t('portal.hospital.mapAria')">
      <div class="fallback-caption" data-testid="amap-fallback-note">{{ t('portal.hospital.mapFallback') }}</div>
      <div class="fallback-water" aria-hidden="true"></div>
      <div class="fallback-road road-h road-1" aria-hidden="true"></div>
      <div class="fallback-road road-h road-2" aria-hidden="true"></div>
      <div class="fallback-road road-v road-3" aria-hidden="true"></div>
      <div class="fallback-road road-v road-4" aria-hidden="true"></div>
      <div class="fallback-ring" aria-hidden="true"></div>
      <span class="map-label label-north">龙泉驿 · 北</span>
      <span class="map-label label-city">龙泉驿区</span>

      <button
        v-for="h in hospitals"
        :key="h.id"
        type="button"
        class="fallback-marker"
        :class="{ 'is-selected': h.id === selectedId, 'is-nearest': h.id === nearestId }"
        :style="markerStyle(h)"
        :data-testid="`hospital-marker-${h.id}`"
        :aria-label="localizedHospitalName(h, locale)"
        @click="onFallbackMarker(h)"
      >
        <span class="pin-dot" aria-hidden="true"></span>
        <span class="pin-label">{{ shortHospitalName(h, locale) }}</span>
        <span v-if="h.id === nearestId" class="pin-nearest">{{ t('portal.hospital.nearest') }}</span>
      </button>

      <div
        v-if="userLocation"
        class="fallback-user"
        :style="pointStyle(userLocation)"
        data-testid="map-user-marker"
        :title="t('portal.hospital.you')"
      >
        <span class="user-dot" aria-hidden="true"></span>
        <span class="user-label">{{ t('portal.hospital.you') }}</span>
      </div>

      <div class="fallback-legend">
        <span><i class="legend-dot normal"></i>{{ t('portal.hospital.campusLegend') }}</span>
        <span v-if="nearestId"><i class="legend-dot nearest"></i>{{ t('portal.hospital.nearest') }}</span>
        <span v-if="userLocation"><i class="legend-dot me"></i>{{ t('portal.hospital.you') }}</span>
      </div>
    </div>
  </div>
</template>

<style scoped>
.hospital-map {
  position: relative;
  width: 100%;
  overflow: hidden;
  border-radius: 22px;
  border: 1px solid var(--color-border);
  background: #e8f3f1;
  isolation: isolate;
}

.amap-canvas {
  position: absolute;
  inset: 0;
  opacity: 0;
  pointer-events: none;
  transition: opacity 0.2s ease;
}

.amap-canvas.is-visible {
  opacity: 1;
  pointer-events: auto;
}

.map-state {
  position: absolute;
  inset: 0;
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 10px;
  color: var(--color-text-2);
  background: linear-gradient(160deg, #edf7f4, #e7f0f7);
  font-weight: 650;
}

.state-dot {
  width: 10px;
  height: 10px;
  border-radius: 50%;
  background: var(--color-brand);
  animation: pulse 1.2s ease-in-out infinite;
}

@keyframes pulse {
  0%, 100% { opacity: 0.35; transform: scale(0.85); }
  50% { opacity: 1; transform: scale(1.1); }
}

.fallback-map {
  position: absolute;
  inset: 0;
  overflow: hidden;
  background:
    radial-gradient(circle at 75% 22%, rgba(125, 211, 252, 0.26), transparent 32%),
    radial-gradient(circle at 18% 80%, rgba(134, 239, 172, 0.24), transparent 36%),
    linear-gradient(150deg, #eff8f5 0%, #e8f2f1 48%, #e8f0f6 100%);
}

.fallback-map::before {
  content: "";
  position: absolute;
  inset: 0;
  background-image:
    linear-gradient(rgba(15, 61, 58, 0.05) 1px, transparent 1px),
    linear-gradient(90deg, rgba(15, 61, 58, 0.05) 1px, transparent 1px);
  background-size: 44px 44px;
  mask-image: linear-gradient(180deg, rgba(0, 0, 0, 0.7), rgba(0, 0, 0, 0.35));
}

.fallback-caption {
  position: absolute;
  top: 12px;
  left: 12px;
  right: 12px;
  z-index: 6;
  padding: 8px 12px;
  border-radius: 12px;
  background: rgba(255, 255, 255, 0.88);
  color: #4a5d63;
  font-size: 0.74em;
  line-height: 1.5;
  box-shadow: 0 4px 14px rgba(15, 61, 58, 0.08);
  backdrop-filter: blur(6px);
}

.fallback-water {
  position: absolute;
  right: -12%;
  top: -14%;
  width: 46%;
  height: 42%;
  border-radius: 48% 52% 58% 42%;
  background: rgba(147, 197, 253, 0.25);
  transform: rotate(-16deg);
}

.fallback-road {
  position: absolute;
  background: rgba(255, 255, 255, 0.88);
  box-shadow: 0 0 0 1px rgba(15, 61, 58, 0.05);
}

.road-h { height: 10px; left: -5%; right: -5%; }
.road-v { width: 10px; top: -5%; bottom: -5%; }
.road-1 { top: 32%; transform: rotate(-4deg); }
.road-2 { top: 68%; transform: rotate(3deg); }
.road-3 { left: 29%; transform: rotate(7deg); }
.road-4 { left: 70%; transform: rotate(-9deg); }

.fallback-ring {
  position: absolute;
  left: 50%;
  top: 52%;
  width: 44%;
  aspect-ratio: 1;
  transform: translate(-50%, -50%);
  border: 2px dashed rgba(13, 148, 136, 0.22);
  border-radius: 50%;
}

.map-label {
  position: absolute;
  color: rgba(15, 61, 58, 0.42);
  font-size: 0.74em;
  font-weight: 700;
  letter-spacing: 0.1em;
  pointer-events: none;
}

.label-north { top: 58px; right: 18px; }
.label-city { left: 22px; bottom: 58px; }

.fallback-marker {
  position: absolute;
  z-index: 7;
  transform: translate(-50%, -50%);
  display: inline-flex;
  align-items: center;
  gap: 5px;
  padding: 6px 10px;
  border-radius: 999px;
  border: 2px solid #0c7c76;
  background: #fff;
  color: #0f3d3a;
  font-size: 0.78em;
  font-weight: 800;
  font-family: inherit;
  white-space: nowrap;
  cursor: pointer;
  box-shadow: 0 8px 20px rgba(15, 61, 58, 0.18);
  transition: transform 0.16s ease, box-shadow 0.16s ease, background 0.16s ease;
}

.fallback-marker:hover {
  transform: translate(-50%, -50%) translateY(-2px);
  box-shadow: 0 12px 24px rgba(15, 61, 58, 0.24);
}

.fallback-marker.is-selected {
  background: #0c7c76;
  color: #fff;
}

.fallback-marker.is-nearest {
  border-color: #d97706;
  box-shadow: 0 8px 22px rgba(217, 119, 6, 0.25);
}

.fallback-marker.is-nearest.is-selected {
  background: #0c7c76;
  border-color: #0c7c76;
}

.pin-dot {
  width: 8px;
  height: 8px;
  border-radius: 50%;
  background: currentColor;
  flex: 0 0 auto;
}

.pin-nearest {
  font-size: 0.8em;
  font-weight: 700;
  padding: 1px 6px;
  border-radius: 999px;
  background: #fef3c7;
  color: #b45309;
}

.fallback-marker.is-selected .pin-nearest {
  background: rgba(255, 255, 255, 0.2);
  color: #fff;
}

.fallback-user {
  position: absolute;
  z-index: 8;
  transform: translate(-50%, -50%);
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 2px;
  pointer-events: none;
}

.user-dot {
  width: 16px;
  height: 16px;
  border-radius: 50%;
  background: #2563eb;
  border: 3px solid #fff;
  box-shadow: 0 0 0 6px rgba(37, 99, 235, 0.16);
}

.user-label {
  padding: 1px 6px;
  border-radius: 6px;
  background: #1d4ed8;
  color: #fff;
  font-size: 0.66em;
  font-weight: 700;
  white-space: nowrap;
}

.fallback-legend {
  position: absolute;
  left: 12px;
  bottom: 12px;
  z-index: 6;
  display: flex;
  flex-wrap: wrap;
  gap: 6px 12px;
  padding: 6px 10px;
  border-radius: 10px;
  background: rgba(255, 255, 255, 0.88);
  color: #4a5d63;
  font-size: 0.68em;
  font-weight: 650;
  backdrop-filter: blur(6px);
}

.fallback-legend span {
  display: inline-flex;
  align-items: center;
  gap: 5px;
}

.legend-dot {
  width: 8px;
  height: 8px;
  border-radius: 50%;
  display: inline-block;
}

.legend-dot.normal { background: #0c7c76; }
.legend-dot.nearest { background: #d97706; }
.legend-dot.me { background: #2563eb; }

@media (max-width: 560px) {
  .fallback-caption { font-size: 0.68em; }
  .fallback-marker { font-size: 0.7em; padding: 5px 8px; }
  .fallback-legend { font-size: 0.64em; }
}
</style>
