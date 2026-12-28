<script setup lang="ts">
import { computed } from 'vue'
import { useI18n } from 'vue-i18n'
import { ElMessage } from 'element-plus'
import { usePreferenceStore } from '../stores/preference'
import { useAuthStore } from '../stores/auth'

const { t } = useI18n()
const pref = usePreferenceStore()
const auth = useAuthStore()

const language = computed({
  get: () => pref.language,
  set: (value: string) => { pref.language = value; pref.applyDom() }
})
const theme = computed({
  get: () => pref.theme,
  set: (value: string) => { pref.theme = value; pref.applyDom() }
})
const fontSize = computed({
  get: () => pref.fontSize,
  set: (value: string) => { pref.fontSize = value; pref.applyDom() }
})
const elderlyMode = computed({
  get: () => pref.elderlyMode,
  set: (value: boolean) => { pref.elderlyMode = value; pref.applyDom() }
})

async function save() {
  try {
    const where = await pref.save()
    ElMessage.success(where === 'server' ? t('portal.preferences.savedServer') : t('portal.preferences.savedLocal'))
  } catch (e: any) {
    ElMessage.error(e.message || t('common.failed'))
  }
}
</script>

<template>
  <div class="preference-panel">
    <div class="pref-row">
      <span class="pref-label">{{ t('portal.preferences.language') }}</span>
      <el-radio-group v-model="language">
        <el-radio-button value="zh-CN">中文</el-radio-button>
        <el-radio-button value="en-US">English</el-radio-button>
      </el-radio-group>
    </div>
    <div class="pref-row">
      <span class="pref-label">{{ t('portal.preferences.theme') }}</span>
      <el-radio-group v-model="theme">
        <el-radio-button value="light">{{ t('portal.preferences.theme.light') }}</el-radio-button>
        <el-radio-button value="dark">{{ t('portal.preferences.theme.dark') }}</el-radio-button>
      </el-radio-group>
    </div>
    <div class="pref-row">
      <span class="pref-label">{{ t('portal.preferences.fontSize') }}</span>
      <el-radio-group v-model="fontSize">
        <el-radio-button value="standard">{{ t('portal.preferences.fontSize.standard') }}</el-radio-button>
        <el-radio-button value="large">{{ t('portal.preferences.fontSize.large') }}</el-radio-button>
        <el-radio-button value="extra_large">{{ t('portal.preferences.fontSize.extra_large') }}</el-radio-button>
      </el-radio-group>
    </div>
    <div class="pref-row">
      <span class="pref-label">{{ t('portal.preferences.elderlyMode') }}</span>
      <el-switch v-model="elderlyMode" />
    </div>
    <p class="hint">{{ t('portal.preferences.elderlyHint') }}</p>
    <p class="hint" v-if="!auth.isPublic">{{ t('portal.preferences.guestHint') }}</p>
    <el-button type="primary" @click="save">{{ t('common.save') }}</el-button>
  </div>
</template>

<style scoped>
.preference-panel { display: flex; flex-direction: column; gap: 14px; max-width: 720px; }
.pref-row { display: flex; flex-wrap: wrap; gap: 12px; align-items: center; }
.pref-label { min-width: 140px; font-weight: 600; color: var(--color-text-primary); }
</style>
