<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { getMyVisit, listMyVisits, type AftercareVisitDetail, type AftercareVisitSummary } from '../../api/aftercare'

const { t, locale } = useI18n()
const visits = ref<AftercareVisitSummary[]>([])
const selectedId = ref<number | null>(null)
const detail = ref<AftercareVisitDetail | null>(null)
const listLoading = ref(false)
const detailLoading = ref(false)
const listError = ref('')
const detailError = ref('')
let detailSeq = 0

const selected = computed(() => visits.value.find(v => v.registrationId === selectedId.value) || null)

function localized(zh: string | null | undefined, en: string | null | undefined): string {
  return (locale.value === 'en-US' ? en || zh : zh || en) || '—'
}

function periodText(period: string | null | undefined): string {
  if (!period) return ''
  const key = `period.${period}`
  return t(key) === key ? period : t(key)
}

function typeText(type: string | null): string {
  if (!type) return '—'
  const key = `portal.aftercare.type.${type}`
  return t(key) === key ? type : t(key)
}

async function openVisit(visit: AftercareVisitSummary) {
  const seq = ++detailSeq
  selectedId.value = visit.registrationId
  detail.value = null
  detailError.value = ''
  detailLoading.value = true
  try {
    const res = await getMyVisit(visit.registrationId)
    if (seq !== detailSeq) return
    detail.value = res.list?.[0] || null
    if (!detail.value) detailError.value = t('portal.aftercare.detailFailed')
  } catch (e: any) {
    if (seq !== detailSeq) return
    detailError.value = e?.message || t('portal.aftercare.detailFailed')
  } finally {
    if (seq === detailSeq) detailLoading.value = false
  }
}

async function loadList() {
  listLoading.value = true
  listError.value = ''
  try {
    const res = await listMyVisits()
    visits.value = res.list || []
    if (!visits.value.length) {
      detailSeq++
      selectedId.value = null
      detail.value = null
      detailLoading.value = false
      detailError.value = ''
      return
    }
    const keep = visits.value.find(v => v.registrationId === selectedId.value)
    await openVisit(keep || visits.value[0])
  } catch (e: any) {
    visits.value = []
    selectedId.value = null
    detail.value = null
    detailSeq++
    detailLoading.value = false
    listError.value = e?.message || t('portal.aftercare.loadFailed')
  } finally {
    listLoading.value = false
  }
}

onMounted(loadList)
</script>

