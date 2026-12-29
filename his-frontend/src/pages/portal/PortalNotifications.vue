<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { ElMessage } from 'element-plus'
import { listMySmsNotifications } from '../../api/p1'

const { t, locale } = useI18n()
const list = ref<any[]>([])
const loading = ref(false)

function campusName(item: any): string {
  const name = locale.value === 'en-US'
    ? (item.hospitalNameEn || item.hospitalNameZh)
    : (item.hospitalNameZh || item.hospitalNameEn)
  return name || t('notification.campusUnknown')
}

async function load() {
  loading.value = true
  try {
    const res: any = await listMySmsNotifications()
    list.value = res.list || []
  } catch (e: any) {
    ElMessage.error(e.message || t('common.failed'))
  } finally {
    loading.value = false
  }
}

function statusType(status: string) {
  return status === 'SIMULATED_SENT' ? 'success' : 'info'
}

onMounted(load)
</script>

<template>
  <section class="page-card">
    <h1 class="page-title">{{ t('notification.title') }}</h1>
    <p class="page-subtitle">{{ t('notification.subtitle') }}</p>
    <el-alert type="warning" :closable="false" show-icon :title="t('notification.demoNotice')" style="margin-bottom: 14px" />
    <div class="toolbar">
      <el-button type="primary" @click="load">{{ t('notification.refresh') }}</el-button>
    </div>
    <div v-if="!loading && list.length === 0" class="hint">{{ t('notification.empty') }}</div>
    <div v-loading="loading" class="notification-list" data-testid="sms-notification-list">
      <article v-for="item in list" :key="item.id" class="notification-card">
        <header>
          <div>
            <strong>{{ t(`notification.template.${item.templateCode}`) }}</strong>
            <span class="notification-no">{{ item.notificationNo }}</span>
          </div>
          <el-tag :type="statusType(item.status)" effect="plain">{{ t(`notification.status.${item.status}`) }}</el-tag>
        </header>
        <p class="notification-content">{{ item.content }}</p>
        <footer>
          <span class="notification-campus" data-testid="notification-campus">
            {{ t('notification.campus') }}：{{ campusName(item) }}
          </span>
          <span>{{ t('notification.recipient') }}：{{ item.recipientPhoneMask }}</span>
          <span>{{ t('notification.sentAt') }}：{{ item.simulatedSentAt }}</span>
          <span>{{ item.provider }}</span>
        </footer>
      </article>
    </div>
  </section>
</template>

<style scoped>
.notification-list { display: grid; gap: 12px; }
.notification-card { border: 1px solid var(--color-border); border-radius: 14px; padding: 14px 16px; background: var(--color-surface-2); }
.notification-card header { display: flex; justify-content: space-between; gap: 10px; flex-wrap: wrap; align-items: center; }
.notification-card header strong { color: var(--color-text); }
.notification-no { margin-left: 10px; color: var(--color-text-2); font-size: 0.8em; }
.notification-content { white-space: pre-wrap; line-height: 1.75; color: var(--color-text); margin: 10px 0; }
.notification-card footer { display: flex; flex-wrap: wrap; gap: 8px 18px; color: var(--color-text-2); font-size: 0.82em; }
.notification-campus { color: var(--color-brand-ink); font-weight: 700; }
@media (max-width: 640px) { .notification-no { display: block; margin-left: 0; } }
</style>
