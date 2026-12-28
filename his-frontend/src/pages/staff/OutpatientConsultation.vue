<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useI18n } from 'vue-i18n'
import { ElMessage, ElMessageBox } from 'element-plus'
import MedicalRecordForm from './MedicalRecordForm.vue'
import PrescriptionEditor from './PrescriptionEditor.vue'
import TechOrderEditor from '../../components/TechOrderEditor.vue'
import { getDoctorOrders, voidTechOrder as requestVoidTechOrder, type TechOrderVO } from '../../api/tech'
import {
  completeConsultation,
  getMedicalRecord,
  listCompletedVisits,
  listCurrentVisits,
  type MedicalRecordVO,
  type OutpatientVisitVO
} from '../../api/staff/outpatient'

const { t, locale } = useI18n()
const route = useRoute()
const router = useRouter()
const registrationId = computed(() => Number(route.params.registrationId))
const loading = ref(true)
const acting = ref(false)
const loadError = ref('')
const visit = ref<OutpatientVisitVO | null>(null)
const record = ref<MedicalRecordVO | null>(null)
const techOrders = ref<TechOrderVO[]>([])
const voidingTechId = ref<number | null>(null)

const inConsultation = computed(() => visit.value?.status === 'IN_CONSULTATION')
const completed = computed(() => visit.value?.status === 'COMPLETED')

function errorMessage(error: unknown): string {
  return error instanceof Error && error.message ? error.message : t('common.failed')
}

function localizedDepartment(value: OutpatientVisitVO): string {
  return locale.value === 'en-US' ? value.departmentNameEn || value.departmentNameZh : value.departmentNameZh
}

function localizedDoctor(value: OutpatientVisitVO): string {
  return locale.value === 'en-US' ? value.doctorNameEn || value.doctorNameZh : value.doctorNameZh
}

function localizedTechDepartment(value: TechOrderVO): string {
  const zh = value.executingDepartmentName || '—'
  return locale.value === 'en-US' ? value.executingDepartmentNameEn || zh : zh
}

function techStatusType(status: string): 'warning' | 'primary' | 'success' | 'info' | 'danger' {
  const types: Record<string, 'warning' | 'primary' | 'success' | 'info' | 'danger'> = {
    WAIT_PAY: 'warning', WAIT_EXECUTE: 'primary', COMPLETED: 'success', VOIDED: 'info', REFUNDED: 'danger'
  }
  return types[status] || 'info'
}

function statusTagType(status: string): 'warning' | 'primary' | 'success' | 'info' | 'danger' {
  const types: Record<string, 'warning' | 'primary' | 'success' | 'info' | 'danger'> = {
    WAIT_CONSULTATION: 'warning', IN_CONSULTATION: 'primary', COMPLETED: 'success'
  }
  return types[status] || 'info'
}

async function loadAll(): Promise<void> {
  if (!Number.isInteger(registrationId.value) || registrationId.value <= 0) {
    loadError.value = t('outpatient.consultation.invalidRegistration')
    loading.value = false
    return
  }
  loading.value = true
  loadError.value = ''
  try {
    const [currentResult, completedResult, recordResult, doctorOrders] = await Promise.all([
      listCurrentVisits(),
      listCompletedVisits(),
      getMedicalRecord(registrationId.value),
      getDoctorOrders(registrationId.value)
    ])
    visit.value = [...(currentResult.list || []), ...(completedResult.list || [])]
      .find((item) => item.registrationId === registrationId.value) || null
    record.value = recordResult.list?.[0] || null
    techOrders.value = doctorOrders || []
    if (!visit.value) {
      loadError.value = t('outpatient.consultation.notFound')
    }
  } catch (error) {
    loadError.value = errorMessage(error)
  } finally {
    loading.value = false
  }
}

function backToList(): void {
  void router.push({ name: 'outpatient-workbench' })
}

async function onRecordSaved(saved: MedicalRecordVO): Promise<void> {
  record.value = saved
}

async function loadTechOrders(): Promise<void> {
  techOrders.value = await getDoctorOrders(registrationId.value)
}

async function onTechCreated(): Promise<void> {
  await loadTechOrders()
}

async function voidTechOrder(order: TechOrderVO): Promise<void> {
  try {
    await ElMessageBox.confirm(t('doctor.voidConfirmBody'), t('doctor.voidConfirmTitle'), {
      type: 'warning', confirmButtonText: t('doctor.voidBtn'), cancelButtonText: t('common.cancel')
    })
  } catch {
    return
  }
  voidingTechId.value = order.id
  try {
    await requestVoidTechOrder(order.id)
    ElMessage.success(t('doctor.voidSuccess'))
    await loadTechOrders()
  } catch (error) {
    ElMessage.error(errorMessage(error))
    await loadTechOrders().catch(() => undefined)
  } finally {
    voidingTechId.value = null
  }
}

