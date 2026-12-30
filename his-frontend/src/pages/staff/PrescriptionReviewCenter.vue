<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { decidePrescriptionReview, listPrescriptionReviews, type PrescriptionReview } from '../../api/medicationReview'

const rows = ref<PrescriptionReview[]>([])
const loading = ref(false)
const busy = ref<number | null>(null)
const filter = ref<'ALL' | 'PENDING' | 'APPROVED' | 'RETURNED' | 'CANCELLED'>('PENDING')
const comments = reactive<Record<number, string>>({})
const statusText: Record<string, string> = { PENDING: '待审方', APPROVED: '已通过', RETURNED: '已退回', CANCELLED: '已作废' }
const count = (s: string) => rows.value.filter(r => r.status === s).length
const visible = computed(() => rows.value.filter(r => filter.value === 'ALL' || r.status === filter.value))
const message = (e: unknown) => e instanceof Error ? e.message : '操作失败'

async function load() {
  loading.value = true
  try { rows.value = await listPrescriptionReviews('') } catch (e) { ElMessage.error(message(e)) } finally { loading.value = false }
}
async function decide(row: PrescriptionReview, decision: 'APPROVE' | 'RETURN') {
  const comment = (comments[row.id] || '').trim()
  if (decision === 'RETURN' && !comment) { ElMessage.warning('退回处方必须填写审方意见，说明需要医生回应或核对的问题'); return }
  busy.value = row.id
  try {
    await decidePrescriptionReview(row.id, decision, comment)
    ElMessage.success(decision === 'APPROVE' ? '审方通过；用药指导已冻结，处方可继续收费发药' : '已退回；未通过前不能收费发药，等待开单医生回应并重提')
    comments[row.id] = ''
    await load()
  } catch (e) { ElMessage.error(message(e)) } finally { busy.value = null }
}
onMounted(load)
</script>

