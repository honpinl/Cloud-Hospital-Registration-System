<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import PreferenceSwitcher from '../../components/PreferenceSwitcher.vue'

const { t } = useI18n()
</script>

<template>
  <section class="page-card">
    <h1 class="page-title">{{ t('portal.preferences.title') }}</h1>
    <p class="page-subtitle">{{ t('portal.preferences.subtitle') }}</p>
    <PreferenceSwitcher />
  </section>
</template>
