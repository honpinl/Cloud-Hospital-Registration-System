<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { createTechItemForAdmin, getTechItemsForAdmin, updateTechItemForAdmin } from '../../api/p1b'

const rows = ref<any[]>([])
const loading = ref(false)
const visible = ref(false)
const editingId = ref<number | null>(null)
const saving = ref(false)
const form = reactive<any>({ itemCode: '', techType: 'CHECK', departmentId: 4, nameZh: '', nameEn: '', unitPrice: 0, enabled: true })
const deptByType: Record<string, number> = { CHECK: 4, LAB: 5, TREATMENT: 6 }

async function load() {
  loading.value = true
  try { const res: any = await getTechItemsForAdmin(); rows.value = res.list || [] } catch (e: any) { ElMessage.error(e.message || '加载失败') } finally { loading.value = false }
}
function open(row?: any) {
  editingId.value = row?.id || null
  Object.assign(form, row ? { itemCode: row.itemCode, techType: row.techType, departmentId: row.departmentId, nameZh: row.nameZh, nameEn: row.nameEn, unitPrice: Number(row.unitPrice), enabled: row.enabled } : { itemCode: '', techType: 'CHECK', departmentId: 4, nameZh: '', nameEn: '', unitPrice: 0, enabled: true })
  visible.value = true
}
async function save() {
  form.departmentId = deptByType[form.techType]
  saving.value = true
  try {
    const res: any = editingId.value ? await updateTechItemForAdmin(editingId.value, { ...form }) : await createTechItemForAdmin({ ...form })
    ElMessage.success(res.msg || '保存成功'); visible.value = false; await load()
  } catch (e: any) { ElMessage.error(e.message || '保存失败') } finally { saving.value = false }
}
onMounted(load)
</script>

<template>
  <section class="page-card">
    <h1 class="page-title">医技项目维护（P1-B / FR-28 教学候选）</h1>
    <div class="rule-box">当前仅为<strong>ROOT</strong>开放检查/检验/处置项目目录教学维护；这是AP-02未正式确认前的候选授权，不代表规则已确认。可新增、改名、改价、启停；历史申请/收费明细保存的名称与价格快照不会被改写。药品目录、排班与挂号价格维护不在本页授权范围。</div>
    <div class="toolbar"><el-button type="primary" data-testid="tech-admin-new" @click="open()">新增项目</el-button><el-button @click="load">刷新</el-button></div>
    <el-table :data="rows" v-loading="loading" stripe data-testid="tech-admin-table">
      <el-table-column prop="id" label="ID" width="65" />
      <el-table-column prop="itemCode" label="项目编码" min-width="165" />
      <el-table-column prop="techType" label="类型" width="110" />
      <el-table-column prop="departmentNameZh" label="执行科室" min-width="135" />
      <el-table-column prop="nameZh" label="中文名" min-width="150" />
      <el-table-column prop="nameEn" label="English name" min-width="190" />
      <el-table-column label="单价" width="105"><template #default="{ row }">¥{{ Number(row.unitPrice).toFixed(2) }}</template></el-table-column>
      <el-table-column label="状态" width="85"><template #default="{ row }"><el-tag :type="row.enabled ? 'success' : 'info'" effect="plain">{{ row.enabled ? '启用' : '停用' }}</el-tag></template></el-table-column>
      <el-table-column label="操作" width="100"><template #default="{ row }"><el-button link type="primary" data-testid="tech-admin-edit" @click="open(row)">编辑</el-button></template></el-table-column>
    </el-table>
  </section>
  <el-dialog v-model="visible" :title="editingId ? '编辑医技项目' : '新增医技项目'" width="560px">
    <el-form label-position="top">
      <el-form-item label="项目编码（CHECK-/LAB-/TREAT- 前缀需匹配类型）"><el-input v-model="form.itemCode" data-testid="tech-form-code" placeholder="如 LAB-FBG" /></el-form-item>
      <el-form-item label="类型"><el-radio-group v-model="form.techType" :disabled="Boolean(editingId)" data-testid="tech-form-type"><el-radio-button value="CHECK">检查</el-radio-button><el-radio-button value="LAB">检验</el-radio-button><el-radio-button value="TREATMENT">处置</el-radio-button></el-radio-group></el-form-item>
      <el-form-item label="目录名称（中文 / English）"><el-input v-model="form.nameZh" data-testid="tech-form-name-zh" placeholder="中文名称" /><el-input v-model="form.nameEn" data-testid="tech-form-name-en" placeholder="English name" style="margin-top:8px" /></el-form-item>
      <el-form-item label="单价（元，非负，最多2位小数）"><el-input-number v-model="form.unitPrice" :min="0" :max="999999" :precision="2" :step="1" data-testid="tech-form-price" /></el-form-item>
      <el-form-item label="目录状态"><el-switch v-model="form.enabled" active-text="启用" inactive-text="停用" data-testid="tech-form-enabled" /></el-form-item>
    </el-form>
    <template #footer><el-button @click="visible=false">取消</el-button><el-button type="primary" :loading="saving" data-testid="tech-form-save" @click="save">保存并留痕</el-button></template>
  </el-dialog>
</template>
