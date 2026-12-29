import { ref } from 'vue'
import { getPublicP1bRules } from '../api/p1b'

export interface P1bPolicy { initialScore: number; noShowDeduction: number; restrictThreshold: number; restrictionDays: number; recoveryBonus: number; duplicateScope: string; duplicateMode: string; note: string }
export const p1bPolicy = ref<P1bPolicy | null>(null)
export type P1bRuleKind = 'credit' | 'attendance' | 'duplicate' | 'replacement'

export async function loadP1bPolicy(force = false): Promise<P1bPolicy | null> {
  if (p1bPolicy.value && !force) return p1bPolicy.value
  try { const res: any = await getPublicP1bRules(); p1bPolicy.value = res.list?.[0] || null } catch { /* 规则获取失败时按钮显示明确占位说明，不编造数值 */ }
  return p1bPolicy.value
}

export function p1bRuleTitle(kind: P1bRuleKind): string {
  return { credit: '爽约与就医信誉规则', attendance: '到院取号与签到规则', duplicate: '同日重复挂号提示规则', replacement: '非患者原因替诊规则' }[kind]
}

/** 文案中的数值来自 /api/public/p1b/rules 当前后端政策，不是前端写死的另一套规则。 */
export function p1bRuleLines(kind: P1bRuleKind, p: P1bPolicy | null): string[] {
  const policy = p ? `当前教学默认：初始${p.initialScore}分，每次爽约−${p.noShowDeduction}分，低于${p.restrictThreshold}分限制公众线上预约，限制期${p.restrictionDays}天，完成一次就诊+${p.recoveryBonus}分（最多${p.initialScore}分）。` : '规则数值加载中；以登录后的信誉摘要及实际办理校验为准。'
  const caveat = '以上为P1-B教学候选默认口径，尚待业务负责人正式确认，不冒充医院正式制度或真实征信。'
  if (kind === 'credit') return [
    policy,
    '认定：预约就诊日结束后仍未同时完成“取号+签到”的预约；仅完成其中一项也不豁免。已按规则退号、已接诊/完成、非患者原因替诊告知均不记爽约，同一挂号单最多认定一次。',
    '限制：低于阈值只限制该实际就诊人的公众线上预约，仍可到窗口咨询/办理；恢复：完成一次真实就诊加少量信誉分，达到阈值后解除限制，或限制期到期解除。',
    '查询：本人登录后可在“我的账户”“我的挂号”查看每个实际就诊人的信誉分、爽约/恢复次数和变动流水；不向游客公开任何人的分数。',
    caveat,
  ]
  if (kind === 'attendance') return [
    '先完成到院确认或现场缴费，使挂号单进入“待诊”；取号、签到须在预约就诊当天办理，每项只记录一次。',
    '“取号”和“签到”是两个独立动作，分别记录时间、办理渠道（公众自助/窗口）和操作人；完成取号不会自动完成签到，两个按钮可分别点击。',
    '两项都完成，不认定爽约；只完成任意一项或两项都未完成，预约日结束后按爽约规则处理。已按规则退号的预约不计爽约。',
    '本页为流程规则说明，不代表真实医院签到系统或真实短信送达。',
  ]
  if (kind === 'duplicate') return [
    '检查对象是“实际就诊人”，不是公众账号：同一账号下王建国与王小雨各有预约互不误报；切换账号查看同一实际就诊人仍识别为同一人。',
    '当前教学范围：同一实际就诊人同一天的全部非已退号有效挂号（含待就诊、已接诊/完成等）。这是偏保守的同日提醒，没有细分正式口径的“相近时段”阈值。',
    '提示会列出已有挂号的单号、实际就诊人、科室、医生、日期/时段、状态，并提醒重复就诊/占用号源与爽约信誉后果。',
    '当前模式为“提示后由用户确认，仍可继续”。未确认时服务端拒绝提交；确认仅表示已知悉，不是医院认可重复挂号或承诺不扣信誉。',
    caveat,
  ]
  return [
    '仅适用非患者原因（如原预约医生临时停诊）。原挂号单保留，工作人员选择等级严格高于原医生的替诊医生排班，仍按原挂号价格收费，不记患者爽约、不扣信誉。',
    '公众在“替诊安排”查看原医生/等级、替诊医生/等级/科室/时间、原费用及原因：接受则真实改到替诊排班并占用1个号源、生成新排队号；拒绝则转人工跟进并由工作人员留痕，不等同爽约。',
    '告知与选择记录均留痕，消息为站内模拟短信，不接真实短信网关；目前默认任一非患者替诊告知存在即豁免爽约，医生等级为教学种子映射。',
    '正式范围（同专业/院区、原号源释放、拒绝后的改约/退费方案）仍待业务确认；本页是P1-B教学候选，不是正式院规。',
  ]
}
