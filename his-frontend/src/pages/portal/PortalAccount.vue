<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { ElMessage } from 'element-plus'
import { changePassword, getProfile, updateProfile } from '../../api/auth'
import { useAuthStore } from '../../stores/auth'
import { getMyCredits } from '../../api/p1b'
import RuleInfoButton from '../../components/RuleInfoButton.vue'
import { loadP1bPolicy } from '../../utils/p1bRules'

const { t } = useI18n()
const auth = useAuthStore()
const profile = ref<any>(null)
const savingProfile = ref(false)
const savingPassword = ref(false)
const credits = ref<any[]>([])
const creditsLoading = ref(false)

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
  return { NO_SHOW_DEDUCTION: '爽约扣分', VISIT_RECOVERY: '完成就诊恢复' }[type] || type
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

onMounted(load)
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

    <section v-loading="creditsLoading" class="credit-section" data-testid="account-credit-section">
      <div class="credit-heading">
        <h2 class="section-title">我的就医信誉</h2>
        <RuleInfoButton kind="credit" label="爽约与信誉规则" test-id="rule-credit-account" />
        <RuleInfoButton kind="attendance" label="取号签到规则" test-id="rule-attendance-account" />
      </div>
      <p class="credit-note">按实际就诊人分别计算。当前规则数值来自后端生效配置，为待确认教学候选口径；仅登录本人可见。</p>
      <div v-if="credits.length === 0" class="credit-empty">暂无信誉记录。</div>
      <div v-for="c in credits" :key="c.patientId" class="credit-card" :class="{ restricted: c.restricted }" :data-testid="`credit-card-${c.patientId}`">
        <div class="credit-row">
          <strong class="credit-person">{{ c.patientName }}</strong>
          <span class="credit-score">{{ c.score }}<small>/100</small></span>
          <el-tag :type="c.restricted ? 'danger' : 'success'" effect="plain">{{ c.restricted ? '公众线上预约受限' : '信誉正常' }}</el-tag>
          <span class="credit-meta">初始 {{ c.initialScore }} · 限制阈值 {{ c.restrictThreshold }} · 历史爽约 {{ c.noShowCount }} 次 · 完成就诊恢复 {{ c.recoveryCount }} 次</span>
        </div>
        <div class="credit-bar"><i :style="{ width: `${Math.max(0, Math.min(100, c.score))}%` }"></i></div>
        <div v-if="c.restricted" class="credit-warning">线上预约限制至 {{ c.restrictedUntil }}；仍可到窗口办理，完成就诊可逐步恢复信誉，限制期届满也会解除。</div>
        <details v-if="c.ledger?.length" class="credit-ledger">
          <summary>查看信誉变动记录（{{ c.ledger.length }}条）</summary>
          <el-table :data="c.ledger" size="small" style="margin-top:8px">
            <el-table-column label="时间" min-width="150"><template #default="{ row }">{{ row.occurredAt }}</template></el-table-column>
            <el-table-column label="类型" min-width="120"><template #default="{ row }">{{ ledgerLabel(row.eventType) }}</template></el-table-column>
            <el-table-column label="关联挂号单" min-width="150"><template #default="{ row }">{{ row.registrationNo || '-' }}</template></el-table-column>
            <el-table-column label="变动" width="70"><template #default="{ row }">{{ row.delta > 0 ? '+' + row.delta : row.delta }}</template></el-table-column>
            <el-table-column prop="scoreAfter" label="变动后" width="70" />
            <el-table-column prop="note" label="说明" min-width="230" />
          </el-table>
        </details>
        <div v-else class="credit-empty-ledger">还没有爽约扣分或就诊恢复记录。</div>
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
</style>
