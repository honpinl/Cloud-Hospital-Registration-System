import http from '../http'

export type AiAnswerMode = 'KNOWLEDGE_BASE' | 'LLM_RAG'
export type AiRouteKey = 'SCHEDULE_SEARCH' | 'MY_REGISTRATIONS' | 'PREFERENCES' | 'NOTIFICATIONS'

export interface AskAiQuestionCommand {
  question: string
  language: 'zh-CN' | 'en-US'
}

export interface AiSuggestedActionVO {
  routeKey: AiRouteKey
  label: string
}

export interface AiAnswerVO {
  answerText: string
  language: string
  answerMode: AiAnswerMode
  citedKnowledgeKeys: string[]
  suggestedActions: AiSuggestedActionVO[]
  disclaimer: string
}

/**
 * 公开 AI 问答接口：POST /api/public/ai/qa。
 * 不发送账号/患者/业务上下文，不携带员工 token，不读取或保存任何本地存储。
 * 使用 X-Language 明确指定响应语言（优先于全局 Accept-Language，避免请求头被偏好拦截器覆盖）。
 */
export async function askAiQuestion(command: AskAiQuestionCommand): Promise<AiAnswerVO> {
  const res: any = await http.post('/public/ai/qa', command, {
    headers: { 'X-Language': command.language },
  })
  const vo = res?.list?.[0] as AiAnswerVO | undefined
  if (!vo) {
    const error = new Error('AI 暂时没有返回内容，请稍后重试') as Error & { status?: number }
    error.status = 0
    throw error
  }
  return vo
}
