<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { listMyPrescriptionReviews, resubmitPrescriptionReview, type PrescriptionReview } from '../../api/medicationReview'
import {
  createVisitSummaryDraft, listMyCompletedVisits, listMySummaryVersions, publishVisitSummary, reviseVisitSummary,
  updateVisitSummaryDraft, type CompletedVisitVO, type SummaryDraftPayload, type VisitSummaryVO,
} from '../../api/visitSummary'

const visits = ref<CompletedVisitVO[]>([])
const summaries = ref<VisitSummaryVO[]>([])
const reviews = ref<PrescriptionReview[]>([])
const loading = ref(false), saving = ref(false), busy = ref('')
const responses = reactive<Record<number, string>>({})
const dialogOpen = ref(false)
const form = reactive({ id: null as number | null, registrationId: 0, label: '', title: '', summaryText: '', adviceText: '', followupNote: '' })
const msg = (e: unknown) => e instanceof Error ? e.message : '操作失败'
const rxStatus: Record<string, string> = { PENDING: '待药师审方', APPROVED: '审方通过', RETURNED: '已退回', CANCELLED: '审方已关闭（处方作废）' }
const sumStatus: Record<string, string> = { DRAFT: '草稿', PUBLISHED: '已发布', SUPERSEDED: '已被新版替代' }
const latestReviews = computed(() => {
  const byRx = new Map<number, PrescriptionReview>()
  for (const r of reviews.value) { const old = byRx.get(r.prescriptionId); if (!old || r.versionNo > old.versionNo) byRx.set(r.prescriptionId, r) }
  return [...byRx.values()]
})
const versions = (regId: number) => summaries.value.filter(s => s.registrationId === regId).sort((a, b) => b.versionNo - a.versionNo)
const draft = (regId: number) => versions(regId).find(s => s.status === 'DRAFT')
const published = (regId: number) => versions(regId).find(s => s.status === 'PUBLISHED')

async function load() {
  loading.value = true
  try {
    const [v, s, r] = await Promise.all([listMyCompletedVisits(), listMySummaryVersions(), listMyPrescriptionReviews()])
    visits.value = v; summaries.value = s; reviews.value = r
  } catch (e) { ElMessage.error(msg(e)) } finally { loading.value = false }
}
function openNew(v: CompletedVisitVO) {
  Object.assign(form, { id: null, registrationId: v.registrationId, label: `${v.patientName} · ${v.visitDate} ${v.period} · ${v.registrationNo}`, title: `${v.patientName}的就诊小结`, summaryText: '', adviceText: '', followupNote: '' })
  dialogOpen.value = true
}
function openEdit(v: CompletedVisitVO, s: VisitSummaryVO) {
  Object.assign(form, { id: s.id, registrationId: v.registrationId, label: `${v.patientName} · ${v.visitDate} ${v.period} · 第${s.versionNo}版草稿`, title: s.title, summaryText: s.summaryText, adviceText: s.adviceText, followupNote: s.followupNote || '' })
  dialogOpen.value = true
}
async function save(publishAfter: boolean) {
  if (!form.title.trim() || !form.summaryText.trim() || !form.adviceText.trim()) { ElMessage.warning('请填写小结标题、病情摘要和康复/注意事项'); return }
  saving.value = true
  try {
    const payload: SummaryDraftPayload = { title: form.title, summaryText: form.summaryText, adviceText: form.adviceText, followupNote: form.followupNote }
    let saved = form.id ? await updateVisitSummaryDraft(form.id, payload) : await createVisitSummaryDraft(form.registrationId, payload)
    if (publishAfter) saved = await publishVisitSummary(saved.id)
    dialogOpen.value = false
    ElMessage.success(publishAfter ? `第${saved.versionNo}版已发布并冻结；患者现在可见此版本` : '草稿已保存，患者端仍不可见')
    await load()
  } catch (e) { ElMessage.error(msg(e)); await load() } finally { saving.value = false }
}
async function revise(v: CompletedVisitVO) {
  busy.value = `revise-${v.registrationId}`
  try { const d = await reviseVisitSummary(v.registrationId); await load(); const visit = visits.value.find(x => x.registrationId === v.registrationId); if (visit) openEdit(visit, d) }
  catch (e) { ElMessage.error(msg(e)) } finally { busy.value = '' }
}
async function resubmit(r: PrescriptionReview) {
  const response = (responses[r.prescriptionId] || '').trim()
  if (response.length < 2) { ElMessage.warning('重新提交审方前请填写医生回应'); return }
  busy.value = `rx-${r.prescriptionId}`
  try { await resubmitPrescriptionReview(r.prescriptionId, response); responses[r.prescriptionId] = ''; ElMessage.success('已提交新的待审版本，等待药师再次审方'); await load() }
  catch (e) { ElMessage.error(msg(e)) } finally { busy.value = '' }
}
onMounted(load)
</script>

