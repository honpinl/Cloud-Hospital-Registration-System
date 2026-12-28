<script setup lang="ts">
import { useRouter } from 'vue-router'
import { useI18n } from 'vue-i18n'
import { useAuthStore } from '../../stores/auth'

const { t } = useI18n()
const router = useRouter()
const auth = useAuthStore()

function back() {
  auth.clearStaff()
  router.push('/staff/login')
}
</script>

<template>
  <section class="page-card">
    <h1 class="page-title">{{ t('staff.placeholder.title') }}</h1>
    <p class="page-subtitle">{{ t('staff.placeholder.desc') }}</p>
    <p v-if="auth.staffUser" class="hint">
      {{ auth.staffUser.nameZh }} · {{ auth.staffUser.roleNameZh }} · {{ auth.staffUser.departmentNameZh || '-' }}
    </p>
    <el-button type="primary" @click="back">{{ t('staff.placeholder.back') }}</el-button>
  </section>
</template>
