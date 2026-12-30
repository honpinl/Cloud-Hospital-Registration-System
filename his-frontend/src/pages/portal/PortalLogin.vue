<script setup lang="ts">
import { computed, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useI18n } from 'vue-i18n'
import { ElMessage } from 'element-plus'
import { publicForgotPassword, publicLogin, publicRegister, staffForgotPassword, staffLogin } from '../../api/auth'
import { useAuthStore, defaultStaffPath } from '../../stores/auth'
import { usePreferenceStore } from '../../stores/preference'

const { t, locale } = useI18n()
const route = useRoute()
const router = useRouter()
const auth = useAuthStore()
const pref = usePreferenceStore()

const mode = ref<'public' | 'staff'>(route.query.mode === 'staff' ? 'staff' : 'public')
const authView = ref<'login' | 'register' | 'forgot'>('login')
const loading = ref(false)
const registering = ref(false)
const resetting = ref(false)
const error = ref('')
const form = reactive({ loginName: '', password: '' })
const forgotForm = reactive({ loginName: '', newPassword: '', confirmPassword: '' })
const registerForm = reactive({
  name: '', documentType: 'ID_CARD', documentNo: '', phone: '', gender: '', birthDate: '', email: '', password: '', confirmPassword: ''
})
const NAME_PATTERN = /^[\u4e00-\u9fa5A-Za-z0-9_.@·-]{2,50}$/
const PHONE_PATTERN = /^[0-9+\-\s]{5,20}$/
const ID_CARD_PATTERN = /^(?:\d{15}|\d{17}[\dXx])$/
const OTHER_DOCUMENT_PATTERN = /^[A-Za-z0-9-]{3,40}$/
const EMAIL_PATTERN = /^[^@\s]+@[^@\s]+\.[^@\s]+$/
// 公众端可安全回跳的站内路径（排除 /login 与 /staff 员工端，避免公众登录/注册后被员工端守卫弹回员工登录页）
const PUBLIC_REDIRECT_PATHS = ['/', '/booking', '/real-hospitals', '/my-registrations', '/my-visits', '/my-settlements', '/notifications', '/replacement-offers', '/patients', '/account', '/preferences']

function queryString(value: unknown): string {
  if (typeof value === 'string') return value
  if (Array.isArray(value)) {
    const first = value.find((item) => typeof item === 'string')
    return typeof first === 'string' ? first : ''
  }
  return ''
}

