<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { ElMessage, ElMessageBox } from 'element-plus'
import { changePassword, getProfile, updateProfile } from '../../api/auth'
import { useAuthStore } from '../../stores/auth'
import { getMyCredits } from '../../api/p1b'
import {
  applyPriorityPolicy, listMyPriorityPolicies, withdrawPriorityPolicy,
  type PatientPriorityStatus, type PriorityHistory, type PriorityPolicyOption,
} from '../../api/priorityPolicy'
import RuleInfoButton from '../../components/RuleInfoButton.vue'
import { loadP1bPolicy } from '../../utils/p1bRules'

const { t, locale } = useI18n()
const auth = useAuthStore()
const profile = ref<any>(null)
const savingProfile = ref(false)
const savingPassword = ref(false)
const credits = ref<any[]>([])
const creditsLoading = ref(false)
const priorityPatients = ref<PatientPriorityStatus[]>([])
const priorityLoading = ref(false)
const prioritySubmitting = ref(false)
const withdrawingId = ref<number | null>(null)
const policyDialog = ref(false)
const policyForm = reactive({
  patientId: 0, patientName: '', policyCode: '', nameZh: '', nameEn: '', conditionZh: '', conditionEn: '',
  replacingName: '', statement: '', confirmed: false,
})

const profileForm = reactive({ name: '', phone: '', email: '' })
const passwordForm = reactive({ oldPassword: '', newPassword: '', confirmPassword: '' })

async function load() {
  try {
    const res: any = await getProfile()
    profile.value = res.list[0]
    profileForm.name = profile.value.name
  } catch (e: any) {
    ElMessage.error(e.message || t('common.failed'))
  }
  creditsLoading.value = true
  try {
    await loadP1bPolicy()
    const c: any = await getMyCredits()
    credits.value = c.list || []
  } catch (e: any) { ElMessage.error(e.message || t('common.failed')) } finally { creditsLoading.value = false }
}

function ledgerLabel(type: string) {
  if (type === 'NO_SHOW_DEDUCTION') return t('portal.credit.noShowEvent')
  if (type === 'VISIT_RECOVERY') return t('portal.credit.recoveryEvent')
  return type
}

async function loadPriority() {
  priorityLoading.value = true
  try { priorityPatients.value = await listMyPriorityPolicies() } catch (e: any) {
    ElMessage.error(e.message || t('common.failed'))
  } finally { priorityLoading.value = false }
}

function policyName(p: { nameZh: string; nameEn: string }) { return locale.value === 'en-US' ? p.nameEn : p.nameZh }
function policyCondition(p: { conditionZh: string; conditionEn: string }) { return locale.value === 'en-US' ? p.conditionEn : p.conditionZh }
function historyPolicyName(h: PriorityHistory) { return locale.value === 'en-US' ? h.policyNameEn : h.policyNameZh }
function priorityStatusLabel(status: string) {
  return t(`portal.priority.status.${status}`)
}

function openPriorityApplication(patient: PatientPriorityStatus, option: PriorityPolicyOption) {
  if (option.selected) return
  policyForm.patientId = patient.patientId
  policyForm.patientName = patient.patientName
  policyForm.policyCode = option.code
  policyForm.nameZh = option.nameZh
  policyForm.nameEn = option.nameEn
  policyForm.conditionZh = option.conditionZh
  policyForm.conditionEn = option.conditionEn
  policyForm.replacingName = patient.current ? policyName({ nameZh: patient.current.policyNameZh, nameEn: patient.current.policyNameEn }) : ''
  policyForm.statement = ''
  policyForm.confirmed = false
  policyDialog.value = true
}

async function submitPriorityApplication() {
  if (policyForm.statement.trim().length < 4) {
    ElMessage.warning(t('portal.priority.statementTooShort'))
    return
  }
  if (!policyForm.confirmed) {
    ElMessage.warning(t('portal.priority.confirmRequired'))
    return
  }
  prioritySubmitting.value = true
  try {
    await applyPriorityPolicy(policyForm.patientId, policyForm.policyCode, policyForm.statement.trim(), true)
    policyDialog.value = false
    ElMessage.success(t('portal.priority.approved'))
    await loadPriority()
  } catch (e: any) {
    ElMessage.error(e.message || t('common.failed'))
  } finally { prioritySubmitting.value = false }
}

