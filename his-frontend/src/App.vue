<script setup lang="ts">
import { watch, onMounted } from 'vue'
import { useI18n } from 'vue-i18n'
import { usePreferenceStore } from './stores/preference'
import { setLocale } from './locales'
import { useAuthStore } from './stores/auth'

const preference = usePreferenceStore()
const auth = useAuthStore()
const { locale } = useI18n()

watch(() => preference.language, (lang) => {
  setLocale(lang)
  locale.value = lang === 'en-US' ? 'en-US' : 'zh-CN'
}, { immediate: true })

onMounted(async () => {
  if (auth.isPublic) {
    try {
      await preference.loadFromServer()
    } catch {
      // keep local preference when server is temporarily unavailable
    }
  }
})
</script>

<template>
  <router-view />
</template>
