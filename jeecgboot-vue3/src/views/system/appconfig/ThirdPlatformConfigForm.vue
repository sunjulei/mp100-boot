<template>
  <div class="platform-config-panel">
    <a-card :bordered="false" :title="meta.title">
      <template #extra>
        <span class="status-label">{{ meta.switchLabel }}</span>
        <a-switch :checked="status === 1" checked-children="启用" un-checked-children="停用" @change="handleStatusChange" />
      </template>

      <a-alert type="info" show-icon :message="meta.tip" class="config-tip" />

      <a-spin :spinning="loading">
        <a-form :label-col="{ style: { width: '210px' } }" :wrapper-col="{ style: { flex: 1 } }" class="config-form">
          <template v-if="type === 'oss' || type === 'minio'">
            <a-form-item :label="type === 'oss' ? 'Endpoint' : '服务地址'" required>
              <a-input
                v-model:value="formData.endpoint"
                :placeholder="type === 'oss' ? '如 oss-cn-beijing.aliyuncs.com' : '如 http://127.0.0.1:9000'"
                allow-clear
              />
            </a-form-item>
            <a-form-item :label="type === 'oss' ? 'AccessKey ID' : 'AccessKey / 用户名'" required>
              <a-input v-model:value="formData.accessKey" placeholder="请输入 AccessKey" allow-clear />
            </a-form-item>
            <a-form-item :label="type === 'oss' ? 'AccessKey Secret' : 'SecretKey / 密码'" :required="!secretConfigured.secretKey">
              <a-input-password
                v-model:value="formData.secretKey"
                :placeholder="secretPlaceholder('secretKey', type === 'oss' ? '请输入 AccessKey Secret' : '请输入 SecretKey / 密码')"
                autocomplete="new-password"
              />
            </a-form-item>
            <a-form-item label="Bucket 名称" required>
              <a-input v-model:value="formData.bucketName" placeholder="请输入默认 Bucket 名称" allow-clear />
            </a-form-item>
            <a-form-item v-if="type === 'oss'" label="自定义域名">
              <a-input v-model:value="formData.staticDomain" placeholder="可选，CDN 或自定义访问域名，如 https://static.example.com" allow-clear />
            </a-form-item>
          </template>

          <template v-else-if="type === 'aliyun_sms'">
            <a-form-item label="AccessKey ID（可选）">
              <a-input v-model:value="formData.accessKeyId" placeholder="留空则复用阿里云 OSS 的 AccessKey" allow-clear />
            </a-form-item>
            <a-form-item label="AccessKey Secret（可选）">
              <a-input-password
                v-model:value="formData.accessKeySecret"
                :placeholder="secretPlaceholder('accessKeySecret', '留空复用 OSS；清空上方 AccessKey ID 后保存可清除独立密钥')"
                autocomplete="new-password"
              />
            </a-form-item>
            <a-form-item label="短信签名">
              <a-input v-model:value="formData.signature" placeholder="留空则使用默认签名（敲敲云），建议填写审核通过的签名" allow-clear />
            </a-form-item>
            <a-form-item label="地域 Region">
              <a-input v-model:value="formData.region" placeholder="cn-hangzhou" allow-clear />
            </a-form-item>
            <a-form-item label="接入点 Endpoint">
              <a-input v-model:value="formData.endpoint" placeholder="dysmsapi.aliyuncs.com" allow-clear />
            </a-form-item>
            <a-form-item v-for="item in templateItems" :key="item.key" :label="item.label">
              <a-input
                v-model:value="formData.templateCode[item.key]"
                :placeholder="`默认模板编码 ${item.defaultCode}，留空则使用默认值`"
                allow-clear
              />
            </a-form-item>
          </template>

          <template v-else-if="type === 'tencent_sms'">
            <a-form-item label="SecretId" required>
              <a-input v-model:value="formData.secretId" placeholder="腾讯云 API 密钥 SecretId" allow-clear />
            </a-form-item>
            <a-form-item label="SecretKey" :required="!secretConfigured.secretKey">
              <a-input-password
                v-model:value="formData.secretKey"
                :placeholder="secretPlaceholder('secretKey', '请输入腾讯云 API 密钥 SecretKey')"
                autocomplete="new-password"
              />
            </a-form-item>
            <a-form-item label="短信应用 SdkAppId" required>
              <a-input v-model:value="formData.sdkAppId" placeholder="腾讯云短信应用 SDK AppID" allow-clear />
            </a-form-item>
            <a-form-item label="地域 Region" required>
              <a-input v-model:value="formData.region" placeholder="如 ap-beijing" allow-clear />
            </a-form-item>
            <a-form-item label="接入点 Endpoint" required>
              <a-input v-model:value="formData.endpoint" placeholder="sms.tencentcloudapi.com" allow-clear />
            </a-form-item>
            <a-form-item label="短信签名" required>
              <a-input v-model:value="formData.signature" placeholder="腾讯云短信控制台审核通过的签名内容" allow-clear />
            </a-form-item>
            <a-form-item v-for="item in templateItems" :key="item.key" :label="item.label" required>
              <a-input v-model:value="formData.templateCode[item.key]" placeholder="腾讯云短信模板 ID（数字）" allow-clear />
            </a-form-item>
          </template>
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
  import { useMessage } from '/@/hooks/web/useMessage';

  const props = defineProps<{ type: string }>();
  const { createMessage } = useMessage();

  const templateItems = [
    { key: 'SMS_175435174', label: '登录/忘记密码模板', defaultCode: 'SMS_175435174' },
    { key: 'SMS_465391221', label: '修改密码模板', defaultCode: 'SMS_465391221' },
    { key: 'SMS_175430166', label: '注册模板', defaultCode: 'SMS_175430166' },
  ];

  const metas: Record<string, { title: string; tip: string; switchLabel: string }> = {
    oss: {
      title: '阿里云 OSS 配置',
      tip: '配置阿里云 OSS 的连接参数与访问凭证。启用后平台 OSS 上传将使用此配置，保存后立即生效，无需重启。',
      switchLabel: '启用 OSS 配置',
    },
    minio: {
      title: 'MinIO 对象存储配置',
      tip: '配置 MinIO 服务的连接参数与访问凭证。启用后平台 MinIO 上传将使用此配置，保存后立即生效，无需重启。',
      switchLabel: '启用 MinIO 配置',
    },
    aliyun_sms: {
      title: '阿里云短信配置',
      tip: 'AccessKey ID 与 Secret 同时留空表示复用 OSS 密钥；ID 保留而 Secret 留空表示保留已保存的独立密钥。模板编码与签名留空时使用代码默认项。右上角启用并保存后作为当前短信通道，自动停用腾讯短信。',
      switchLabel: '启用为当前短信通道',
    },
    tencent_sms: {
      title: '腾讯短信配置',
      tip: '请填写腾讯云短信审核通过的签名和模板 ID。右上角启用并保存后作为当前短信通道，自动停用阿里云短信；两个通道也可都停用。',
      switchLabel: '启用为当前短信通道',
    },
  };

  const meta = computed(() => metas[props.type] || metas.oss);
  const loading = ref(false);
  const saving = ref(false);
  const status = ref(1);
  const secretConfigured = ref<Record<string, boolean>>({});
  const formData = reactive<Record<string, any>>(createDefaultForm());

  function createDefaultForm(): Record<string, any> {
    const templateCode: Record<string, string> = {};
    templateItems.forEach((item) => (templateCode[item.key] = ''));
    if (props.type === 'oss') {
      return { endpoint: '', accessKey: '', secretKey: '', bucketName: '', staticDomain: '' };
    }
    if (props.type === 'minio') {
      return { endpoint: '', accessKey: '', secretKey: '', bucketName: '' };
    }
    if (props.type === 'aliyun_sms') {
      return {
        accessKeyId: '',
        accessKeySecret: '',
        signature: '',
        region: 'cn-hangzhou',
        endpoint: 'dysmsapi.aliyuncs.com',
        templateCode,
      };
    }
    return {
      secretId: '',
      secretKey: '',
      sdkAppId: '',
      region: 'ap-beijing',
      endpoint: 'sms.tencentcloudapi.com',
      signature: '',
      templateCode,
    };
  }

  function handleStatusChange(checked: boolean) {
    status.value = checked ? 1 : 0;
  }

  function secretPlaceholder(key: string, fallback: string) {
    return secretConfigured.value[key] ? '已配置密钥，留空则不修改' : fallback;
  }

  async function loadConfig() {
    loading.value = true;
    try {
      const result = await getThirdPlatformConfig({ thirdType: props.type });
      const defaults = createDefaultForm();
      const next: Record<string, any> = { ...defaults, ...(result?.config || {}) };
      next.templateCode = { ...(defaults.templateCode || {}), ...(result?.config?.templateCode || {}) };
      next.secretKey = '';
      next.accessKeySecret = '';
      Object.keys(formData).forEach((key) => delete formData[key]);
      Object.assign(formData, next);
      status.value = result?.status === 0 ? 0 : 1;
      secretConfigured.value = result?.secretConfigured || {};
    } catch (e) {
      // defHttp 统一提示后端错误信息
    } finally {
      loading.value = false;
    }
  }

  function validateForm(): string {
    const trim = (value: any) => (value == null ? '' : String(value).trim());
    if (props.type === 'oss' || props.type === 'minio') {
      if (!trim(formData.endpoint)) return props.type === 'oss' ? '请填写 Endpoint' : '请填写 MinIO 服务地址';
      if (!trim(formData.accessKey)) return '请填写 AccessKey';
      if (!trim(formData.bucketName)) return '请填写 Bucket 名称';
      if (!trim(formData.secretKey) && !secretConfigured.value.secretKey) return '首次配置必须填写密钥';
    }
    if (props.type === 'aliyun_sms') {
      const hasId = !!trim(formData.accessKeyId);
      const hasNewSecret = !!trim(formData.accessKeySecret);
      if (!hasId && hasNewSecret) return '填写 AccessKey Secret 时请同时填写 AccessKey ID';
      if (hasId && !hasNewSecret && !secretConfigured.value.accessKeySecret) {
        return '请填写 AccessKey Secret，或同时清空 AccessKey ID 以复用 OSS 密钥';
      }
    }
    if (props.type === 'tencent_sms') {
      if (!trim(formData.secretId) || !trim(formData.sdkAppId)) return '请填写腾讯短信 SecretId 和 SdkAppId';
      if (!trim(formData.secretKey) && !secretConfigured.value.secretKey) return '首次配置必须填写腾讯短信 SecretKey';
      if (!trim(formData.signature)) return '请填写腾讯短信签名';
      for (const item of templateItems) {
        if (!trim(formData.templateCode?.[item.key])) return `请填写${item.label} ID`;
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
        config: { ...formData, templateCode: { ...(formData.templateCode || {}) } },
      });
      createMessage.success('配置保存成功，已实时生效');
      await loadConfig();
    } catch (e) {
      // 保持当前编辑内容，便于修正后重试
    } finally {
      saving.value = false;
    }
  }

  onMounted(loadConfig);
</script>

<style lang="less" scoped>
  .platform-config-panel {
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
    padding-left: 210px;
    margin-top: 8px;
  }

  .reload-btn {
    margin-left: 12px;
  }
</style>
