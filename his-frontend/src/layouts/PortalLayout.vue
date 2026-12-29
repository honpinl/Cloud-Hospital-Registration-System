<script setup lang="ts">
import { computed, onMounted } from 'vue'
import { useRouter, useRoute } from 'vue-router'
import { useI18n } from 'vue-i18n'
import { ElMessage } from 'element-plus'
import { useAuthStore } from '../stores/auth'
import { usePreferenceStore } from '../stores/preference'
import { useHospitalStore } from '../stores/hospital'
import { localizedHospitalName } from '../utils/hospital'
import { publicLogout } from '../api/auth'
import PortalAiAssistant from '../components/PortalAiAssistant.vue'

const { t, locale } = useI18n()
const router = useRouter()
const route = useRoute()
const auth = useAuthStore()
const pref = usePreferenceStore()
const hospitalStore = useHospitalStore()
const currentCampusName = computed(() =>
  hospitalStore.selected ? localizedHospitalName(hospitalStore.selected, locale.value) : t('portal.hospital.chooseCampus')
)

onMounted(() => {
  hospitalStore.ensureLoaded().catch(() => {
    // 院区列表加载失败不阻塞公众端主流程
  })
})

const navItems = [
  { path: '/', key: 'portal.nav.home' },
  { path: '/real-hospitals', key: 'portal.nav.realHospitals' },
  { path: '/my-registrations', key: 'portal.nav.myRegistrations' },
  { path: '/my-visits', key: 'portal.nav.myVisits' },
  { path: '/my-settlements', key: 'portal.nav.mySettlements' },
  { path: '/notifications', key: 'portal.nav.notifications' },
  { path: '/replacement-offers', key: 'portal.nav.replacementOffers' },
  { path: '/patients', key: 'portal.nav.patients' },
  { path: '/account', key: 'portal.nav.account' },
  { path: '/preferences', key: 'portal.nav.preferences' }
]

async function saveQuietly() {
  try {
    await pref.save()
  } catch {
    // 游客或网络异常时保留本地偏好，不打断页面操作
  }
}

async function onLanguageChange(event: Event) {
  pref.language = (event.target as HTMLSelectElement).value === 'en-US' ? 'en-US' : 'zh-CN'
  pref.applyDom()
  await saveQuietly()
}

async function onFontSizeChange(event: Event) {
  const value = (event.target as HTMLSelectElement).value
  pref.fontSize = ['standard', 'large', 'extra_large'].includes(value) ? value : 'standard'
  pref.applyDom()
  await saveQuietly()
}

async function toggleTheme() {
  pref.theme = pref.theme === 'light' ? 'dark' : 'light'
  pref.applyDom()
  await saveQuietly()
}

async function toggleElder() {
  pref.elderlyMode = !pref.elderlyMode
  pref.applyDom()
  await saveQuietly()
}

async function logout() {
  try {
    await publicLogout()
  } catch {
    // 令牌可能已过期，仍清理本地登录态
  }
  auth.clearPublic()
  ElMessage.success(t('common.success'))
  router.push('/')
}

function isActive(path: string) {
  if (path === '/') return route.path === '/'
  return route.path.startsWith(path)
}
</script>

