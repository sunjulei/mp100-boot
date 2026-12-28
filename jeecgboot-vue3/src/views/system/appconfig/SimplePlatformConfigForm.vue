<template>
  <div class="simple-config-panel">
    <a-card :bordered="false" :title="meta.title">
      <template #extra>
        <span class="status-label">{{ meta.switchLabel }}</span>
        <a-switch :checked="status === 1" checked-children="启用" un-checked-children="停用" @change="handleStatusChange" />
      </template>

      <a-alert type="info" show-icon :message="meta.tip" class="config-tip" />

      <a-spin :spinning="loading">
        <a-form :label-col="{ style: { width: '220px' } }" :wrapper-col="{ style: { flex: 1 } }" class="config-form">
          <a-form-item v-for="field in meta.fields" :key="field.key" :label="field.label" :required="!!field.requiredOnEnable && status === 1">
            <a-input-password
              v-if="field.component === 'InputPassword'"
              v-model:value="formData[field.key]"
              :placeholder="passwordPlaceholder(field)"
              autocomplete="new-password"
            />
            <a-input-number
              v-else-if="field.component === 'InputNumber'"
              v-model:value="formData[field.key]"
              :placeholder="field.placeholder"
              style="width: 100%"
            />
            <a-switch v-else-if="field.component === 'Switch'" v-model:checked="formData[field.key]" />
            <a-input v-else v-model:value="formData[field.key]" :placeholder="field.placeholder" allow-clear />
          </a-form-item>
        </a-form>
      </a-spin>

      <div class="form-footer">
        <a-button v-auth="'system:third:config:edit'" type="primary" :loading="saving" preIcon="ant-design:save-outlined" @click="handleSave">
          保存配置
        </a-button>
        <a-button class="reload-btn" :disabled="saving" @click="loadConfig">重新加载</a-button>
      </div>
    </a-card>
  </div>
</template>

<script lang="ts" setup>
  import { computed, onMounted, reactive, ref } from 'vue';
  import { getThirdPlatformConfig, saveThirdPlatformConfig } from './ThirdApp.api';
  import { PlatformFieldSchema, simplePlatformFormMetas } from './platformConfig.data';
  import { useMessage } from '/@/hooks/web/useMessage';

  const props = defineProps<{ type: string }>();
  const { createMessage } = useMessage();

  const meta = computed(() => simplePlatformFormMetas[props.type] || simplePlatformFormMetas.baidu_api);
  const loading = ref(false);
  const saving = ref(false);
  const status = ref(0);
  const secretConfigured = ref<Record<string, boolean>>({});
  const formData = reactive<Record<string, any>>(createDefaultForm());

  function createDefaultForm(): Record<string, any> {
    const data: Record<string, any> = {};
    meta.value.fields.forEach((field) => {
      if (field.defaultValue !== undefined) {
        data[field.key] = field.defaultValue;
      } else if (field.component === 'Switch') {
        data[field.key] = false;
      } else if (field.component === 'InputNumber') {
        data[field.key] = null;
      } else {
        data[field.key] = '';
      }
    });
    return data;
  }

  function passwordPlaceholder(field: PlatformFieldSchema) {
    return secretConfigured.value[field.key] ? '已配置密钥，留空则不修改' : field.placeholder || '请输入密钥';
  }

  function handleStatusChange(checked: boolean) {
    status.value = checked ? 1 : 0;
  }

  async function loadConfig() {
    loading.value = true;
    try {
      const result = await getThirdPlatformConfig({ thirdType: props.type });
      const next: Record<string, any> = { ...createDefaultForm(), ...(result?.config || {}) };
      meta.value.fields.forEach((field) => {
        if (field.component === 'InputPassword') {
          next[field.key] = '';
        }
      });
      Object.keys(formData).forEach((key) => delete formData[key]);
      Object.assign(formData, next);
      status.value = result?.status === 1 ? 1 : 0;
      secretConfigured.value = result?.secretConfigured || {};
    } catch (e) {
      // defHttp 已统一提示错误
    } finally {
      loading.value = false;
    }
  }

  function validateForm(): string {
    for (const field of meta.value.fields) {
      if (!field.requiredOnEnable || status.value !== 1) continue;
      if (field.component === 'InputPassword') {
        const hasValue = String(formData[field.key] || '').trim() !== '' || !!secretConfigured.value[field.key];
        if (!hasValue) return `请填写${field.label}`;
      } else if (field.component !== 'Switch') {
        if (formData[field.key] == null || String(formData[field.key]).trim() === '') return `请填写${field.label}`;
      }
    }
    if (props.type === 'mail') {
      const port = formData.port;
      if (port != null && port !== '' && (Number(port) < 1 || Number(port) > 65535)) return 'SMTP 端口需在 1~65535 之间';
      if (status.value === 1 && formData.smtpAuth === false && !String(formData.from || formData.username || '').trim()) {
        return '请填写发件人地址 from';
      }
    }
    if (props.type.startsWith('login_')) {
      const redirectUri = String(formData.redirectUri || '').trim();
      if (redirectUri && !redirectUri.startsWith('http://') && !redirectUri.startsWith('https://')) {
        return '回调地址需以 http:// 或 https:// 开头，留空则自动拼接';
      }
    }
    return '';
  }

  async function handleSave() {
    const errorMessage = validateForm();
    if (errorMessage) {
      createMessage.warning(errorMessage);
      return;
    }
    saving.value = true;
    try {
      await saveThirdPlatformConfig({
        thirdType: props.type,
        status: status.value,
        config: { ...formData },
      });
      createMessage.success('配置保存成功，已实时生效');
      await loadConfig();
    } catch (e) {
      // 保留当前输入内容供修正
    } finally {
      saving.value = false;
    }
  }

  onMounted(loadConfig);
</script>

<style lang="less" scoped>
  .simple-config-panel {
    padding: 8px 12px 24px;
  }

  .status-label {
    margin-right: 10px;
    color: @text-color-secondary;
  }

  .config-tip {
    margin-bottom: 24px;
  }

  .config-form {
    max-width: 960px;
    padding-top: 8px;
  }

  .form-footer {
    padding-left: 220px;
    margin-top: 8px;
  }

  .reload-btn {
    margin-left: 12px;
  }
</style>
