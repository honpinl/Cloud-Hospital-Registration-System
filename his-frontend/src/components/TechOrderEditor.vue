<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { ElMessage } from 'element-plus'
import {
  createTechOrders,
  listTechItems,
  type PaymentMethod,
  type TechItemVO,
  type TechOrderType,
  type TechOrderVO,
} from '../api/tech'
import FormDraftBanner from './FormDraftBanner.vue'
import { useFormDraft } from '../composables/useFormDraft'

const props = defineProps<{ registrationId: number }>()
const emit = defineEmits<{ (event: 'created', orders: TechOrderVO[]): void }>()

const { t } = useI18n()

const TYPES: TechOrderType[] = ['CHECK', 'LAB', 'TREATMENT']
// P1-A：医生只记录患者选择；医保卡（演示）实际收费时须在收费窗口完成模拟读卡授权。
const PAYMENT_METHODS: PaymentMethod[] = ['SIMULATED_CASH', 'SIMULATED_ONLINE', 'MEDICAL_INSURANCE_CARD_DEMO']

const items = ref<TechItemVO[]>([])
const itemsLoading = ref(false)
const selectedType = ref<TechOrderType>('CHECK')
const selectedItemIds = ref<number[]>([])
const paymentMethod = ref<PaymentMethod | ''>('')
const submitting = ref(false)
const errorText = ref('')
let applyingDraft = false
interface TechOrderDraft {
  selectedType: TechOrderType
  selectedItemIds: number[]
  paymentMethod: PaymentMethod | ''
}

const availableItems = computed(() => items.value.filter((item) => item.techType === selectedType.value && item.enabled))

watch(selectedType, () => {
  if (applyingDraft) return
  selectedItemIds.value = []
}, { flush: 'sync' })

const { pendingDraft, savedAt, restoreDraft, discardDraft, clearDraft, scheduleDraft } = useFormDraft<TechOrderDraft>({
  namespace: 'staff-tech-order',
  scope: () => props.registrationId,
  enabled: () => !submitting.value,
  onRestore: (data) => {
    applyingDraft = true
    selectedType.value = TYPES.includes(data.selectedType) ? data.selectedType : 'CHECK'
    selectedItemIds.value = Array.isArray(data.selectedItemIds) ? data.selectedItemIds.filter((id) => Number.isInteger(id)) : []
    paymentMethod.value = PAYMENT_METHODS.includes(data.paymentMethod as PaymentMethod) ? data.paymentMethod as PaymentMethod : ''
    applyingDraft = false
  }
})

watch([selectedType, selectedItemIds, paymentMethod], () => {
  if (applyingDraft || submitting.value) return
  scheduleDraft({ selectedType: selectedType.value, selectedItemIds: [...selectedItemIds.value], paymentMethod: paymentMethod.value })
}, { deep: true, flush: 'sync' })

async function loadItems(): Promise<void> {
  itemsLoading.value = true
  try {
    items.value = await listTechItems()
  } catch (error) {
    errorText.value = error instanceof Error ? error.message : String(error)
  } finally {
    itemsLoading.value = false
  }
}

function toggleItem(id: number, checked: boolean): void {
  if (checked) {
    if (!selectedItemIds.value.includes(id)) {
      selectedItemIds.value = [...selectedItemIds.value, id]
    }
  } else {
    selectedItemIds.value = selectedItemIds.value.filter((value) => value !== id)
  }
}

function reset(): void {
  applyingDraft = true
  selectedItemIds.value = []
  paymentMethod.value = ''
  applyingDraft = false
  errorText.value = ''
  clearDraft()
}

function abandonDraft(): void {
  discardDraft()
  applyingDraft = true
  selectedType.value = 'CHECK'
  selectedItemIds.value = []
  paymentMethod.value = ''
  applyingDraft = false
  errorText.value = ''
}

async function submit(): Promise<void> {
  errorText.value = ''
  if (selectedItemIds.value.length === 0) {
    ElMessage.warning(t('doctor.chooseItems'))
    return
  }
  if (!paymentMethod.value) {
    ElMessage.warning(t('doctor.choosePayment'))
    return
  }
  if (submitting.value) {
    return
  }
  submitting.value = true
  try {
    const created = await createTechOrders({
      registrationId: props.registrationId,
      orders: [
        {
          techType: selectedType.value,
          paymentMethod: paymentMethod.value,
          items: selectedItemIds.value.map((techItemId) => ({ techItemId, quantity: 1 })),
        },
      ],
    })
    ElMessage.success(t('doctor.createdSuccess', { count: created.length }))
    emit('created', created)
    reset()
  } catch (error) {
    errorText.value = error instanceof Error ? error.message : String(error)
    ElMessage.error(errorText.value)
  } finally {
    submitting.value = false
  }
}

onMounted(() => {
  void loadItems()
})
</script>

