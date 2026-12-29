<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { useI18n } from 'vue-i18n'
import { listStaffRegistrations } from '../../api/registration'
import { createReplacementOffer, followUpReplacementOffer, getEligibleReplacementSchedules, listStaffReplacementOffers } from '../../api/p1b'
import { fuzzyFilter } from '../../utils/fuzzySearch'
import RuleInfoButton from '../../components/RuleInfoButton.vue'
import { loadP1bPolicy } from '../../utils/p1bRules'
import { doctorLevelLabel, replacementFollowUpLabel, replacementStatusLabel } from '../../utils/p1bLabels'

const { locale } = useI18n()
const isEn = computed(() => locale.value === 'en-US')
const registrations = ref<any[]>([])
const eligible = ref<any[]>([])
const offers = ref<any[]>([])
const selectedRegistrationId = ref<number | undefined>()
const selectedScheduleId = ref<number | undefined>()
const reason = ref('')
const loading = ref(false)
const saving = ref(false)
const keyword = ref('')
const followTarget = ref<any>(null)
const followNote = ref('')
const followVisible = ref(false)
const activeRegistrations = computed(() => fuzzyFilter(registrations.value.filter((r: any) => ['RESERVED','WAIT_CONSULTATION','WAIT_PAY'].includes(r.status)), keyword.value, (r: any) => [r.registrationNo, r.patientName, r.doctorNameZh, r.departmentNameZh]))
const filteredOffers = computed(() => offers.value.filter((o: any) => o.status === 'REJECTED' && o.followUpStatus === 'OPEN'))

async function load() {
  loading.value = true
  try {
    const [r, o]: any = await Promise.all([listStaffRegistrations({}), listStaffReplacementOffers()])
    registrations.value = r.list || []; offers.value = o.list || []
  } catch (e: any) { ElMessage.error(e.message || '加载失败') } finally { loading.value = false }
}
async function loadEligible() {
  eligible.value = []; selectedScheduleId.value = undefined
  if (!selectedRegistrationId.value) return
  try { const res: any = await getEligibleReplacementSchedules(selectedRegistrationId.value); eligible.value = res.list || [] }
  catch (e: any) { ElMessage.error(e.message || '加载失败') }
}
async function submit() {
  if (!selectedRegistrationId.value || !selectedScheduleId.value || !reason.value.trim()) { ElMessage.warning('请选择原挂号单、更高等级替诊排班并填写非患者原因'); return }
  saving.value = true
  try {
    const res: any = await createReplacementOffer({ registrationId: selectedRegistrationId.value, proposedScheduleId: selectedScheduleId.value, reason: reason.value.trim() })
    ElMessage.success(`替诊告知已创建并生成站内模拟短信：${res.list?.[0]?.offerNo || ''}`)
    selectedRegistrationId.value = undefined; selectedScheduleId.value = undefined; reason.value = ''; eligible.value = []
    await load()
  } catch (e: any) { ElMessage.error(e.message || '提交失败') } finally { saving.value = false }
}
function openFollow(row: any) { followTarget.value = row; followNote.value = ''; followVisible.value = true }
async function submitFollow() {
  if (!followNote.value.trim()) { ElMessage.warning('请填写人工跟进记录'); return }
  try {
    await followUpReplacementOffer(followTarget.value.id, followNote.value.trim())
    ElMessage.success('人工跟进记录已保存，替诊单关闭'); followVisible.value = false; await load()
  } catch (e: any) { ElMessage.error(e.message || '保存失败') }
}
onMounted(async () => { await loadP1bPolicy(); await load() })
</script>