<template>
  <section class="aftercare-page" data-testid="aftercare-page">
    <header class="aftercare-hero">
      <div class="hero-copy">
        <span class="eyebrow">{{ t('portal.aftercare.eyebrow') }}</span>
        <h1>{{ t('portal.aftercare.title') }}</h1>
        <p>{{ t('portal.aftercare.subtitle') }}</p>
      </div>
      <div class="read-only-stamp" aria-label="read only">
        <span class="lock" aria-hidden="true">▤</span>
        <div><strong>{{ t('portal.aftercare.readonly') }}</strong><small>{{ t('portal.aftercare.completedOnly') }}</small></div>
      </div>
    </header>

    <div class="aftercare-notice" role="note" data-testid="aftercare-notice">
      <span class="notice-icon" aria-hidden="true">i</span>
      <div><strong>{{ t('portal.aftercare.noticeTitle') }}</strong><p>{{ t('portal.aftercare.notice') }}</p></div>
    </div>

    <div v-if="listError" class="state-box error-box" role="alert" data-testid="aftercare-list-error">
      <strong>{{ t('portal.aftercare.loadFailed') }}</strong><p>{{ listError }}</p>
      <button type="button" class="outline-btn" @click="loadList">{{ t('portal.aftercare.retry') }}</button>
    </div>

    <div v-else class="aftercare-workspace">
      <aside class="visit-list-pane" :aria-label="t('portal.aftercare.listTitle')">
        <div class="pane-heading">
          <div>
            <h2>{{ t('portal.aftercare.listTitle') }}</h2>
            <span v-if="!listLoading" class="muted">{{ t('portal.aftercare.count', { count: visits.length }) }}</span>
          </div>
          <button type="button" class="refresh-btn" :disabled="listLoading" data-testid="aftercare-refresh" @click="loadList">
            ↻ {{ t('portal.aftercare.refresh') }}
          </button>
        </div>

        <div v-if="listLoading" class="state-box compact" data-testid="aftercare-list-loading">
          <span class="pulse-dot" aria-hidden="true"></span>{{ t('portal.aftercare.loading') }}
        </div>
        <div v-else-if="!visits.length" class="state-box empty-box" data-testid="aftercare-empty">
          <div class="empty-mark" aria-hidden="true">▢</div>
          <strong>{{ t('portal.aftercare.emptyTitle') }}</strong>
          <p>{{ t('portal.aftercare.empty') }}</p>
        </div>
        <div v-else class="visit-list">
          <button
            v-for="visit in visits"
            :key="visit.registrationId"
            type="button"
            class="visit-card"
            :class="{ active: selectedId === visit.registrationId }"
            :aria-pressed="selectedId === visit.registrationId"
            data-testid="aftercare-visit-card"
            @click="openVisit(visit)"
          >
            <span class="date-tile">
              <b>{{ visit.visitDate?.slice(8, 10) || '—' }}</b>
              <small>{{ visit.visitDate?.slice(0, 7) || '' }}</small>
            </span>
            <span class="visit-main">
              <strong>{{ localized(visit.departmentNameZh, visit.departmentNameEn) }}</strong>
              <span>{{ localized(visit.doctorNameZh, visit.doctorNameEn) }}</span>
              <small>{{ visit.visitDate || '—' }} {{ periodText(visit.period) }} · {{ visit.registrationNo }}</small>
            </span>
            <span class="chevron" aria-hidden="true">›</span>
          </button>
        </div>
      </aside>

      <article class="visit-detail-pane" aria-live="polite" data-testid="aftercare-detail-pane">
        <div v-if="listLoading && !visits.length" class="state-box detail-placeholder">{{ t('portal.aftercare.loading') }}</div>
        <div v-else-if="detailLoading" class="state-box detail-placeholder" data-testid="aftercare-detail-loading">
          <span class="pulse-dot" aria-hidden="true"></span>{{ t('portal.aftercare.detailLoading') }}
        </div>
        <div v-else-if="detailError" class="state-box error-box detail-placeholder" role="alert" data-testid="aftercare-detail-error">
          <strong>{{ t('portal.aftercare.detailFailed') }}</strong><p>{{ detailError }}</p>
          <button v-if="selected" type="button" class="outline-btn" @click="openVisit(selected)">{{ t('portal.aftercare.retry') }}</button>
        </div>
        <div v-else-if="!visits.length" class="state-box detail-placeholder">
          <div class="empty-mark" aria-hidden="true">▤</div>
          <strong>{{ t('portal.aftercare.emptyTitle') }}</strong>
          <p>{{ t('portal.aftercare.empty') }}</p>
        </div>
        <div v-else-if="!detail" class="state-box detail-placeholder">
          <p>{{ t('portal.aftercare.selectHint') }}</p>
        </div>
        <div v-else data-testid="aftercare-detail">
          <header class="detail-head">
            <div>
              <span class="detail-kicker">{{ detail.registrationNo }}</span>
              <h2>{{ localized(detail.departmentNameZh, detail.departmentNameEn) }}</h2>
              <p>{{ localized(detail.doctorNameZh, detail.doctorNameEn) }} · {{ detail.visitDate || '—' }} {{ periodText(detail.period) }}</p>
            </div>
            <span class="completed-pill">✓ {{ t('portal.aftercare.completedTag') }}</span>
          </header>

          <section v-if="detail.publishedSummary" class="formal-summary" data-testid="aftercare-formal-summary">
            <div class="formal-top"><span class="formal-badge">{{ t('portal.aftercare.formalBadge', { version: detail.publishedSummary.versionNo }) }}</span><small>{{ t('portal.aftercare.formalPublishedAt', { time: detail.publishedSummary.publishedAt || '—' }) }}</small></div>
            <h3>{{ detail.publishedSummary.title }}</h3>
            <div class="formal-field"><b>{{ t('portal.aftercare.formalSummaryText') }}</b><p>{{ detail.publishedSummary.summaryText }}</p></div>
            <div class="formal-field advice"><b>{{ t('portal.aftercare.formalAdviceText') }}</b><p>{{ detail.publishedSummary.adviceText }}</p></div>
            <div v-if="detail.publishedSummary.followupNote" class="formal-field follow"><b>{{ t('portal.aftercare.formalFollowup') }}</b><p>{{ detail.publishedSummary.followupNote }}</p></div>
            <p class="formal-note">{{ t('portal.aftercare.formalNote') }}</p>
          </section>
          <template v-else>
            <section class="info-block diagnosis-block">
              <span class="block-index">01</span><div><h3>{{ t('portal.aftercare.finalDiagnosis') }}</h3><p class="diagnosis-text" :class="{ empty: !detail.finalDiagnosis }">{{ detail.finalDiagnosis || t('portal.aftercare.noDiagnosis') }}</p></div>
            </section>
            <section class="info-block advice-block">
              <span class="block-index">02</span><div><h3>{{ t('portal.aftercare.doctorAdvice') }}</h3><p class="advice-text" :class="{ empty: !detail.doctorAdvice }">{{ detail.doctorAdvice || t('portal.aftercare.noAdvice') }}</p></div>
            </section>
          </template>

          <section class="detail-section" data-testid="aftercare-medications">
            <div class="section-title">
              <div><span class="section-icon med" aria-hidden="true">Rx</span><h3>{{ t('portal.aftercare.medications') }}</h3></div>
              <span class="count-pill">{{ t('portal.aftercare.medCount', { count: detail.medications.length }) }}</span>
            </div>
            <p v-if="!detail.medications.length" class="inline-empty">{{ t('portal.aftercare.noMedications') }}</p>
            <div v-else class="med-grid">
              <div v-for="(med, idx) in detail.medications" :key="idx" class="med-card" data-testid="aftercare-medication">
                <div class="med-name"><strong>{{ med.drugName || '—' }}</strong><span>{{ med.specification || '—' }}</span></div>
                <dl>
                  <div><dt>{{ t('portal.aftercare.usageMethod') }}</dt><dd>{{ med.usageMethod || '—' }}</dd></div>
                  <div><dt>{{ t('portal.aftercare.dosage') }}</dt><dd>{{ med.dosage || '—' }}</dd></div>
                  <div><dt>{{ t('portal.aftercare.frequency') }}</dt><dd>{{ med.frequency || '—' }}</dd></div>
                  <div><dt>{{ t('portal.aftercare.days') }}</dt><dd>{{ med.days != null ? t('portal.aftercare.daysValue', { n: med.days }) : '—' }}</dd></div>
                  <div><dt>{{ t('portal.aftercare.quantity') }}</dt><dd>{{ med.quantity ?? '—' }}</dd></div>
                </dl>
              </div>
            </div>
            <p class="section-footnote">{{ t('portal.aftercare.medNotice') }}</p>
          </section>

          <section class="detail-section" data-testid="aftercare-medication-guidance">
            <div class="section-title"><div><span class="section-icon guide" aria-hidden="true">i</span><h3>{{ t('portal.aftercare.medGuidance') }}</h3></div><span class="count-pill">{{ detail.medicationGuidances.length }}</span></div>
            <p v-if="!detail.medicationGuidances.length" class="inline-empty">{{ t('portal.aftercare.noMedGuidance') }}</p>
            <div v-else class="guidance-list">
              <article v-for="(g, gi) in detail.medicationGuidances" :key="gi" class="guidance-card" data-testid="aftercare-guidance">
                <p class="guidance-general">{{ localized(g.generalNoteZh, g.generalNoteEn) }}</p>
                <div v-for="(item, ii) in g.items" :key="ii" class="guidance-item">
                  <strong>{{ item.drugName }} <small>{{ item.specification }}</small></strong>
                  <span>{{ item.usageMethod }} · {{ item.dosage }} · {{ item.frequency }} · {{ item.days != null ? t('portal.aftercare.daysValue', { n: item.days }) : '—' }}</span>
                  <p>{{ localized(item.noteZh, item.noteEn) }}</p>
                </div>
                <small>{{ t('portal.aftercare.guidanceTemplate', { version: g.templateVersion }) }}</small>
              </article>
            </div>
            <p class="section-footnote">{{ t('portal.aftercare.medGuidanceNotice') }}</p>
          </section>

          <section class="detail-section" data-testid="aftercare-examinations">
            <div class="section-title">
              <div><span class="section-icon exam" aria-hidden="true">✓</span><h3>{{ t('portal.aftercare.examinations') }}</h3></div>
              <span class="count-pill">{{ t('portal.aftercare.examCount', { count: detail.examinations.length }) }}</span>
            </div>
            <p v-if="!detail.examinations.length" class="inline-empty">{{ t('portal.aftercare.noExaminations') }}</p>
            <div v-else class="exam-list">
              <div v-for="(exam, idx) in detail.examinations" :key="exam.orderNo || idx" class="exam-row" data-testid="aftercare-examination">
                <span class="type-chip">{{ typeText(exam.techType) }}</span>
                <div class="exam-main"><strong>{{ exam.itemNames.join('、') || '—' }}</strong><small>{{ exam.orderNo }}</small></div>
                <span class="exam-time">{{ t('portal.aftercare.completedAt', { time: exam.completedAt || '—' }) }}</span>
              </div>
            </div>
            <p class="section-footnote">{{ t('portal.aftercare.examNotice') }}</p>
          </section>
          <section class="detail-section released-reports" data-testid="aftercare-released-reports">
            <div class="section-title">
              <div><span class="section-icon report" aria-hidden="true">R</span><h3>{{ t('portal.aftercare.releasedReports') }}</h3></div>
              <span class="count-pill">{{ t('portal.aftercare.reportCount', { count: detail.releasedReports.length }) }}</span>
            </div>
            <p v-if="!detail.releasedReports.length" class="inline-empty" data-testid="aftercare-reports-empty">{{ t('portal.aftercare.noReleasedReports') }}</p>
            <div v-else class="released-list">
              <article v-for="report in detail.releasedReports" :key="report.reportId" class="released-report" data-testid="aftercare-released-report">
                <header class="released-head">
                  <div>
                    <span class="type-chip">{{ typeText(report.techType) }}</span>
                    <strong>{{ report.reportTitle }}</strong>
                    <small>{{ report.orderNo }} · {{ t('portal.aftercare.reportVersion', { version: report.versionNo }) }}</small>
                  </div>
                  <span v-if="report.critical" class="report-critical">{{ t('portal.aftercare.reportCritical') }}</span>
                  <span v-else class="report-normal">{{ t('portal.aftercare.reportReleased') }}</span>
                </header>
                <p class="report-published">{{ t('portal.aftercare.reportPublishedAt', { time: report.publishedAt || '—' }) }}</p>
                <div class="released-field"><b>{{ t('portal.aftercare.reportFindings') }}</b><p>{{ report.findings }}</p></div>
                <div class="released-rows">
                  <div v-for="(row, idx) in report.rows" :key="idx" class="released-row" :class="row.abnormalFlag.toLowerCase()">
                    <div class="rr-name">{{ row.itemName }}<small>{{ row.referenceRange ? t('portal.aftercare.reportReference', { range: row.referenceRange }) : '' }}</small></div>
                    <div class="rr-result"><b>{{ row.resultText }}</b><span v-if="row.unit">{{ row.unit }}</span></div>
                    <span class="rr-flag">{{ t(`portal.aftercare.flag.${row.abnormalFlag}`) }}</span>
                  </div>
                </div>
                <div class="released-field conclusion"><b>{{ t('portal.aftercare.reportConclusion') }}</b><p>{{ report.conclusion }}</p></div>
              </article>
            </div>
            <p class="section-footnote">{{ t('portal.aftercare.reportNotice') }}</p>
          </section>
        </div>
      </article>
    </div>

    <footer class="aftercare-foot">{{ t('portal.aftercare.footer') }}</footer>
  </section>
