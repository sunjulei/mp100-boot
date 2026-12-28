package org.jeecg.modules.airag.llm.config;

import dev.langchain4j.store.embedding.pgvector.PgVectorEmbeddingStore;
import org.jeecg.ai.prop.AiChatProperties;
import org.jeecg.config.AiChatConfig;
import org.jeecg.config.AiRagConfigBean;
import org.jeecg.config.platform.IPlatformConfigProvider;
import org.jeecg.config.platform.PlatformConfigChangedEvent;
import org.jeecg.modules.airag.llm.handler.EmbeddingHandler;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.aspectj.lang.ProceedingJoinPoint;
import org.springframework.test.util.ReflectionTestUtils;

import javax.sql.DataSource;
import java.lang.reflect.Proxy;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

class AiExternalConfigSyncTest {

    private final Map<String, Map<String, Object>> store = new LinkedHashMap<>();
    private AiChatConfig aiChatConfig;
    private AiRagConfigBean aiRagConfigBean;
    private EmbedStoreConfigBean embedStoreConfigBean;
    private AiChatProperties aiChatProperties;
    private AiExternalConfigSync sync;

    @BeforeEach
    void setUp() {
        EmbeddingHandler.clearEmbedStoreCache();
        aiChatConfig = new AiChatConfig();
        aiRagConfigBean = new AiRagConfigBean();
        embedStoreConfigBean = new EmbedStoreConfigBean();
        aiChatProperties = new AiChatProperties();
        sync = new AiExternalConfigSync();
        IPlatformConfigProvider provider = this::readStore;
        ReflectionTestUtils.setField(sync, "configProvider", provider);
        ReflectionTestUtils.setField(sync, "aiChatConfig", aiChatConfig);
        ReflectionTestUtils.setField(sync, "aiRagConfigBean", aiRagConfigBean);
        ReflectionTestUtils.setField(sync, "embedStoreConfigBean", embedStoreConfigBean);
        ReflectionTestUtils.setField(sync, "aiChatProperties", aiChatProperties);
    }

    @AfterEach
    void tearDown() {
        EmbeddingHandler.clearEmbedStoreCache();
    }

    @Test
    void chatVoiceVideoAndBraveApplyAndDisableWithoutStaleSecrets() {
        store.put("ai_default_chat", mapOf(
                "provider", "OPENAI", "apiHost", "https://api.deepseek.com/v1", "model", "deepseek-v4-pro",
                "secretKey", "chat-key-123", "timeout", 90));
        sync.refreshNow();
        assertEquals("chat-key-123", aiChatProperties.getApiKey());
        assertEquals("deepseek-v4-pro", aiChatProperties.getModel());
        assertEquals("deepseek-v4-pro", aiChatConfig.getModel());
        assertEquals(90, aiChatProperties.getTimeout());

        store.remove("ai_default_chat");
        sync.refreshNow();
        assertNull(aiChatProperties.getApiKey());

        store.put("ai_model_voice", mapOf(
                "provider", "ZHIPU", "apiHost", "https://open.bigmodel.cn/api/paas/v4", "model", "glm-tts",
                "secretKey", "voice-key", "timeout", 45, "voice", "xiaochen", "speed", 1.5, "volume", 2.0));
        sync.refreshNow();
        assertEquals("voice-key", aiChatConfig.getAiModelVoice().getApiKey());
        assertEquals("xiaochen", aiChatConfig.getAiModelVoice().getVoice());
        assertEquals(1.5, aiChatConfig.getAiModelVoice().getSpeed());

        aiChatConfig.getAiModelVideo().setFfmpegPath("D:/tools/ffmpeg.exe");
        store.put("ai_model_video", mapOf(
                "provider", "ZHIPU", "apiHost", "https://open.bigmodel.cn/api/paas/v4", "model", "cogvideox-3",
                "secretKey", "video-key", "timeout", 60));
        sync.refreshNow();
        assertEquals("video-key", aiChatConfig.getAiModelVideo().getApiKey());
        assertEquals("D:/tools/ffmpeg.exe", aiChatConfig.getAiModelVideo().getFfmpegPath());

        AiRagConfigBean.BraveSearchConfig originalRef = aiRagConfigBean.getBraveSearch();
        store.put("brave_search", mapOf(
                "endpoint", "https://api.search.brave.com/res/v1/web/search", "secretKey", "brave-key",
                "count", 8, "timeout", 20, "cacheExpireMinutes", 0));
        sync.onPlatformConfigChanged(new PlatformConfigChangedEvent(this, "brave_search"));
        assertSame(originalRef, aiRagConfigBean.getBraveSearch());
        assertEquals("brave-key", originalRef.getApiKey());
        assertEquals(Integer.valueOf(8), originalRef.getCount());
        assertEquals(Integer.valueOf(0), originalRef.getCacheExpireMinutes());

        store.remove("brave_search");
        sync.refreshNow();
        assertEquals("", originalRef.getApiKey());
    }