<template>
  <section class="page-card">
    <div style="display:flex;align-items:center;flex-wrap:wrap;gap:10px"><h1 class="page-title" style="margin-right:auto">替诊告知（P1-B教学候选）</h1><RuleInfoButton kind="replacement" label="替诊规则" test-id="rule-replacement-cashier" /></div>
    <div class="rule-box">仅用于<strong>非患者原因</strong>（如医生停诊）导致原预约医生无法接诊。替诊医生等级必须严格高于原医生，接受后沿用原挂号单和原挂号费，不记爽约、不扣信誉；拒绝后转人工跟进。教学候选默认规则，短信为站内模拟。</div>
    <h3>发起替诊告知</h3>
    <div class="form-grid" style="display:grid;grid-template-columns:repeat(auto-fit,minmax(260px,1fr));gap:12px;align-items:end">
      <div><label>查找原有效挂号</label><el-input v-model="keyword" clearable placeholder="挂号单号/患者/医生/科室" /></div>
      <div><label>原挂号单（实际有效状态）</label><el-select v-model="selectedRegistrationId" filterable style="width:100%" data-testid="replacement-registration-select" @change="loadEligible">
        <el-option v-for="r in activeRegistrations" :key="r.id" :label="`${r.registrationNo} · ${r.patientName} · ${r.doctorNameZh} · ${r.workDate}`" :value="r.id" />
      </el-select></div>
      <div><label>更高等级医生替诊排班</label><el-select v-model="selectedScheduleId" style="width:100%" data-testid="replacement-schedule-select" :placeholder="selectedRegistrationId ? (eligible.length ? '请选择' : '没有更高等级且有余号的排班') : '先选择原挂号单'">
        <el-option v-for="s in eligible" :key="s.scheduleId" :label="`${s.doctor.nameZh}（${s.doctor.levelLabel}）· ${s.departmentNameZh} · ${s.workDate} ${s.period} · 余${s.remainingSlots}`" :value="s.scheduleId" />
      </el-select></div>
    </div>
    <el-input v-model="reason" type="textarea" :rows="2" maxlength="280" show-word-limit placeholder="非患者原因说明，如：原预约医生临时停诊（教学演示）" style="margin-top:10px" data-testid="replacement-reason" />
    <div style="margin-top:10px"><el-button type="primary" :loading="saving" data-testid="replacement-submit" :disabled="!selectedRegistrationId || !selectedScheduleId || !reason.trim()" @click="submit">发送替诊告知（站内模拟短信）</el-button></div>
    <el-divider />
    <h3>全部替诊告知</h3>
    <div v-if="filteredOffers.length" class="rule-box" data-testid="replacement-followup-needed">有{{ filteredOffers.length }}条患者已拒绝、待人工跟进。<el-button v-for="o in filteredOffers" :key="o.id" size="small" type="warning" plain style="margin-left:8px" @click="openFollow(o)">{{ o.offerNo }} 登记跟进</el-button></div>
    <el-table :data="offers" v-loading="loading" stripe data-testid="replacement-offers-table">
      <el-table-column prop="offerNo" label="告知单号" min-width="170" />
      <el-table-column prop="registrationNo" label="原挂号单" min-width="150" />
      <el-table-column prop="patientName" label="患者" min-width="80" />
      <el-table-column label="原医生/等级" min-width="170"><template #default="{ row }"><span data-testid="original-doctor-level">{{ row.originalDoctorName }} · {{ doctorLevelLabel(row.originalDoctorLevel, isEn) }}</span></template></el-table-column>
      <el-table-column label="替诊医生/等级" min-width="185"><template #default="{ row }"><span data-testid="proposed-doctor-level">{{ row.proposedDoctorName }} · {{ doctorLevelLabel(row.proposedDoctorLevel, isEn) }}</span></template></el-table-column>
      <el-table-column label="替诊时间" min-width="150"><template #default="{ row }">{{ row.proposedWorkDate }} {{ row.proposedPeriod }}<br/><small>余{{ row.proposedRemainingSlots }} · 原费¥{{ row.originalFee }}</small></template></el-table-column>
      <el-table-column label="患者选择" min-width="170"><template #default="{ row }"><span data-testid="replacement-status-label">{{ replacementStatusLabel(row.status, isEn) }}</span></template></el-table-column>
      <el-table-column label="人工跟进" min-width="140"><template #default="{ row }"><span data-testid="replacement-followup-label">{{ replacementFollowUpLabel(row.followUpStatus, isEn) }}</span></template></el-table-column>
      <el-table-column label="操作" min-width="130"><template #default="{ row }"><el-button v-if="row.status === 'REJECTED' && row.followUpStatus === 'OPEN'" type="warning" size="small" @click="openFollow(row)">登记跟进</el-button><small v-else-if="row.followUpNote">{{ row.followUpNote }}</small></template></el-table-column>
    </el-table>
  </section>
  <el-dialog v-model="followVisible" title="人工跟进记录（不记爽约）" width="520px">
    <p>告知单：{{ followTarget?.offerNo }} · 患者已拒绝替诊。请记录工作人员后续另行安排/联系情况；保存后仅关闭人工跟进，不产生爽约扣分。</p>
    <el-input v-model="followNote" type="textarea" :rows="3" maxlength="450" show-word-limit placeholder="处置/联系记录（必填）" data-testid="replacement-followup-note" />
    <template #footer><el-button @click="followVisible=false">取消</el-button><el-button type="primary" data-testid="replacement-followup-save" @click="submitFollow">保存跟进并关闭</el-button></template>
  </el-dialog>
</template>
