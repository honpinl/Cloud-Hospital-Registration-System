<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { useAuthStore } from '../../stores/auth'
import {
  acknowledgeReportAlert, createReportDraft, listReportAlerts, listReportOrders, reviewReport,
  saveReportDraft, submitReportDraft,
  type AbnormalFlag, type ReportAlertVO, type ReportOrderVO, type ReportRow, type ReportStatus, type TechReportVO,
} from '../../api/reports'

const auth = useAuthStore()
const isDoctor = computed(() => auth.roleCode === 'OUTPATIENT_DOCTOR')
const isAuthor = computed(() => ['CHECK_DOCTOR', 'LAB_DOCTOR', 'TREATMENT_DOCTOR'].includes(auth.roleCode))
const orders = ref<ReportOrderVO[]>([])
const alerts = ref<ReportAlertVO[]>([])
const loading = ref(false)
const busy = ref(false)
const editorOpen = ref(false)
const editor = reactive({
  id: null as number | null, techOrderId: null as number | null, orderNo: '', orderLabel: '',
  reportTitle: '', findings: '', conclusion: '', rows: [] as ReportRow[],
})
const reviewComments = reactive<Record<number, string>>({})
const dispositions = reactive<Record<number, string>>({})

const statusLabel: Record<ReportStatus, string> = {
  DRAFT: '草稿', SUBMITTED: '待审核', RETURNED: '已退回', PUBLISHED: '已发布', SUPERSEDED: '已被新版替代',
}
const flagLabel: Record<string, string> = { NORMAL: '正常', ABNORMAL: '异常', CRITICAL: '危急（教学）' }
const typeLabel = (type: string) => ({ CHECK: '检查', LAB: '检验', TREATMENT: '处置' } as Record<string, string>)[type] || type
const editorTitle = computed(() => editor.id ? `编辑报告草稿 · ${editor.orderNo}` : `新建结构化报告草稿 · ${editor.orderNo}`)
const active = (order: ReportOrderVO) => order.reports.find(r => r.status === 'DRAFT' || r.status === 'SUBMITTED')
const latest = (order: ReportOrderVO) => order.reports[0]

function emptyRow(): ReportRow {
  return { itemName: '', resultText: '', unit: '', referenceRange: '', abnormalFlag: 'NORMAL' }
}
function errorText(e: unknown): string { return e instanceof Error ? e.message : '操作失败' }

async function load() {
  loading.value = true
  try {
    orders.value = await listReportOrders()
    alerts.value = isDoctor.value ? await listReportAlerts() : []
  } catch (e) {
    ElMessage.error(errorText(e))
  } finally {
    loading.value = false
  }
}

function openCreate(order: ReportOrderVO) {
  const template = order.reports.find(r => r.status === 'RETURNED' || r.status === 'PUBLISHED') || latest(order)
  editor.id = null
  editor.techOrderId = order.techOrderId
  editor.orderNo = order.orderNo
  editor.orderLabel = `${typeLabel(order.techType)} · ${order.departmentNameZh || ''} · ${order.patientName}`
  editor.reportTitle = template?.reportTitle || `${typeLabel(order.techType)}报告（教学）`
  editor.findings = template?.findings || order.legacyResult || ''
  editor.conclusion = template?.conclusion || ''
  editor.rows = template?.rows?.length ? template.rows.map(r => ({ ...r })) : [emptyRow()]
  editorOpen.value = true
}

function openEdit(order: ReportOrderVO, report: TechReportVO) {
  editor.id = report.id
  editor.techOrderId = order.techOrderId
  editor.orderNo = order.orderNo
  editor.orderLabel = `${typeLabel(order.techType)} · ${order.departmentNameZh || ''} · ${order.patientName}`
  editor.reportTitle = report.reportTitle
  editor.findings = report.findings
  editor.conclusion = report.conclusion
  editor.rows = report.rows.map(r => ({ ...r }))
  editorOpen.value = true
}

