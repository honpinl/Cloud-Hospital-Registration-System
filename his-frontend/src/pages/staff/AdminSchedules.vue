<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { adjustAdminScheduleSlots, changeAdminScheduleStatus, createAdminSchedule, listAdminSchedules, listDepartments, listStaffAccounts } from '../../api/admin'

const rows = ref<any[]>([])
const doctors = ref<any[]>([])
const departments = ref<any[]>([])
const loading = ref(false)
const filters = reactive({ from: '', to: '', doctorId: undefined as number | undefined, departmentId: undefined as number | undefined, status: 'ALL' })
const createVisible = ref(false)
const createSaving = ref(false)
const createForm = reactive<any>({ doctorId: undefined, workDate: '', period: 'AM', totalSlots: 20, registrationFee: 0, reason: '' })
const slotVisible = ref(false)
const slotSaving = ref(false)
const slotForm = reactive<any>({ id: 0, doctorName: '', workDate: '', period: '', used: 0, totalSlots: 1, reason: '' })
const today = new Date().toISOString().slice(0, 10)
const selectedDoctor = computed(() => doctors.value.find((d) => d.id === createForm.doctorId))
const used = (row: any) => Number(row.totalSlots) - Number(row.remainingSlots)
const periodLabel = (p: string) => p === 'AM' ? '上午' : '下午'

async function load() {
  loading.value = true
  try {
    const params: any = { status: filters.status }
    for (const k of ['from', 'to', 'doctorId', 'departmentId']) if ((filters as any)[k]) params[k] = (filters as any)[k]
    const res: any = await listAdminSchedules(params)
    rows.value = res.list || []
  } catch (e: any) { ElMessage.error(e.message || '加载排班失败') } finally { loading.value = false }
}
async function init() {
  try {
    const [d, s]: any = await Promise.all([listDepartments(), listStaffAccounts({ roleCode: 'OUTPATIENT_DOCTOR' })])
    departments.value = (d.list || []).filter((x: any) => x.enabled !== false)
    doctors.value = (s.list || []).filter((x: any) => x.enabled !== false && x.roleCode === 'OUTPATIENT_DOCTOR')
  } catch (e: any) { ElMessage.error(e.message || '加载医生/科室失败') }
  await load()
}
function openCreate() {
  const d = new Date(); d.setDate(d.getDate() + 1)
  Object.assign(createForm, { doctorId: undefined, workDate: d.toISOString().slice(0, 10), period: 'AM', totalSlots: 20, registrationFee: 0, reason: '' })
  createVisible.value = true
}
async function saveCreate() {
  if (!createForm.doctorId || !selectedDoctor.value) { ElMessage.warning('请选择医生'); return }
  createSaving.value = true
  try {
    const res: any = await createAdminSchedule({ ...createForm, departmentId: selectedDoctor.value.departmentId })
    ElMessage.success(res.msg || '排班已创建'); createVisible.value = false; await load()
  } catch (e: any) { ElMessage.error(e.message || '创建失败') } finally { createSaving.value = false }
}
function openSlots(row: any) {
  Object.assign(slotForm, { id: row.id, doctorName: row.doctorNameZh, workDate: row.workDate, period: row.period, used: used(row), totalSlots: row.totalSlots, reason: '' })
  slotVisible.value = true
}
async function saveSlots() {
  slotSaving.value = true
  try {
    const res: any = await adjustAdminScheduleSlots(slotForm.id, { totalSlots: slotForm.totalSlots, reason: slotForm.reason })
    ElMessage.success(res.msg || '号源已调整'); slotVisible.value = false; await load()
  } catch (e: any) { ElMessage.error(e.message || '调整失败') } finally { slotSaving.value = false }
}
async function toggleStatus(row: any) {
  try {
    if (row.enabled) {
      const result: any = await ElMessageBox.prompt(`停诊 ${row.workDate} ${periodLabel(row.period)} ${row.doctorNameZh}：只停止新挂号，已预约 ${used(row)} 人不自动取消，需另行走改约/替诊/人工跟进。请填写停诊原因：`, '确认停诊', { inputPlaceholder: '必填，例如：医生临时出差', inputValidator: (v) => Boolean(v && v.trim()) || '必须填写停诊原因', confirmButtonText: '确认停诊', cancelButtonText: '取消' })
      const res: any = await changeAdminScheduleStatus(row.id, { enabled: false, reason: result.value })
      ElMessage.success(res.msg || '已停诊')
    } else {
      await ElMessageBox.confirm(`重新启用 ${row.workDate} ${periodLabel(row.period)} ${row.doctorNameZh} 的排班？剩余号源保持 ${row.remainingSlots}。`, '确认复诊', { confirmButtonText: '确认复诊', cancelButtonText: '取消' })
      const res: any = await changeAdminScheduleStatus(row.id, { enabled: true, reason: '管理员复诊' })
      ElMessage.success(res.msg || '已复诊')
    }
    await load()
  } catch (e: any) { if (e !== 'cancel' && e !== 'close' && e?.action !== 'cancel') ElMessage.error(e.message || '状态更新失败') }
}
onMounted(init)
</script>

