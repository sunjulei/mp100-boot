package org.jeecg.modules.airag.llm.config;

import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Pointcut;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

@Aspect
@Component
public class AiRuntimeConfigSyncAspect {

    @Autowired
    private AiExternalConfigSync aiExternalConfigSync;

    @Pointcut("execution(* org.jeecg.ai.handler.LLMHandler.*(..))" +
            " || execution(* org.jeecg.modules.airag.llm.handler.AIChatHandler.*(..))" +
            " || execution(* org.jeecg.modules.airag.llm.handler.EmbeddingHandler.*(..))" +
            " || execution(* org.jeecg.modules.airag.voice.util.VoiceApiHelper.*(..))" +
            " || execution(* org.jeecg.modules.airag.voice.service.impl.VoiceServiceImpl.*(..))" +
            " || execution(* org.jeecg.modules.airag.video.service.impl.VideoGenerationServiceImpl.*(..))" +
            " || execution(* org.jeecg.modules.airag.app.service.impl.AiragChatServiceImpl.*(..))" +
            " || execution(* org.jeecg.modules.airag.flow.component..*.*(..))")
    public void aiConfigConsumerMethods() {
    }

    @Around("aiConfigConsumerMethods()")
    public Object syncBeforeCall(ProceedingJoinPoint joinPoint) throws Throwable {
        aiExternalConfigSync.syncIfNeeded();
        return joinPoint.proceed();
    }
}
