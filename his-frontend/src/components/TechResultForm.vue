<script setup lang="ts">
import { computed } from 'vue'
import { useI18n } from 'vue-i18n'
import { RESULT_FIELDS, type TechOrderType, type TechResultFields } from '../utils/techResult'

const props = defineProps<{
  techType: TechOrderType
  modelValue: TechResultFields
  disabled?: boolean
}>()

const emit = defineEmits<{
  (event: 'update:modelValue', value: TechResultFields): void
}>()

const { t } = useI18n()
const fields = computed(() => RESULT_FIELDS[props.techType])

function onInput(key: string, event: Event): void {
  const value = (event.target as HTMLTextAreaElement).value
  emit('update:modelValue', { ...props.modelValue, [key]: value })
}

function onBlur(key: string): void {
  const next = { ...props.modelValue }
  next[key] = (next[key] ?? '').replace(/\s*\n+\s*/g, ' ').trim()
  emit('update:modelValue', next)
}
</script>

<template>
  <div class="result-form">
    <div v-for="field in fields" :key="field.key" class="result-field">
      <label class="field-label" :for="`result-${techType}-${field.key}`">
        {{ field.label }}<span v-if="field.optional" class="muted">{{ t('common.optional') }}</span>
      </label>
      <textarea
        :id="`result-${techType}-${field.key}`"
        class="textarea"
        rows="2"
        maxlength="1000"
        :value="modelValue[field.key] ?? ''"
        :placeholder="field.placeholder"
        :disabled="disabled"
        :aria-label="field.label"
        @input="onInput(field.key, $event)"
        @blur="onBlur(field.key)"
      />
    </div>
    <p class="hint">模板标签「{{ fields.map((f) => f.label).join('、') }}」由后端 Handler 按类型校验；多行输入会合并为单行。</p>
  </div>
</template>

<style scoped>
.result-form {
  margin-top: 0.3em;
}

.result-field {
  margin-bottom: 0.55em;
}

.result-field .field-label {
  display: block;
  margin-bottom: 0.25em;
}

.result-field .textarea {
  min-height: 3.6em;
  font-size: 0.9em;
}

.result-form .hint {
  margin: 0;
}
</style>
