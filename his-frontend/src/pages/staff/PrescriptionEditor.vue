<script setup lang="ts">
import { onMounted, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  createPrescriptions,
  listEnabledDrugs,
  listPrescriptions,
  voidPrescription,
  type CreatePrescriptionsCommand,
  type DrugVO,
  type PaymentMethod,
  type PrescriptionDraft,
  type PrescriptionVO
} from '../../api/staff/prescription'
import FormDraftBanner from '../../components/FormDraftBanner.vue'
import { useFormDraft } from '../../composables/useFormDraft'

const props = defineProps<{ registrationId: number; inConsultation: boolean }>()
const { t, locale } = useI18n()

const prescriptions = ref<PrescriptionVO[]>([])
const drugs = ref<DrugVO[]>([])
const loading = ref(false)
const saving = ref(false)
const voidingId = ref<number | null>(null)
const drafts = ref<PrescriptionDraft[]>([newDraft()])
const paymentOptions: PaymentMethod[] = ['SIMULATED_CASH', 'SIMULATED_ONLINE', 'MEDICAL_INSURANCE_CARD_DEMO']
let applyingDraft = false

function newItem() {
  return { drugId: null as number | null, quantity: 1, usageMethod: '', dosage: '', frequency: '', days: 1 }
}

function newDraft(): PrescriptionDraft {
  return { selectedPaymentMethod: '', items: [newItem()] }
}

function errorMessage(error: unknown): string {
  return error instanceof Error && error.message ? error.message : t('common.failed')
}

function formatMoney(value: number | string | null | undefined): string {
  return Number(value || 0).toFixed(2)
}

function drugName(drug: DrugVO): string {
  return locale.value === 'en-US' ? drug.nameEn || drug.nameZh : drug.nameZh
}

function drugOptionLabel(drug: DrugVO): string {
  return `${drugName(drug)} · ${drug.spec} · ¥${formatMoney(drug.unitPrice)}/${drug.unit}`
}

function findDrug(drugId: number | null | undefined): DrugVO | undefined {
  return drugs.value.find((drug) => drug.id === drugId)
}

function itemAmount(item: PrescriptionDraft['items'][number]): number {
  const drug = findDrug(item.drugId)
  return drug ? Number(drug.unitPrice) * Number(item.quantity || 0) : 0
}

function draftTotal(draft: PrescriptionDraft): number {
  return draft.items.reduce((sum, item) => sum + itemAmount(item), 0)
}

function statusTagType(status: string): 'warning' | 'primary' | 'success' | 'info' | 'danger' {
  const types: Record<string, 'warning' | 'primary' | 'success' | 'info' | 'danger'> = {
    WAIT_PAY: 'warning', WAIT_DISPENSE: 'primary', DISPENSED: 'success',
    VOIDED: 'info', REFUNDED: 'danger', RETURNED: 'info'
  }
  return types[status] || 'info'
}

function addDraft(): void {
  drafts.value.push(newDraft())
}

function removeDraft(index: number): void {
  if (drafts.value.length <= 1) return
  drafts.value.splice(index, 1)
}

function addItem(draft: PrescriptionDraft): void {
  draft.items.push(newItem())
}

function removeItem(draft: PrescriptionDraft, index: number): void {
  if (draft.items.length <= 1) return
  draft.items.splice(index, 1)
}

function resetLocalDrafts(): void {
  applyingDraft = true
  drafts.value = [newDraft()]
  applyingDraft = false
}

const { pendingDraft, savedAt, restoreDraft, discardDraft, clearDraft, scheduleDraft } = useFormDraft<PrescriptionDraft[]>({
  namespace: 'staff-prescription',
  scope: () => props.registrationId,
  enabled: () => props.inConsultation && !saving.value,
  onRestore: (data) => {
    applyingDraft = true
    const restored = Array.isArray(data) && data.length ? data : [newDraft()]
    drafts.value = restored.map((source: any) => ({
      selectedPaymentMethod: paymentOptions.includes(source?.selectedPaymentMethod) ? source.selectedPaymentMethod : '',
      items: (Array.isArray(source?.items) && source.items.length ? source.items : [newItem()]).map((item: any) => ({
        drugId: Number.isInteger(item?.drugId) ? item.drugId : null,
        quantity: Number.isFinite(Number(item?.quantity)) ? Math.max(1, Math.trunc(Number(item.quantity))) : 1,
        usageMethod: typeof item?.usageMethod === 'string' ? item.usageMethod : '',
        dosage: typeof item?.dosage === 'string' ? item.dosage : '',
        frequency: typeof item?.frequency === 'string' ? item.frequency : '',
        days: Number.isFinite(Number(item?.days)) ? Math.max(1, Math.trunc(Number(item.days))) : 1
      }))
    }))
    applyingDraft = false
  }
})