</template>

<style scoped>
.aftercare-page{max-width:1180px;margin:0 auto;padding:22px 20px 30px;color:var(--color-text)}
.aftercare-hero{position:relative;overflow:hidden;display:flex;justify-content:space-between;align-items:center;gap:22px;border-radius:26px;padding:28px 31px;background:linear-gradient(122deg,#123f5a 0%,#146779 55%,#278b89 100%);color:#fff;box-shadow:0 13px 28px rgba(18,73,92,.2)}
.aftercare-hero:after{content:"";position:absolute;right:-70px;top:-130px;width:360px;height:360px;border-radius:50%;background:radial-gradient(circle,rgba(161,236,222,.28),rgba(161,236,222,0) 68%)}
.eyebrow{font-size:13px;font-weight:800;letter-spacing:2px;color:#a8ece1}
.hero-copy h1{font-size:36px;line-height:1.2;margin:9px 0 8px;font-weight:900;letter-spacing:1px}
.hero-copy p{font-size:15px;line-height:1.65;margin:0;color:#d9f0f2;max-width:700px}
.read-only-stamp{position:relative;z-index:1;flex:0 0 auto;display:flex;align-items:center;gap:10px;border:1px solid rgba(255,255,255,.3);background:rgba(255,255,255,.12);backdrop-filter:blur(8px);padding:11px 16px;border-radius:16px}
.read-only-stamp .lock{font-size:25px;line-height:1}.read-only-stamp strong{display:block;font-size:17px;line-height:1.3}.read-only-stamp small{display:block;font-size:12px;color:#c7edf0;margin-top:2px;white-space:nowrap}
.aftercare-notice{display:flex;gap:12px;margin-top:16px;padding:14px 18px;border-radius:15px;border:1px solid #f1d49b;background:#fffaf0;color:#654818}
.notice-icon{flex:0 0 auto;display:grid;place-items:center;width:24px;height:24px;border-radius:50%;background:#e9a532;color:#fff;font-family:Georgia,serif;font-weight:800;font-size:15px;margin-top:1px}
.aftercare-notice strong{font-size:14px}.aftercare-notice p{font-size:13px;line-height:1.6;margin:2px 0 0;color:#71552b}
.aftercare-workspace{display:grid;grid-template-columns:340px minmax(0,1fr);gap:17px;margin-top:17px;align-items:start}
.visit-list-pane,.visit-detail-pane{border:1px solid var(--color-border,#dbe5ec);background:var(--color-surface,#fff);border-radius:20px;box-shadow:0 6px 18px rgba(24,58,81,.06)}
.visit-list-pane{padding:17px 12px 14px;min-height:260px}
.pane-heading{display:flex;justify-content:space-between;align-items:center;gap:8px;padding:0 7px 12px}
.pane-heading h2{font-size:18px;margin:0 0 2px}.pane-heading .muted{font-size:12px;color:var(--color-text-2,#708498)}
.refresh-btn{border:1px solid #c9dce9;background:#f2f9fd;color:#155778;border-radius:9px;cursor:pointer;font:inherit;font-size:12px;font-weight:700;padding:7px 10px;transition:.16s}
.refresh-btn:hover{background:#e1f1fb}.refresh-btn:disabled{opacity:.55;cursor:wait}
.visit-list{display:flex;flex-direction:column;gap:8px}
.visit-card{width:100%;display:flex;align-items:center;gap:11px;text-align:left;border:1px solid transparent;border-radius:15px;padding:11px 9px;background:transparent;color:inherit;font:inherit;cursor:pointer;transition:background .15s,border-color .15s,box-shadow .15s}
.visit-card:hover{background:#f0f9fb}.visit-card:focus-visible,.refresh-btn:focus-visible,.outline-btn:focus-visible{outline:3px solid rgba(28,131,173,.35);outline-offset:2px}
.visit-card.active{background:#eaf7f6;border-color:#90cfc9;box-shadow:0 4px 10px rgba(24,119,117,.09)}
.date-tile{flex:0 0 auto;display:flex;flex-direction:column;align-items:center;justify-content:center;width:52px;height:58px;border-radius:12px;background:#e8f4ff;color:#155778}
.visit-card.active .date-tile{background:#137f83;color:#fff}
.date-tile b{font-size:22px;line-height:1.05}.date-tile small{font-size:10px;opacity:.78;margin-top:3px;letter-spacing:.2px}
.visit-main{min-width:0;display:flex;flex-direction:column;gap:2px;flex:1}
.visit-main strong{font-size:15px;overflow:hidden;text-overflow:ellipsis;white-space:nowrap}.visit-main>span{font-size:13px;color:#3e6078}
.visit-main small{font-size:11px;color:#7b8d9c;white-space:nowrap;overflow:hidden;text-overflow:ellipsis}.chevron{font-size:24px;line-height:1;color:#80a8b6}
.visit-detail-pane{min-height:555px;overflow:hidden}
.detail-head{display:flex;justify-content:space-between;gap:15px;align-items:flex-start;padding:23px 25px 20px;border-bottom:1px solid #e4edf3;background:linear-gradient(110deg,#eff9fc,#f8fcfb)}
.detail-kicker{font-size:11px;font-weight:800;letter-spacing:1.1px;color:#4f8598}
.detail-head h2{font-size:28px;line-height:1.25;margin:4px 0 4px;color:#163c55}.detail-head p{font-size:14px;color:#547085;margin:0}
.completed-pill{flex:0 0 auto;background:#e2f6ed;border:1px solid #a6dac5;color:#176a52;border-radius:999px;padding:5px 11px;font-weight:800;font-size:12px;margin-top:3px}
.info-block{display:flex;gap:13px;margin:18px 25px 0;padding:15px 17px;border-radius:15px}
.info-block .block-index{flex:0 0 auto;font-weight:900;font-size:12px;letter-spacing:.6px;padding-top:3px;opacity:.65}
.info-block h3{font-size:13px;margin:0 0 5px;color:#5d7383;letter-spacing:.4px}
.info-block p{font-size:17px;line-height:1.6;margin:0;white-space:pre-wrap;overflow-wrap:anywhere}
.diagnosis-block{background:#edf7ff;color:#143e5c}.diagnosis-block .diagnosis-text{font-weight:800;font-size:18px}
.advice-block{background:#f0faf5;color:#184d43}.advice-block .advice-text{font-size:16px}
.info-block p.empty{font-weight:400;font-size:15px;opacity:.66}
.detail-section{margin:20px 25px 0;padding-top:18px;border-top:1px solid #e6edf3}
.section-title{display:flex;align-items:center;justify-content:space-between;gap:12px;margin-bottom:11px}
.section-title>div{display:flex;align-items:center;gap:9px}.section-title h3{font-size:17px;margin:0;color:#203f56}
.section-icon{display:inline-grid;place-items:center;width:30px;height:30px;border-radius:9px;font-size:13px;font-weight:900}
.section-icon.med{background:#e4f3ff;color:#1a6c9c}.section-icon.exam{background:#e3f5ee;color:#19755d}
.section-icon.report{background:#ede9fb;color:#5845a5}
.section-icon.guide{background:#fff0d9;color:#9b5a0c}
.formal-summary{margin:18px 25px 0;padding:15px 17px;border:1px solid #a8d8c7;border-radius:15px;background:linear-gradient(140deg,#f1fbf7,#fbfefd)}
.formal-top{display:flex;justify-content:space-between;gap:8px;flex-wrap:wrap;align-items:center}.formal-badge{font-size:11px;font-weight:800;color:#116450;background:#d2f0e3;border-radius:999px;padding:4px 8px}.formal-top small{font-size:11px;color:#668577}.formal-summary h3{margin:8px 0 7px;font-size:19px;color:#164f43}.formal-field{margin-top:8px}.formal-field b{display:block;font-size:11px;color:#51796e;letter-spacing:.4px}.formal-field p{margin:3px 0 0;font-size:14px;line-height:1.7;white-space:pre-wrap;overflow-wrap:anywhere;color:#214d44}.formal-field.advice{background:#e6f6ef;padding:8px 10px;border-radius:8px}.formal-field.follow{border-left:3px solid #7ebcac;padding-left:9px}.formal-note{font-size:11px;color:#6c877e;line-height:1.6;margin:9px 0 0}
.guidance-list{display:flex;flex-direction:column;gap:9px}.guidance-card{border:1px solid #f0d5a8;border-radius:12px;background:#fffdf8;padding:11px 12px}.guidance-general{margin:0 0 9px;font-size:12px;line-height:1.65;color:#6c5a2e}.guidance-item{border-top:1px dashed #ecd6ad;padding-top:8px;margin-top:8px}.guidance-item strong{display:block;font-size:14px;color:#364f5c}.guidance-item strong small{font-weight:400;font-size:11px;color:#7b8e99}.guidance-item>span{display:block;font-size:11px;color:#657e8d;margin-top:2px}.guidance-item p{margin:5px 0 0;font-size:13px;line-height:1.65;color:#5c4b26}.guidance-card>small{display:block;text-align:right;font-size:10px;color:#9a8a68;margin-top:6px}
.count-pill{font-size:12px;font-weight:700;border-radius:999px;background:#eef3f7;color:#506c82;padding:4px 10px}
.inline-empty{font-size:13px;line-height:1.65;color:#6b7f90;background:#f7fafc;border:1px dashed #cfdde8;border-radius:12px;margin:0;padding:12px 14px}
.med-grid{display:grid;grid-template-columns:repeat(auto-fit,minmax(250px,1fr));gap:10px}
.med-card{border:1px solid #dbe8ef;border-radius:14px;padding:13px 15px;background:#fbfdff}
.med-name{display:flex;flex-wrap:wrap;justify-content:space-between;gap:5px 10px;align-items:baseline;margin-bottom:9px}
.med-name strong{font-size:15px;color:#153e58}.med-name span{font-size:12px;color:#758b9b}
.med-card dl{display:grid;grid-template-columns:repeat(3,minmax(0,1fr));gap:9px;margin:0}
.med-card dl div{background:#edf5f8;border-radius:8px;padding:6px 8px}.med-card dt{font-size:10px;color:#6d8697;margin-bottom:2px}.med-card dd{font-size:13px;font-weight:700;color:#244b63;margin:0;overflow-wrap:anywhere}
.section-footnote{font-size:11px;line-height:1.65;color:#7b8b98;margin:10px 0 0}
.exam-list{display:flex;flex-direction:column;gap:7px}
.exam-row{display:flex;align-items:center;gap:11px;background:#f5faf8;border:1px solid #dbece5;border-radius:11px;padding:10px 12px}
.type-chip{flex:0 0 auto;background:#d9f0e8;color:#176a56;font-size:12px;font-weight:800;border-radius:7px;padding:4px 8px}
.exam-main{display:flex;flex-direction:column;gap:1px;flex:1;min-width:0}.exam-main strong{font-size:14px;color:#214c44;overflow-wrap:anywhere}.exam-main small{font-size:10px;color:#78958c}
.exam-time{font-size:11px;color:#577971;white-space:nowrap}
.released-list{display:flex;flex-direction:column;gap:11px}.released-report{border:1px solid #c7dcee;border-radius:14px;padding:13px 15px;background:#f8fcff}
.aftercare-foot{margin-top:17px;padding:0 6px;font-size:12px;line-height:1.65;color:var(--color-text-2,#708498)}
.state-box{display:flex;flex-direction:column;align-items:center;justify-content:center;gap:7px;text-align:center;padding:26px 22px;border-radius:15px;border:1px dashed #cfdee9;background:#f8fbfd;color:#526f84;min-height:220px}
.state-box.compact{min-height:120px;flex-direction:row;font-size:13px}.state-box p{font-size:12px;line-height:1.65;margin:0;max-width:370px;overflow-wrap:anywhere}
.state-box strong{font-size:15px;color:#294d65}.error-box{border-color:#e9b7b7;background:#fff7f7;color:#9d4646}.error-box strong{color:#842d2d}
.empty-mark{width:42px;height:42px;border-radius:12px;display:grid;place-items:center;background:#e8f3f7;color:#76a2b4;font-size:24px;margin-bottom:3px}
.detail-placeholder{min-height:555px;margin:0;border:0;border-radius:0;background:linear-gradient(135deg,#f7fbfd,#eff8f8)}
.pulse-dot{width:10px;height:10px;border-radius:50%;background:#209393;box-shadow:0 0 0 5px rgba(32,147,147,.13);animation:pulse 1.25s ease-in-out infinite}
@keyframes pulse{50%{opacity:.4;transform:scale(.82)}}
.outline-btn{border:1px solid #b3cfd9;background:#fff;color:#185b73;border-radius:9px;padding:7px 13px;font:inherit;font-size:12px;font-weight:700;cursor:pointer}
.outline-btn:hover{background:#eef9fa}
@media(max-width:850px){.aftercare-workspace{grid-template-columns:1fr}.visit-list{display:grid;grid-template-columns:repeat(auto-fit,minmax(260px,1fr))}.visit-list-pane{min-height:0}.visit-detail-pane,.detail-placeholder{min-height:360px}.aftercare-hero{padding:24px}.hero-copy h1{font-size:30px}}
 @media(max-width:580px){.aftercare-page{padding:13px 12px 24px}.aftercare-hero{align-items:flex-start;flex-direction:column;padding:22px}.read-only-stamp{padding:8px 12px}.aftercare-hero:after{top:-230px}.notice-icon{margin-top:2px}.visit-list-pane{padding:13px 9px}.detail-head{padding:19px 17px 16px;flex-wrap:wrap}.detail-head h2{font-size:24px}.info-block,.detail-section,.formal-summary{margin-left:16px;margin-right:16px}.info-block{padding:13px}.med-card dl{grid-template-columns:repeat(2,minmax(0,1fr))}.exam-row{align-items:flex-start;flex-wrap:wrap}.exam-time{flex-basis:100%;padding-left:45px}.detail-placeholder,.visit-detail-pane{min-height:300px}}
@media(prefers-reduced-motion:reduce){.pulse-dot{animation:none}.visit-card,.refresh-btn{transition:none}}
@media(max-width:580px){.released-report{padding:11px 10px}.released-row{flex-wrap:wrap}}
</style>