async function withdrawPriority(patient: PatientPriorityStatus) {
  if (!patient.current) return
  try {
    await ElMessageBox.confirm(
      t('portal.priority.withdrawConfirm', { name: patient.patientName, policy: policyName({ nameZh: patient.current.policyNameZh, nameEn: patient.current.policyNameEn }) }),
      t('portal.priority.withdrawTitle'),
      { type: 'warning', confirmButtonText: t('portal.priority.withdraw'), cancelButtonText: t('common.cancel') },
    )
  } catch { return }
  withdrawingId.value = patient.current.id
  try {
    await withdrawPriorityPolicy(patient.current.id)
    ElMessage.success(t('portal.priority.withdrawn'))
    await loadPriority()
  } catch (e: any) {
    ElMessage.error(e.message || t('common.failed'))
  } finally { withdrawingId.value = null }
}

async function saveProfile() {
  if (!profileForm.name) {
    ElMessage.warning(t('common.failed'))
    return
  }
  savingProfile.value = true
  try {
    const res: any = await updateProfile({
      name: profileForm.name,
      phone: profileForm.phone || null,
      email: profileForm.email || null
    })
    profile.value = res.list[0]
    profileForm.phone = ''
    profileForm.email = ''
    if (auth.publicAccount) {
      auth.setPublicAccount({ ...auth.publicAccount, name: profile.value.name, phoneMasked: profile.value.phoneMasked, emailMasked: profile.value.emailMasked })
    }
    ElMessage.success(t('portal.account.updated'))
  } catch (e: any) {
    ElMessage.error(e.message || t('common.failed'))
  } finally {
    savingProfile.value = false
  }
}

async function savePassword() {
  if (!passwordForm.oldPassword || !passwordForm.newPassword) {
    ElMessage.warning(t('common.failed'))
    return
  }
  if (passwordForm.newPassword !== passwordForm.confirmPassword) {
    ElMessage.warning(t('portal.account.passwordMismatch'))
    return
  }
  savingPassword.value = true
  try {
    await changePassword({ oldPassword: passwordForm.oldPassword, newPassword: passwordForm.newPassword })
    ElMessage.success(t('common.success'))
    passwordForm.oldPassword = ''
    passwordForm.newPassword = ''
    passwordForm.confirmPassword = ''
  } catch (e: any) {
    ElMessage.error(e.message || t('common.failed'))
  } finally {
    savingPassword.value = false
  }
}

onMounted(() => { void load(); void loadPriority() })
</script>