watch(drafts, () => {
  if (applyingDraft || saving.value || !props.inConsultation) return
  scheduleDraft(drafts.value.map((item) => ({ selectedPaymentMethod: item.selectedPaymentMethod, items: item.items.map((line) => ({ ...line })) })))
}, { deep: true, flush: 'sync' })

function abandonDraft(): void {
  discardDraft()
  resetLocalDrafts()
}

async function loadPrescriptions(): Promise<void> {
  const result = await listPrescriptions(props.registrationId)
  prescriptions.value = result.list || []
}

async function loadAll(): Promise<void> {
  loading.value = true
  try {
    const [prescriptionResult, drugResult] = await Promise.all([
      listPrescriptions(props.registrationId),
      listEnabledDrugs()
    ])
    prescriptions.value = prescriptionResult.list || []
    drugs.value = drugResult.list || []
  } catch (error) {
    ElMessage.error(errorMessage(error))
  } finally {
    loading.value = false
  }
}

function validateDrafts(): string | null {
  for (const draft of drafts.value) {
    if (!draft.selectedPaymentMethod) return 'prescription.paymentMethod.required'
    if (!draft.items.length) return 'prescription.items.empty'
    for (const item of draft.items) {
      if (item.drugId === null) return 'prescription.editor.drugRequired'
      if (!Number.isInteger(item.quantity) || item.quantity <= 0) return 'prescription.quantity.invalid'
      if (!Number.isInteger(item.days) || item.days <= 0) return 'prescription.days.invalid'
      if (!item.usageMethod.trim() || !item.dosage.trim() || !item.frequency.trim()) return 'prescription.usage.required'
      if ([item.usageMethod, item.dosage, item.frequency].some((text) => text.trim().length > 100)) {
        return 'prescription.usage.tooLong'
      }
    }
  }
  return null
}

async function submit(): Promise<void> {
  if (saving.value || !props.inConsultation) return
  const invalidKey = validateDrafts()
  if (invalidKey) {
    ElMessage.warning(t(invalidKey))
    return
  }
  const command: CreatePrescriptionsCommand = {
    registrationId: props.registrationId,
    prescriptions: drafts.value.map((draft) => ({
      selectedPaymentMethod: draft.selectedPaymentMethod as PaymentMethod,
      items: draft.items.map((item) => ({
        drugId: item.drugId as number,
        quantity: item.quantity,
        usageMethod: item.usageMethod.trim(),
        dosage: item.dosage.trim(),
        frequency: item.frequency.trim(),
        days: item.days
      }))
    }))
  }
  saving.value = true
  try {
    const result = await createPrescriptions(command)
    ElMessage.success(result.msg || t('prescription.created'))
    resetLocalDrafts()
    clearDraft()
    await loadPrescriptions()
  } catch (error) {
    ElMessage.error(errorMessage(error))
  } finally {
    saving.value = false
  }
}

async function voidOne(prescription: PrescriptionVO): Promise<void> {
  try {
    await ElMessageBox.confirm(t('prescription.void.body'), t('prescription.void.title'), {
      type: 'warning', confirmButtonText: t('prescription.void.action'), cancelButtonText: t('common.cancel')
    })
  } catch {
    return
  }
  voidingId.value = prescription.id
  try {
    const result = await voidPrescription(prescription.id)
    ElMessage.success(result.msg || t('prescription.void.success'))
    await loadPrescriptions()
  } catch (error) {
    ElMessage.error(errorMessage(error))
    await loadPrescriptions().catch(() => undefined)
  } finally {
    voidingId.value = null
  }
}

watch(() => props.registrationId, () => { resetLocalDrafts(); void loadAll() })
watch(() => props.inConsultation, (editing) => { if (!editing) { resetLocalDrafts(); clearDraft() } })
onMounted(loadAll)
</script>