<template>
  <section class="card editor-card">
    <div class="editor-head">
      <h2>{{ t('doctor.editorTitle') }}</h2>
      <span class="tag-demo">{{ t('doctor.paymentLabel') }}</span>
    </div>
    <FormDraftBanner :pending="!!pendingDraft" :saved-at="pendingDraft?.savedAt || savedAt" :disabled="submitting" @restore="restoreDraft" @discard="abandonDraft" />

    <div class="field">
      <span class="field-label">{{ t('doctor.typeLabel') }}</span>
      <div class="type-row" role="group" :aria-label="t('doctor.typeLabel')">
        <button
          v-for="type in TYPES"
          :key="type"
          type="button"
          class="type-btn"
          :class="{ active: selectedType === type }"
          :aria-pressed="selectedType === type"
          @click="selectedType = type"
        >
          {{ t(`enum.techType.${type}`) }}
        </button>
      </div>
    </div>

    <div class="field">
      <span class="field-label">{{ t('doctor.itemsLabel') }}</span>
      <p v-if="itemsLoading" class="hint">{{ t('common.loading') }}</p>
      <p v-else-if="availableItems.length === 0" class="hint">{{ t('doctor.noItems') }}</p>
      <div v-else class="item-grid">
        <label v-for="item in availableItems" :key="item.id" class="item-option" :class="{ checked: selectedItemIds.includes(item.id) }">
          <input
            type="checkbox"
            :checked="selectedItemIds.includes(item.id)"
            @change="toggleItem(item.id, ($event.target as HTMLInputElement).checked)"
          />
          <span class="item-main">
            <strong>{{ item.nameZh }}</strong>
            <small>{{ item.nameEn }} · {{ item.itemCode }}</small>
            <small>{{ item.departmentNameZh }} · ¥{{ Number(item.unitPrice).toFixed(2) }}</small>
          </span>
        </label>
      </div>
    </div>

    <div class="field">
      <span class="field-label">{{ t('doctor.paymentLabel') }}</span>
      <div class="payment-row" role="radiogroup" :aria-label="t('doctor.paymentLabel')">
        <label v-for="method in PAYMENT_METHODS" :key="method" class="payment-option" :class="{ checked: paymentMethod === method }">
          <input v-model="paymentMethod" type="radio" name="payment-method" :value="method" />
          <span>{{ t(`enum.paymentMethod.${method}`) }}</span>
        </label>
      </div>
      <p class="hint">{{ t('doctor.paymentHint') }}</p>
    </div>

    <p v-if="errorText" class="notice danger" role="alert">{{ errorText }}</p>

    <div class="editor-actions">
      <button class="btn btn-primary" type="button" :disabled="submitting" @click="submit">
        {{ submitting ? t('doctor.submitting') : t('doctor.submit') }}
      </button>
      <button class="btn btn-outline" type="button" :disabled="submitting" @click="reset">{{ t('doctor.reset') }}</button>
    </div>
  </section>
</template>

<style scoped>
.editor-card {
  padding: 1.2em 1.3em;
  box-shadow: none;
}

.editor-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 0.6em;
  flex-wrap: wrap;
  margin-bottom: 0.9em;
}

.editor-head h2 {
  margin: 0;
  font-size: 1.05em;
}

.type-row,
.payment-row {
  display: flex;
  flex-wrap: wrap;
  gap: 0.45em;
}

.type-btn {
  border: 1px solid var(--color-border);
  background: var(--color-surface-2);
  color: var(--color-text-2);
  border-radius: 0.75em;
  padding: 0.55em 1.1em;
  font-weight: 700;
}

.type-btn.active {
  background: var(--color-brand-gradient);
  border-color: transparent;
  color: #fff;
}

.item-grid {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(230px, 1fr));
  gap: 0.5em;
}

.item-option {
  display: flex;
  align-items: flex-start;
  gap: 0.55em;
  padding: 0.65em 0.75em;
  border-radius: 0.8em;
  border: 1px solid var(--color-border);
  background: var(--color-surface-2);
  cursor: pointer;
  line-height: 1.45;
}

.item-option.checked,
.payment-option.checked {
  border-color: var(--color-brand-2);
  background: var(--color-bg-soft);
}

.item-option input,
.payment-option input {
  margin-top: 0.25em;
  accent-color: var(--color-brand);
}

.item-main {
  display: flex;
  flex-direction: column;
  gap: 0.1em;
  min-width: 0;
}

.item-main strong {
  font-size: 0.88em;
}

.item-main small {
  font-size: 0.74em;
  color: var(--color-text-2);
  overflow-wrap: anywhere;
}

.payment-option {
  display: inline-flex;
  align-items: center;
  gap: 0.4em;
  padding: 0.5em 0.75em;
  border-radius: 0.75em;
  border: 1px solid var(--color-border);
  background: var(--color-surface-2);
  cursor: pointer;
  font-size: 0.88em;
  font-weight: 600;
}

.editor-actions {
  display: flex;
  gap: 0.5em;
  flex-wrap: wrap;
  margin-top: 0.3em;
}
</style>
