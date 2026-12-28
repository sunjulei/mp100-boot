<template>
  <div class="third-login-panel">
    <a-tabs v-model:activeKey="activeKey" type="card">
      <a-tab-pane v-for="item in loginProviderTabs" :key="item.key" :tab="item.label">
        <SimplePlatformConfigForm v-if="activeKey === item.key" :type="item.type" />
      </a-tab-pane>
    </a-tabs>
  </div>
</template>

<script lang="ts" setup>
  import { ref } from 'vue';
  import SimplePlatformConfigForm from './SimplePlatformConfigForm.vue';
  import { loginProviderTabs } from './platformConfig.data';

  const activeKey = ref(loginProviderTabs[0].key);
</script>

<style lang="less" scoped>
  .third-login-panel {
    padding: 16px 20px 8px;
  }
</style>
