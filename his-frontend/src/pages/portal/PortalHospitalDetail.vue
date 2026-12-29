<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useI18n } from 'vue-i18n'
import { getPublicHospital, type HospitalDetail } from '../../api/hospital'
import { useHospitalStore } from '../../stores/hospital'
import HospitalMap from '../../components/HospitalMap.vue'
import {
  amapNavigationUrl,
  localizedHospitalAddress,
  localizedHospitalIntro,
  localizedHospitalName
} from '../../utils/hospital'

const { t, locale } = useI18n()
const route = useRoute()
const router = useRouter()
const hospitalStore = useHospitalStore()

const detail = ref<HospitalDetail | null>(null)
const loading = ref(true)
const error = ref('')

const hospital = computed(() => detail.value?.hospital || null)
const announcements = computed(() => detail.value?.announcements || [])
const isCurrent = computed(() => !!hospital.value && hospitalStore.selected?.id === hospital.value.id)

async function load(): Promise<void> {
  loading.value = true
  error.value = ''
  detail.value = null
  try {
    const res: any = await getPublicHospital(String(route.params.id))
    const item = (res.list || [])[0] as HospitalDetail | undefined
    if (!item || !item.hospital) {
      error.value = t('portal.hospital.notFound')
      return
    }
    detail.value = item
  } catch (e: any) {
    error.value = e?.message || t('portal.hospital.loadFailed')
  } finally {
    loading.value = false
  }
}

function goRegister(): void {
  if (!hospital.value) return
  hospitalStore.selectHospital(hospital.value)
  router.push('/')
}

function goBack(): void {
  router.push('/hospitals')
}

onMounted(load)
watch(() => route.params.id, () => {
  void load()
})
</script>

<template>
  <section class="detail-page" data-testid="hospital-detail-page">
    <button type="button" class="back-link" data-testid="back-to-hospitals" @click="goBack">
      ← {{ t('portal.hospital.backToList') }}
    </button>

    <div v-if="loading" class="state-card" v-loading="true">
      <p>{{ t('portal.hospital.loading') }}</p>
    </div>

    <div v-else-if="error || !hospital" class="state-card" data-testid="hospital-detail-error">
      <h1>{{ t('portal.hospital.loadFailed') }}</h1>
      <p>{{ error || t('portal.hospital.notFound') }}</p>
      <div class="state-actions">
        <el-button type="primary" @click="load">{{ t('portal.hospital.retry') }}</el-button>
        <el-button @click="goBack">{{ t('portal.hospital.backToList') }}</el-button>
      </div>
    </div>

    <template v-else>
      <header class="detail-hero">
        <div class="hero-main">
          <div class="hero-tags">
            <span class="city-tag">成都 · {{ hospital.district }}</span>
            <span v-if="isCurrent" class="current-tag">{{ t('portal.hospital.currentCampus') }}</span>
          </div>
          <h1 data-testid="hospital-detail-name">{{ localizedHospitalName(hospital, locale) }}</h1>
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
          <el-button type="primary" size="large" round data-testid="go-register" @click="goRegister">
            {{ t('portal.hospital.goRegister') }} →
          </el-button>
          <a
            class="amap-btn"
            :href="amapNavigationUrl(hospital)"
            target="_blank"
            rel="noopener noreferrer"
            data-testid="open-amap"
          >
            {{ t('portal.hospital.openAmap') }} ↗
          </a>
          <el-button text @click="goBack">{{ t('portal.hospital.switchCampus') }}</el-button>
        </div>
      </header>

      <div class="detail-grid">
        <div class="map-card">
          <HospitalMap
            :hospitals="[hospital]"
            :selected-id="hospital.id"
            height="340px"
            @select="goRegister"
          />
          <p class="map-hint">{{ t('portal.hospital.demoNote') }}</p>
        </div>

        <div class="notice-panel" data-testid="hospital-announcements">
          <div class="panel-head">
            <div>
              <h2>{{ t('portal.hospital.announcementsTitle') }}</h2>
              <p>{{ t('portal.hospital.announcementCount', { count: announcements.length }) }}</p>
            </div>
            <span class="panel-mark" aria-hidden="true">✦</span>
          </div>

          <div v-if="!announcements.length" class="empty-notice">
            {{ t('portal.hospital.announcementsEmpty') }}
          </div>

          <div v-else class="notice-list">
            <article
              v-for="item in announcements"
              :key="item.id"
              class="notice-item"
              data-testid="announcement-item"
            >
              <div class="notice-meta">
                <span class="notice-cat" :class="`cat-${item.category}`">
                  {{ t(`portal.hospital.category.${item.category}`) }}
                </span>
                <time>{{ item.publishedAt }}</time>
              </div>
              <h3>{{ locale === 'en-US' ? item.titleEn : item.titleZh }}</h3>
              <p>{{ locale === 'en-US' ? item.contentEn : item.contentZh }}</p>
            </article>
          </div>
        </div>
      </div>
    </template>
  </section>
</template>