function isSafePublicRedirect(raw: string): boolean {
  if (!raw || !raw.startsWith('/') || raw.startsWith('//') || raw.includes('\\')) return false
  const path = raw.split(/[?#]/, 1)[0]
  return PUBLIC_REDIRECT_PATHS.some((base) => base === '/' ? path === '/' : path === base || path.startsWith(base + '/'))
}

function isSafeStaffRedirect(raw: string): boolean {
  if (!raw || raw.startsWith('//') || raw.includes('\\')) return false
  const path = raw.split(/[?#]/, 1)[0]
  if (path === '/staff/login') return false
  return path === '/staff' || path.startsWith('/staff/')
}

function publicRedirectTarget(fallback: string, afterRegister = false): string {
  const raw = queryString(route.query.redirect)
  if (!isSafePublicRedirect(raw)) return fallback
  // 注册后若来源只是首页，仍优先去“就诊人管理”查看自动建档结果
  if (afterRegister && raw.split(/[?#]/, 1)[0] === '/') return fallback
  return raw
}

function queryForMode(next: 'public' | 'staff'): Record<string, string> {
  const query: Record<string, string> = {}
  for (const [key, value] of Object.entries(route.query)) {
    const text = queryString(value)
    if (text) query[key] = text
  }
  query.mode = next
  if (next === 'public' && !isSafePublicRedirect(query.redirect || '')) delete query.redirect
  if (next === 'staff' && !isSafeStaffRedirect(query.redirect || '')) delete query.redirect
  return query
}

watch(() => route.query.mode, (m) => {
  mode.value = m === 'staff' ? 'staff' : 'public'
  authView.value = 'login'
  error.value = ''
})

function switchMode(next: 'public' | 'staff') {
  if (mode.value === next) return
  mode.value = next
  authView.value = 'login'
  form.password = ''
  error.value = ''
  router.replace({ path: '/login', query: queryForMode(next) })
}

function showRegister() {
  authView.value = 'register'
  error.value = ''
  form.password = ''
}

function showLogin() {
  authView.value = 'login'
  error.value = ''
  registerForm.password = ''
  registerForm.confirmPassword = ''
  forgotForm.newPassword = ''
  forgotForm.confirmPassword = ''
}

function showForgot() {
  authView.value = 'forgot'
  error.value = ''
  forgotForm.loginName = form.loginName.trim()
  forgotForm.newPassword = ''
  forgotForm.confirmPassword = ''
}

/** 忘记密码（教学演示）：无需短信/邮箱验证，凭登录名直接设置新密码。 */
async function submitForgot() {
  error.value = ''
  const loginName = forgotForm.loginName.trim()
  if (!loginName) {
    error.value = t('portal.login.loginNameRequired')
    return
  }
  if (forgotForm.newPassword.length < 6) {
    error.value = t('portal.login.passwordTooShort')
    return
  }
  if (forgotForm.newPassword.length > 64) {
    error.value = t('portal.login.passwordTooLong')
    return
  }
  if (forgotForm.newPassword !== forgotForm.confirmPassword) {
    error.value = t('portal.login.passwordMismatch')
    return
  }
  resetting.value = true
  try {
    if (mode.value === 'public') {
      await publicForgotPassword({ loginName, newPassword: forgotForm.newPassword })
    } else {
      await staffForgotPassword({ loginName, newPassword: forgotForm.newPassword })
    }
    form.loginName = loginName
    form.password = ''
    forgotForm.newPassword = ''
    forgotForm.confirmPassword = ''
    authView.value = 'login'
    ElMessage.success(t('portal.login.resetSuccess'))
  } catch (e: any) {
    error.value = e.message || t('common.failed')
  } finally {
    resetting.value = false
  }
}

async function submitRegister() {
  error.value = ''
  const name = registerForm.name.trim()
  const phone = registerForm.phone.trim()
  const documentNo = registerForm.documentNo.trim()
  const email = registerForm.email.trim()
  const birthDate = registerForm.birthDate.trim()
  if (!name) {
    error.value = t('portal.login.nameRequired')
    return
  }
  if (!NAME_PATTERN.test(name)) {
    error.value = t('portal.login.nameInvalid')
    return
  }
  if (!documentNo) {
    error.value = t('portal.login.documentNoRequired')
    return
  }
  const validDoc = registerForm.documentType === 'ID_CARD'
    ? ID_CARD_PATTERN.test(documentNo)
    : OTHER_DOCUMENT_PATTERN.test(documentNo)
  if (!validDoc) {
    error.value = t('portal.login.documentNoInvalid')
    return
  }
  if (!phone) {
    error.value = t('portal.login.phoneRequired')
    return
  }
  if (!PHONE_PATTERN.test(phone)) {
    error.value = t('portal.login.phoneInvalid')
    return
  }
  if (!registerForm.gender) {
    error.value = t('portal.login.genderRequired')
    return
  }
  if (birthDate) {
    const d = new Date(birthDate + 'T00:00:00')
    if (Number.isNaN(d.getTime()) || d.getTime() > Date.now()) {
      error.value = t('portal.login.birthDateInvalid')
      return
    }
  }
  if (email && !EMAIL_PATTERN.test(email)) {
    error.value = t('portal.login.emailInvalid')
    return
  }
  if (registerForm.password.length < 6) {
    error.value = t('portal.login.passwordTooShort')
    return
  }
  if (registerForm.password.length > 64) {
    error.value = t('portal.login.passwordTooLong')
    return
  }
  if (registerForm.password !== registerForm.confirmPassword) {
    error.value = t('portal.login.passwordMismatch')
    return
  }
  registering.value = true
  try {
    const res: any = await publicRegister({
      name,
      password: registerForm.password,
      phone,
      email: email || undefined,
      documentType: registerForm.documentType,
      documentNo,
      gender: registerForm.gender,
      birthDate: birthDate || undefined
    })
    const item = res.list[0]
    auth.setPublicLogin(item.token, item.account)
    pref.applyAccountPreference(item.account.preference)
    ElMessage.success(t('portal.login.registerSuccess'))
    router.replace(publicRedirectTarget('/patients', true))
  } catch (e: any) {
    error.value = e.message || t('common.failed')
  } finally {
    registering.value = false
  }
}

const quickAccounts = computed(() => {
  if (mode.value === 'public') {
    return [
      { loginName: 'public01', password: 'Patient@2026', title: locale.value === 'en-US' ? 'Wang Jianguo' : '王建国', note: t('login.demoPublic01Note') },
      { loginName: 'public02', password: 'Member@2026', title: locale.value === 'en-US' ? 'Li Mei' : '李梅', note: t('login.demoPublic02Note') }
    ]
  }
  return [
    { loginName: 'reg01', password: 'Cashier@2026', title: t('staff.admin.staff.role.REGISTRATION_CASHIER'), note: t('login.demoRegNote') },
    { loginName: 'root', password: 'Root@2026', title: t('staff.admin.staff.role.ROOT'), note: t('login.demoRootNote') },
    { loginName: 'doctor01', password: 'Doctor@2026', title: t('staff.admin.staff.role.OUTPATIENT_DOCTOR'), note: t('login.demoDoctorNote') }
  ]
})

async function submit() {
  error.value = ''
  if (!form.loginName || !form.password) {
    error.value = t('common.failed')
    return
  }
  loading.value = true
  try {
    if (mode.value === 'public') {
      const res: any = await publicLogin({ loginName: form.loginName.trim(), password: form.password })
      const item = res.list[0]
      auth.setPublicLogin(item.token, item.account)
      pref.applyAccountPreference(item.account.preference)
      ElMessage.success(t('portal.login.loginSuccess'))
      // 忽略员工端或非法 redirect，公共账号登录后始终留在公众端
      router.replace(publicRedirectTarget('/'))
    } else {
      const res: any = await staffLogin({ loginName: form.loginName.trim(), password: form.password })
      const user = res.list[0]
      auth.setStaffLogin(user.token, user)
      ElMessage.success(t('staff.login.loginSuccess'))
      const rawRedirect = queryString(route.query.redirect)
      const target = isSafeStaffRedirect(rawRedirect) ? rawRedirect : defaultStaffPath(user.menus)
      router.replace(target)
    }
  } catch (e: any) {
    error.value = e.message || t('common.failed')
  } finally {
    loading.value = false
  }
}

async function quickLogin(account: { loginName: string; password: string }) {
  form.loginName = account.loginName
  form.password = account.password
  await submit()
}

function guestBrowse() {
  router.push('/')
}
</script>

<template>
  <div class="login-screen">
    <div class="login-wrap">
      <section class="login-hero">
        <div class="brand">
          <span class="brand-mark">
            <svg viewBox="0 0 24 24" fill="none" aria-hidden="true">
              <path d="M9 3.5h6v5.5h5.5v6H15v5.5H9V15H3.5V9H9V3.5Z" fill="currentColor" />
            </svg>
          </span>
          <span class="brand-out">
            {{ t('common.hospitalName') }}
            <small>{{ t('login.heroBrandSub') }}</small>
          </span>
        </div>
        <h1>{{ t('login.heroTitle1') }}<br /><span>{{ t('login.heroTitle2') }}</span></h1>
        <p class="lead">{{ t('login.heroLead') }}</p>
        <div class="feature-list">
          <span>{{ t('login.feature1') }}</span>
          <span>{{ t('login.feature2') }}</span>
          <span>{{ t('login.feature3') }}</span>
          <span>{{ t('login.feature4') }}</span>
          <span>{{ t('login.feature5') }}</span>
        </div>
        <div class="login-pulse">
          <div class="pulse-art">
            <div class="heartring">＋</div>
            <div>
              <b>{{ t('login.pulseTitle') }}</b>
              <small>{{ t('login.pulseText') }}</small>
            </div>
          </div>
        </div>
      </section>

      <section class="login-card">
        <h2>{{ authView === 'forgot' ? t('portal.login.forgotTitle') : (mode === 'public' && authView === 'register' ? t('portal.login.register') : (mode === 'public' ? t('login.publicTitle') : t('login.staffTitle'))) }}</h2>
        <p class="login-sub">{{ authView === 'forgot' ? t('portal.login.forgotSub') : (mode === 'public' && authView === 'register' ? t('portal.login.registerSub') : (mode === 'public' ? t('login.publicSub') : t('login.staffSub'))) }}</p>

        <div class="login-tabs" role="tablist">
          <button type="button" :class="{ active: mode === 'public' }" @click="switchMode('public')">
            {{ t('login.tabPublic') }}
          </button>
          <button type="button" :class="{ active: mode === 'staff' }" @click="switchMode('staff')">
            {{ t('login.tabStaff') }}
          </button>
        </div>

        <template v-if="authView === 'forgot'">
          <form class="login-form forgot-form" autocomplete="off" data-testid="forgot-form" @submit.prevent="submitForgot">
            <p class="forgot-hint">{{ t('portal.login.resetHint') }}</p>
            <div class="field">
              <label for="forgot-username">{{ mode === 'public' ? t('login.usernamePublic') : t('login.usernameStaff') }}</label>
              <input
                id="forgot-username"
                v-model="forgotForm.loginName"
                class="input"
                name="forgot-username"
                autocomplete="username"
                :placeholder="mode === 'public' ? t('login.usernamePlaceholderPublic') : t('login.usernamePlaceholderStaff')"
              />
            </div>
            <div class="field">
              <label for="forgot-password">{{ t('portal.login.newPassword') }}</label>
              <input
                id="forgot-password"
                v-model="forgotForm.newPassword"
                class="input"
                name="forgot-password"
                type="password"
                autocomplete="new-password"
                maxlength="64"
                :placeholder="t('portal.login.passwordNewPlaceholder')"
              />
            </div>
            <div class="field">
              <label for="forgot-confirm">{{ t('portal.login.confirmPassword') }}</label>
              <input
                id="forgot-confirm"
                v-model="forgotForm.confirmPassword"
                class="input"
                name="forgot-confirm"
                type="password"
                autocomplete="new-password"
                maxlength="64"
                :placeholder="t('portal.login.confirmPasswordPlaceholder')"
              />
            </div>
            <div class="login-error" role="alert" data-testid="forgot-error">{{ error }}</div>
            <button id="forgot-submit" class="submit-btn" type="submit" :disabled="resetting">
              {{ resetting ? t('common.loading') : t('portal.login.resetBtn') }} →
            </button>
          </form>
          <button type="button" class="guest-browse" data-testid="back-to-login-from-forgot" @click="showLogin">{{ t('portal.login.backToLogin') }} →</button>
          <div class="login-foot">{{ t('portal.login.resetTip') }}</div>
        </template>

        <template v-else-if="mode === 'public' && authView === 'register'">
          <form class="login-form register-form" autocomplete="off" data-testid="register-form" @submit.prevent="submitRegister">
            <div class="field">
              <label for="register-name">{{ t('portal.login.nameAccount') }}</label>
              <input
                id="register-name"
                v-model="registerForm.name"
                class="input"
                name="register-name"
                autocomplete="name"
                maxlength="50"
                :placeholder="t('portal.login.namePlaceholder')"
              />
            </div>
            <div class="field-row">
              <div class="field">
                <label for="register-document-type">{{ t('portal.login.documentType') }}</label>
                <select id="register-document-type" v-model="registerForm.documentType" class="input" name="register-document-type">
                  <option value="ID_CARD">{{ t('portal.login.docIdCard') }}</option>
                  <option value="PASSPORT">{{ t('portal.login.docPassport') }}</option>
                  <option value="OTHER">{{ t('portal.login.docOther') }}</option>
                </select>
              </div>
              <div class="field">
                <label for="register-document-no">{{ t('portal.login.documentNo') }}</label>
                <input
                  id="register-document-no"
                  v-model="registerForm.documentNo"
                  class="input"
                  name="register-document-no"
                  maxlength="40"
                  :placeholder="t('portal.login.documentNoPlaceholder')"
                />
              </div>
            </div>
            <div class="field-row">
              <div class="field">
                <label for="register-phone">{{ t('portal.login.phone') }}</label>
                <input
                  id="register-phone"
                  v-model="registerForm.phone"
                  class="input"
                  name="register-phone"
                  autocomplete="tel"
                  maxlength="20"
                  :placeholder="t('portal.login.phonePlaceholder')"
                />
              </div>
              <div class="field">
                <label for="register-gender">{{ t('portal.login.gender') }}</label>
                <select id="register-gender" v-model="registerForm.gender" class="input" name="register-gender">
                  <option value="" disabled>{{ t('portal.login.genderPlaceholder') }}</option>
                  <option value="MALE">{{ t('portal.login.genderMale') }}</option>
                  <option value="FEMALE">{{ t('portal.login.genderFemale') }}</option>
                  <option value="OTHER">{{ t('portal.login.genderOther') }}</option>
                </select>
              </div>
            </div>
            <div class="field-row">
              <div class="field">
                <label for="register-birth-date">{{ t('portal.login.birthDate') }}</label>
                <input
                  id="register-birth-date"
                  v-model="registerForm.birthDate"
                  class="input"
                  name="register-birth-date"
                  type="date"
                />
              </div>
              <div class="field">
                <label for="register-email">{{ t('portal.login.email') }}</label>
                <input
                  id="register-email"
                  v-model="registerForm.email"
                  class="input"
                  name="register-email"
                  type="email"
                  autocomplete="email"
                  maxlength="100"
                  :placeholder="t('portal.login.emailPlaceholder')"
                />
              </div>
            </div>
            <div class="field-row">
              <div class="field">
                <label for="register-password">{{ t('portal.login.password') }}</label>
                <input
                  id="register-password"
                  v-model="registerForm.password"
                  class="input"
                  name="register-password"
                  type="password"
                  autocomplete="new-password"
                  maxlength="64"
                  :placeholder="t('portal.login.passwordNewPlaceholder')"
                />
              </div>
              <div class="field">
                <label for="register-confirm-password">{{ t('portal.login.confirmPassword') }}</label>
                <input
                  id="register-confirm-password"
                  v-model="registerForm.confirmPassword"
                  class="input"
                  name="register-confirm-password"
                  type="password"
                  autocomplete="new-password"
                  maxlength="64"
                  :placeholder="t('portal.login.confirmPasswordPlaceholder')"
                />
              </div>
            </div>
            <div class="login-error" role="alert" data-testid="register-error">{{ error }}</div>
            <button id="register-submit" class="submit-btn" type="submit" :disabled="registering">
              {{ registering ? t('common.loading') : t('portal.login.registerBtn') }} →
            </button>
          </form>
          <button type="button" class="guest-browse" data-testid="back-to-login" @click="showLogin">{{ t('portal.login.haveAccount') }} →</button>
          <div class="login-foot">{{ t('portal.login.registerTip') }}</div>
        </template>

        <template v-else>
          <form class="login-form" autocomplete="off" @submit.prevent="submit">
            <div class="field">
              <label for="login-username">{{ mode === 'public' ? t('login.usernamePublic') : t('login.usernameStaff') }}</label>
              <input
                id="login-username"
                v-model="form.loginName"
                class="input"
                name="username"
                autocomplete="username"
                :placeholder="mode === 'public' ? t('login.usernamePlaceholderPublic') : t('login.usernamePlaceholderStaff')"
              />
            </div>
            <div class="field">
              <label for="login-password">{{ t('portal.login.password') }}</label>
              <input
                id="login-password"
                v-model="form.password"
                class="input"
                name="password"
                type="password"
                autocomplete="current-password"
                :placeholder="t('login.passwordPlaceholder')"
                @keyup.enter="submit"
              />
            </div>
            <div class="login-forgot-row">
              <button type="button" class="forgot-link" data-testid="open-forgot" @click="showForgot">{{ t('portal.login.forgotPassword') }}</button>
            </div>
            <div class="login-error" role="alert">{{ error }}</div>
            <button id="login-submit" class="submit-btn" type="submit" :disabled="loading">
              {{ loading ? t('common.loading') : (mode === 'public' ? t('login.submitPublic') : t('login.submitStaff')) }} →
            </button>
          </form>

          <button v-if="mode === 'public'" type="button" class="guest-browse register-link" data-testid="open-register" @click="showRegister">{{ t('portal.login.noAccount') }} →</button>
          <button type="button" class="guest-browse" @click="guestBrowse">{{ t('login.guestBrowse') }} →</button>

          <div class="quick-box">
            <div class="quick-title">
              <span>{{ t('login.quickTitle') }}</span>
              <span class="muted">{{ t('login.quickNote') }}</span>
            </div>
            <div class="quick-grid">
              <button
                v-for="acc in quickAccounts"
                :key="acc.loginName"
                type="button"
                class="quick-btn"
                :disabled="loading"
                @click="quickLogin(acc)"
              >
                <b>{{ acc.title }}</b>
                <small>@{{ acc.loginName }} · {{ acc.note }}</small>
              </button>
            </div>
          </div>

          <div class="login-foot">{{ t('login.footNote') }}</div>
        </template>
      </section>
    </div>
  </div>
</template>

<style scoped>
.login-screen {
  min-height: 100vh;
  background:
    radial-gradient(1100px 650px at 6% -8%, #c8eee5 0, transparent 56%),
    radial-gradient(900px 600px at 100% 100%, #d4e8fb 0, transparent 53%),
    #eef6f4;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 28px 20px;
  color: #163446;
  font-size: 16px;
  line-height: 1.6;
}

.login-wrap {
  width: min(1220px, 100%);
  display: grid;
  grid-template-columns: 1.03fr 0.97fr;
  background: #fff;
  border-radius: 32px;
  overflow: hidden;
  box-shadow: 0 32px 85px rgba(15, 69, 76, 0.16);
  min-height: 690px;
}

.login-hero {
  position: relative;
  overflow: hidden;
  padding: 44px 46px 38px;
  color: #fff;
  background: linear-gradient(152deg, #063f4d 0%, #0b686a 54%, #129187 100%);
  display: flex;
  flex-direction: column;
}

.login-hero::before {
  content: "";
  position: absolute;
  right: -135px;
  top: -130px;
  width: 400px;
  height: 400px;
  border-radius: 50%;
  background: radial-gradient(circle, rgba(112, 232, 209, 0.35), rgba(112, 232, 209, 0) 66%);
}

.login-hero::after {
  content: "";
  position: absolute;
  left: -100px;
  bottom: -170px;
  width: 440px;
  height: 380px;
  border-radius: 50%;
  background: radial-gradient(circle, rgba(255, 205, 127, 0.2), rgba(255, 205, 127, 0) 68%);
}

.brand {
  display: flex;
  align-items: center;
  gap: 13px;
  position: relative;
  z-index: 1;
}

.brand .brand-mark {
  width: 44px;
  height: 44px;
  border-radius: 14px;
  background: rgba(255, 255, 255, 0.16);
  border: 1px solid rgba(255, 255, 255, 0.3);
  box-shadow: none;
}

.brand .brand-mark svg {
  width: 27px;
  height: 27px;
}

.brand-out {
  color: #fff;
  letter-spacing: 0.04em;
  font-weight: 800;
  font-size: 1.12em;
  line-height: 1.25;
}

.brand-out small {
  display: block;
  font-weight: 500;
  opacity: 0.72;
  font-size: 0.64em;
  letter-spacing: 0.12em;
  margin-top: 2px;
}

.login-hero h1 {
  position: relative;
  z-index: 1;
  font-size: 2.7em;
  line-height: 1.35;
  margin: 54px 0 15px;
  letter-spacing: 0.01em;
  font-weight: 800;
}

.login-hero h1 span {
  color: #ffd28f;
}

.login-hero .lead {
  position: relative;
  z-index: 1;
  font-size: 1em;
  line-height: 1.9;
  color: #d8f2ed;
  max-width: 32em;
  margin: 0;
}

.feature-list {
  position: relative;
  z-index: 1;
  display: flex;
  flex-wrap: wrap;
  gap: 9px;
  margin-top: 24px;
}

.feature-list span {
  padding: 7px 13px;
  background: rgba(255, 255, 255, 0.1);
  border: 1px solid rgba(255, 255, 255, 0.18);
  border-radius: 999px;
  font-size: 0.79em;
  color: #e5fbf7;
}

.login-pulse {
  position: relative;
  z-index: 1;
  margin-top: auto;
  padding-top: 28px;
}

.pulse-art {
  display: flex;
  gap: 13px;
  align-items: center;
}

.pulse-art .heartring {
  width: 45px;
  height: 45px;
  border-radius: 50%;
  display: grid;
  place-items: center;
  background: #e8fff9;
  color: #08756e;
  font-weight: 900;
  font-size: 1.35em;
  flex: 0 0 auto;
}

.pulse-art b {
  display: block;
  font-size: 0.93em;
  margin-bottom: 3px;
}

.pulse-art small {
  font-size: 0.76em;
  color: #c5ebe5;
  line-height: 1.5;
  display: block;
}

.login-card {
  padding: 36px 42px 28px;
  display: flex;
  flex-direction: column;
  justify-content: center;
  background: #fff;
  color: #183747;
  overflow: auto;
}

.login-card h2 {
  margin: 0;
  font-size: 1.55em;
  letter-spacing: 0.01em;
  font-weight: 800;
}

.login-sub {
  margin: 6px 0 16px;
  color: #6a808d;
  font-size: 0.88em;
  line-height: 1.6;
}

.login-tabs {
  display: flex;
  background: #eff5f4;
  padding: 4px;
  border-radius: 13px;
  margin-bottom: 16px;
}

.login-tabs button {
  flex: 1;
  border: 0;
  background: transparent;
  color: #56707d;
  font-weight: 700;
  border-radius: 10px;
  padding: 0.6em 0.5em;
  transition: 0.15s;
  cursor: pointer;
  font-size: 1em;
  font-family: inherit;
}

.login-tabs button.active {
  background: #fff;
  color: #0c706b;
  box-shadow: 0 3px 10px rgba(20, 70, 70, 0.1);
}

.login-form .field {
  margin-bottom: 11px;
}

.field-row {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 10px;
}

.register-form .field {
  margin-bottom: 9px;
}

.register-link {
  color: #b26a0a;
  padding-top: 6px;
}

.login-form .field label {
  display: block;
  font-size: 0.84em;
  font-weight: 700;
  color: #4f6774;
  margin-bottom: 5px;
  letter-spacing: 0.02em;
}

.input {
  width: 100%;
  border: 1.5px solid #d4e3e4;
  border-radius: 12px;
  background: #fff;
  color: #15313d;
  padding: 0.74em 0.92em;
  outline: none;
  font-size: 1em;
  font-family: inherit;
  transition: border 0.15s, box-shadow 0.15s;
}

.input:focus {
  border-color: #0d9488;
  box-shadow: 0 0 0 3px rgba(13, 148, 136, 0.14);
}

.login-error {
  min-height: 1.5em;
  color: #b4312a;
  font-size: 0.86em;
  margin: -2px 0 6px;
  font-weight: 600;
}

.submit-btn {
  width: 100%;
  border: 0;
  border-radius: 13px;
  padding: 0.82em 1em;
  background: linear-gradient(135deg, #0c7c76, #0d9488);
  color: #fff;
  font-weight: 800;
  font-size: 1.02em;
  letter-spacing: 0.02em;
  cursor: pointer;
  box-shadow: 0 10px 22px rgba(13, 148, 136, 0.25);
  font-family: inherit;
  transition: transform 0.12s, box-shadow 0.12s;
}

.submit-btn:hover {
  transform: translateY(-1px);
  box-shadow: 0 13px 26px rgba(13, 148, 136, 0.3);
}

.submit-btn:disabled {
  opacity: 0.65;
  cursor: not-allowed;
}

.guest-browse {
  border: 0;
  background: transparent;
  color: #0b736e;
  font-weight: 700;
  text-decoration: underline;
  padding: 10px 0 0;
  font-size: 0.86em;
  text-align: left;
  cursor: pointer;
  font-family: inherit;
}

.login-forgot-row {
  display: flex;
  justify-content: flex-end;
  margin: -2px 0 6px;
}

.forgot-link {
  border: 0;
  background: transparent;
  color: #0b736e;
  font-weight: 700;
  text-decoration: underline;
  padding: 2px 0;
  font-size: 0.84em;
  cursor: pointer;
  font-family: inherit;
}

.forgot-hint {
  margin: 0 0 12px;
  padding: 10px 12px;
  border-radius: 10px;
  background: #fff7e8;
  color: #8a5a12;
  font-size: 0.84em;
  line-height: 1.6;
}

.quick-box {
  margin-top: 14px;
  border-top: 1px dashed #d4e3e4;
  padding-top: 12px;
}

.quick-title {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 8px;
  margin-bottom: 8px;
  color: #5e7581;
  font-size: 0.8em;
  font-weight: 700;
}

.quick-title .muted {
  font-weight: 500;
  color: #8a9ba5;
}

.quick-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 8px;
}

.quick-btn {
  border: 1.5px solid #d9e6e6;
  background: #f8fbfb;
  border-radius: 11px;
  padding: 9px 10px;
  text-align: left;
  cursor: pointer;
  font-family: inherit;
  color: #17404f;
  transition: 0.14s;
}

.quick-btn:hover {
  border-color: #67c3bc;
  background: #eefaf8;
}

.quick-btn:disabled {
  opacity: 0.6;
  cursor: not-allowed;
}

.quick-btn b {
  display: block;
  font-size: 0.8em;
  font-weight: 800;
}

.quick-btn small {
  display: block;
  font-size: 0.68em;
  color: #7c919b;
  margin-top: 2px;
}

.login-foot {
  font-size: 0.73em;
  color: #8b9aa3;
  line-height: 1.65;
  margin-top: 12px;
}

@media (max-width: 900px) {
  .login-screen {
    padding: 16px 10px;
    align-items: flex-start;
  }
  .login-wrap {
    grid-template-columns: minmax(0, 1fr);
    min-height: 0;
    width: 100%;
    border-radius: 24px;
  }
  .login-hero {
    padding: 26px 22px 24px;
  }
  .login-hero h1 {
    font-size: 2em;
    margin-top: 22px;
  }
  .login-hero .lead {
    font-size: 0.95em;
    line-height: 1.8;
  }
  .login-pulse {
    display: none;
  }
  .login-card {
    padding: 24px 20px 22px;
  }
  .quick-title {
    flex-direction: column;
    align-items: flex-start;
    gap: 3px;
  }
  .quick-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
  .field-row {
    grid-template-columns: minmax(0, 1fr);
    gap: 0;
  }
  .brand-out {
    min-width: 0;
    overflow-wrap: anywhere;
  }
}
</style>
