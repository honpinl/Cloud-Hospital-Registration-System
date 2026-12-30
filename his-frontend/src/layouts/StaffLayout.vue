<script setup lang="ts">
import { computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useI18n } from 'vue-i18n'
import { ElMessage } from 'element-plus'
import { useAuthStore } from '../stores/auth'
import { staffLogout } from '../api/auth'

const { t } = useI18n()
const route = useRoute()
const router = useRouter()
const auth = useAuthStore()

const menuPathMap: Record<string, string> = {
  'admin.staff': '/staff/admin/staff',
  'admin.roles': '/staff/admin/roles',
  'admin.logs': '/staff/admin/logs',
  'admin.dashboard': '/staff/admin/dashboard',
  'admin.schedules': '/staff/admin/schedules',
  'admin.tech-items': '/staff/admin/tech-items',
  'cashier.schedules': '/staff/cashier/schedules',
  'cashier.patients': '/staff/cashier/patients',
  'cashier.registration': '/staff/cashier/registration',
  'cashier.settlements': '/staff/cashier/settlements',
  'cashier.refunds': '/staff/cashier/refunds',
  'cashier.receipts': '/staff/cashier/receipts',
  'cashier.replacements': '/staff/cashier/replacements',
  'doctor.workbench': '/staff/doctor/workbench',
  'doctor.summaries': '/staff/doctor/summaries',
  'reports.center': '/staff/reports',
  'tech.workbench': '/staff/tech/workbench',
  'pharmacy.workbench': '/staff/pharmacy/workbench',
  'pharmacist.review': '/staff/pharmacy/reviews'
}

const menuIconMap: Record<string, string> = {
  'admin.staff': '人',
  'admin.roles': '角',
  'admin.logs': '审',
  'admin.dashboard': '图',
  'admin.schedules': '班',
  'admin.tech-items': '项',
  'cashier.schedules': '源',
  'cashier.patients': '档',
  'cashier.registration': '挂',
  'cashier.settlements': '收',
  'cashier.refunds': '退',
  'cashier.receipts': '据',
  'cashier.replacements': '替',
  'doctor.workbench': '医',
  'doctor.summaries': '结',
  'reports.center': '报',
  'tech.workbench': '技',
  'pharmacy.workbench': '药',
  'pharmacist.review': '审'
}

const menuItems = computed(() =>
  auth.menus
    .filter((code) => menuPathMap[code])
    .map((code) => ({ code, path: menuPathMap[code], icon: menuIconMap[code] || '·', label: t(`staff.menu.${code}`) }))
)

const initial = computed(() => (auth.staffUser?.nameZh || auth.staffUser?.loginName || '?').slice(0, 1))

const currentTitle = computed(() => {
  const item = menuItems.value.find((m) => m.path === route.path)
  if (item) return item.label
  if (route.name === 'outpatient-consultation') return t('outpatient.consultation.title')
  if (route.path === '/staff/placeholder') return auth.staffUser?.roleNameZh || t('common.staff')
  return t('common.staff')
})

const departmentName = computed(() => auth.staffUser?.departmentNameZh || '')

async function logout() {
  try {
    await staffLogout()
  } catch {
    // 令牌过期时仍清理本地登录态
  }
  auth.clearStaff()
  ElMessage.success(t('common.success'))
  router.push('/staff/login')
}
</script>

