export type TechOrderType = 'CHECK' | 'LAB' | 'TREATMENT'

export interface TechResultFieldDef {
  key: string
  /** 与后端结果模板标签严格一致 */
  label: string
  placeholder: string
  optional?: boolean
}

/**
 * 三类医技结果字段模板，必须与后端 CheckOrderHandler/LabOrderHandler/TreatmentOrderHandler 保持一致。
 * 结果文本为纯文本模板：`字段名：内容`，每行一个字段；前端合成时把多行输入压成单行。
 */
export const RESULT_FIELDS: Record<TechOrderType, TechResultFieldDef[]> = {
  CHECK: [
    { key: 'findings', label: '检查所见', placeholder: '例如：双肺纹理清晰，未见明显实质性病变（演示）' },
    { key: 'impression', label: '检查结论', placeholder: '例如：胸部CT平扫未见明显异常（演示）' },
  ],
  LAB: [
    { key: 'labResult', label: '检验结果', placeholder: '例如：白细胞 6.8×10⁹/L，中性粒细胞 62%（演示）' },
    { key: 'remark', label: '检验备注', placeholder: '选填，例如：其余指标在演示参考范围内（演示）', optional: true },
  ],
  TREATMENT: [
    { key: 'procedure', label: '处置措施', placeholder: '例如：予雾化吸入处置 15 分钟（演示）' },
    { key: 'outcome', label: '处置后情况', placeholder: '例如：患者诉症状缓解，无不适（演示）' },
  ],
}

export type TechResultFields = Record<string, string>

export function emptyResultFields(type: TechOrderType): TechResultFields {
  const fields: TechResultFields = {}
  for (const def of RESULT_FIELDS[type]) {
    fields[def.key] = ''
  }
  return fields
}

/** 将服务端草稿/正式结果模板解析为可编辑字段；未识别行忽略，未知类型返回空字段。 */
export function parseResultContent(type: TechOrderType, content?: string | null): TechResultFields {
  const fields = emptyResultFields(type)
  if (!content) {
    return fields
  }
  const labelToKey = new Map<string, string>()
  for (const def of RESULT_FIELDS[type]) {
    labelToKey.set(def.label, def.key)
  }
  for (const rawLine of content.split(/\r?\n/)) {
    const line = rawLine.trim()
    if (!line) {
      continue
    }
    let index = line.indexOf('：')
    if (index < 0) {
      index = line.indexOf(':')
    }
    if (index <= 0) {
      continue
    }
    const label = line.slice(0, index).trim()
    const value = line.slice(index + 1).trim()
    const key = labelToKey.get(label)
    if (key) {
      fields[key] = value
    }
  }
  return fields
}

/** 按后端模板合成纯文本：`label：value`；空值行省略，多行内容折叠为单行。 */
export function composeResultContent(type: TechOrderType, fields: TechResultFields): string {
  const lines: string[] = []
  for (const def of RESULT_FIELDS[type]) {
    const value = (fields[def.key] ?? '').replace(/\s*\n+\s*/g, ' ').trim()
    if (value) {
      lines.push(`${def.label}：${value}`)
    }
  }
  return lines.join('\n')
}