<template>
  <section class="prescription-panel" v-loading="loading">
    <div class="panel-heading">
      <div>
        <h2>{{ t('prescription.editor.title') }}</h2>
        <p class="panel-desc">{{ t('prescription.editor.subtitle') }}</p>
      </div>
      <el-tag type="info" effect="plain">{{ t('common.status') }} · {{ t(`enum.registrationStatus.${props.inConsultation ? 'IN_CONSULTATION' : 'COMPLETED'}`) }}</el-tag>
    </div>

    <div v-if="inConsultation" class="editor-area">
      <el-alert :title="t('outpatient.payment.doctorNotice')" type="info" :closable="false" show-icon />
      <FormDraftBanner :pending="!!pendingDraft" :saved-at="pendingDraft?.savedAt || savedAt" :disabled="saving" @restore="restoreDraft" @discard="abandonDraft" />
      <div class="free-text-note">{{ t('prescription.editor.freeTextNotice') }}</div>
      <article v-for="(draft, draftIndex) in drafts" :key="draftIndex" class="draft-card">
        <header class="draft-head">
          <div class="draft-title">{{ t('prescription.editor.draftTitle', { index: draftIndex + 1 }) }}</div>
          <el-button v-if="drafts.length > 1" link type="danger" :disabled="saving" @click="removeDraft(draftIndex)">
            {{ t('prescription.editor.removeDraft') }}
          </el-button>
        </header>

        <div v-for="(item, itemIndex) in draft.items" :key="itemIndex" class="draft-item">
          <div class="item-head">
            <span>{{ t('prescription.editor.itemTitle', { index: itemIndex + 1 }) }}</span>
            <el-button v-if="draft.items.length > 1" link :disabled="saving" @click="removeItem(draft, itemIndex)">
              {{ t('prescription.editor.removeItem') }}
            </el-button>
          </div>
          <div class="field-grid">
            <label class="field drug-field">
              <span>{{ t('prescription.editor.drug') }}</span>
              <el-select
                v-model="item.drugId"
                filterable
                clearable
                :disabled="saving"
                :placeholder="drugs.length ? t('prescription.editor.selectDrug') : t('prescription.editor.noDrugs')"
              >
                <el-option v-for="drug in drugs" :key="drug.id" :label="drugOptionLabel(drug)" :value="drug.id" />
              </el-select>
              <small v-if="findDrug(item.drugId)" class="drug-stock">
                {{ t('prescription.editor.stockNotice', { stock: findDrug(item.drugId)?.stockQuantity, unit: findDrug(item.drugId)?.unit }) }}
              </small>
            </label>
            <label class="field quantity-field">
              <span>{{ t('prescription.editor.quantity') }}</span>
              <el-input-number v-model="item.quantity" :min="1" :step="1" step-strictly :disabled="saving" />
            </label>
            <label class="field days-field">
              <span>{{ t('prescription.editor.days') }}</span>
              <el-input-number v-model="item.days" :min="1" :step="1" step-strictly :disabled="saving" />
            </label>
            <label class="field">
              <span>{{ t('prescription.editor.usageMethod') }}</span>
              <el-input v-model="item.usageMethod" maxlength="100" :disabled="saving" :placeholder="t('prescription.editor.exampleUsage')" />
            </label>
            <label class="field">
              <span>{{ t('prescription.editor.dosage') }}</span>
              <el-input v-model="item.dosage" maxlength="100" :disabled="saving" :placeholder="t('prescription.editor.exampleDosage')" />
            </label>
            <label class="field">
              <span>{{ t('prescription.editor.frequency') }}</span>
              <el-input v-model="item.frequency" maxlength="100" :disabled="saving" :placeholder="t('prescription.editor.exampleFrequency')" />
            </label>
          </div>
          <div class="item-preview">
            <span>{{ t('prescription.editor.unitPrice') }}：¥{{ formatMoney(findDrug(item.drugId)?.unitPrice) }}</span>
            <span>{{ t('prescription.editor.itemAmount') }}：<b>¥{{ formatMoney(itemAmount(item)) }}</b></span>
          </div>
        </div>

        <div class="draft-tools">
          <el-button plain :disabled="saving" @click="addItem(draft)">{{ t('prescription.editor.addItem') }}</el-button>
        </div>
        <div class="payment-line">
          <div class="payment-question">{{ t('outpatient.payment.optionsLabel') }}</div>
          <el-radio-group v-model="draft.selectedPaymentMethod" :disabled="saving">
            <el-radio v-for="method in paymentOptions" :key="method" :value="method">
              {{ t(`enum.paymentMethod.${method}`) }}
            </el-radio>
          </el-radio-group>
          <span class="sim-note">{{ t('outpatient.payment.simulatedNotice') }}</span>
        </div>
        <div class="draft-total">
          {{ t('prescription.editor.totalAmount') }}：<b>¥{{ formatMoney(draftTotal(draft)) }}</b>
        </div>
      </article>

      <div class="editor-actions">
        <el-button plain :disabled="saving" @click="addDraft">{{ t('prescription.editor.addPrescription') }}</el-button>
        <el-button type="primary" :loading="saving" @click="submit">
          {{ saving ? t('prescription.editor.submitting') : t('prescription.editor.submit') }}
        </el-button>
      </div>
      <p class="preview-note">{{ t('prescription.editor.previewNotice') }}</p>
    </div>
    <div v-else class="locked-hint">{{ t('prescription.editor.completedReadOnly') }}</div>

    <div class="issued-area">
      <h3>{{ t('prescription.list.title') }}</h3>
      <div v-if="!loading && !prescriptions.length" class="issued-empty">{{ t('prescription.editor.empty') }}</div>
      <article v-for="item in prescriptions" :key="item.id" class="issued-card">
        <header class="issued-head">
          <div>
            <span class="issued-no">{{ item.prescriptionNo }}</span>
            <span class="issued-time">{{ item.createdAt }}</span>
          </div>
          <div class="issued-head-right">
            <el-tag :type="statusTagType(item.status)" effect="light">
              {{ t(`enum.prescriptionStatus.${item.status}`) }}
            </el-tag>
            <span class="issued-total">¥{{ formatMoney(item.totalAmount) }}</span>
          </div>
        </header>
        <el-table :data="item.items" size="small">
          <el-table-column :label="t('prescription.list.drug')" min-width="170">
            <template #default="{ row }">
              <b>{{ row.drugNameSnapshot }}</b>
              <div class="subline">{{ row.specSnapshot }}</div>
            </template>
          </el-table-column>
          <el-table-column :label="t('prescription.editor.unitPrice')" width="100">
            <template #default="{ row }">¥{{ formatMoney(row.unitPriceSnapshot) }}</template>
          </el-table-column>
          <el-table-column :label="t('prescription.editor.quantity')" prop="quantity" width="76" />
          <el-table-column :label="t('prescription.editor.days')" prop="days" width="76" />
          <el-table-column :label="t('prescription.editor.usageShort')" min-width="180">
            <template #default="{ row }">
              {{ row.usageMethod }} · {{ row.dosage }} · {{ row.frequency }}
            </template>
          </el-table-column>
          <el-table-column :label="t('prescription.editor.itemAmount')" width="110">
            <template #default="{ row }"><b>¥{{ formatMoney(row.amount) }}</b></template>
          </el-table-column>
        </el-table>
        <div class="payment-facts">
          <div><span>{{ t('outpatient.payment.selectedLabel') }}：</span><b>{{ item.selectedPaymentMethod ? t(`enum.paymentMethod.${item.selectedPaymentMethod}`) : '—' }}</b></div>
          <div>
            <span>{{ t('outpatient.payment.actualLabel') }}：</span>
            <b>{{ item.paymentMethod ? t(`enum.paymentMethod.${item.paymentMethod}`) : t('outpatient.payment.notPaid') }}</b>
          </div>
          <div v-if="item.paymentMethodChangedReason" class="changed-reason">
            {{ t('prescription.list.changedReason', { reason: item.paymentMethodChangedReason }) }}
          </div>
        </div>
        <div v-if="item.canVoid && inConsultation" class="issued-actions">
          <el-button type="danger" plain :loading="voidingId === item.id" @click="voidOne(item)">
            {{ t('prescription.void.action') }}
          </el-button>
        </div>
      </article>
    </div>
  </section>