async function finish(): Promise<void> {
  if (!visit.value || acting.value) return
  try {
    await ElMessageBox.confirm(t('outpatient.complete.body'), t('outpatient.complete.title'), {
      type: 'warning', confirmButtonText: t('outpatient.complete.action'), cancelButtonText: t('common.cancel')
    })
  } catch {
    return
  }
  acting.value = true
  try {
    const result = await completeConsultation(visit.value.registrationId)
    if (result.list[0]) visit.value = result.list[0]
    const latestRecord = await getMedicalRecord(visit.value.registrationId)
    record.value = latestRecord.list?.[0] || null
    ElMessage.success(result.msg || t('outpatient.complete.success'))
  } catch (error) {
    ElMessage.error(errorMessage(error))
    await loadAll()
  } finally {
    acting.value = false
  }
}

onMounted(loadAll)
</script>

<template>
  <div class="outpatient-consultation" v-loading="loading">
    <div class="top-actions">
      <el-button plain @click="backToList">← {{ t('outpatient.waiting.title') }}</el-button>
      <el-button :loading="loading" @click="loadAll">{{ t('common.refresh') }}</el-button>
    </div>

    <div v-if="loadError" class="error-state page-card" role="alert">
      <h1>{{ t('outpatient.consultation.loadFailed') }}</h1>
      <p>{{ loadError }}</p>
      <div class="error-actions">
        <el-button type="primary" @click="loadAll">{{ t('common.refresh') }}</el-button>
        <el-button @click="backToList">{{ t('outpatient.backToList') }}</el-button>
      </div>
    </div>

    <template v-else-if="visit">
      <section class="patient-hero">
        <div class="hero-main">
          <div class="avatar" aria-hidden="true">{{ visit.patientName.slice(0, 1) }}</div>
          <div>
            <div class="title-row">
              <h1>{{ visit.patientName }}</h1>
              <el-tag :type="statusTagType(visit.status)" effect="light">
                {{ t(`enum.registrationStatus.${visit.status}`) }}
              </el-tag>
            </div>
            <p class="hero-sub">
              {{ localizedDepartment(visit) }} · {{ visit.workDate }} · {{ t(`period.${visit.period}`) }}
            </p>
          </div>
        </div>
        <dl class="visit-facts">
          <div><dt>{{ t('outpatient.consultation.field.registrationNo') }}</dt><dd>{{ visit.registrationNo }}</dd></div>
          <div><dt>{{ t('outpatient.consultation.field.queueNo') }}</dt><dd>{{ visit.queueNo }}</dd></div>
          <div><dt>{{ t('outpatient.consultation.field.patientNo') }}</dt><dd>{{ visit.patientNo }}</dd></div>
          <div><dt>{{ t('outpatient.consultation.field.doctorName') }}</dt><dd>{{ localizedDoctor(visit) }}</dd></div>
          <div><dt>{{ t('outpatient.consultation.field.maskedDocumentNo') }}</dt><dd>{{ visit.maskedDocumentNo || '—' }}</dd></div>
          <div><dt>{{ t('outpatient.consultation.field.maskedPhone') }}</dt><dd>{{ visit.maskedPhone || '—' }}</dd></div>
        </dl>
      </section>

      <div v-if="completed" class="completed-banner" role="status">{{ t('outpatient.consultation.completedBanner') }}</div>
      <div v-else-if="inConsultation" class="consulting-banner">{{ t('outpatient.consultation.inConsultationBanner') }}</div>

      <MedicalRecordForm
        :registration-id="registrationId"
        :record="record"
        :read-only="!inConsultation"
        @saved="onRecordSaved"
      />

      <section class="tech-panel">
        <div class="panel-heading">
          <div>
            <h2>{{ t('outpatient.tech.title') }}</h2>
            <p class="panel-desc">{{ t('outpatient.tech.subtitle') }}</p>
          </div>
          <el-tag :type="inConsultation ? 'primary' : 'info'" effect="plain">
            {{ t(`enum.registrationStatus.${visit.status}`) }}
          </el-tag>
        </div>
        <TechOrderEditor v-if="inConsultation" :registration-id="registrationId" @created="onTechCreated" />

        <h3 class="orders-heading">{{ t('outpatient.tech.ordersTitle') }}</h3>
        <div v-if="!techOrders.length" class="tech-empty">{{ t('doctor.ordersEmpty') }}</div>
        <article v-for="order in techOrders" :key="order.id" class="tech-card">
          <header>
            <div>
              <b>{{ order.orderNo }}</b>
              <el-tag size="small" :type="techStatusType(order.status)" effect="light">
                {{ t(`enum.status.${order.status}`) }}
              </el-tag>
              <el-tag size="small" type="info" effect="plain">{{ t(`enum.techType.${order.techType}`) }}</el-tag>
            </div>
            <span class="order-total">¥{{ Number(order.totalAmount || 0).toFixed(2) }}</span>
          </header>
          <dl class="tech-meta">
            <div><dt>{{ t('outpatient.tech.result.department') }}</dt><dd>{{ localizedTechDepartment(order) }}</dd></div>
            <div><dt>{{ t('outpatient.tech.createdAt') }}</dt><dd>{{ order.createdAt || '—' }}</dd></div>
            <div><dt>{{ t('outpatient.payment.selectedLabel') }}</dt>
              <dd>{{ order.selectedPaymentMethod ? t(`enum.paymentMethod.${order.selectedPaymentMethod}`) : '—' }}</dd>
            </div>
            <div><dt>{{ t('outpatient.payment.actualLabel') }}</dt>
              <dd>{{ order.actualPaymentMethod ? t(`enum.paymentMethod.${order.actualPaymentMethod}`) : t('outpatient.payment.notPaid') }}</dd>
            </div>
          </dl>
          <el-table v-if="order.items?.length" :data="order.items" size="small" class="order-items">
            <el-table-column :label="t('outpatient.tech.item')" min-width="180">
              <template #default="{ row }">{{ row.itemNameSnapshot }}</template>
            </el-table-column>
            <el-table-column :label="t('outpatient.tech.unitPrice')" width="110">
              <template #default="{ row }">¥{{ Number(row.unitPriceSnapshot || 0).toFixed(2) }}</template>
            </el-table-column>
            <el-table-column :label="t('prescription.editor.quantity')" prop="quantity" width="80" />
            <el-table-column :label="t('prescription.editor.itemAmount')" width="110">
              <template #default="{ row }">¥{{ Number(row.amount || 0).toFixed(2) }}</template>
            </el-table-column>
          </el-table>
          <template v-if="order.status === 'COMPLETED'">
            <dl class="tech-meta">
              <div><dt>{{ t('outpatient.tech.result.doctor') }}</dt><dd>{{ order.resultDoctorName || '—' }}</dd></div>
              <div><dt>{{ t('outpatient.tech.result.completedAt') }}</dt><dd>{{ order.completedAt || '—' }}</dd></div>
            </dl>
            <div class="result-content">
              <div class="result-label">{{ t('outpatient.tech.result.resultContent') }} · {{ t('common.readOnly') }}</div>
              <p v-if="order.resultContent">{{ order.resultContent }}</p>
              <p v-else class="muted">{{ t('outpatient.tech.result.noContent') }}</p>
            </div>
          </template>
          <div v-else-if="order.status === 'VOIDED' || order.status === 'REFUNDED'" class="tech-closed-note">
            {{ t('outpatient.tech.closedNoResult') }}
          </div>
          <div v-else class="tech-pending-note">{{ t('outpatient.tech.pendingNoResult') }}</div>
          <div v-if="order.status === 'WAIT_PAY' && inConsultation" class="tech-actions">
            <el-button
              type="danger"
              plain
              :loading="voidingTechId === order.id"
              @click="voidTechOrder(order)"
            >{{ t('doctor.voidBtn') }}</el-button>
          </div>
        </article>
        <p class="tech-note">{{ t('outpatient.tech.result.integrationNote') }}</p>
      </section>

      <PrescriptionEditor :registration-id="registrationId" :in-consultation="inConsultation" />

      <section v-if="inConsultation" class="finish-panel">
        <div>
          <h2>{{ t('outpatient.complete.action') }}</h2>
          <p>{{ t('outpatient.complete.hint') }}</p>
        </div>
        <el-button type="primary" size="large" :loading="acting" @click="finish">
          {{ t('outpatient.complete.action') }}
        </el-button>
      </section>
    </template>
  </div>