<template>
  <div class="staff-shell">
    <aside class="staff-sidebar">
      <div class="s-brand">
        <span class="brand-mark">
          <svg viewBox="0 0 24 24" fill="none" aria-hidden="true">
            <path d="M9 3.5h6v5.5h5.5v6H15v5.5H9V15H3.5V9H9V3.5Z" fill="currentColor" />
          </svg>
        </span>
        <span>
          <b>{{ t('common.hospitalName') }}</b>
          <small>{{ t('common.staff') }}</small>
        </span>
      </div>

      <div class="s-role-card">
        <div class="sr-top">
          <span class="sr-badge">{{ initial }}</span>
          <div>
            <b>{{ auth.staffUser?.roleNameZh }}</b>
            <small>{{ auth.staffUser?.nameZh }}<template v-if="departmentName"> · {{ departmentName }}</template></small>
          </div>
        </div>
      </div>

      <div class="s-navlabel">WORKSPACE</div>
      <nav class="s-nav">
        <router-link
          v-for="item in menuItems"
          :key="item.code + item.path"
          :to="item.path"
          class="s-nav-item"
          :class="{ active: route.path === item.path }"
        >
          <span class="ni">{{ item.icon }}</span>
          <span>{{ item.label }}</span>
        </router-link>
      </nav>

      <div class="s-sidebar-foot">
        <div class="s-user">
          <span class="avatar">{{ initial }}</span>
          <div>
            <div class="su-name">{{ auth.staffUser?.nameZh }}</div>
            <div class="su-un">@{{ auth.staffUser?.loginName }}</div>
          </div>
        </div>
        <div class="s-foot-actions">
          <button type="button" @click="router.push('/')">{{ t('common.portal') }}</button>
          <button type="button" @click="logout">{{ t('common.logoutShort') }}</button>
        </div>
      </div>
    </aside>

    <div class="staff-body">
      <header class="staff-topbar">
        <div>
          <h1>{{ currentTitle }}</h1>
          <p>{{ auth.staffUser?.roleNameZh }}<template v-if="departmentName"> · {{ departmentName }}</template></p>
        </div>
        <div class="staff-top-right">
          <span class="staff-chip">{{ auth.staffUser?.nameZh }} · {{ auth.staffUser?.roleNameZh }}</span>
          <button type="button" class="top-btn" @click="logout">{{ t('common.logout') }}</button>
        </div>
      </header>
      <main class="staff-main">
        <router-view />
      </main>
    </div>
  </div>
</template>

<style scoped>
.staff-shell {
  display: grid;
  grid-template-columns: 244px minmax(0, 1fr);
  min-height: 100vh;
  background: var(--color-bg-page);
}