<template>
  <div class="portal-shell">
    <header class="portal-header">
      <div class="portal-head-inner">
        <router-link class="portal-brand" to="/" aria-label="东软云医院">
          <span class="brand-mark">
            <svg viewBox="0 0 24 24" fill="none" aria-hidden="true">
              <path d="M9 3.5h6v5.5h5.5v6H15v5.5H9V15H3.5V9H9V3.5Z" fill="currentColor" />
            </svg>
          </span>
          <span>
            <b>{{ t('common.hospitalName') }}</b>
            <small>{{ t('common.portalSubtitle') }}</small>
          </span>
        </router-link>

        <nav class="portal-nav" :aria-label="t('common.portal')">
          <router-link
            v-for="item in navItems"
            :key="item.path"
            :to="item.path"
            class="nav-link"
            :class="{ active: isActive(item.path) }"
          >
            {{ t(item.key) }}
          </router-link>
        </nav>

        <div class="portal-tools">
          <router-link
            to="/hospitals"
            class="tool-campus"
            data-testid="header-campus-switch"
            :title="t('portal.hospital.switchCampus')"
          >
            <span class="tool-campus-pin" aria-hidden="true">⌖</span>
            <span class="tool-campus-name">{{ currentCampusName }}</span>
          </router-link>
          <select class="tool-select" :value="pref.language" :aria-label="t('common.language')" @change="onLanguageChange">
            <option value="zh-CN">中文</option>
            <option value="en-US">English</option>
          </select>
          <button
            type="button"
            class="tool-icon"
            :title="t('common.theme')"
            @click="toggleTheme"
          >
            {{ pref.theme === 'dark' ? '☀' : '☾' }}
            <span>{{ pref.theme === 'dark' ? t('portal.preferences.theme.light') : t('portal.preferences.theme.dark') }}</span>
          </button>
          <select class="tool-select" :value="pref.fontSize" :aria-label="t('common.fontSize')" @change="onFontSizeChange">
            <option value="standard">{{ t('portal.preferences.fontSize.standard') }}</option>
            <option value="large">{{ t('portal.preferences.fontSize.large') }}</option>
            <option value="extra_large">{{ t('portal.preferences.fontSize.extra_large') }}</option>
          </select>
          <button
            type="button"
            class="tool-icon"
            :class="{ 'is-on': pref.elderlyMode }"
            :aria-pressed="pref.elderlyMode"
            @click="toggleElder"
          >
            {{ t('common.elderlyShort') }}{{ pref.elderlyMode ? ' ✓' : '' }}
          </button>
          <template v-if="auth.isPublic">
            <span class="tool-user">{{ auth.publicAccount?.name }}</span>
            <button type="button" class="tool-icon" :title="t('common.logout')" @click="logout">
              {{ t('common.logoutShort') }}
            </button>
          </template>
          <template v-else>
            <button type="button" class="tool-login" @click="router.push('/login')">
              {{ t('common.login') }}
            </button>
          </template>
        </div>
      </div>
    </header>

    <main class="portal-main">
      <router-view />
    </main>

    <!-- P1 受控 AI 就医问答助手（FR-34）：仅挂载公众端布局，不进入员工端 -->
    <PortalAiAssistant />

    <footer class="portal-footer">
      <span>{{ t('portal.footer.text') }}</span>
      <button type="button" class="footer-link" @click="router.push('/staff/login')">{{ t('common.staffEntry') }}</button>
    </footer>
  </div>
</template>

<style scoped>
.portal-shell {
  min-height: 100vh;
  width: 100%;
  background:
    radial-gradient(900px 520px at 100% -5%, rgba(134, 214, 201, 0.22), transparent 68%),
    var(--color-bg-page);
  display: flex;
  flex-direction: column;
  transition: background 0.25s;
}

.portal-header {
  position: sticky;
  top: 0;
  z-index: 40;
  background: color-mix(in srgb, var(--color-surface) 91%, transparent);
  backdrop-filter: blur(16px);
  border-bottom: 1px solid var(--color-border);
}

.portal-head-inner {
  max-width: 1180px;
  margin: 0 auto;
  padding: 11px 20px;
  display: flex;
  align-items: center;
  gap: 14px;
  flex-wrap: wrap;
}

.portal-brand {
  display: flex;
  align-items: center;
  gap: 0.65em;
  color: var(--color-text);
  flex: 0 0 auto;
}

.portal-brand .brand-mark {
  width: 2.7em;
  height: 2.7em;
  border-radius: 0.85em;
}

.portal-brand b {
  display: block;
  font-size: 1.14em;
  line-height: 1.25;
  letter-spacing: 0.03em;
  font-weight: 800;
}

.portal-brand small {
  display: block;
  font-size: 0.64em;
  color: var(--color-text-2);
  letter-spacing: 0.11em;
  font-weight: 600;
}

.portal-nav {
  display: flex;
  flex-wrap: wrap;
  gap: 0.15em;
  align-items: center;
}

.portal-nav .nav-link {
  text-decoration: none;
  padding: 0.5em 0.74em;
  border-radius: 0.75em;
  color: var(--color-text-2);
  font-weight: 650;
  font-size: 0.9em;
  white-space: nowrap;
  transition: 0.15s;
}

.portal-nav .nav-link:hover {
  color: var(--color-brand);
  background: var(--color-bg-soft);
}

.portal-nav .nav-link.active {
  color: var(--color-brand-ink);
  background: var(--color-bg-soft);
  font-weight: 800;
}

.portal-tools {
  margin-left: auto;
  display: flex;
  align-items: center;
  gap: 0.4em;
  flex-wrap: wrap;
}