async function saveDraft(submitAfter: boolean) {
  if (!editor.reportTitle.trim() || !editor.findings.trim() || !editor.conclusion.trim()) {
    ElMessage.warning('请填写报告标题、检查所见和结论')
    return
  }
  if (!editor.rows.length || editor.rows.some(r => !r.itemName?.trim() || !r.resultText?.trim() || !r.abnormalFlag)) {
    ElMessage.warning('每项结构化结果都必须填写项目名称、结果和异常标记')
    return
  }
  busy.value = true
  try {
    const payload = {
      reportTitle: editor.reportTitle, findings: editor.findings, conclusion: editor.conclusion,
      rows: editor.rows.map(r => ({
        itemName: r.itemName, resultText: r.resultText, unit: r.unit || '',
        referenceRange: r.referenceRange || '', abnormalFlag: r.abnormalFlag as AbnormalFlag,
      })),
    }
    let saved: TechReportVO
    if (editor.id) saved = await saveReportDraft(editor.id, payload)
    else saved = await createReportDraft(editor.techOrderId as number, payload)
    if (submitAfter) {
      await submitReportDraft(saved.id)
      ElMessage.success(`第${saved.versionNo}版已保存并提交审核，提交后不可修改`)
    } else {
      ElMessage.success(`第${saved.versionNo}版草稿已保存`)
    }
    editorOpen.value = false
    await load()
  } catch (e) {
    ElMessage.error(errorText(e))
    await load()
  } finally {
    busy.value = false
  }
}

async function decide(order: ReportOrderVO, report: TechReportVO, decision: 'APPROVE' | 'RETURN') {
  const comment = (reviewComments[report.id] || '').trim()
  if (decision === 'RETURN' && !comment) {
    ElMessage.warning('退回报告必须填写审核意见')
    return
  }
  busy.value = true
  try {
    await reviewReport(report.id, decision, comment)
    ElMessage.success(decision === 'APPROVE'
      ? (report.critical ? '已审核发布；危急项目已生成待开单医生确认的提醒' : '已审核发布，患者端现在可见')
      : '已退回；该版本保留，作者需新建版本修订')
    reviewComments[report.id] = ''
    await load()
  } catch (e) {
    ElMessage.error(errorText(e))
  } finally {
    busy.value = false
  }
}

async function acknowledge(alert: ReportAlertVO) {
  const text = (dispositions[alert.id] || '').trim()
  if (!text) {
    ElMessage.warning('确认危急异常必须填写处置说明')
    return
  }
  busy.value = true
  try {
    await acknowledgeReportAlert(alert.id, text)
    ElMessage.success('异常已确认处置并写入审计')
    dispositions[alert.id] = ''
    await load()
  } catch (e) {
    ElMessage.error(errorText(e))
  } finally {
    busy.value = false
  }
}

onMounted(load)
</script>