<template>
  <section class="review-page" data-testid="review-page">
    <header class="hero">
      <div><span class="eyebrow">A2 · 药师审方与用药指导 · 教学模拟</span><h1>处方审方</h1><p>先审方，后收费发药。教学规则仅给出可解释提示，最终决定由药师人工作出，不自动改剂量或替代处方。</p></div>
      <button type="button" class="refresh" :disabled="loading" data-testid="review-refresh" @click="load">↻ 刷新</button>
    </header>
    <div class="notice">仅显示教学提示，不构成真实用药决策。未通过的新处方禁止收费发药；历史演示种子没有审方记录按兼容处理。审方通过即确认当前处方并生成患者用药指导快照。</div>
    <div class="filters">
      <button v-for="key in (['PENDING','APPROVED','RETURNED','CANCELLED','ALL'] as const)" :key="key" type="button" :class="{ active: filter === key }" :data-testid="`review-filter-${key}`" @click="filter = key">
        {{ key === 'ALL' ? '全部' : statusText[key] }} <b>{{ key === 'ALL' ? rows.length : count(key) }}</b>
      </button>
    </div>
    <div v-if="loading" class="empty">正在读取审方记录…</div>
    <div v-else-if="!visible.length" class="empty" data-testid="review-empty">当前筛选下没有审方记录。</div>
    <div v-else class="list">
      <article v-for="row in visible" :key="row.id" class="card" :class="row.status.toLowerCase()" :data-testid="`review-card-${row.id}`">
        <header class="card-head">
          <div><span class="status">{{ statusText[row.status] }}</span><strong>{{ row.patientName }} <small>{{ row.patientAge ?? '—' }}岁 · {{ row.patientGender || '—' }}</small></strong><p>{{ row.prescriptionNo }} · v{{ row.versionNo }} · 开单 {{ row.doctorName || '—' }} · ¥{{ Number(row.totalAmount).toFixed(2) }}</p></div>
          <span class="rx-state">处方 {{ row.prescriptionStatus }}</span>
        </header>
        <table>
          <thead><tr><th>药品</th><th>规格</th><th>数量</th><th>用法</th><th>剂量</th><th>频次</th><th>天数</th></tr></thead>
          <tbody><tr v-for="i in row.items" :key="i.id"><td><b>{{ i.drugName }}</b></td><td>{{ i.specification }}</td><td>{{ i.quantity }}</td><td>{{ i.usageMethod }}</td><td>{{ i.dosage }}</td><td>{{ i.frequency }}</td><td>{{ i.days }}</td></tr></tbody>
        </table>
        <div class="rules">
          <b>教学规则提示 <small>{{ row.ruleVersion || '待保存' }}</small></b>
          <p v-if="!row.ruleHits.length" class="no-hit">未命中当前教学规则；仍需药师结合真实病情、过敏史、相互作用和说明书人工审核。</p>
          <ul v-else><li v-for="hit in row.ruleHits" :key="hit.ruleId"><span>{{ hit.ruleId }}</span>{{ hit.messageZh }}</li></ul>
          <p class="rule-bound">规则仅覆盖重复有效成分及年龄提示，不检查真实过敏、肝肾功能、妊娠/哺乳或全部相互作用，不会自动计算剂量。</p>
        </div>
        <div v-if="row.status === 'PENDING'" class="action-box">
          <p v-if="row.doctorResponse" class="doctor-response" data-testid="review-doctor-response"><b>医生回应（重提）：</b>{{ row.doctorResponse }}</p>
          <label :for="`review-comment-${row.id}`">审方意见（退回必填；通过可选；最多500字）</label>
          <textarea :id="`review-comment-${row.id}`" v-model="comments[row.id]" maxlength="500" :data-testid="`review-comment-${row.id}`" placeholder="填写核对结果、需医生回应的问题或退回原因（教学模拟）"></textarea>
          <div class="actions">
            <button type="button" class="primary" :disabled="busy === row.id" :data-testid="`review-approve-${row.id}`" @click="decide(row, 'APPROVE')">审方通过并冻结用药指导</button>
            <button type="button" class="ghost" :disabled="busy === row.id" :data-testid="`review-return-${row.id}`" @click="decide(row, 'RETURN')">退回开单医生回应</button>
          </div>
        </div>
        <div v-else class="decision">
          <template v-if="row.status === 'CANCELLED'">
            <strong>已作废 · 处方作废后待审记录已关闭</strong>
            <p v-if="row.doctorResponse"><b>医生回应：</b>{{ row.doctorResponse }}</p>
          </template>
          <template v-else>
            <strong>{{ statusText[row.status] }} · {{ row.reviewerName || '药师' }} · {{ row.reviewedAt || '—' }}</strong>
            <p v-if="row.doctorResponse"><b>医生回应：</b>{{ row.doctorResponse }}</p>
            <p v-if="row.reviewComment"><b>药师意见：</b>{{ row.reviewComment }}</p>
          </template>
        </div>
      </article>
    </div>
  </section>
</template>

