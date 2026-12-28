package org.jeecg.modules.airag.llm.config;

import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.jeecg.ai.prop.AiChatProperties;
import org.jeecg.config.AiChatConfig;
import org.jeecg.config.AiRagConfigBean;
import org.jeecg.config.platform.IPlatformConfigProvider;
import org.jeecg.config.platform.PlatformConfigChangedEvent;
import org.jeecg.modules.airag.llm.handler.EmbeddingHandler;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.Objects;
import java.util.Set;

@Slf4j
@Component
public class AiExternalConfigSync implements ApplicationRunner {

    public static final String TYPE_DEFAULT_CHAT = "ai_default_chat";
    public static final String TYPE_DEFAULT_EMBED = "ai_default_embed";
    public static final String TYPE_DRAW = "ai_model_draw";
    public static final String TYPE_PIC_DRAW = "ai_model_pic_draw";
    public static final String TYPE_VOICE = "ai_model_voice";
    public static final String TYPE_VIDEO = "ai_model_video";
    public static final String TYPE_BRAVE = "brave_search";
    public static final String TYPE_PGVECTOR = "pgvector_store";

    private static final long SYNC_TTL_MS = 5_000L;
    private static final Set<String> AI_TYPES = Set.of(
            TYPE_DEFAULT_CHAT, TYPE_DEFAULT_EMBED, TYPE_DRAW, TYPE_PIC_DRAW,
            TYPE_VOICE, TYPE_VIDEO, TYPE_BRAVE, TYPE_PGVECTOR);

    @Autowired
    private IPlatformConfigProvider configProvider;
    @Autowired
    private AiChatConfig aiChatConfig;
    @Autowired
    private AiRagConfigBean aiRagConfigBean;
    @Autowired
    private EmbedStoreConfigBean embedStoreConfigBean;
    @Autowired(required = false)
    private AiChatProperties aiChatProperties;

    private final Object syncLock = new Object();
    private volatile long lastSyncAt;
    private volatile Integer lastPgFingerprint;
    private volatile Integer lastEmbedModelFingerprint;

    @Override
    public void run(ApplicationArguments args) {
        refreshNow();
    }

    @EventListener
    public void onPlatformConfigChanged(PlatformConfigChangedEvent event) {
        if (event != null && AI_TYPES.contains(event.getThirdType())) {
            refreshNow();
        }
    }

    public void syncIfNeeded() {
        long now = System.currentTimeMillis();
        if (now - lastSyncAt < SYNC_TTL_MS) {
            return;
        }
        synchronized (syncLock) {
            if (System.currentTimeMillis() - lastSyncAt < SYNC_TTL_MS) {
                return;
            }
            syncAll();
            lastSyncAt = System.currentTimeMillis();
        }
    }

    public void refreshNow() {
        synchronized (syncLock) {
            syncAll();
            lastSyncAt = System.currentTimeMillis();
        }
    }

    private void syncAll() {
        for (String type : AI_TYPES) {
            try {
                Map<String, Object> config = configProvider.getEnabledConfig(type);
                applyOne(type, config);
            } catch (Exception e) {
                log.warn("同步AI/向量库配置失败，thirdType={}：{}", type, e.getMessage());
            }
        }
    }

    private void applyOne(String type, Map<String, Object> config) {
        switch (type) {
            case TYPE_DEFAULT_CHAT -> applyDefaultChat(config);
            case TYPE_DEFAULT_EMBED -> {
                applyModel(aiChatConfig.getAiModelEmbed(), config, TYPE_DEFAULT_EMBED);
                clearEmbedStoresOnModelChange(config);
            }
            case TYPE_DRAW -> applyModel(aiChatConfig.getAiModelDraw(), config, TYPE_DRAW);
            case TYPE_PIC_DRAW -> applyModel(aiChatConfig.getAiModelPicDraw(), config, TYPE_PIC_DRAW);
            case TYPE_VOICE -> applyVoice(config);
            case TYPE_VIDEO -> applyModel(aiChatConfig.getAiModelVideo(), config, TYPE_VIDEO);
            case TYPE_BRAVE -> applyBrave(config);
            case TYPE_PGVECTOR -> applyPgvector(config);
            default -> {
            }
        }
    }

    private void applyDefaultChat(Map<String, Object> config) {
        if (aiChatProperties == null) {
            return;
        }
        if (config == null) {
            aiChatProperties.setApiKey(null);
            aiChatProperties.setApiHost(null);
            return;
        }
        String model = defaultStr(config.get("model"), "deepseek-v4-flash");
        aiChatProperties.setEnabled(true);
        aiChatProperties.setProvider(defaultStr(config.get("provider"), "OPENAI"));
        aiChatProperties.setModel(model);
        aiChatProperties.setApiHost(defaultStr(config.get("apiHost"), "https://api.deepseek.com/v1"));
        aiChatProperties.setApiKey(str(config.get("secretKey")));
        aiChatProperties.setTimeout(intVal(config.get("timeout"), 60));
        aiChatConfig.setModel(model);
    }