<template>
  <section class="care-page" data-testid="care-page">
    <header class="hero"><div><span class="eyebrow">A2 + B1 · 医生诊后工作台 · 教学模拟</span><h1>诊后发布</h1><p>处理被药师退回的处方；为本人已完成诊次编写并发布患者版小结。草稿只有医生可见，发布后患者只看到最新已发布版本。</p></div><button class="refresh" :disabled="loading" data-testid="care-refresh" @click="load">↻ 刷新</button></header>
    <div v-if="loading" class="empty">正在加载诊后待办…</div>
    <template v-else>
      <section class="panel rx-panel" data-testid="doctor-review-panel">
        <div class="panel-head"><h2>A2 · 我的处方审方状态</h2><span class="count">{{ latestReviews.length }} 张处方</span></div>
        <p class="hint">新处方需药师审方通过后才能收费发药。被退回时，请阅读审方意见并填写回应后重提新版本；原处方药品/用法不自动修改。</p>
        <div v-if="!latestReviews.length" class="inline-empty">暂无处方审方记录。开立新处方后会在此显示状态。</div>
        <article v-for="r in latestReviews" :key="r.prescriptionId" class="rx-card" :class="r.status.toLowerCase()" :data-testid="`rx-review-${r.prescriptionId}`">
          <header><span class="pill">{{ rxStatus[r.status] }}</span><strong>{{ r.patientName }} · {{ r.prescriptionNo }} · v{{ r.versionNo }}</strong><small>¥{{ Number(r.totalAmount).toFixed(2) }}</small></header>
          <p class="drug-line">{{ r.items.map(i => `${i.drugName}×${i.quantity}`).join('、') }}</p>
          <p v-if="r.status !== 'PENDING' && r.reviewComment" class="comment">药师审方意见：{{ r.reviewComment }}</p>
          <p v-if="r.doctorResponse" class="comment">我的回应：{{ r.doctorResponse }}</p>
          <div v-if="r.status === 'RETURNED'" class="resubmit-box">
            <label :for="`rx-response-${r.prescriptionId}`">医生回应（必填；新版本将重新进入审方队列）</label>
            <textarea :id="`rx-response-${r.prescriptionId}`" v-model="responses[r.prescriptionId]" maxlength="500" :data-testid="`rx-response-${r.prescriptionId}`" placeholder="请说明已核对的问题或后续处理（教学模拟）"></textarea>
            <button class="primary" :disabled="busy === `rx-${r.prescriptionId}`" :data-testid="`rx-resubmit-${r.prescriptionId}`" @click="resubmit(r)">填写回应并重新提交审方</button>
          </div>
        </article>
      </section>
      <section class="panel" data-testid="doctor-summary-panel">
        <div class="panel-head"><h2>B1 · 患者版就诊小结</h2><span class="count">{{ visits.length }} 个已完成诊次</span></div>
        <div class="flow-note">病例/医生建议草稿 → 医生确认发布 → 冻结版本供患者本人只读。发布后修改须发起新版本；旧版保留为已替代。复用的病历、已发药和报告仍是教学演示，不替代正式医疗文书。</div>
        <div v-if="!visits.length" class="inline-empty" data-testid="summary-empty">暂无已完成诊次。完成接诊后可为本人诊次编写患者版小结。</div>
        <article v-for="v in visits" :key="v.registrationId" class="visit-card" :data-testid="`summary-visit-${v.registrationId}`">
          <header><div><strong>{{ v.patientName }}</strong><small>{{ v.registrationNo }} · {{ v.visitDate }} {{ v.period }} · {{ v.departmentNameZh }}</small></div><span class="count">已完成</span></header>
          <div v-if="published(v.registrationId)" class="published-box" data-testid="summary-published">
            <span class="pill green">患者当前可见 · v{{ published(v.registrationId)?.versionNo }}</span>
            <strong>{{ published(v.registrationId)?.title }}</strong><p>{{ published(v.registrationId)?.summaryText }}</p>
            <small>发布于 {{ published(v.registrationId)?.publishedAt }}</small>
          </div>
          <div v-else class="unpublished">尚未发布正式患者版小结；患者端仍只显示D0派生记录（若有）。</div>
          <div v-if="draft(v.registrationId)" class="draft-box" data-testid="summary-draft">草稿 v{{ draft(v.registrationId)?.versionNo }} · {{ draft(v.registrationId)?.title }} <small>患者不可见</small></div>
          <div class="actions">
            <button v-if="!versions(v.registrationId).length" class="primary" :data-testid="`summary-new-${v.registrationId}`" @click="openNew(v)">编写患者版小结</button>
            <button v-if="draft(v.registrationId)" class="primary" :data-testid="`summary-edit-${v.registrationId}`" @click="openEdit(v, draft(v.registrationId)!)">继续编辑草稿</button>
            <button v-if="published(v.registrationId) && !draft(v.registrationId)" class="ghost" :disabled="busy === `revise-${v.registrationId}`" :data-testid="`summary-revise-${v.registrationId}`" @click="revise(v)">发起新版本修订</button>
          </div>
          <details v-if="versions(v.registrationId).length" class="history"><summary>版本历史（{{ versions(v.registrationId).length }}）</summary><p v-for="s in versions(v.registrationId)" :key="s.id"><b>{{ sumStatus[s.status] }} · v{{ s.versionNo }} · {{ s.title }}</b><small>{{ s.publishedAt ? '发布于 ' + s.publishedAt : '编辑于 ' + s.updatedAt }}</small></p></details>
        </article>
      </section>
    </template>
    <el-dialog v-model="dialogOpen" :title="form.id ? '编辑患者版小结草稿' : '编写患者版小结草稿'" width="min(760px, 94vw)" :close-on-click-modal="false" append-to-body>
      <div class="summary-dialog" data-testid="summary-dialog"><p class="dialog-label">{{ form.label }}</p>
        <label>小结标题<input v-model="form.title" maxlength="200" data-testid="summary-title-input" /></label>
        <label>病情摘要 / 本次就诊情况<textarea v-model="form.summaryText" rows="3" maxlength="2000" data-testid="summary-text-input" placeholder="用患者能理解的语言概括本次就诊、检查和结论（教学模拟）"></textarea></label>
        <label>康复与注意事项<textarea v-model="form.adviceText" rows="3" maxlength="2000" data-testid="summary-advice-input" placeholder="写明确可执行的护理、用药和复诊注意事项（教学模拟）"></textarea></label>
        <label>复诊提示（选填，最多500字）<input v-model="form.followupNote" maxlength="500" data-testid="summary-followup-input" placeholder="例如：如症状加重请及时就医；该提示不生成预约" /></label>
        <p class="dialog-note">患者端只展示已发布版本，不含本稿。发布即冻结该版；修改需另创新版本，旧版保留为已替代。请不要在此保存无关敏感信息。</p>
      </div>
      <template #footer><button class="ghost" :disabled="saving" @click="dialogOpen = false">取消</button><button class="ghost" :disabled="saving" data-testid="summary-save-draft" @click="save(false)">仅保存草稿</button><button class="primary" :disabled="saving" data-testid="summary-save-publish" @click="save(true)">保存并发布给患者</button></template>
    </el-dialog>
  </section>
