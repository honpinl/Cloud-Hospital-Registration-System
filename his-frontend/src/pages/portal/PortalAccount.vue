<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { ElMessage } from 'element-plus'
import { changePassword, getProfile, updateProfile } from '../../api/auth'
import { useAuthStore } from '../../stores/auth'

const { t } = useI18n()
const auth = useAuthStore()
const profile = ref<any>(null)
const savingProfile = ref(false)
const savingPassword = ref(false)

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
</style>