    @Test
    @SuppressWarnings("unchecked")
    void pgvectorChangeClosesOldPoolAndClearsCache() throws Exception {
        store.put("pgvector_store", mapOf(
                "host", "127.0.0.1", "port", 5432, "database", "vector_db", "user", "postgres",
                "password", "pg-pass-1", "table", "embeddings"));
        sync.refreshNow();
        assertEquals("pg-pass-1", embedStoreConfigBean.getPassword());

        AtomicBoolean closed = new AtomicBoolean(false);
        Object proxyDs = Proxy.newProxyInstance(getClass().getClassLoader(),
                new Class<?>[]{DataSource.class, AutoCloseable.class}, (proxy, method, args) -> {
                    if ("close".equals(method.getName())) {
                        closed.set(true);
                    }
                    return null;
                });
        PgVectorEmbeddingStore fakeStore = new PgVectorEmbeddingStore();
        ReflectionTestUtils.setField(fakeStore, "datasource", proxyDs);
        Map<Object, Object> cacheMap = (Map<Object, Object>) ReflectionTestUtils.getField(EmbeddingHandler.class, "EMBED_STORE_CACHE");
        assertNotNull(cacheMap);
        cacheMap.put("old-key", fakeStore);

        Map<String, Object> updated = mapOf(
                "host", "127.0.0.1", "port", 5432, "database", "vector_db", "user", "postgres",
                "password", "pg-pass-2", "table", "embeddings");
        store.put("pgvector_store", updated);
        sync.refreshNow();

        assertEquals("pg-pass-2", embedStoreConfigBean.getPassword());
        assertTrue(closed.get(), "旧向量库连接池应被关闭");
        assertTrue(cacheMap.isEmpty(), "向量库缓存应被清空");

        store.remove("pgvector_store");
        sync.refreshNow();
        assertEquals("", embedStoreConfigBean.getHost());
    }

    @Test
    void pointcutExpressionParsesAndMatchesTargets() throws Exception {
        org.springframework.aop.aspectj.AspectJExpressionPointcut pointcut = new org.springframework.aop.aspectj.AspectJExpressionPointcut();
        pointcut.setExpression("execution(* org.jeecg.ai.handler.LLMHandler.*(..))" +
                " || execution(* org.jeecg.modules.airag.llm.handler.AIChatHandler.*(..))" +
                " || execution(* org.jeecg.modules.airag.llm.handler.EmbeddingHandler.*(..))" +
                " || execution(* org.jeecg.modules.airag.voice.util.VoiceApiHelper.*(..))" +
                " || execution(* org.jeecg.modules.airag.voice.service.impl.VoiceServiceImpl.*(..))" +
                " || execution(* org.jeecg.modules.airag.video.service.impl.VideoGenerationServiceImpl.*(..))" +
                " || execution(* org.jeecg.modules.airag.app.service.impl.AiragChatServiceImpl.*(..))" +
                " || execution(* org.jeecg.modules.airag.flow.component..*.*(..))");
        java.lang.reflect.Method chatMethod = org.jeecg.modules.airag.llm.handler.AIChatHandler.class.getMethods()[0];
        assertTrue(pointcut.getMethodMatcher().matches(chatMethod, org.jeecg.modules.airag.llm.handler.AIChatHandler.class));
        java.lang.reflect.Method lengthMethod = String.class.getMethod("length");
        assertFalse(pointcut.getMethodMatcher().matches(lengthMethod, String.class));
    }

    @Test
    void aspectSyncsBeforeProceeding() throws Throwable {
        ProceedingJoinPoint pjp = Mockito.mock(ProceedingJoinPoint.class);
        when(pjp.proceed()).thenReturn("ok");
        AiRuntimeConfigSyncAspect aspect = new AiRuntimeConfigSyncAspect();
        ReflectionTestUtils.setField(aspect, "aiExternalConfigSync", sync);
        assertEquals("ok", aspect.syncBeforeCall(pjp));
        Mockito.verify(pjp, Mockito.times(1)).proceed();
    }

    private Map<String, Object> readStore(String thirdType) {
        Map<String, Object> value = store.get(thirdType);
        return value == null ? null : new LinkedHashMap<>(value);
    }

    private Map<String, Object> mapOf(Object... kv) {
        Map<String, Object> map = new LinkedHashMap<>();
        for (int i = 0; i < kv.length; i += 2) {
            map.put((String) kv[i], kv[i + 1]);
        }
        return map;
    }
}