<template>
  <section class="page-card">
    <h1 class="page-title">{{ t('portal.account.title') }}</h1>
    <template v-if="profile">
      <el-descriptions :column="2" border style="margin-bottom: 18px">
        <el-descriptions-item :label="t('portal.login.loginName')">{{ profile.loginName }}</el-descriptions-item>
        <el-descriptions-item :label="t('common.status')">{{ profile.status }}</el-descriptions-item>
        <el-descriptions-item :label="t('common.phone')">{{ profile.phoneMasked || '-' }}</el-descriptions-item>
        <el-descriptions-item :label="t('common.email')">{{ profile.emailMasked || '-' }}</el-descriptions-item>
      </el-descriptions>
    </template>

    <section v-loading="priorityLoading" class="priority-section" data-testid="priority-section">
      <header class="priority-heading">
        <div>
          <span class="priority-kicker">{{ t('portal.account.priorityKicker') }}</span>
          <h2>{{ t('portal.priority.title') }}</h2>
        </div>
        <span class="auto-badge">{{ t('portal.priority.autoBadge') }}</span>
      </header>
      <p class="priority-lead">{{ t('portal.priority.lead') }}</p>
      <div class="priority-boundary"><strong>{{ t('portal.priority.boundaryTitle') }}</strong><span>{{ t('portal.priority.boundary') }}</span></div>

      <div v-if="!priorityLoading && !priorityPatients.length" class="priority-empty">{{ t('portal.priority.noPatients') }}</div>
      <article v-for="p in priorityPatients" :key="p.patientId" class="priority-patient" :data-testid="`priority-patient-${p.patientId}`">
        <header class="patient-head">
          <div><span class="patient-avatar">{{ p.patientName.slice(0, 1) }}</span><div><small>{{ t('portal.priority.patientLabel') }}</small><strong>{{ p.patientName }}</strong></div></div>
          <span v-if="p.current" class="current-state">{{ t('portal.priority.currentTag') }}</span>
          <span v-else class="unselected-state">{{ t('portal.priority.notSelected') }}</span>
        </header>

        <div v-if="p.current" class="current-policy" data-testid="priority-current">
          <div class="current-main">
            <span class="current-check" aria-hidden="true">✓</span>
            <div><small>{{ t('portal.priority.currentPolicy') }}</small><strong>{{ policyName({ nameZh: p.current.policyNameZh, nameEn: p.current.policyNameEn }) }}</strong></div>
          </div>
          <div class="current-meta">
            <span>{{ t('portal.priority.autoApprovedAt', { time: p.current.submittedAt || '—' }) }}</span>
            <span>{{ t('portal.priority.applicationNo', { no: p.current.applicationNo }) }}</span>
          </div>
          <blockquote>{{ p.current.declaredStatement }}</blockquote>
          <button type="button" class="withdraw-btn" :disabled="withdrawingId === p.current.id" :data-testid="`priority-withdraw-${p.patientId}`" @click="withdrawPriority(p)">
            {{ withdrawingId === p.current.id ? t('portal.priority.withdrawing') : t('portal.priority.withdraw') }}
          </button>
        </div>
        <p v-else class="not-selected-hint">{{ t('portal.priority.notSelectedHint', { name: p.patientName }) }}</p>

        <h3>{{ t('portal.priority.possibleTypes') }}</h3>
        <div class="policy-grid">
          <div v-for="opt in p.policies" :key="opt.code" class="policy-option" :class="{ selected: opt.selected }" :data-policy-code="opt.code">
            <div class="option-top">
              <strong>{{ policyName(opt) }}</strong>
              <span v-if="opt.selected" class="selected-mini">{{ t('portal.priority.currentTag') }}</span>
            </div>
            <p>{{ policyCondition(opt) }}</p>
            <button v-if="!opt.selected" type="button" class="apply-btn" :disabled="prioritySubmitting" :data-testid="`priority-apply-${p.patientId}-${opt.code}`" @click="openPriorityApplication(p, opt)">
              {{ p.current ? t('portal.priority.changeApply') : t('portal.priority.apply') }}
            </button>
            <span v-else class="selected-note">{{ t('portal.priority.selectedNote') }}</span>
          </div>
        </div>

        <details v-if="p.history.length" class="priority-history" :data-testid="`priority-history-${p.patientId}`">
          <summary>{{ t('portal.priority.historyTitle', { count: p.history.length }) }}</summary>
          <div v-for="h in p.history" :key="h.id" class="history-row">
            <div class="history-top">
              <strong>{{ historyPolicyName(h) }}</strong>
              <span class="history-status" :class="h.status.toLowerCase()">{{ priorityStatusLabel(h.status) }}</span>
              <small>{{ h.submittedAt }}<template v-if="h.endedAt"> → {{ h.endedAt }}</template></small>
            </div>
            <p>{{ h.declaredStatement }}</p>
            <small class="history-no">{{ h.applicationNo }} · {{ t('portal.priority.autoNoStaff') }}</small>
          </div>
        </details>
      </article>
    </section>

    <el-dialog v-model="policyDialog" :title="t('portal.priority.dialogTitle')" width="min(660px, 94vw)" :close-on-click-modal="false" append-to-body>
      <div class="priority-apply-form" data-testid="priority-dialog">
        <div class="dialog-policy-head">
          <small>{{ policyForm.patientName }} · {{ t('portal.priority.selectedPatient') }}</small>
          <strong>{{ locale === 'en-US' ? policyForm.nameEn : policyForm.nameZh }}</strong>
          <p>{{ locale === 'en-US' ? policyForm.conditionEn : policyForm.conditionZh }}</p>
        </div>
        <p v-if="policyForm.replacingName" class="replace-warning">{{ t('portal.priority.replaceWarning', { old: policyForm.replacingName }) }}</p>
        <label class="statement-label" for="priority-statement">{{ t('portal.priority.statementLabel') }}</label>
        <el-input id="priority-statement" v-model="policyForm.statement" type="textarea" :rows="4" maxlength="300" show-word-limit
                  :placeholder="t('portal.priority.statementPlaceholder')" data-testid="priority-statement" />
        <p class="privacy-hint">{{ t('portal.priority.privacyHint') }}</p>
        <el-checkbox v-model="policyForm.confirmed" class="confirm-check" data-testid="priority-confirm">{{ t('portal.priority.confirmLabel') }}</el-checkbox>
        <div class="auto-flow"><span>{{ t('portal.priority.flowSubmit') }}</span><i>→</i><span>{{ t('portal.priority.flowApprove') }}</span><i>→</i><span>{{ t('portal.priority.flowActive') }}</span></div>
      </div>
      <template #footer>
        <el-button :disabled="prioritySubmitting" @click="policyDialog = false">{{ t('common.cancel') }}</el-button>
        <el-button type="primary" :loading="prioritySubmitting" data-testid="priority-submit" @click="submitPriorityApplication">{{ t('portal.priority.submit') }}</el-button>
      </template>
    </el-dialog>

    <section v-loading="creditsLoading" class="credit-section" data-testid="account-credit-section">
      <div class="credit-heading">
        <h2 class="section-title">{{ t('portal.credit.title') }}</h2>
        <RuleInfoButton kind="credit" :label="t('portal.credit.ruleLabel')" test-id="rule-credit-account" />
        <RuleInfoButton kind="attendance" :label="t('portal.reg.ruleAttendance')" test-id="rule-attendance-account" />
      </div>
      <p class="credit-note">{{ t('portal.credit.noteFull') }}</p>
      <div v-if="credits.length === 0" class="credit-empty">{{ t('portal.credit.empty') }}</div>
      <div v-for="c in credits" :key="c.patientId" class="credit-card" :class="{ restricted: c.restricted }" :data-testid="`credit-card-${c.patientId}`">
        <div class="credit-row">
          <strong class="credit-person">{{ c.patientName }}</strong>
          <span class="credit-score">{{ c.score }}<small>/100</small></span>
          <el-tag :type="c.restricted ? 'danger' : 'success'" effect="plain">{{ c.restricted ? t('portal.credit.restrictedTag') : t('portal.credit.normalTag') }}</el-tag>
          <span class="credit-meta">{{ t('portal.credit.meta', { initial: c.initialScore, threshold: c.restrictThreshold, noShow: c.noShowCount, recovery: c.recoveryCount }) }}</span>
        </div>
        <div class="credit-bar"><i :style="{ width: `${Math.max(0, Math.min(100, c.score))}%` }"></i></div>
        <div v-if="c.restricted" class="credit-warning">{{ t('portal.credit.restrictedWarning', { until: c.restrictedUntil }) }}</div>
        <details v-if="c.ledger?.length" class="credit-ledger">
          <summary>{{ t('portal.credit.ledgerSummary', { count: c.ledger.length }) }}</summary>
          <el-table :data="c.ledger" size="small" style="margin-top:8px">
            <el-table-column :label="t('portal.credit.ledgerTime')" min-width="150"><template #default="{ row }">{{ row.occurredAt }}</template></el-table-column>
            <el-table-column :label="t('portal.credit.ledgerType')" min-width="120"><template #default="{ row }">{{ ledgerLabel(row.eventType) }}</template></el-table-column>
            <el-table-column :label="t('portal.credit.ledgerRegistration')" min-width="150"><template #default="{ row }">{{ row.registrationNo || '-' }}</template></el-table-column>
            <el-table-column :label="t('portal.credit.ledgerDelta')" width="70"><template #default="{ row }">{{ row.delta > 0 ? '+' + row.delta : row.delta }}</template></el-table-column>
            <el-table-column prop="scoreAfter" :label="t('portal.credit.ledgerScoreAfter')" width="70" />
            <el-table-column prop="note" :label="t('portal.credit.ledgerNote')" min-width="230" />
          </el-table>
        </details>
        <div v-else class="credit-empty-ledger">{{ t('portal.credit.ledgerEmpty') }}</div>
      </div>
    </section>

    <h2 class="section-title">{{ t('portal.account.profile') }}</h2>
    <el-form label-position="top" class="narrow-form">
      <el-form-item :label="t('common.name')">
        <el-input v-model="profileForm.name" />
      </el-form-item>
      <el-form-item :label="`${t('common.phone')} (${t('common.edit')})`">
        <el-input v-model="profileForm.phone" :placeholder="profile?.phoneMasked || ''" />
      </el-form-item>
      <el-form-item :label="`${t('common.email')} (${t('common.edit')})`">
        <el-input v-model="profileForm.email" :placeholder="profile?.emailMasked || ''" />
      </el-form-item>
      <el-button type="primary" :loading="savingProfile" @click="saveProfile">{{ t('portal.account.updateProfile') }}</el-button>
    </el-form>

    <h2 class="section-title">{{ t('portal.account.password') }}</h2>
    <el-form label-position="top" class="narrow-form">
      <el-form-item :label="t('portal.account.oldPassword')">
        <el-input v-model="passwordForm.oldPassword" type="password" show-password />
      </el-form-item>
      <el-form-item :label="t('portal.account.newPassword')">
        <el-input v-model="passwordForm.newPassword" type="password" show-password />
      </el-form-item>
      <el-form-item :label="t('portal.account.confirmPassword')">
        <el-input v-model="passwordForm.confirmPassword" type="password" show-password />
      </el-form-item>
      <el-button type="primary" :loading="savingPassword" @click="savePassword">{{ t('portal.account.changePassword') }}</el-button>
    </el-form>
  </section>
