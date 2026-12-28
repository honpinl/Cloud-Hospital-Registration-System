<script setup lang="ts">
import { reactive, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { ElMessage } from 'element-plus'
import { saveMedicalRecord, type MedicalRecordVO, type SaveMedicalRecordCommand } from '../../api/staff/outpatient'

const props = defineProps<{
  registrationId: number
  record: MedicalRecordVO | null
  readOnly: boolean
}>()
const emit = defineEmits<{ (event: 'saved', record: MedicalRecordVO): void }>()
const { t } = useI18n()

const form = reactive<SaveMedicalRecordCommand>({
  chiefComplaint: '',
  presentIllness: '',
  pastHistory: '',
  preliminaryDiagnosis: '',
  finalDiagnosis: '',
  doctorAdvice: ''
})
const saving = ref(false)

function applyRecord(record: MedicalRecordVO | null): void {
  form.chiefComplaint = record?.chiefComplaint || ''
  form.presentIllness = record?.presentIllness || ''
  form.pastHistory = record?.pastHistory || ''
  form.preliminaryDiagnosis = record?.preliminaryDiagnosis || ''
  form.finalDiagnosis = record?.finalDiagnosis || ''
  form.doctorAdvice = record?.doctorAdvice || ''
}

watch(
  () => [props.record, props.readOnly] as const,
  ([record]) => applyRecord(record ?? null),
  { immediate: true }
)

function errorMessage(error: unknown): string {
  return error instanceof Error && error.message ? error.message : t('common.failed')
}

async function save(): Promise<void> {
  if (props.readOnly || saving.value) return
  const command: SaveMedicalRecordCommand = {
    chiefComplaint: form.chiefComplaint.trim(),
    presentIllness: form.presentIllness.trim(),
    pastHistory: form.pastHistory.trim(),
    preliminaryDiagnosis: form.preliminaryDiagnosis.trim(),
    finalDiagnosis: form.finalDiagnosis.trim(),
    doctorAdvice: form.doctorAdvice.trim()
  }
  if (Object.values(command).every((value) => !value)) {
    ElMessage.warning(t('medicalRecord.empty'))
    return
  }
  if (command.preliminaryDiagnosis.length > 500 || command.finalDiagnosis.length > 500) {
    ElMessage.warning(t('medicalRecord.diagnosisTooLong'))
    return
  }
  if (Object.values(command).some((value) => value.length > 10000)) {
    ElMessage.warning(t('medicalRecord.textTooLong'))
    return
  }
  saving.value = true
  try {
    const result = await saveMedicalRecord(props.registrationId, command)
    if (result.list[0]) emit('saved', result.list[0])
    ElMessage.success(result.msg || t('medicalRecord.saved'))
  } catch (error) {
    ElMessage.error(errorMessage(error))
  } finally {
    saving.value = false
  }
}
</script>

<template>
  <section class="record-panel">
    <div class="panel-heading">
      <div>
        <h2>{{ t('outpatient.record.title') }}</h2>
        <p class="panel-desc">{{ t('outpatient.record.subtitle') }}</p>
      </div>
      <el-tag v-if="readOnly" type="info" effect="light">{{ t('common.readOnly') }}</el-tag>
      <el-tag v-else type="warning" effect="light">{{ t('outpatient.record.editing') }}</el-tag>
    </div>

    <div v-if="readOnly" class="readonly-banner" role="status">
      {{ t('outpatient.record.readOnlyHint') }}
    </div>

    <el-form label-position="top" :disabled="readOnly || saving" class="record-form" @submit.prevent>
      <div class="form-grid two-cols">
        <el-form-item :label="t('outpatient.record.chiefComplaint')" prop="chiefComplaint">
          <el-input
            v-model="form.chiefComplaint"
            type="textarea"
            :autosize="{ minRows: 2, maxRows: 5 }"
            maxlength="10000"
            :placeholder="readOnly ? '' : t('outpatient.record.placeholder')"
          />
        </el-form-item>
        <el-form-item :label="t('outpatient.record.preliminaryDiagnosis')" prop="preliminaryDiagnosis">
          <el-input
            v-model="form.preliminaryDiagnosis"
            type="textarea"
            :autosize="{ minRows: 2, maxRows: 5 }"
            maxlength="500"
            show-word-limit
            :placeholder="readOnly ? '' : t('outpatient.record.diagnosisPlaceholder')"
          />
        </el-form-item>
        <el-form-item :label="t('outpatient.record.presentIllness')" prop="presentIllness" class="span-two">
          <el-input
            v-model="form.presentIllness"
            type="textarea"
            :autosize="{ minRows: 3, maxRows: 8 }"
            maxlength="10000"
            :placeholder="readOnly ? '' : t('outpatient.record.placeholder')"
          />
        </el-form-item>
        <el-form-item :label="t('outpatient.record.pastHistory')" prop="pastHistory" class="span-two">
          <el-input
            v-model="form.pastHistory"
            type="textarea"
            :autosize="{ minRows: 2, maxRows: 6 }"
            maxlength="10000"
            :placeholder="readOnly ? '' : t('outpatient.record.pastHistoryPlaceholder')"
          />
        </el-form-item>
        <el-form-item :label="t('outpatient.record.finalDiagnosis')" prop="finalDiagnosis">
          <el-input
            v-model="form.finalDiagnosis"
            type="textarea"
            :autosize="{ minRows: 2, maxRows: 5 }"
            maxlength="500"
            show-word-limit
            :placeholder="readOnly ? '' : t('outpatient.record.diagnosisPlaceholder')"
          />
        </el-form-item>
        <el-form-item :label="t('outpatient.record.doctorAdvice')" prop="doctorAdvice">
          <el-input
            v-model="form.doctorAdvice"
            type="textarea"
            :autosize="{ minRows: 2, maxRows: 5 }"
            maxlength="10000"
            :placeholder="readOnly ? '' : t('outpatient.record.doctorAdvicePlaceholder')"
          />
        </el-form-item>
      </div>
    </el-form>

    <div class="panel-footer">
      <p v-if="record?.updatedAt" class="saved-at">{{ t('outpatient.record.savedAt', { updatedAt: record.updatedAt }) }}</p>
      <p v-else class="saved-at">{{ t('outpatient.record.unsaved') }}</p>
      <el-button v-if="!readOnly" type="primary" :loading="saving" @click="save">
        {{ t('outpatient.record.action.save') }}
      </el-button>
    </div>
  </section>
</template>

<style scoped>
.record-panel {
  background: var(--color-surface);
  border: 1.5px solid var(--color-border);
  border-radius: 20px;
  padding: 22px 24px;
  margin-bottom: 20px;
}
.panel-heading {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16px;
  margin-bottom: 14px;
}
.panel-heading h2 {
  margin: 0 0 4px;
  font-size: 1.16em;
  color: var(--color-text);
}
.panel-desc {
  margin: 0;
  color: var(--color-text-2);
  font-size: 0.88em;
}
.readonly-banner {
  padding: 11px 14px;
  border-radius: 12px;
  background: var(--color-status-info-soft);
  color: var(--color-text);
  margin-bottom: 14px;
  font-size: 0.9em;
}
.form-grid {
  display: grid;
  gap: 2px 20px;
}
.two-cols {
  grid-template-columns: repeat(2, minmax(0, 1fr));
}
.span-two {
  grid-column: 1 / -1;
}
.record-form :deep(textarea) {
  line-height: 1.7;
}
.panel-footer {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 12px;
  padding-top: 4px;
}
.saved-at {
  margin: 0;
  color: var(--color-text-2);
  font-size: 0.84em;
}
@media (max-width: 900px) {
  .two-cols {
    grid-template-columns: 1fr;
  }
  .span-two {
    grid-column: auto;
  }
  .record-panel {
    padding: 18px 16px;
  }
}
</style>
