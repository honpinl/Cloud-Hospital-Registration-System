<script setup lang="ts">
import { ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { readMedicalCardDemo, type MedicalCardReadVO } from '../api/p1'

defineProps<{ disabled?: boolean }>()
const token = defineModel<string>('token', { default: '' })
const emit = defineEmits<{ (event: 'authorization', verified: boolean): void }>()
const { t } = useI18n()

const reading = ref<'' | 'SUCCESS' | 'FAILURE'>('')
const scenario = ref<'' | 'SUCCESS' | 'FAILURE'>('')
const message = ref('')
const expiresAt = ref('')

async function read(cardScenario: 'SUCCESS' | 'FAILURE') {
  if (reading.value) return
  reading.value = cardScenario
  scenario.value = ''
  message.value = ''
  token.value = ''
  expiresAt.value = ''
  emit('authorization', false)
  try {
    const res: any = await readMedicalCardDemo(cardScenario)
    const data: MedicalCardReadVO | undefined = res.list?.[0]
    if (data?.success && data.authorizationToken) {
      scenario.value = 'SUCCESS'
      token.value = data.authorizationToken
      expiresAt.value = data.expiresAt || ''
      message.value = `${res.msg} ${t('demo.medicalCard.expiryNote', { time: data.expiresAt })}`
      emit('authorization', true)
    } else {
      scenario.value = 'FAILURE'
      message.value = res.msg || t('demo.medicalCard.failed')
    }
  } catch (error: any) {
    scenario.value = 'FAILURE'
    message.value = error?.message || t('demo.medicalCard.failed')
  } finally {
    reading.value = ''
  }
}

function reset() {
  token.value = ''
  scenario.value = ''
  message.value = ''
  expiresAt.value = ''
  emit('authorization', false)
}

defineExpose({ reset })
</script>

<template>
  <div class="medical-demo-reader" data-testid="medical-card-demo">
    <el-alert type="info" :closable="false" show-icon :title="t('demo.medicalCard.hint')" />
    <div class="reader-actions">
      <el-button type="primary" plain :loading="reading === 'SUCCESS'" :disabled="disabled || !!reading" @click="read('SUCCESS')">
        {{ t('demo.medicalCard.readSuccess') }}
      </el-button>
      <el-button type="danger" plain :loading="reading === 'FAILURE'" :disabled="disabled || !!reading" @click="read('FAILURE')">
        {{ t('demo.medicalCard.readFailure') }}
      </el-button>
    </div>
    <el-alert v-if="message" :type="scenario === 'SUCCESS' ? 'success' : 'error'" :closable="false" show-icon :title="message" />
  </div>
</template>

<style scoped>
.medical-demo-reader { display: grid; gap: 10px; margin: 10px 0 14px; }
.reader-actions { display: flex; gap: 8px; flex-wrap: wrap; }
</style>