.staff-sidebar {
  background: linear-gradient(180deg, #0b2435 0%, #102d3d 56%, #0d2938 100%);
  color: #dbe9ef;
  display: flex;
  flex-direction: column;
  padding: 22px 15px 18px;
  position: sticky;
  top: 0;
  height: 100vh;
  overflow-y: auto;
}

.s-brand {
  display: flex;
  align-items: center;
  gap: 11px;
  padding: 0 7px 18px;
  border-bottom: 1px solid rgba(255, 255, 255, 0.09);
  margin-bottom: 14px;
}

.s-brand .brand-mark {
  background: linear-gradient(145deg, #0f9088, #0e6e9c);
  width: 40px;
  height: 40px;
  border-radius: 12px;
  box-shadow: 0 8px 18px rgba(0, 0, 0, 0.2);
}

.s-brand b {
  display: block;
  font-size: 17px;
  color: #fff;
  letter-spacing: 0.04em;
}

.s-brand small {
  display: block;
  color: #89a9b9;
  font-size: 10px;
  letter-spacing: 0.08em;
  margin-top: 3px;
}

.s-role-card {
  margin: 0 3px 14px;
  padding: 12px 12px 11px;
  border-radius: 14px;
  background: rgba(255, 255, 255, 0.06);
  border: 1px solid rgba(255, 255, 255, 0.08);
}

.sr-top {
  display: flex;
  align-items: center;
  gap: 9px;
}

.sr-badge {
  width: 32px;
  height: 32px;
  border-radius: 10px;
  display: grid;
  place-items: center;
  background: rgba(83, 214, 193, 0.15);
  color: #83ead9;
  font-weight: 800;
  font-size: 13px;
  flex: 0 0 auto;
}

.s-role-card b {
  display: block;
  font-size: 12.5px;
  color: #eaf8f9;
  font-weight: 700;
}

.s-role-card small {
  display: block;
  font-size: 10.5px;
  color: #8fb0bf;
  margin-top: 2px;
}

.s-navlabel {
  font-size: 10px;
  letter-spacing: 0.15em;
  color: #6f94a5;
  font-weight: 700;
  margin: 6px 12px 7px;
}

.s-nav {
  display: flex;
  flex-direction: column;
  gap: 4px;
}

.s-nav-item {
  display: flex;
  align-items: center;
  gap: 10px;
  width: 100%;
  color: #b9d0da;
  padding: 9px 11px;
  border-radius: 11px;
  font-size: 13.5px;
  font-weight: 600;
  transition: 0.14s;
  text-decoration: none;
}

.s-nav-item:hover {
  background: rgba(255, 255, 255, 0.06);
  color: #effbfa;
}

.s-nav-item.active {
  background: linear-gradient(90deg, rgba(28, 154, 143, 0.27), rgba(28, 154, 143, 0.08));
  color: #fff;
  box-shadow: inset 3px 0 0 #39cbb6;
}

.s-nav-item .ni {
  width: 26px;
  height: 26px;
  border-radius: 8px;
  display: grid;
  place-items: center;
  background: rgba(255, 255, 255, 0.055);
  font-size: 11px;
  font-weight: 800;
  color: #9fc7d4;
  flex: 0 0 auto;
}

.s-nav-item.active .ni {
  background: #168a84;
  color: #fff;
}

.s-sidebar-foot {
  margin-top: auto;
  padding-top: 16px;
}

.s-user {
  display: flex;
  align-items: center;
  gap: 9px;
  padding: 8px 4px 10px;
}

.avatar {
  width: 32px;
  height: 32px;
  border-radius: 10px;
  display: grid;
  place-items: center;
  background: linear-gradient(135deg, #276d86, #1a9a8e);
  color: #fff;
  font-weight: 800;
  font-size: 12px;
  flex: 0 0 auto;
}

.su-name {
  font-size: 12.5px;
  font-weight: 700;
  color: #eaf8f9;
}

.su-un {
  font-size: 10px;
  color: #7fa3b3;
  margin-top: 2px;
}

.s-foot-actions {
  display: flex;
  gap: 6px;
}

.s-foot-actions button {
  flex: 1;
  border: 1px solid rgba(255, 255, 255, 0.1);
  background: rgba(255, 255, 255, 0.05);
  color: #b7d0da;
  border-radius: 9px;
  padding: 7px 4px;
  font-size: 11px;
  font-weight: 650;
  cursor: pointer;
  font-family: inherit;
}

.s-foot-actions button:hover {
  background: rgba(255, 255, 255, 0.1);
  color: #fff;
}

.staff-body {
  min-width: 0;
  display: flex;
  flex-direction: column;
}

.staff-topbar {
  position: sticky;
  top: 0;
  z-index: 30;
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
  background: color-mix(in srgb, var(--color-surface) 93%, transparent);
  backdrop-filter: blur(12px);
  border-bottom: 1px solid var(--color-border);
  padding: 14px 22px;
}

.staff-topbar h1 {
  margin: 0;
  font-size: 19px;
  font-weight: 800;
  color: var(--color-text);
  line-height: 1.35;
}

.staff-topbar p {
  margin: 3px 0 0;
  color: var(--color-text-2);
  font-size: 12px;
}

.staff-top-right {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}

.staff-chip {
  font-size: 12px;
  font-weight: 700;
  color: var(--color-brand-ink);
  background: var(--color-bg-soft);
  border: 1px solid var(--color-border);
  border-radius: 999px;
  padding: 5px 12px;
}

.top-btn {
  border: 1px solid var(--color-border);
  background: var(--color-surface);
  color: var(--color-text);
  border-radius: 10px;
  padding: 6px 12px;
  font-size: 12px;
  font-weight: 700;
  cursor: pointer;
  font-family: inherit;
}

.top-btn:hover {
  border-color: var(--color-brand-2);
  color: var(--color-brand-ink);
}

.staff-main {
  padding: 18px 22px 40px;
  min-width: 0;
}

@media (max-width: 1000px) {
  .staff-shell {
    grid-template-columns: minmax(0, 1fr);
  }
  .staff-sidebar {
    position: relative;
    height: auto;
    padding: 14px 14px 12px;
  }
  .s-brand {
    padding-bottom: 12px;
    margin-bottom: 10px;
  }
  .s-role-card {
    display: none;
  }
  .s-nav {
    flex-direction: row;
    overflow-x: auto;
    gap: 5px;
    padding-bottom: 2px;
  }
  .s-nav-item {
    white-space: nowrap;
    width: auto;
    padding: 8px 11px;
  }
  .s-sidebar-foot {
    margin-top: 10px;
    padding-top: 0;
    display: flex;
    align-items: center;
    justify-content: space-between;
    gap: 10px;
    flex-wrap: wrap;
  }
  .s-user {
    padding: 4px;
  }
  .staff-main {
    padding: 14px 12px 36px;
  }
}
</style>