.tool-campus {
  display: inline-flex;
  align-items: center;
  gap: 0.35em;
  max-width: 13.5em;
  padding: 0.42em 0.7em;
  border: 1px solid rgba(12, 124, 118, 0.28);
  border-radius: 0.65em;
  background: var(--color-bg-soft);
  color: var(--color-brand-ink);
  text-decoration: none;
  font-size: 0.78em;
  font-weight: 800;
  white-space: nowrap;
  transition: border-color 0.15s ease, box-shadow 0.15s ease;
}

.tool-campus:hover {
  border-color: var(--color-brand-2);
  box-shadow: 0 4px 12px rgba(13, 148, 136, 0.14);
}

.tool-campus-pin {
  flex: 0 0 auto;
  color: var(--color-brand);
}

.tool-campus-name {
  overflow: hidden;
  text-overflow: ellipsis;
}

.tool-select {
  border: 1px solid var(--color-border);
  background: var(--color-surface);
  color: var(--color-text);
  padding: 0.42em 0.4em;
  border-radius: 0.65em;
  font-size: 0.78em;
  font-weight: 700;
  max-width: 6.6em;
  font-family: inherit;
}

.tool-icon {
  border: 1px solid var(--color-border);
  background: var(--color-surface);
  color: var(--color-text);
  border-radius: 0.65em;
  padding: 0.42em 0.62em;
  font-size: 0.8em;
  font-weight: 700;
  display: inline-flex;
  align-items: center;
  gap: 0.3em;
  cursor: pointer;
  font-family: inherit;
  white-space: nowrap;
}

.tool-icon:hover {
  border-color: var(--color-brand-2);
  color: var(--color-brand-ink);
}

.tool-icon.is-on {
  border-color: var(--color-brand-2);
  color: var(--color-brand-ink);
  background: var(--color-bg-soft);
}

.tool-user {
  font-size: 0.82em;
  font-weight: 700;
  color: var(--color-brand-ink);
  padding: 0 0.3em;
}

.tool-login {
  border: 0;
  border-radius: 0.65em;
  padding: 0.5em 0.9em;
  background: linear-gradient(135deg, #0c7c76, #0d9488);
  color: #fff;
  font-size: 0.82em;
  font-weight: 800;
  cursor: pointer;
  font-family: inherit;
  box-shadow: 0 6px 14px rgba(13, 148, 136, 0.22);
}

.portal-main {
  flex: 1;
  width: 100%;
  max-width: 1180px;
  margin: 0 auto;
  padding: 22px 16px 46px;
}

.portal-footer {
  border-top: 1px solid var(--color-border);
  padding: 16px 24px;
  color: var(--color-text-2);
  font-size: 0.76em;
  text-align: center;
  background: var(--color-surface);
  display: flex;
  flex-wrap: wrap;
  gap: 8px 14px;
  align-items: center;
  justify-content: center;
  line-height: 1.6;
}

.footer-link {
  border: 0;
  background: transparent;
  color: var(--color-brand);
  font-weight: 700;
  cursor: pointer;
  font-size: 1em;
  text-decoration: underline;
  font-family: inherit;
  padding: 0;
}

@media (max-width: 900px) {
  .portal-head-inner {
    padding: 10px 12px;
  }
  .portal-nav {
    order: 5;
    flex: 0 0 100%;
    flex-wrap: nowrap;
    overflow-x: auto;
    padding-bottom: 2px;
  }
  .portal-nav .nav-link {
    padding: 0.46em 0.64em;
    font-size: 0.84em;
  }
  .portal-main {
    padding: 16px 12px 40px;
  }
}

@media (max-width: 560px) {
  .portal-head-inner {
    padding: 10px 8px;
  }
  .portal-brand {
    flex: 1 1 100%;
    min-width: 0;
    max-width: 100%;
  }
  .portal-brand b,
  .portal-brand small {
    overflow-wrap: anywhere;
  }
  .portal-brand b {
    font-size: 1em;
  }
  .portal-brand .brand-mark {
    width: 2.3em;
    height: 2.3em;
  }
  .portal-tools {
    margin-left: 0;
    flex: 1 1 100%;
  }
  .tool-campus {
    max-width: 11em;
    font-size: 0.72em;
  }
  .tool-select {
    font-size: 0.72em;
  }
  .tool-icon {
    padding: 0.42em 0.5em;
    font-size: 0.74em;
  }
}
</style>