</template>

<style scoped>
.prescription-panel {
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
  margin-bottom: 12px;
}
.panel-heading h2 {
  margin: 0 0 4px;
  font-size: 1.16em;
}
.panel-desc {
  margin: 0;
  color: var(--color-text-2);
  font-size: 0.88em;
}
.free-text-note {
  font-size: 0.84em;
  color: var(--color-text-2);
  margin: 10px 2px 14px;
}
.draft-card {
  border: 1.5px dashed var(--color-border);
  border-radius: 16px;
  background: var(--color-surface-2);
  padding: 16px;
  margin-bottom: 14px;
}
.draft-head {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 10px;
}
.draft-title {
  font-weight: 800;
  color: var(--color-brand-ink);
}
.draft-item {
  background: var(--color-surface);
  border: 1px solid var(--color-border);
  border-radius: 12px;
  padding: 12px 14px;
  margin-bottom: 10px;
}
.item-head {
  display: flex;
  justify-content: space-between;
  align-items: center;
  font-size: 0.88em;
  color: var(--color-text-2);
  margin-bottom: 6px;
}
.field-grid {
  display: grid;
  grid-template-columns: minmax(250px, 1.5fr) repeat(2, 128px) repeat(3, minmax(125px, 1fr));
  gap: 10px;
}
.field {
  display: flex;
  flex-direction: column;
  gap: 4px;
  min-width: 0;
}
.field > span {
  font-size: 0.82em;
  color: var(--color-text-2);
  font-weight: 600;
}
.field :deep(.el-input-number) {
  width: 100%;
}
.drug-stock {
  color: var(--color-text-2);
  font-size: 0.78em;
}
.item-preview {
  display: flex;
  gap: 24px;
  justify-content: flex-end;
  margin-top: 9px;
  font-size: 0.86em;
  color: var(--color-text-2);
}
.item-preview b,
.draft-total b,
.issued-total {
  color: var(--color-brand-ink);
  font-variant-numeric: tabular-nums;
}
.draft-tools {
  margin: 6px 0 12px;
}
.payment-line {
  background: var(--color-bg-soft);
  border-radius: 12px;
  padding: 12px 14px;
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px 18px;
}
.payment-question {
  font-weight: 700;
}
.sim-note {
  color: var(--color-text-2);
  font-size: 0.8em;
}
.draft-total {
  text-align: right;
  margin-top: 11px;
  font-size: 0.95em;
}
.editor-actions {
  display: flex;
  justify-content: space-between;
  gap: 12px;
  margin-top: 4px;
}
.preview-note {
  font-size: 0.78em;
  color: var(--color-text-2);
  margin: 8px 0 0;
}
.locked-hint {
  padding: 12px 14px;
  border-radius: 12px;
  background: var(--color-status-info-soft);
  color: var(--color-text);
  font-size: 0.9em;
  margin-bottom: 14px;
}
.issued-area {
  margin-top: 20px;
}
.issued-area h3 {
  font-size: 1em;
  margin: 0 0 10px;
  color: var(--color-text);
}
.issued-empty {
  padding: 20px 0 8px;
  color: var(--color-text-2);
  font-size: 0.9em;
}
.issued-card {
  border: 1px solid var(--color-border);
  border-radius: 14px;
  padding: 14px 16px;
  margin-bottom: 12px;
  background: var(--color-surface);
}
.issued-head {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
  margin-bottom: 8px;
}
.issued-no {
  font-weight: 800;
  margin-right: 10px;
  color: var(--color-text);
  font-variant-numeric: tabular-nums;
}
.issued-time {
  color: var(--color-text-2);
  font-size: 0.8em;
}
.issued-head-right {
  display: flex;
  gap: 12px;
  align-items: center;
}
.issued-total {
  font-weight: 800;
}
.subline {
  color: var(--color-text-2);
  font-size: 0.8em;
}
.payment-facts {
  display: flex;
  flex-wrap: wrap;
  gap: 8px 22px;
  margin-top: 11px;
  font-size: 0.88em;
}
.payment-facts span {
  color: var(--color-text-2);
}
.changed-reason {
  width: 100%;
  color: var(--color-warn);
  font-size: 0.92em;
}
.issued-actions {
  display: flex;
  justify-content: flex-end;
  margin-top: 10px;
}
@media (max-width: 1300px) {
  .field-grid {
    grid-template-columns: repeat(3, minmax(130px, 1fr));
  }
  .drug-field {
    grid-column: 1 / -1;
  }
}
@media (max-width: 720px) {
  .prescription-panel {
    padding: 18px 14px;
  }
  .field-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
  .editor-actions {
    flex-direction: column;
  }
}
</style>