</template>

<style scoped>
.section-title { font-size: var(--font-size-body); margin: 20px 0 10px; }
.narrow-form { max-width: 460px; }
.priority-section { margin: 4px 0 22px; padding: 18px; border: 1px solid #bedbd5; border-radius: 16px; background: linear-gradient(145deg, var(--color-surface), #f1faf7); box-shadow: 0 7px 20px rgba(16, 88, 77, .06); }
.priority-heading { display: flex; align-items: center; justify-content: space-between; gap: 12px; flex-wrap: wrap; }
.priority-kicker { display: block; color: #167465; font-size: .73em; font-weight: 800; letter-spacing: .08em; margin-bottom: 4px; }
.priority-heading h2 { margin: 0; color: #123f39; font-size: 1.32em; }
.auto-badge { background: #d5f3e8; border: 1px solid #9fdac9; color: #0f6655; border-radius: 999px; padding: 5px 11px; font-size: .77em; font-weight: 800; white-space: nowrap; }
.priority-lead { margin: 9px 0; font-size: .9em; line-height: 1.7; color: var(--color-text); }
.priority-boundary { display: flex; gap: 8px; flex-wrap: wrap; font-size: .78em; line-height: 1.6; padding: 8px 11px; border-radius: 9px; background: #fff9e9; border: 1px solid #f0dca9; color: #684f1e; }
.priority-boundary strong { flex: 0 0 auto; }
.priority-empty { color: var(--color-text-2); font-size: .9em; padding: 10px 2px; }
.priority-patient { background: var(--color-surface); border: 1px solid var(--color-border); border-radius: 13px; padding: 14px; margin-top: 13px; }
.patient-head { display: flex; align-items: center; justify-content: space-between; gap: 8px; flex-wrap: wrap; }
.patient-head > div { display: flex; align-items: center; gap: 9px; }
.patient-avatar { display: grid; place-items: center; width: 34px; height: 34px; border-radius: 10px; background: #d6efe9; color: #126b5c; font-weight: 800; }
.patient-head small { display: block; color: var(--color-text-2); font-size: .69em; line-height: 1.2; }
.patient-head strong { display: block; font-size: 1.05em; margin-top: 2px; }
.current-state, .unselected-state { border-radius: 999px; padding: 4px 9px; font-size: .74em; font-weight: 800; }
.current-state { background: #d5f3e8; color: #0f6655; }
.unselected-state { background: #eef2f5; color: #657887; }
.current-policy { position: relative; margin-top: 11px; padding: 12px 13px; border-radius: 11px; background: linear-gradient(120deg, #e5f9f1, #f2fbf7); border: 1px solid #a8dcc9; }
.current-main { display: flex; align-items: center; gap: 9px; }
.current-check { display: grid; place-items: center; width: 26px; height: 26px; border-radius: 50%; background: #14866d; color: white; font-weight: 800; }
.current-main small { display: block; font-size: .7em; color: #3a7467; }
.current-main strong { display: block; font-size: 1.02em; color: #0e5346; margin-top: 2px; }
.current-meta { display: flex; gap: 5px 16px; flex-wrap: wrap; font-size: .73em; color: #50796f; margin: 8px 0 0 35px; }
.current-policy blockquote { margin: 8px 0 0 35px; padding: 7px 10px; border-left: 3px solid #70bca8; background: rgba(255,255,255,.72); border-radius: 0 7px 7px 0; font-size: .86em; line-height: 1.6; white-space: pre-wrap; overflow-wrap: anywhere; }
.withdraw-btn { position: absolute; right: 10px; top: 10px; border: 1px solid #cddeda; background: rgba(255,255,255,.78); color: #436c65; border-radius: 8px; padding: 5px 9px; font: inherit; font-size: .73em; cursor: pointer; }
.withdraw-btn:disabled { opacity: .5; cursor: wait; }
.not-selected-hint { margin: 10px 0 0; padding: 9px 11px; background: #f6f8fa; border: 1px dashed #cbd9df; border-radius: 9px; font-size: .85em; color: #5f7483; line-height: 1.6; }
.priority-patient h3 { font-size: .9em; margin: 14px 0 7px; color: #315c55; }
.policy-grid { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 8px; }
.policy-option { border: 1px solid #d6e2e8; border-radius: 10px; padding: 10px 11px; background: #fbfdfe; display: flex; flex-direction: column; gap: 5px; }
.policy-option.selected { border-color: #69bda7; background: #f2fbf7; }
.option-top { display: flex; align-items: flex-start; justify-content: space-between; gap: 6px; }
.option-top strong { font-size: .91em; line-height: 1.4; color: #183e56; }
.selected-mini { flex: 0 0 auto; background: #c8f0e0; color: #0e6655; font-size: .67em; font-weight: 800; padding: 2px 6px; border-radius: 999px; }
.policy-option p { margin: 0; font-size: .8em; line-height: 1.6; color: #5d7484; flex: 1; }
.apply-btn { align-self: flex-start; border: 1px solid #258979; background: #ffffff; color: #116c5d; font: inherit; font-size: .79em; font-weight: 800; border-radius: 8px; padding: 6px 10px; cursor: pointer; }
.apply-btn:hover { background: #e8f8f2; }
.apply-btn:disabled { opacity: .55; cursor: wait; }
.selected-note { font-size: .76em; color: #17705e; font-weight: 700; padding: 5px 0; }
.priority-history { margin-top: 11px; border-top: 1px dashed #cbdde2; padding-top: 9px; font-size: .84em; }
.priority-history summary { color: #315e74; font-weight: 700; cursor: pointer; }
.history-row { margin-top: 8px; padding: 8px 9px; background: #f7fafc; border-radius: 8px; }
.history-top { display: flex; align-items: center; flex-wrap: wrap; gap: 6px; }
.history-top strong { font-size: .95em; }
.history-top small { color: var(--color-text-2); }
.history-status { font-size: .76em; padding: 2px 6px; border-radius: 5px; font-weight: 800; }
.history-status.approved { background: #d5f3e8; color: #0f6655; }.history-status.replaced { background: #e8edf4; color: #4a657e; }.history-status.withdrawn { background: #fff0dc; color: #80581a; }
.history-row p { margin: 5px 0; color: #526b7d; line-height: 1.55; white-space: pre-wrap; overflow-wrap: anywhere; }
.history-no { color: #8496a4; font-size: .86em; }
.priority-apply-form { display: flex; flex-direction: column; gap: 10px; }
.dialog-policy-head { padding: 11px 13px; border-radius: 11px; background: #eff9f6; border: 1px solid #badfd3; }
.dialog-policy-head small { color: #397364; font-size: .78em; }.dialog-policy-head strong { display: block; color: #104d42; font-size: 1.05em; margin-top: 3px; }.dialog-policy-head p { margin: 5px 0 0; color: #42695f; font-size: .87em; line-height: 1.6; }
.replace-warning { margin: 0; padding: 8px 10px; border-radius: 8px; background: #fff6e6; border: 1px solid #f1d59f; color: #72551c; font-size: .85em; line-height: 1.6; }
.statement-label { font-weight: 800; font-size: .9em; color: #294c63; }
.privacy-hint { margin: -4px 0 0; font-size: .79em; line-height: 1.6; color: #6b7f8e; }
.confirm-check { height: auto; align-items: flex-start; white-space: normal; }
.confirm-check :deep(.el-checkbox__label) { white-space: normal; line-height: 1.65; font-size: .88em; }
.auto-flow { display: flex; align-items: center; flex-wrap: wrap; gap: 7px; padding: 9px 11px; background: #f0faf7; border: 1px dashed #9bcfc1; border-radius: 9px; font-size: .8em; color: #28685c; }
.auto-flow i { font-style: normal; color: #6aa697; }
.credit-section { margin: 4px 0 18px; padding: 14px 16px; border: 1px solid var(--color-border); border-radius: 12px; background: var(--color-surface-2); }
.credit-heading { display: flex; align-items: center; flex-wrap: wrap; gap: 8px; }
.credit-heading .section-title { margin: 0 auto 0 0; }
.credit-note { margin: 6px 0 10px; color: var(--color-text-2); font-size: .85em; line-height: 1.65; }
.credit-empty { color: var(--color-text-2); font-size: .88em; }
.credit-card { margin-top: 10px; padding: 12px 14px; border: 1px solid var(--color-border); border-radius: 10px; background: var(--color-surface); }
.credit-card.restricted { border-color: var(--color-warn); }
.credit-row { display: flex; align-items: baseline; align-items: center; flex-wrap: wrap; gap: 10px; }
.credit-person { font-size: 1.02em; }
.credit-score { color: var(--color-brand); font-size: 2em; font-weight: 800; line-height: 1; }
.credit-score small { font-size: .42em; font-weight: 600; color: var(--color-text-2); margin-left: 2px; }
.credit-meta { color: var(--color-text-2); font-size: .82em; }
.credit-bar { height: 6px; border-radius: 99px; background: var(--color-border); overflow: hidden; margin: 9px 0; }
.credit-bar i { display: block; height: 100%; border-radius: 99px; background: var(--color-brand); transition: width .2s; }
.credit-card.restricted .credit-bar i { background: var(--color-warn); }
.credit-warning { padding: 7px 9px; border-radius: 7px; background: var(--color-warning-soft); color: var(--color-text); font-size: .84em; line-height: 1.65; }
.credit-ledger { margin-top: 8px; font-size: .86em; }
.credit-ledger summary { cursor: pointer; color: var(--color-brand-ink); font-weight: 700; }
.credit-empty-ledger { margin-top: 7px; color: var(--color-text-2); font-size: .8em; }
@media (max-width: 640px) {
  .priority-section { padding: 13px 11px; }
  .policy-grid { grid-template-columns: 1fr; }
  .withdraw-btn { position: static; margin: 8px 0 0 35px; }
  .current-policy blockquote { margin-left: 0; }
  .current-meta { margin-left: 0; }
  .auto-badge { white-space: normal; }
}
</style>