<style scoped>
.detail-page {
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.back-link {
  align-self: flex-start;
  border: 1px solid var(--color-border);
  background: var(--color-surface);
  color: var(--color-text-2);
  border-radius: 10px;
  padding: 7px 12px;
  font-family: inherit;
  font-size: 0.82em;
  font-weight: 700;
  cursor: pointer;
}

.back-link:hover {
  color: var(--color-brand-ink);
  border-color: var(--color-brand-2);
}

.state-card {
  min-height: 260px;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 10px;
  padding: 28px;
  text-align: center;
  border-radius: 22px;
  border: 1px solid var(--color-border);
  background: var(--color-surface);
  color: var(--color-text-2);
}

.state-card h1 {
  margin: 0;
  font-size: 1.15em;
  color: var(--color-text);
}

.state-card p {
  margin: 0;
  max-width: 34em;
  line-height: 1.7;
}

.state-actions {
  display: flex;
  gap: 8px;
  flex-wrap: wrap;
  justify-content: center;
}

.detail-hero {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  gap: 20px;
  flex-wrap: wrap;
  padding: 26px 28px;
  border-radius: 26px;
  background:
    radial-gradient(circle at 90% 18%, rgba(125, 211, 252, 0.25), transparent 34%),
    linear-gradient(128deg, #083f4d 0%, #0a6268 58%, #0e857f 100%);
  color: #fff;
  box-shadow: 0 18px 40px rgba(7, 75, 80, 0.18);
}

.hero-main {
  flex: 1 1 440px;
  min-width: 0;
}

.hero-tags {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
  margin-bottom: 8px;
}

.city-tag,
.current-tag {
  display: inline-flex;
  align-items: center;
  padding: 3px 9px;
  border-radius: 999px;
  font-size: 0.74em;
  font-weight: 800;
}

.city-tag {
  background: rgba(255, 255, 255, 0.15);
  color: #e2fffa;
}

.current-tag {
  background: #b7f5e9;
  color: #0b5f5c;
}

.detail-hero h1 {
  margin: 0 0 8px;
  font-size: clamp(1.5em, 2.8vw, 2.05em);
  line-height: 1.3;
}

.intro {
  margin: 0;
  max-width: 44em;
  color: #d8f3ee;
  font-size: 0.9em;
  line-height: 1.75;
}

.facts {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(220px, 1fr));
  gap: 8px 18px;
  margin-top: 16px;
}

.fact {
  display: flex;
  flex-direction: column;
  gap: 2px;
}

.fact-label {
  font-size: 0.72em;
  font-weight: 700;
  letter-spacing: 0.06em;
  color: #9eddd4;
}

.fact-value {
  font-size: 0.88em;
  line-height: 1.55;
  color: #fff;
}

.hero-actions {
  flex: 0 0 auto;
  display: flex;
  flex-direction: column;
  align-items: stretch;
  gap: 8px;
  min-width: 190px;
}

.hero-actions :deep(.el-button--primary) {
  --el-button-bg-color: #f8fffd;
  --el-button-border-color: #f8fffd;
  --el-button-text-color: #0b5f5c;
  --el-button-hover-bg-color: #e8fbf6;
  --el-button-hover-border-color: #e8fbf6;
  --el-button-hover-text-color: #084a48;
  font-weight: 800;
}

.amap-btn {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  padding: 10px 16px;
  border-radius: 999px;
  border: 1px solid rgba(255, 255, 255, 0.5);
  color: #fff;
  text-decoration: none;
  font-size: 0.86em;
  font-weight: 700;
  transition: background 0.15s ease;
}

.amap-btn:hover {
  background: rgba(255, 255, 255, 0.14);
}

.hero-actions :deep(.el-button.is-text) {
  color: #d8f3ee;
  font-weight: 700;
}

.detail-grid {
  display: grid;
  grid-template-columns: minmax(0, 0.9fr) minmax(0, 1.1fr);
  gap: 16px;
  align-items: start;
}

.map-card {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.map-hint {
  margin: 0;
  color: var(--color-text-2);
  font-size: 0.74em;
  line-height: 1.55;
}

.notice-panel {
  border-radius: 22px;
  border: 1px solid var(--color-border);
  background: var(--color-surface);
  padding: 18px 18px 8px;
  box-shadow: 0 8px 22px rgba(15, 61, 58, 0.05);
}

.panel-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 12px;
  padding-bottom: 12px;
  border-bottom: 1px solid var(--color-border);
}

.panel-head h2 {
  margin: 0 0 3px;
  font-size: 1.12em;
  color: var(--color-text);
}

.panel-head p {
  margin: 0;
  color: var(--color-text-2);
  font-size: 0.78em;
}

.panel-mark {
  width: 34px;
  height: 34px;
  display: grid;
  place-items: center;
  border-radius: 11px;
  background: var(--color-bg-soft);
  color: var(--color-brand-ink);
  font-weight: 900;
}

.notice-list {
  display: flex;
  flex-direction: column;
}

.notice-item {
  padding: 14px 2px;
  border-bottom: 1px dashed var(--color-border);
}

.notice-item:last-child {
  border-bottom: 0;
}

.notice-meta {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
  margin-bottom: 6px;
  color: var(--color-text-2);
  font-size: 0.74em;
}

.notice-cat {
  display: inline-flex;
  padding: 2px 8px;
  border-radius: 999px;
  font-weight: 800;
  background: rgba(13, 148, 136, 0.12);
  color: var(--color-brand-ink);
}

.notice-cat.cat-CLOSURE {
  background: rgba(220, 38, 38, 0.1);
  color: #b91c1c;
}

.notice-cat.cat-GUIDE {
  background: rgba(37, 99, 235, 0.1);
  color: #1d4ed8;
}

.notice-item h3 {
  margin: 0 0 6px;
  font-size: 0.98em;
  color: var(--color-text);
  line-height: 1.45;
}

.notice-item p {
  margin: 0;
  color: var(--color-text-2);
  font-size: 0.84em;
  line-height: 1.75;
  white-space: pre-line;
}

.empty-notice {
  padding: 26px 6px;
  text-align: center;
  color: var(--color-text-2);
  font-size: 0.86em;
}

@media (max-width: 980px) {
  .detail-grid {
    grid-template-columns: 1fr;
  }
  .detail-hero {
    padding: 20px 18px;
    border-radius: 20px;
  }
  .hero-actions {
    flex: 1 1 100%;
    flex-direction: row;
    flex-wrap: wrap;
    align-items: center;
    min-width: 0;
  }
}
</style>