</template>

<style scoped>
.care-page{max-width:1200px;margin:0 auto;padding:22px 20px 42px;color:#213e51}.hero{display:flex;justify-content:space-between;align-items:center;gap:16px;border-radius:22px;padding:26px 29px;color:#fff;background:linear-gradient(122deg,#143b56,#136479 65%,#19826f);box-shadow:0 10px 24px rgba(18,66,84,.17)}.eyebrow{font-size:12px;letter-spacing:1.4px;font-weight:800;color:#a9e8db}.hero h1{font-size:32px;margin:6px 0}.hero p{margin:0;color:#d9eff3;line-height:1.65;max-width:790px}.refresh{border:1px solid rgba(255,255,255,.4);background:rgba(255,255,255,.14);color:#fff;border-radius:10px;padding:8px 14px;font:inherit;cursor:pointer}.panel{background:#fff;border:1px solid #d4e2ea;border-radius:18px;padding:18px;margin-top:16px;box-shadow:0 5px 16px rgba(20,55,77,.05)}.panel-head{display:flex;justify-content:space-between;align-items:center;gap:9px;flex-wrap:wrap}.panel-head h2{font-size:20px;margin:0}.count{font-size:12px;background:#e8f3f4;color:#286678;border-radius:999px;padding:4px 9px}.hint,.flow-note{font-size:13px;line-height:1.65;color:#5c7484;margin:7px 0 11px}.flow-note{background:#f3faf8;border:1px solid #c5e2da;border-radius:10px;padding:9px 11px;color:#35645b}.inline-empty{font-size:13px;color:#708696;background:#f8fafc;border:1px dashed #cbdbe4;border-radius:10px;padding:14px}.rx-card{border:1px solid #d7e2e9;border-left:4px solid #8a9dab;border-radius:11px;padding:11px 13px;margin-top:9px}.rx-card.returned{border-left-color:#c53e55;background:#fff8f9}.rx-card.pending{border-left-color:#d18b16;background:#fffdf6}.rx-card.approved{border-left-color:#19846c}.rx-card header{display:flex;align-items:center;gap:8px;flex-wrap:wrap}.rx-card header strong{font-size:14px}.rx-card header small{color:#6f8595}.pill{font-size:11px;font-weight:800;border-radius:6px;padding:3px 7px;background:#e6eef2;color:#49657a}.pill.green{background:#d7f2e5;color:#13664f}.drug-line{font-size:12px;color:#556e80;margin:5px 0}.comment{font-size:13px;margin:5px 0;color:#7e3041;white-space:pre-wrap}.resubmit-box{margin-top:8px;padding-top:8px;border-top:1px dashed #e1b3bd}.resubmit-box label{display:block;font-size:12px;font-weight:700;color:#7b3949;margin-bottom:4px}.resubmit-box textarea,.summary-dialog textarea,.summary-dialog input{width:100%;box-sizing:border-box;border:1px solid #c6d5df;border-radius:8px;padding:8px 9px;font:inherit;font-size:13px;resize:vertical}.primary,.ghost{border-radius:8px;padding:7px 12px;font:inherit;font-size:13px;font-weight:700;cursor:pointer}.primary{background:#147b82;border:1px solid #147b82;color:#fff}.ghost{background:#fff;border:1px solid #bccfd9;color:#315970}.primary:disabled,.ghost:disabled{opacity:.5;cursor:wait}.visit-card{border:1px solid #d9e4ea;border-radius:12px;padding:13px;margin-top:10px}.visit-card>header{display:flex;justify-content:space-between;gap:8px;align-items:center}.visit-card strong{font-size:15px}.visit-card small{display:block;color:#738999;font-size:11px;margin-top:2px}.published-box{margin-top:8px;background:#f1fbf7;border:1px solid #a5d7c4;border-radius:10px;padding:9px 11px}.published-box strong{display:block;margin-top:5px;color:#155347}.published-box p{margin:4px 0;font-size:13px;line-height:1.6;white-space:pre-wrap}.unpublished{margin-top:8px;background:#f8fafc;border:1px dashed #cbd9e2;border-radius:9px;padding:8px 10px;font-size:12px;color:#637b8c}.draft-box{margin-top:7px;background:#fff9eb;border:1px solid #eddaad;border-radius:8px;padding:7px 9px;font-size:12px;color:#75581c}.draft-box small{display:inline;color:#906f31;margin-left:7px}.actions{display:flex;gap:8px;flex-wrap:wrap;margin-top:8px}.history{margin-top:9px;font-size:12px;color:#60798a}.history summary{cursor:pointer;font-weight:700}.history p{margin:5px 0}.history b{display:inline-block;font-weight:600;color:#3f6074}.history small{margin-left:7px}.empty{padding:28px;border:1px dashed #c7d7e2;border-radius:14px;background:#f9fbfc;text-align:center;color:#6e8594;margin-top:14px}.summary-dialog{display:flex;flex-direction:column;gap:10px}.dialog-label{margin:0;padding:8px 10px;border-radius:8px;background:#eff8f5;color:#1a6657;font-weight:700;font-size:13px}.summary-dialog label{display:flex;flex-direction:column;gap:4px;font-size:13px;font-weight:700;color:#315167}.dialog-note{font-size:12px;line-height:1.65;color:#6e5b27;background:#fff9ea;border:1px solid #efdcaf;border-radius:8px;padding:8px 10px;margin:0}@media(max-width:650px){.care-page{padding:13px 11px 28px}.hero{align-items:flex-start;padding:20px}.hero h1{font-size:26px}.panel{padding:13px}}
</style>