    private void applyModel(AiChatConfig.ModelConfig target, Map<String, Object> config, String type) {
        if (config == null) {
            target.setApiKey("");
            return;
        }
        target.setProvider(defaultStr(config.get("provider"), defaultProvider(type)));
        target.setModel(defaultStr(config.get("model"), defaultModel(type)));
        target.setApiHost(defaultStr(config.get("apiHost"), defaultHost(type)));
        target.setApiKey(str(config.get("secretKey")));
        target.setTimeout(intVal(config.get("timeout"), 60));
    }

    private void applyVoice(Map<String, Object> config) {
        AiChatConfig.VoiceModelConfig voice = aiChatConfig.getAiModelVoice();
        applyModel(voice, config, TYPE_VOICE);
        if (config == null) {
            return;
        }
        voice.setVoice(defaultStr(config.get("voice"), "tongtong"));
        voice.setSpeed(doubleVal(config.get("speed"), 1.0));
        voice.setVolume(doubleVal(config.get("volume"), 0.0));
    }

    private void applyBrave(Map<String, Object> config) {
        AiRagConfigBean.BraveSearchConfig brave = aiRagConfigBean.getBraveSearch();
        if (brave == null) {
            brave = new AiRagConfigBean.BraveSearchConfig();
            aiRagConfigBean.setBraveSearch(brave);
        }
        if (config == null) {
            brave.setApiKey("");
            return;
        }
        brave.setApiKey(str(config.get("secretKey")));
        brave.setEndpoint(defaultStr(config.get("endpoint"), "https://api.search.brave.com/res/v1/web/search"));
        brave.setCount(intVal(config.get("count"), 10));
        brave.setTimeout(intVal(config.get("timeout"), 15));
        brave.setCacheExpireMinutes(intVal(config.get("cacheExpireMinutes"), 60));
    }

    private void applyPgvector(Map<String, Object> config) {
        int fingerprint = config == null ? -1 : config.hashCode();
        boolean changed = !Objects.equals(lastPgFingerprint, fingerprint);
        if (config == null) {
            embedStoreConfigBean.setHost("");
            embedStoreConfigBean.setPassword(null);
        } else {
            embedStoreConfigBean.setHost(defaultStr(config.get("host"), "127.0.0.1"));
            embedStoreConfigBean.setPort(intVal(config.get("port"), 5432));
            embedStoreConfigBean.setDatabase(defaultStr(config.get("database"), "postgres"));
            embedStoreConfigBean.setUser(defaultStr(config.get("user"), "postgres"));
            embedStoreConfigBean.setPassword(str(config.get("password")));
            embedStoreConfigBean.setTable(defaultStr(config.get("table"), "embeddings"));
        }
        lastPgFingerprint = fingerprint;
        if (changed) {
            EmbeddingHandler.clearEmbedStoreCache();
        }
    }

    private void clearEmbedStoresOnModelChange(Map<String, Object> config) {
        int fingerprint = config == null ? -1 : config.hashCode();
        if (!Objects.equals(lastEmbedModelFingerprint, fingerprint)) {
            lastEmbedModelFingerprint = fingerprint;
            EmbeddingHandler.clearEmbedStoreCache();
        }
    }

    private String defaultProvider(String type) {
        if (TYPE_DEFAULT_CHAT.equals(type)) {
            return "OPENAI";
        }
        return TYPE_VOICE.equals(type) || TYPE_VIDEO.equals(type) ? "ZHIPU" : "QWEN";
    }

    private String defaultModel(String type) {
        return switch (type) {
            case TYPE_DEFAULT_CHAT -> "deepseek-v4-flash";
            case TYPE_DEFAULT_EMBED -> "text-embedding-v1";
            case TYPE_DRAW -> "wan2.2-t2i-flash";
            case TYPE_PIC_DRAW -> "wan2.5-i2i-preview";
            case TYPE_VOICE -> "glm-tts";
            case TYPE_VIDEO -> "cogvideox-3";
            default -> "";
        };
    }

    private String defaultHost(String type) {
        return switch (type) {
            case TYPE_DEFAULT_CHAT -> "https://api.deepseek.com/v1";
            case TYPE_DEFAULT_EMBED -> "https://dashscope.aliyuncs.com/api/v1/services/";
            case TYPE_DRAW, TYPE_PIC_DRAW -> "https://dashscope.aliyuncs.com/api/v1/";
            case TYPE_VOICE, TYPE_VIDEO -> "https://open.bigmodel.cn/api/paas/v4";
            default -> "";
        };
    }

    private String defaultStr(Object value, String defaultValue) {
        String text = str(value);
        return StringUtils.isBlank(text) ? defaultValue : text.trim();
    }

    private int intVal(Object value, int defaultValue) {
        if (value == null || value.toString().isBlank()) {
            return defaultValue;
        }
        if (value instanceof Number number) {
            return number.intValue();
        }
        return Integer.parseInt(value.toString().trim());
    }

    private double doubleVal(Object value, double defaultValue) {
        if (value == null || value.toString().isBlank()) {
            return defaultValue;
        }
        if (value instanceof Number number) {
            return number.doubleValue();
        }
        return Double.parseDouble(value.toString().trim());
    }

    private String str(Object value) {
        return value == null ? null : value.toString();
    }
}
