<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { useI18n } from 'vue-i18n'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  acceptRegistration,
  listCompletedVisits,
  listCurrentVisits,
  type OutpatientVisitVO
} from '../../api/staff/outpatient'

const { t, locale } = useI18n()
const router = useRouter()
const loading = ref(false)
const acceptingId = ref<number | null>(null)
const keyword = ref('')
const activeTab = ref('waiting')
const currentVisits = ref<OutpatientVisitVO[]>([])
const completedVisits = ref<OutpatientVisitVO[]>([])

const waitingVisits = computed(() => currentVisits.value.filter((item) => item.status === 'WAIT_CONSULTATION'))
const inConsultationVisits = computed(() => currentVisits.value.filter((item) => item.status === 'IN_CONSULTATION'))

function errorMessage(error: unknown): string {
  return error instanceof Error && error.message ? error.message : t('common.failed')
}

function departmentName(visit: OutpatientVisitVO): string {
  return locale.value === 'en-US' ? visit.departmentNameEn || visit.departmentNameZh : visit.departmentNameZh
}

async function load(): Promise<void> {
  loading.value = true
  try {
    const params = keyword.value.trim() ? { keyword: keyword.value.trim() } : undefined
    const [current, completed] = await Promise.all([listCurrentVisits(params), listCompletedVisits(params)])
    currentVisits.value = current.list || []
    completedVisits.value = completed.list || []
  } catch (error) {
    ElMessage.error(errorMessage(error))
  } finally {
    loading.value = false
  }
}

async function accept(visit: OutpatientVisitVO): Promise<void> {
  try {
    await ElMessageBox.confirm(
      t('outpatient.waiting.accept.body', { patientName: visit.patientName, queueNo: visit.queueNo }),
      t('outpatient.waiting.accept.title'),
      { type: 'warning', confirmButtonText: t('common.confirm'), cancelButtonText: t('common.cancel') }
    )
  } catch {
    return
  }
  acceptingId.value = visit.registrationId
  try {
    const result = await acceptRegistration(visit.registrationId)
    ElMessage.success(result.msg || t('outpatient.accept.success'))
    await router.push({ name: 'outpatient-consultation', params: { registrationId: visit.registrationId } })
  } catch (error) {
    ElMessage.error(errorMessage(error))
    await load()
  } finally {
    acceptingId.value = null
  }
}

function enter(visit: OutpatientVisitVO): void {
  void router.push({ name: 'outpatient-consultation', params: { registrationId: visit.registrationId } })
}

onMounted(load)
</script>

