<template>
  <div class="ai-config-panel">
    <a-alert
      type="info"
      show-icon
      message="这里集中管理 AI 模型的默认/兜底接口、语音与视频专用接口、Brave 联网搜索和向量库连接。多模型档案与知识库向量模型的选择仍在「AI模型配置」页面维护。"
      class="panel-tip"
    />
    <a-tabs v-model:activeKey="activeKey" type="card">
      <a-tab-pane v-for="item in aiTabs" :key="item.key" :tab="item.label">
        <SimplePlatformConfigForm v-if="activeKey === item.key" :type="item.type" />
      </a-tab-pane>
    </a-tabs>
  </div>
</template>

<script lang="ts" setup>
  import { ref } from 'vue';
  import SimplePlatformConfigForm from './SimplePlatformConfigForm.vue';

  const aiTabs = [
    { key: 'chat', label: '默认聊天模型', type: 'ai_default_chat' },
    { key: 'embed', label: '默认向量模型', type: 'ai_default_embed' },
    { key: 'draw', label: '文生图模型', type: 'ai_model_draw' },
    { key: 'pic_draw', label: '图生图模型', type: 'ai_model_pic_draw' },
    { key: 'voice', label: '语音模型', type: 'ai_model_voice' },
    { key: 'video', label: '视频模型', type: 'ai_model_video' },
    { key: 'brave', label: 'Brave 联网搜索', type: 'brave_search' },
    { key: 'pgvector', label: 'pgvector 向量库', type: 'pgvector_store' },
  ];

  const activeKey = ref(aiTabs[0].key);
</script>

<style lang="less" scoped>
  .ai-config-panel {
    padding: 16px 20px 8px;
  }

  .panel-tip {
    margin-bottom: 16px;
  }
</style>
