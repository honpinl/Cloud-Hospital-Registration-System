package com.neusoft.his.ai.provider;

import com.neusoft.his.ai.model.AiGeneratedAnswer;
import com.neusoft.his.ai.model.AiPromptContext;

/**
 * 可选受控生成端口。只有配置 app.ai.llm-enabled=true 时才存在实现；
 * 没有工具调用、没有业务写接口，也不接触账号/患者业务数据。
 */
public interface AiAnswerProvider {

    AiGeneratedAnswer generate(AiPromptContext context);
}