<template>
  <div class="outpatient-waiting">
    <section class="page-card heading-card">
      <div class="heading-row">
        <div>
          <p class="eyebrow">{{ t('outpatient.waiting.eyebrow') }}</p>
          <h1 class="page-title">{{ t('outpatient.waiting.title') }}</h1>
          <p class="page-subtitle">{{ t('outpatient.waiting.subtitle') }}</p>
        </div>
        <div class="queue-counts" aria-live="polite">
          <span><b>{{ waitingVisits.length }}</b>{{ t('outpatient.waiting.tab.waiting') }}</span>
          <span><b>{{ inConsultationVisits.length }}</b>{{ t('outpatient.waiting.tab.inConsultation') }}</span>
        </div>
      </div>
      <div class="toolbar search-row">
        <el-input
          v-model="keyword"
          clearable
          :placeholder="t('outpatient.waiting.keywordPlaceholder')"
          :aria-label="t('outpatient.waiting.keywordPlaceholder')"
          style="max-width: 360px"
          @keyup.enter="load"
        />
        <el-button type="primary" :loading="loading" @click="load">{{ t('common.query') }}</el-button>
        <el-button :disabled="loading" @click="keyword = ''; load()">{{ t('common.refresh') }}</el-button>
      </div>
    </section>

    <section class="page-card list-card" v-loading="loading">
      <el-tabs v-model="activeTab">
        <el-tab-pane name="waiting">
          <template #label>
            {{ t('outpatient.waiting.tab.waiting') }} <span class="count-pill">{{ waitingVisits.length }}</span>
          </template>
          <el-table :data="waitingVisits" stripe :empty-text="t('outpatient.waiting.empty')">
            <el-table-column :label="t('outpatient.waiting.column.queueNo')" prop="queueNo" width="92" />
            <el-table-column :label="t('outpatient.waiting.column.patientName')" min-width="150">
              <template #default="{ row }">
                <b>{{ row.patientName }}</b>
                <div class="subline">{{ row.patientNo }}</div>
              </template>
            </el-table-column>
            <el-table-column :label="t('outpatient.waiting.column.registrationNo')" min-width="170">
              <template #default="{ row }"><span class="mono">{{ row.registrationNo }}</span></template>
            </el-table-column>
            <el-table-column :label="t('outpatient.waiting.column.departmentName')" min-width="150">
              <template #default="{ row }">{{ departmentName(row) }}</template>
            </el-table-column>
            <el-table-column :label="t('outpatient.waiting.column.visitDate')" min-width="160">
              <template #default="{ row }">{{ row.workDate }} · {{ t(`period.${row.period}`) }}</template>
            </el-table-column>
            <el-table-column :label="t('outpatient.waiting.column.status')" width="140">
              <template #default="{ row }">
                <el-tag type="warning" effect="light">{{ t(`enum.registrationStatus.${row.status}`) }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column :label="t('common.operation')" width="130" fixed="right">
              <template #default="{ row }">
                <el-button
                  type="primary"
                  :loading="acceptingId === row.registrationId"
                  :disabled="acceptingId !== null && acceptingId !== row.registrationId"
                  @click="accept(row)"
                >{{ t('outpatient.waiting.action.accept') }}</el-button>
              </template>
            </el-table-column>
          </el-table>
        </el-tab-pane>
        <el-tab-pane name="inConsultation">
          <template #label>
            {{ t('outpatient.waiting.tab.inConsultation') }} <span class="count-pill">{{ inConsultationVisits.length }}</span>
          </template>
          <el-table :data="inConsultationVisits" stripe :empty-text="t('outpatient.waiting.inConsultationEmpty')">
            <el-table-column :label="t('outpatient.waiting.column.queueNo')" prop="queueNo" width="92" />
            <el-table-column :label="t('outpatient.waiting.column.patientName')" min-width="150">
              <template #default="{ row }">
                <b>{{ row.patientName }}</b>
                <div class="subline">{{ row.patientNo }}</div>
              </template>
            </el-table-column>
            <el-table-column :label="t('outpatient.waiting.column.registrationNo')" min-width="170">
              <template #default="{ row }"><span class="mono">{{ row.registrationNo }}</span></template>
            </el-table-column>
            <el-table-column :label="t('outpatient.waiting.column.departmentName')" min-width="150">
              <template #default="{ row }">{{ departmentName(row) }}</template>
            </el-table-column>
            <el-table-column :label="t('outpatient.waiting.column.visitDate')" min-width="160">
              <template #default="{ row }">{{ row.workDate }} · {{ t(`period.${row.period}`) }}</template>
            </el-table-column>
            <el-table-column :label="t('outpatient.waiting.column.status')" width="140">
              <template #default="{ row }">
                <el-tag type="primary" effect="light">{{ t(`enum.registrationStatus.${row.status}`) }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column :label="t('common.operation')" width="130" fixed="right">
              <template #default="{ row }">
                <el-button type="primary" plain @click="enter(row)">{{ t('outpatient.waiting.action.enter') }}</el-button>
              </template>
            </el-table-column>
          </el-table>
        </el-tab-pane>
        <el-tab-pane name="completed">
          <template #label>
            {{ t('outpatient.waiting.tab.completed') }} <span class="count-pill">{{ completedVisits.length }}</span>
          </template>
          <el-table :data="completedVisits" stripe :empty-text="t('outpatient.waiting.completedEmpty')">
            <el-table-column :label="t('outpatient.waiting.column.queueNo')" prop="queueNo" width="92" />
            <el-table-column :label="t('outpatient.waiting.column.patientName')" min-width="150">
              <template #default="{ row }">
                <b>{{ row.patientName }}</b>
                <div class="subline">{{ row.patientNo }}</div>
              </template>
            </el-table-column>
            <el-table-column :label="t('outpatient.waiting.column.registrationNo')" min-width="170">
              <template #default="{ row }"><span class="mono">{{ row.registrationNo }}</span></template>
            </el-table-column>
            <el-table-column :label="t('outpatient.waiting.column.departmentName')" min-width="150">
              <template #default="{ row }">{{ departmentName(row) }}</template>
            </el-table-column>
            <el-table-column :label="t('outpatient.waiting.column.visitDate')" min-width="160">
              <template #default="{ row }">{{ row.workDate }} · {{ t(`period.${row.period}`) }}</template>
            </el-table-column>
            <el-table-column :label="t('outpatient.waiting.column.status')" width="140">
              <template #default="{ row }">
                <el-tag type="success" effect="light">{{ t(`enum.registrationStatus.${row.status}`) }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column :label="t('common.operation')" width="130" fixed="right">
              <template #default="{ row }">
                <el-button plain @click="enter(row)">{{ t('outpatient.waiting.action.view') }}</el-button>
              </template>
            </el-table-column>
          </el-table>
        </el-tab-pane>
      </el-tabs>
      <p class="hint privacy-hint">{{ t('outpatient.waiting.privacyHint') }}</p>
    </section>
  </div>
</template>

<style scoped>
.heading-card {
  padding-bottom: 18px;
}
.heading-row {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  gap: 18px;
  flex-wrap: wrap;
}
.eyebrow {
  margin: 0 0 6px;
  color: var(--color-brand-ink);
  font-size: 0.78em;
  letter-spacing: 0.12em;
  font-weight: 800;
  text-transform: uppercase;
}
.queue-counts {
  display: flex;
  gap: 12px;
}
.queue-counts span {
  background: var(--color-primary-soft);
  border: 1px solid var(--color-border);
  color: var(--color-text-2);
  border-radius: 14px;
  padding: 10px 16px;
  display: flex;
  gap: 8px;
  align-items: baseline;
  white-space: nowrap;
}
.queue-counts b {
  font-size: 1.45em;
  color: var(--color-brand-ink);
}
.search-row {
  margin: 7px 0 0;
}
.count-pill {
  display: inline-flex;
  min-width: 22px;
  justify-content: center;
  border-radius: 10px;
  padding: 0 6px;
  margin-left: 4px;
  background: var(--color-primary-soft);
  color: var(--color-brand-ink);
  font-size: 0.82em;
  font-weight: 700;
}
.subline {
  color: var(--color-text-2);
  font-size: 0.82em;
}
.mono {
  font-variant-numeric: tabular-nums;
  letter-spacing: 0.02em;
}
.privacy-hint {
  margin: 12px 2px 0;
}
@media (max-width: 760px) {
  .queue-counts {
    width: 100%;
  }
  .queue-counts span {
    flex: 1;
    justify-content: center;
  }
}
</style>