<template>
  <section class="page-card" data-testid="admin-schedules-page">
    <h1 class="page-title">排班运营（P1-C 教学候选）</h1>
    <div class="rule-box" data-testid="schedule-ops-scope">
      当前仅 <strong>ROOT</strong> 可开诊排班、调整总号源、停诊/复诊。新开或调号不能早于今天；总号源不能小于已占用号数（含待缴费/待就诊有效挂号）。<strong>停诊仅阻止新挂号，不自动取消、退费已有挂号，也不会自动生成替诊</strong>；已预约患者需人工改约/替诊。所有操作记审计，不改历史价格、挂号或收费单。教学默认口径，待负责人正式确认。
    </div>
    <div class="toolbar schedule-toolbar">
      <el-select v-model="filters.status" style="width:120px" aria-label="排班状态" data-testid="schedule-filter-status"><el-option label="全部" value="ALL"/><el-option label="启用" value="ENABLED"/><el-option label="已停诊" value="DISABLED"/></el-select>
      <el-date-picker v-model="filters.from" value-format="YYYY-MM-DD" placeholder="开始日期" style="width:145px" />
      <el-date-picker v-model="filters.to" value-format="YYYY-MM-DD" placeholder="结束日期" style="width:145px" />
      <el-select v-model="filters.departmentId" clearable filterable placeholder="全部科室" style="width:170px"><el-option v-for="d in departments" :key="d.id" :label="d.nameZh" :value="d.id" /></el-select>
      <el-select v-model="filters.doctorId" clearable filterable placeholder="全部医生" style="width:170px"><el-option v-for="d in doctors" :key="d.id" :label="d.nameZh" :value="d.id" /></el-select>
      <el-button type="primary" @click="load">查询</el-button>
      <el-button type="success" data-testid="schedule-new" @click="openCreate">新开排班</el-button>
    </div>
    <el-table :data="rows" v-loading="loading" stripe max-height="620" data-testid="schedule-admin-table">
      <el-table-column prop="workDate" label="出诊日期" width="120" sortable />
      <el-table-column label="时段" width="72"><template #default="{ row }">{{ periodLabel(row.period) }}</template></el-table-column>
      <el-table-column prop="departmentNameZh" label="科室" min-width="140" />
      <el-table-column prop="doctorNameZh" label="医生" width="100" />
      <el-table-column label="总号源" width="90"><template #default="{ row }"><span data-testid="schedule-total">{{ row.totalSlots }}</span></template></el-table-column>
      <el-table-column label="已占/待用" width="115"><template #default="{ row }">{{ used(row) }} / {{ row.remainingSlots }}</template></el-table-column>
      <el-table-column label="挂号费" width="100"><template #default="{ row }">¥{{ Number(row.registrationFee).toFixed(2) }}</template></el-table-column>
      <el-table-column label="状态" width="100"><template #default="{ row }"><el-tag :type="row.enabled ? 'success' : 'danger'" effect="plain" data-testid="schedule-status">{{ row.enabled ? '启用' : '已停诊' }}</el-tag></template></el-table-column>
      <el-table-column label="操作" width="185" fixed="right"><template #default="{ row }">
        <el-button link type="primary" :disabled="row.workDate < today" data-testid="schedule-adjust" @click="openSlots(row)">调号源</el-button>
        <el-button link :type="row.enabled ? 'danger' : 'success'" :disabled="row.workDate < today" data-testid="schedule-toggle" @click="toggleStatus(row)">{{ row.enabled ? '停诊' : '复诊' }}</el-button>
      </template></el-table-column>
    </el-table>
    <p class="source-hint">共 {{ rows.length }} 条；历史日期自动只读。号源池仍与公众/窗口挂号实时共享。</p>
  </section>
  <el-dialog v-model="createVisible" title="新开排班" width="560px" data-testid="schedule-create-dialog">
    <el-form label-position="top">
      <el-form-item label="医生（科室自动跟随医生所属科室）"><el-select v-model="createForm.doctorId" filterable placeholder="选择启用的门诊医生" style="width:100%" data-testid="schedule-create-doctor"><el-option v-for="d in doctors" :key="d.id" :label="`${d.nameZh} · ${d.departmentNameZh || d.departmentId}`" :value="d.id" /></el-select></el-form-item>
      <el-form-item label="出诊日期（不能早于今天）"><el-date-picker v-model="createForm.workDate" value-format="YYYY-MM-DD" :disabled-date="(d: Date) => d.toISOString().slice(0,10) < today" style="width:100%" data-testid="schedule-create-date" /></el-form-item>
      <el-form-item label="时段"><el-radio-group v-model="createForm.period" data-testid="schedule-create-period"><el-radio-button value="AM">上午</el-radio-button><el-radio-button value="PM">下午</el-radio-button></el-radio-group></el-form-item>
      <el-form-item label="总号源（1–200，新开时剩余=总号源）"><el-input-number v-model="createForm.totalSlots" :min="1" :max="200" :step="1" data-testid="schedule-create-total" /></el-form-item>
      <el-form-item label="挂号费（元，非负，最多两位小数）"><el-input-number v-model="createForm.registrationFee" :min="0" :max="99999999.99" :precision="2" :step="1" data-testid="schedule-create-fee" /></el-form-item>
      <el-form-item label="开诊说明（可选，审计记录）"><el-input v-model="createForm.reason" maxlength="200" placeholder="例如：补充周五下午门诊" /></el-form-item>
    </el-form>
    <template #footer><el-button @click="createVisible=false">取消</el-button><el-button type="primary" :loading="createSaving" data-testid="schedule-create-save" @click="saveCreate">开诊并留痕</el-button></template>
  </el-dialog>
  <el-dialog v-model="slotVisible" title="调整总号源" width="470px">
    <p><strong>{{ slotForm.workDate }} {{ periodLabel(slotForm.period) }} · {{ slotForm.doctorName }}</strong></p>
    <p>当前已占用 <strong>{{ slotForm.used }}</strong> 个号；新总号源下限为已占用数，剩余号源自动重算。</p>
    <el-form label-position="top"><el-form-item label="新总号源（1–200）"><el-input-number v-model="slotForm.totalSlots" :min="Math.max(1,slotForm.used)" :max="200" data-testid="schedule-adjust-total" /></el-form-item><el-form-item label="调整原因（选填）"><el-input v-model="slotForm.reason" maxlength="200" placeholder="例如：医生可加班，增加5个号" /></el-form-item></el-form>
    <template #footer><el-button @click="slotVisible=false">取消</el-button><el-button type="primary" :loading="slotSaving" data-testid="schedule-adjust-save" @click="saveSlots">确认调号</el-button></template>
  </el-dialog>
</template>

<style scoped>
.schedule-toolbar { display:flex; flex-wrap:wrap; gap:8px; align-items:center; margin:12px 0; }
</style>