</template>

<style scoped>
.outpatient-consultation {
  min-height: 300px;
}
.top-actions {
  display: flex;
  justify-content: space-between;
  margin-bottom: 14px;
}
.error-state {
  text-align: center;
  padding: 42px 20px;
}
.error-state h1 {
  font-size: 1.3em;
  margin: 0 0 10px;
}
.error-state p {
  color: var(--color-text-2);
}
.error-actions {
  display: flex;
  gap: 12px;
  justify-content: center;
  margin-top: 18px;
}
.patient-hero {
  background:
    radial-gradient(circle at 92% 8%, rgba(13, 148, 136, 0.13), transparent 32%),
    var(--color-surface);
  border: 1.5px solid var(--color-border);
  border-radius: 22px;
  padding: 22px 26px;
  margin-bottom: 16px;
}
.hero-main {
  display: flex;
  gap: 14px;
  align-items: center;
}
.avatar {
  width: 52px;
  height: 52px;
  border-radius: 16px;
  display: grid;
  place-items: center;
  font-size: 1.35em;
  font-weight: 800;
  color: var(--color-brand-ink);
  background: var(--color-primary-soft);
}
.title-row {
  display: flex;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
}
.title-row h1 {
  margin: 0;
  font-size: 1.55em;
  color: var(--color-text);
}
.hero-sub {
  margin: 4px 0 0;
  color: var(--color-text-2);
}
.visit-facts {
  display: grid;
  grid-template-columns: repeat(6, minmax(120px, 1fr));
  gap: 12px;
  margin: 20px 0 0;
}
.visit-facts div {
  min-width: 0;
}
.visit-facts dt,
.tech-meta dt {
  color: var(--color-text-2);
  font-size: 0.78em;
  margin-bottom: 3px;
}
.visit-facts dd,
.tech-meta dd {
  margin: 0;
  font-weight: 650;
  overflow-wrap: anywhere;
}
.completed-banner,
.consulting-banner {
  border-radius: 14px;
  padding: 12px 16px;
  margin-bottom: 16px;
  font-size: 0.92em;
}
.completed-banner {
  background: var(--color-status-info-soft);
  color: var(--color-text);
}
.consulting-banner {
  background: var(--color-success-soft);
  color: var(--color-text);
  border: 1px solid var(--color-border);
}
.tech-panel,
.finish-panel {
  background: var(--color-surface);
  border: 1.5px solid var(--color-border);
  border-radius: 20px;
  padding: 22px 24px;
  margin-bottom: 20px;
}
.panel-heading {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  gap: 16px;
  margin-bottom: 12px;
}
.panel-heading h2,
.finish-panel h2 {
  margin: 0 0 4px;
  font-size: 1.16em;
  color: var(--color-text);
}
.panel-desc,
.finish-panel p {
  margin: 0;
  color: var(--color-text-2);
  font-size: 0.88em;
}
.tech-empty {
  padding: 18px 0 8px;
  color: var(--color-text-2);
  font-size: 0.9em;
}
.orders-heading {
  margin: 20px 0 2px;
  font-size: 1em;
  color: var(--color-text);
}
.order-total {
  color: var(--color-brand-ink);
  font-weight: 800;
  font-variant-numeric: tabular-nums;
}
.order-items {
  margin: 10px 0;
}
.tech-pending-note,
.tech-closed-note {
  margin-top: 10px;
  padding: 9px 12px;
  border-radius: 10px;
  font-size: 0.86em;
  color: var(--color-text-2);
  background: var(--color-bg-soft);
}
.tech-closed-note {
  color: var(--color-text);
}
.tech-actions {
  display: flex;
  justify-content: flex-end;
  margin-top: 10px;
}
.tech-card {
  border: 1px solid var(--color-border);
  border-radius: 14px;
  padding: 14px 16px;
  margin-top: 10px;
  background: var(--color-surface-2);
}
.tech-card header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
}
.tech-card header > div {
  display: flex;
  gap: 10px;
  align-items: center;
}
.tech-card header > span {
  color: var(--color-text-2);
  font-size: 0.82em;
}
.tech-meta {
  display: flex;
  gap: 32px;
  flex-wrap: wrap;
  margin: 12px 0;
}
.result-content {
  background: var(--color-surface);
  border: 1px solid var(--color-border);
  border-radius: 12px;
  padding: 12px 14px;
}
.result-label {
  color: var(--color-text-2);
  font-size: 0.78em;
  font-weight: 700;
  margin-bottom: 5px;
}
.result-content p {
  margin: 0;
  white-space: pre-wrap;
  line-height: 1.8;
  overflow-wrap: anywhere;
}
.muted {
  color: var(--color-text-2);
}
.tech-note {
  color: var(--color-text-2);
  font-size: 0.78em;
  margin: 12px 2px 0;
}
.finish-panel {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 18px;
  flex-wrap: wrap;
}
@media (max-width: 1100px) {
  .visit-facts {
    grid-template-columns: repeat(3, minmax(120px, 1fr));
  }
}
@media (max-width: 640px) {
  .visit-facts {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
  .patient-hero,
  .tech-panel,
  .finish-panel {
    padding: 18px 16px;
  }
}
</style>