<style scoped>
.review-page{max-width:1200px;margin:0 auto;padding:22px 20px 40px;color:#203c50}.hero{display:flex;justify-content:space-between;gap:15px;align-items:center;border-radius:22px;padding:26px 29px;color:white;background:linear-gradient(120deg,#103b55,#126878 65%,#178470);box-shadow:0 10px 24px rgba(16,70,88,.18)}.eyebrow{font-size:12px;letter-spacing:1.5px;color:#a6e9dd;font-weight:800}.hero h1{margin:6px 0;font-size:31px}.hero p{margin:0;color:#d9eff2;line-height:1.65;max-width:780px}.refresh{border:1px solid rgba(255,255,255,.4);background:rgba(255,255,255,.14);color:white;border-radius:10px;padding:8px 14px;font:inherit;cursor:pointer}.notice{background:#fff8e8;border:1px solid #f0d9a2;color:#6d531f;border-radius:11px;padding:10px 13px;margin:12px 0;font-size:13px;line-height:1.65}.filters{display:flex;gap:8px;flex-wrap:wrap;margin:14px 0}.filters button{border:1px solid #cbdbe3;background:#fff;color:#426174;border-radius:999px;padding:7px 13px;font:inherit;font-size:13px;cursor:pointer}.filters button.active{background:#126c66;border-color:#126c66;color:white}.filters b{margin-left:4px}.list{display:flex;flex-direction:column;gap:13px}.card{background:#fff;border:1px solid #d5e2e9;border-left:4px solid #8497a5;border-radius:15px;padding:15px 17px;box-shadow:0 4px 13px rgba(25,55,75,.05)}.card.pending{border-left-color:#d28913;background:#fffdf7}.card.approved{border-left-color:#16846a}.card.returned{border-left-color:#c13e55}.card-head{display:flex;justify-content:space-between;gap:10px;align-items:flex-start}.status{background:#e5edf2;color:#3f5e75;border-radius:6px;font-size:11px;font-weight:800;padding:3px 7px;margin-right:7px}.pending .status{background:#ffedc6;color:#7b4e06}.approved .status{background:#d4f2e4;color:#12654f}.returned .status{background:#ffe0e6;color:#95283f}.card-head strong{font-size:17px}.card-head small{font-size:12px;font-weight:500;color:#6e8595}.card-head p{font-size:12px;color:#668093;margin:4px 0}.rx-state{font-size:11px;border:1px solid #cfdae3;border-radius:6px;padding:3px 7px;color:#526e83;white-space:nowrap}table{width:100%;border-collapse:collapse;margin-top:11px;font-size:12px}th{text-align:left;background:#eef4f7;color:#4f6e82;padding:6px 7px}td{border-bottom:1px solid #e5eef2;padding:7px}.rules{margin-top:10px;border-radius:9px;padding:9px 11px;background:#f7fafc;font-size:12px;line-height:1.6}.rules b small{font-weight:500;color:#8094a1}.rules p{margin:4px 0 0}.no-hit{color:#557487}.rules ul{margin:4px 0;padding-left:18px;color:#755519}.rules li span{display:inline-block;font-family:monospace;font-size:10px;font-weight:700;background:#fff0c7;border-radius:4px;padding:0 4px;margin-right:6px}.rule-bound{color:#738794;font-size:11px}.action-box{margin-top:10px;padding-top:10px;border-top:1px dashed #e2cb9a}.action-box label{font-size:12px;font-weight:700;color:#715a29;display:block;margin-bottom:4px}.action-box textarea{width:100%;min-height:62px;border:1px solid #c8d7e1;border-radius:8px;padding:8px 9px;box-sizing:border-box;font:inherit;font-size:13px;resize:vertical}.actions{display:flex;gap:9px;flex-wrap:wrap;margin-top:8px}.primary,.ghost{border-radius:8px;padding:7px 12px;font:inherit;font-size:13px;font-weight:700;cursor:pointer}.primary{background:#147b82;border:1px solid #147b82;color:white}.ghost{background:#fff;border:1px solid #bdced9;color:#365b72}.primary:disabled,.ghost:disabled{opacity:.5;cursor:wait}.decision{font-size:12px;margin-top:10px;background:#f4f8fa;border-radius:8px;padding:8px 10px}.decision strong{color:#365a70}.decision p{margin:4px 0 0;color:#526b7c;white-space:pre-wrap}.empty{text-align:center;border:1px dashed #c5d7e1;border-radius:14px;padding:28px;color:#6c8393;background:#fafcfd}@media(max-width:660px){.review-page{padding:13px 11px 28px}.hero{padding:20px;align-items:flex-start}.hero h1{font-size:26px}.card-head{flex-direction:column}table{display:block;overflow-x:auto}}
</style>