<template>
  <section class="report-page" data-testid="report-page">
    <header class="report-hero">
      <div>
        <span class="eyebrow">A1 · 报告审核发布 · 教学模拟</span>
        <h1>报告中心</h1>
        <p v-if="isAuthor">将已完成医技单整理为结构化患者报告：保存草稿 → 提交审核。提交后锁定，退回须新建版本修正。</p>
        <p v-else>审核并发布开单患者的报告；含危急项目时，须由开单医生确认处置并留痕。</p>
      </div>
      <button type="button" class="refresh" :disabled="loading" data-testid="report-refresh" @click="load">↻ 刷新</button>
    </header>

    <div class="legend-strip">
      <span><i class="dot draft"></i>草稿仅作者科室内可见</span>
      <span><i class="dot submitted"></i>待审核对审核医生可见</span>
      <span><i class="dot published"></i>仅已发布版本进入患者端</span>
      <span><i class="dot critical"></i>危急标记为教学规则提示</span>
    </div>

    <section v-if="isDoctor && alerts.some(a => a.status === 'PENDING')" class="alerts" data-testid="report-alerts-pending">
      <h2>⚠ 危急结果待确认</h2>
      <p class="sub">仅开单医生本人可见。确认处置前，该医技单不能新建修订版本。</p>
      <article v-for="a in alerts.filter(x => x.status === 'PENDING')" :key="a.id" class="alert-card" :data-testid="`report-alert-${a.id}`">
        <div class="alert-meta">
          <strong>{{ a.patientName }} · {{ typeLabel(a.techType || '') }} · {{ a.orderNo }} · 第{{ a.versionNo }}版</strong>
          <span>{{ a.reportTitle }} · {{ a.createdAt }}</span>
        </div>
        <textarea v-model="dispositions[a.id]" maxlength="500" :placeholder="`确认 ${a.patientName} 的危急结果：填写联系/处置/复诊安排（教学模拟）`" :data-testid="`report-alert-disposition-${a.id}`"></textarea>
        <button type="button" class="primary danger" :disabled="busy" :data-testid="`report-alert-ack-${a.id}`" @click="acknowledge(a)">确认已处置并留痕</button>
      </article>
    </section>

    <div v-if="loading" class="empty">正在加载报告工作列表…</div>
    <div v-else-if="!orders.length" class="empty" data-testid="report-empty">当前没有已完成且属于你范围的医技单。报告须基于已完成的检查/检验/处置医嘱。</div>
    <div v-else class="orders">
      <article v-for="order in orders" :key="order.techOrderId" class="order-card" :data-testid="`report-order-${order.orderNo}`">
        <header class="order-head">
          <div>
            <span class="type-badge">{{ typeLabel(order.techType) }}</span>
            <h2>{{ order.patientName }} <small>{{ order.orderNo }}</small></h2>
            <p>{{ order.departmentNameZh }} · 已完成 {{ order.completedAt || '—' }}</p>
          </div>
          <button v-if="isAuthor && !active(order)" type="button" class="primary" data-testid="report-new-draft" @click="openCreate(order)">
            {{ order.reports.some(r => r.status === 'RETURNED' || r.status === 'PUBLISHED') ? '新建修订版本' : '新建报告草稿' }}
          </button>
        </header>
        <details v-if="order.legacyResult" class="legacy">
          <summary>既有医技结果原文（内部，仅供参考；不会直接发给患者）</summary>
          <p>{{ order.legacyResult }}</p>
        </details>
        <div v-if="!order.reports.length" class="no-report">尚未创建患者版结构化报告</div>
        <div v-for="report in order.reports" :key="report.id" class="version-card" :class="report.status.toLowerCase()" :data-testid="`report-version-${report.versionNo}-${report.status}`">
          <div class="version-top">
            <div>
              <span class="status-pill" :class="report.status.toLowerCase()">{{ statusLabel[report.status] }}</span>
              <strong>第{{ report.versionNo }}版 · {{ report.reportTitle }}</strong>
            </div>
            <span v-if="report.critical" class="critical-pill">含危急项目</span>
          </div>
          <p v-if="report.status === 'RETURNED'" class="return-note">审核退回意见：{{ report.reviewComment || '（未填写）' }}<span>该版本仅保留历史，修订请新建版本。</span></p>
          <p v-if="report.status === 'SUPERSEDED'" class="superseded-note">已被更新版本替代，不再向患者展示。</p>
          <div class="report-body">
            <div><b>检查所见 / 结果描述</b><p>{{ report.findings }}</p></div>
            <table class="result-table">
              <thead><tr><th>项目</th><th>结果</th><th>单位</th><th>参考范围</th><th>异常标记</th></tr></thead>
              <tbody><tr v-for="(row, ri) in report.rows" :key="ri" :class="{ criticalrow: row.abnormalFlag === 'CRITICAL', abnormalrow: row.abnormalFlag === 'ABNORMAL' }">
                <td>{{ row.itemName }}</td><td><b>{{ row.resultText }}</b></td><td>{{ row.unit || '—' }}</td><td>{{ row.referenceRange || '—' }}</td><td>{{ flagLabel[row.abnormalFlag] || row.abnormalFlag }}</td>
              </tr></tbody>
            </table>
            <div><b>结论 / 诊断意见</b><p>{{ report.conclusion }}</p></div>
            <p class="audit-line">创建 {{ report.createdAt || '—' }}<template v-if="report.submittedAt"> · 提交 {{ report.submittedAt }}</template><template v-if="report.reviewedAt"> · 审核 {{ report.reviewedAt }}</template><template v-if="report.publishedAt"> · 发布 {{ report.publishedAt }}</template></p>
          </div>
          <div v-if="isAuthor && report.status === 'DRAFT'" class="actions">
            <button type="button" class="primary" :disabled="busy" data-testid="report-edit-draft" @click="openEdit(order, report)">编辑草稿</button>
            <span class="hint">也可在编辑器内“保存并提交审核”；提交后不可修改。</span>
          </div>
          <div v-if="isDoctor && report.status === 'SUBMITTED'" class="review-box">
            <label :for="`review-${report.id}`">审核意见（退回必填，同意可选；最多500字）</label>
            <textarea :id="`review-${report.id}`" v-model="reviewComments[report.id]" maxlength="500" placeholder="填写审核意见 / 退回修改原因（教学模拟）"></textarea>
            <div class="actions">
              <button type="button" class="primary" :disabled="busy" data-testid="report-review-approve" @click="decide(order, report, 'APPROVE')">审核通过并发布</button>
              <button type="button" class="ghost" :disabled="busy" data-testid="report-review-return" @click="decide(order, report, 'RETURN')">退回修改</button>
            </div>
          </div>
        </div>
      </article>
    </div>

    <div v-if="isDoctor && alerts.some(a => a.status === 'ACKNOWLEDGED')" class="ack-history">
      <h3>已确认异常（历史）</h3>
      <p v-for="a in alerts.filter(x => x.status === 'ACKNOWLEDGED')" :key="a.id">{{ a.patientName }} · {{ a.orderNo }} · 第{{ a.versionNo }}版：{{ a.disposition }} <small>{{ a.acknowledgedAt }}</small></p>
    </div>

    <el-dialog v-model="editorOpen" :title="editorTitle" width="min(920px, 94vw)" :close-on-click-modal="false" append-to-body>
      <div class="editor" data-testid="report-editor">
        <p class="editor-order">{{ editor.orderLabel }} <small>· 教学模拟报告，非真实医疗文书</small></p>
        <label>报告标题<input v-model="editor.reportTitle" maxlength="200" data-testid="report-title-input" /></label>
        <label>检查所见 / 结果描述<textarea v-model="editor.findings" maxlength="2000" rows="3" data-testid="report-findings-input"></textarea></label>
        <div class="rows-head"><b>结构化结果（1–30项）</b><button type="button" class="ghost" :disabled="editor.rows.length >= 30" data-testid="report-add-row" @click="editor.rows.push(emptyRow())">＋ 添加一项</button></div>
        <div v-for="(row, i) in editor.rows" :key="i" class="row-edit" :data-testid="`report-row-${i}`">
          <input v-model="row.itemName" maxlength="120" placeholder="项目名称*" aria-label="项目名称" />
          <input v-model="row.resultText" maxlength="500" placeholder="结果*" aria-label="结果" />
          <input v-model="row.unit" maxlength="40" placeholder="单位" aria-label="单位" />
          <input v-model="row.referenceRange" maxlength="120" placeholder="参考范围" aria-label="参考范围" />
          <select v-model="row.abnormalFlag" aria-label="异常标记"><option value="NORMAL">正常</option><option value="ABNORMAL">异常</option><option value="CRITICAL">危急（教学）</option></select>
          <button type="button" class="remove" :disabled="editor.rows.length <= 1" aria-label="删除本项" @click="editor.rows.splice(i, 1)">×</button>
        </div>
        <label>结论 / 诊断意见<textarea v-model="editor.conclusion" maxlength="2000" rows="3" data-testid="report-conclusion-input"></textarea></label>
        <p class="editor-note">提交后报告版本锁定。审核通过前患者端不可见；若含“危急（教学）”项，发布后仅开单医生可确认处置，确认前不能新建修订版。</p>
      </div>
      <template #footer>
        <button type="button" class="ghost" :disabled="busy" @click="editorOpen = false">取消</button>
        <button type="button" class="ghost" :disabled="busy" data-testid="report-save-draft" @click="saveDraft(false)">仅保存草稿</button>
        <button type="button" class="primary" :disabled="busy" data-testid="report-save-submit" @click="saveDraft(true)">保存并提交审核</button>
      </template>
    </el-dialog>
  </section>
</template>

<style scoped>
.report-page{max-width:1220px;margin:0 auto;padding:24px 22px 40px;color:#1b364d}
.report-hero{display:flex;justify-content:space-between;align-items:center;gap:20px;border-radius:24px;padding:27px 30px;color:#fff;background:linear-gradient(120deg,#102f4d,#125f78 65%,#118773);box-shadow:0 12px 26px rgba(18,62,87,.2)}
.eyebrow{font-size:13px;letter-spacing:2px;font-weight:800;color:#9be6dc}.report-hero h1{font-size:34px;margin:7px 0 6px;font-weight:900}.report-hero p{margin:0;font-size:15px;line-height:1.6;color:#d6edf2;max-width:790px}
.refresh{border:1px solid rgba(255,255,255,.4);background:rgba(255,255,255,.13);color:white;border-radius:11px;padding:9px 16px;cursor:pointer;font:inherit}.refresh:disabled{opacity:.5}
.legend-strip{display:flex;flex-wrap:wrap;gap:8px 20px;font-size:12px;color:#587083;margin:12px 5px 0}.legend-strip span{display:flex;align-items:center;gap:6px}.dot{width:9px;height:9px;border-radius:50%;display:inline-block}.dot.draft{background:#71869a}.dot.submitted{background:#d28716}.dot.published{background:#15906f}.dot.critical{background:#d4445d}
.alerts{margin-top:18px;border:2px solid #e77b8c;border-radius:18px;padding:17px 20px;background:#fff5f6}.alerts h2{font-size:20px;margin:0;color:#9c1f39}.alerts .sub{font-size:13px;color:#8c4653;margin:3px 0 10px}.alert-card{background:#fff;border:1px solid #efbdc5;border-radius:13px;padding:13px 15px;margin-top:10px;display:grid;grid-template-columns:1fr 1.3fr auto;gap:12px;align-items:center}.alert-meta strong{display:block;font-size:15px;color:#7c1e32}.alert-meta span{font-size:12px;color:#815260}.alert-card textarea{border:1px solid #ddb4bc;border-radius:9px;padding:8px 10px;min-height:49px;font:inherit;font-size:13px;resize:vertical}
.orders{display:flex;flex-direction:column;gap:16px;margin-top:17px}.order-card{background:#fff;border:1px solid #d7e3ed;border-radius:20px;padding:19px 21px;box-shadow:0 5px 16px rgba(22,55,80,.06)}
.order-head{display:flex;justify-content:space-between;gap:15px;align-items:flex-start}.type-badge{font-size:12px;font-weight:800;background:#dbf1ed;color:#116855;border-radius:6px;padding:3px 8px}.order-head h2{font-size:21px;margin:6px 0 2px}.order-head h2 small{font-size:12px;font-weight:500;color:#7890a0;margin-left:7px}.order-head p{margin:0;color:#61798b;font-size:13px}
.primary,.ghost{border-radius:9px;padding:8px 13px;font:inherit;font-size:13px;font-weight:700;cursor:pointer}.primary{border:1px solid #177b8c;background:#147a89;color:#fff}.primary:hover{background:#0e6874}.primary:disabled,.ghost:disabled{opacity:.5;cursor:wait}.ghost{border:1px solid #bbcedc;background:#fff;color:#27546c}.primary.danger{background:#b43b50;border-color:#b43b50}
.legacy{margin:12px 0;border-radius:9px;background:#f3f7fa;font-size:12px;color:#526b80;padding:8px 11px}.legacy summary{cursor:pointer}.legacy p{margin:7px 0 0;white-space:pre-wrap}.no-report{border:1px dashed #cddbe5;border-radius:11px;padding:15px;color:#738a9b;background:#f8fbfd;font-size:13px;margin-top:12px}
.version-card{margin-top:12px;border:1px solid #d8e3eb;border-left-width:4px;border-radius:13px;padding:13px 16px;background:#fbfdff}.version-card.submitted{border-left-color:#d28716;background:#fffdf6}.version-card.draft{border-left-color:#71869a}.version-card.returned{border-left-color:#c14d60;background:#fff8f9}.version-card.published{border-left-color:#15906f;background:#f6fdf9}.version-card.superseded{opacity:.75;background:#f5f7f9}
.version-top,.version-top>div{display:flex;align-items:center;gap:9px}.version-top{justify-content:space-between}.version-top strong{font-size:15px}.status-pill,.critical-pill{font-size:11px;font-weight:800;padding:3px 8px;border-radius:999px}.status-pill.draft{background:#e7edf1;color:#506b7d}.status-pill.submitted{background:#ffedc8;color:#865407}.status-pill.returned{background:#ffe1e6;color:#9a2940}.status-pill.published{background:#d7f3e7;color:#13684e}.status-pill.superseded{background:#e6eaed;color:#647583}.critical-pill{background:#ffe1e5;color:#a0223a;border:1px solid #f1b4be}
.return-note{font-size:13px;background:#ffedf0;color:#813042;padding:8px 10px;border-radius:8px;margin:9px 0 0}.return-note span{color:#a35566;margin-left:8px}.superseded-note{font-size:12px;color:#657a89;margin:8px 0 0}
.report-body{margin-top:10px;font-size:14px;line-height:1.6}.report-body b{font-size:12px;color:#577185}.report-body p{margin:2px 0 8px;white-space:pre-wrap}.result-table{width:100%;border-collapse:collapse;margin:5px 0 10px;font-size:13px}.result-table th{text-align:left;color:#537186;background:#edf4f8;padding:7px 9px}.result-table td{padding:7px 9px;border-bottom:1px solid #e6eef3}.criticalrow td{background:#fff0f2;color:#9e233c}.abnormalrow td{background:#fff8e6;color:#765411}.audit-line{font-size:11px;color:#7b8e9c}
.actions{display:flex;gap:10px;align-items:center;flex-wrap:wrap;margin-top:10px}.hint{font-size:12px;color:#6b8293}.review-box{margin-top:11px;padding-top:11px;border-top:1px dashed #dfc995}.review-box label{display:block;font-size:12px;color:#80612e;font-weight:700;margin-bottom:5px}.review-box textarea,.editor textarea,.editor input,.row-edit input,.row-edit select{font:inherit;border:1px solid #c5d5e1;border-radius:8px;padding:8px 9px;box-sizing:border-box;background:#fff;color:#1d4059}.review-box textarea{width:100%;min-height:61px;resize:vertical}
.ack-history{margin-top:16px;background:#f5f9fa;border:1px solid #dbe8e6;border-radius:16px;padding:14px 19px}.ack-history h3{font-size:15px;margin:0 0 7px}.ack-history p{font-size:13px;margin:4px 0}.ack-history small{color:#788f9e}
.empty{padding:35px;border:1px dashed #c7d9e5;border-radius:18px;text-align:center;color:#688092;background:#f9fbfd;margin-top:18px}
.editor{display:flex;flex-direction:column;gap:12px}.editor-order{font-weight:700;margin:0}.editor-order small{font-weight:400;color:#748999}.editor label{display:flex;flex-direction:column;gap:5px;font-weight:700;font-size:13px;color:#37566e}.editor textarea{resize:vertical;width:100%}.rows-head{display:flex;justify-content:space-between;align-items:center;font-size:13px;color:#37566e}.row-edit{display:grid;grid-template-columns:1.3fr 1.2fr .65fr 1fr .9fr 30px;gap:6px;align-items:center}.row-edit input,.row-edit select{width:100%;min-width:0;padding:7px 6px;font-size:12px}.remove{border:0;background:#fde8eb;color:#a12d44;border-radius:8px;height:30px;cursor:pointer;font-size:17px}.editor-note{font-size:12px;line-height:1.6;color:#755b28;background:#fff9ea;border:1px solid #f1ddb3;border-radius:10px;padding:9px 11px;margin:0}
@media(max-width:850px){.alert-card{grid-template-columns:1fr}.row-edit{grid-template-columns:1fr 1fr}.remove{width:30px}.order-head{flex-wrap:wrap}.report-page{padding:15px 12px 30px}.report-hero{padding:22px;align-items:flex-start}.report-hero h1{font-size:29px}.result-table{display:block;overflow-x:auto}}
</style>
