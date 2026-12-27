<template>
  <BasicDrawer
    v-bind="$attrs"
    @register="registerDrawer"
    destroy-on-close
    :title="title"
    :width="960"
    placement="right"
    show-footer
    :footer-height="64"
  >
    <div class="miniapp-drawer-body">
      <a-form ref="formRef" :model="formState" :rules="formRules" :label-col="{ style: { width: '104px' } }" scroll-to-first-error>
        <!-- 隐藏 id：编辑提交契约必须携带 -->
        <a-form-item name="id" style="display: none">
          <a-input v-model:value="formState.id" />
        </a-form-item>

        <!-- 1. 基础信息 -->
        <section class="section-card">
          <header class="section-header">
            <div class="section-title-wrap">
              <span class="section-index">1</span>
              <span class="section-title">基础信息</span>
              <span class="section-subtitle">档案名称、编号与展示信息</span>
            </div>
            <a-tag v-if="isDetail && formState.appCode" color="blue">{{ formState.appCode }}</a-tag>
          </header>
          <div class="section-body">
            <a-row :gutter="24">
              <a-col :xs="24" :sm="12">
                <a-form-item label="小程序编号" name="appCode">
                  <template v-if="isDetail">
                    <span class="detail-value">{{ formState.appCode || '-' }}</span>
                  </template>
                  <template v-else>
                    <a-input v-model:value="formState.appCode" disabled placeholder="保存后系统自动分配（如 app001）" />
                    <div class="field-hint">由系统自动分配且不可修改，决定模块名、表前缀与接口前缀</div>
                  </template>
                </a-form-item>
              </a-col>
              <a-col :xs="24" :sm="12">
                <a-form-item label="小程序名称" name="appName">
                  <template v-if="isDetail">
                    <span class="detail-value">{{ formState.appName || '-' }}</span>
                  </template>
                  <a-input v-else v-model:value="formState.appName" allow-clear maxlength="50" placeholder="请输入小程序名称，如：鲜花到家" />
                </a-form-item>
              </a-col>
              <a-col :xs="24" :sm="12">
                <a-form-item label="微信原始ID" name="wechatOriginalId">
                  <template v-if="isDetail">
                    <span class="detail-value">{{ formState.wechatOriginalId || '-' }}</span>
                  </template>
                  <a-input v-else v-model:value="formState.wechatOriginalId" allow-clear maxlength="64" placeholder="gh_xxxxxxxxxxxx（选填）" />
                </a-form-item>
              </a-col>
              <a-col :xs="24" :sm="12">
                <a-form-item label="排序号" name="sortNo">
                  <template v-if="isDetail">
                    <span class="detail-value">{{ formState.sortNo ?? '默认' }}</span>
                  </template>
                  <a-input-number
                    v-else
                    v-model:value="formState.sortNo"
                    :min="0"
                    :precision="0"
                    placeholder="默认按编号顺序排列"
                    style="width: 100%"
                  />
                </a-form-item>
              </a-col>
              <a-col :xs="24" :sm="12">
                <a-form-item label="小程序 Logo" name="appLogo">
                  <template v-if="isDetail">
                    <div v-if="logoPreviewUrl" class="detail-logo-wrap">
                      <a-image :src="logoPreviewUrl" :width="72" :height="72" class="detail-logo" />
                    </div>
                    <span v-else class="detail-muted">未设置</span>
                  </template>
                  <div v-else class="logo-upload-box">
                    <JImageUpload v-model:value="formState.appLogo" :fileMax="1" biz-path="miniapp/logo" />
                    <div class="field-hint">建议正方形图片，仅支持 1 张</div>
                  </div>
                </a-form-item>
              </a-col>
              <a-col :xs="24" :sm="24">
                <a-form-item label="备注" name="remark" :label-col="{ style: { width: '104px' } }">
                  <template v-if="isDetail">
                    <span class="detail-value remark-text">{{ formState.remark || '无' }}</span>
                  </template>
                  <a-textarea v-else v-model:value="formState.remark" :rows="2" maxlength="500" show-count placeholder="备注说明（选填）" />
                </a-form-item>
              </a-col>
            </a-row>
          </div>
        </section>

        <!-- 2. 微信接口凭证 -->
        <section class="section-card">
          <header class="section-header">
            <div class="section-title-wrap">
              <span class="section-index">2</span>
              <span class="section-title">微信接口凭证</span>
              <span class="section-subtitle">用于 wx.login 换取 openid，密钥加密存储</span>
            </div>
            <div class="credential-actions">
              <a-tag :color="secretStatusColor">{{ secretStatusText }}</a-tag>
              <a-button v-if="!isDetail" type="primary" :loading="testing" @click="handleTestWechat">
                <template #icon><ApiOutlined /></template>
                测试微信配置
              </a-button>
            </div>
          </header>
          <div class="section-body">
            <a-row :gutter="24">
              <a-col :xs="24" :sm="12">
                <a-form-item label="微信 AppID" name="wechatAppid">
                  <template v-if="isDetail">
                    <span class="detail-value mono">{{ formState.wechatAppid || '-' }}</span>
                  </template>
                  <template v-else>
                    <a-input v-model:value="formState.wechatAppid" allow-clear placeholder="wx 开头的 18 位小程序 AppID" />
                    <div class="field-hint">在微信公众平台「开发管理 → 开发设置」中查看</div>
                  </template>
                </a-form-item>
              </a-col>
              <a-col :xs="24" :sm="12">
                <a-form-item
                  label="AppSecret"
                  name="wechatSecret"
                  :validate-status="secretCustomError ? 'error' : undefined"
                  :help="secretCustomError || undefined"
                >
                  <template v-if="isDetail">
                    <a-tag :color="hasSavedSecret ? 'green' : 'default'">{{ hasSavedSecret ? '已配置（加密存储）' : '未配置' }}</a-tag>
                  </template>
                  <template v-else>
                    <a-input-password
                      v-model:value="formState.wechatSecret"
                      allow-clear
                      autocomplete="new-password"
                      :placeholder="secretPlaceholder"
                    />
                    <div class="field-hint">{{ secretHint }}</div>
                  </template>
                </a-form-item>
              </a-col>
            </a-row>

            <!-- AppID 变更但 Secret 留空：明显警告 -->
            <a-alert
              v-if="!isDetail && needNewSecretWarning"
              type="warning"
              show-icon
              class="section-alert"
              message="AppID 已变更，需补填新的 AppSecret"
              description="修改 AppID 后不能沿用库中的旧密钥（旧 Secret 与新 AppID 不匹配）。请填写新 AppID 对应的 AppSecret 后再测试或保存。"
            />

            <!-- 持久化测试结果块 -->
            <template v-if="!isDetail">
              <a-alert
                v-if="testResult && testResult.stale"
                type="warning"
                show-icon
                closable
                class="section-alert"
                message="微信凭证已修改，上次测试结果已失效"
                :description="`上次测试（${testResult.time}）：${testResult.message}。请重新点击「测试微信配置」获取最新结果。`"
                @close="testResult = null"
              />
              <a-alert
                v-else-if="testResult && testResult.ok"
                type="success"
                show-icon
                closable
                class="section-alert"
                message="微信配置校验通过"
                :description="`${testResult.message}（测试对象：${testResult.appid}，${testResult.time}）`"
                @close="testResult = null"
              />
              <a-alert v-else-if="testResult && !testResult.ok" type="error" show-icon closable class="section-alert" @close="testResult = null">
                <template #message>微信配置校验未通过</template>
                <template #description>
                  <div class="test-error-desc">
                    <div class="test-error-reason">{{ testResult.message }}</div>
                    <div class="test-checklist-title">建议排查：</div>
                    <ul class="test-checklist">
                      <li>AppID 是否为当前小程序的 AppID（wx 开头，注意不要串号或多填位数）；</li>
                      <li>AppSecret 是否刚在微信公众平台重置过，或误填成了其他小程序的 Secret；</li>
                      <li>输入内容前后是否带空格、换行等不可见字符。</li>
                    </ul>
                  </div>
                </template>
              </a-alert>

              <div class="test-tip-bar">
                <InfoCircleOutlined class="test-tip-icon" />
                <span v-if="isUpdate && hasSavedSecret && !formState.wechatSecret">
                  当前未输入新 Secret：测试时将使用库中已保存的密钥。测试接口只校验连通性，不会修改线上配置。
                </span>
                <span v-else>提示：点击「测试微信配置」会用当前 AppID 与 Secret 请求微信接口验证，不会写入或修改线上配置。</span>
              </div>
            </template>
          </div>
        </section>

        <!-- 3. 登录与运行策略 -->
        <section class="section-card">
          <header class="section-header">
            <div class="section-title-wrap">
              <span class="section-index">3</span>
              <span class="section-title">登录与运行策略</span>
              <span class="section-subtitle">开关保存后实时生效，无需重启服务</span>
            </div>
          </header>
          <div class="section-body">
            <a-row :gutter="16">
              <a-col :xs="24" :md="8">
                <div class="switch-card master-switch" :class="{ active: formState.status === '1', 'is-off': formState.status === '0' }">
                  <div class="switch-card-head">
                    <span class="switch-card-title">小程序总开关</span>
                    <a-switch
                      v-if="!isDetail"
                      :checked="formState.status === '1'"
                      checked-children="开"
                      un-checked-children="关"
                      @change="(checked) => handleSwitchChange('status', checked)"
                    />
                    <a-tag v-else :color="formState.status === '1' ? 'green' : 'red'">{{ formState.status === '1' ? '已启用' : '已停用' }}</a-tag>
                  </div>
                  <div class="switch-status-text" :class="formState.status === '1' ? 'text-success' : 'text-danger'">
                    {{ formState.status === '1' ? 'C 端服务正常开放' : 'C 端服务已全部拦截' }}
                  </div>
                  <div class="switch-desc">关闭后所有 C 端接口立即停止服务（含登录、查询等全部请求），仅后台管理可用。</div>
                </div>
              </a-col>
              <a-col :xs="24" :md="8">
                <div class="switch-card" :class="{ active: formState.wxLoginEnabled === '1', 'is-muted': formState.status === '0' }">
                  <div class="switch-card-head">
                    <span class="switch-card-title">微信登录</span>
                    <a-switch
                      v-if="!isDetail"
                      :checked="formState.wxLoginEnabled === '1'"
                      checked-children="开"
                      un-checked-children="关"
                      @change="(checked) => handleSwitchChange('wxLoginEnabled', checked)"
                    />
                    <a-tag v-else :color="formState.wxLoginEnabled === '1' ? 'green' : 'default'">
                      {{ formState.wxLoginEnabled === '1' ? '已开启' : '已关闭' }}
                    </a-tag>
                  </div>
                  <div class="switch-status-text">wx.login 静默登录</div>
                  <div class="switch-desc">允许用户使用微信一键静默登录，自动创建会员档案，不依赖手机号组件资质。</div>
                </div>
              </a-col>
              <a-col :xs="24" :md="8">
                <div class="switch-card" :class="{ active: formState.pwdLoginEnabled === '1', 'is-muted': formState.status === '0' }">
                  <div class="switch-card-head">
                    <span class="switch-card-title">密码登录</span>
                    <a-switch
                      v-if="!isDetail"
                      :checked="formState.pwdLoginEnabled === '1'"
                      checked-children="开"
                      un-checked-children="关"
                      @change="(checked) => handleSwitchChange('pwdLoginEnabled', checked)"
                    />
                    <a-tag v-else :color="formState.pwdLoginEnabled === '1' ? 'green' : 'default'">
                      {{ formState.pwdLoginEnabled === '1' ? '已开启' : '已关闭' }}
                    </a-tag>
                  </div>
                  <div class="switch-status-text">账号密码登录 / 注册</div>
                  <div class="switch-desc">允许 C 端用户使用用户名与密码登录、注册账号，可与微信登录同时开启。</div>
                </div>
              </a-col>
            </a-row>

            <a-alert
              v-if="formState.status === '0'"
              type="error"
              show-icon
              banner
              class="strategy-alert"
              message="总开关当前为停用状态：上方所有 C 端接口均会被拦截，登录开关即使开启也暂不生效。"
            />
            <a-alert
              v-else-if="formState.wxLoginEnabled !== '1' && formState.pwdLoginEnabled !== '1'"
              type="warning"
              show-icon
              banner
              class="strategy-alert"
              message="微信登录与密码登录均已关闭：C 端用户将无法登录该小程序。"
            />

            <div class="ttl-block">
              <a-form-item label="Token 有效期" name="tokenTtl" class="ttl-form-item">
                <template v-if="isDetail">
                  <span class="detail-value">{{ tokenTtlDisplay }}</span>
                </template>
                <template v-else>
                  <div class="ttl-row">
                    <a-input-number v-model:value="formState.tokenTtl" :min="60" :precision="0" placeholder="默认 604800（7天）" style="width: 230px">
                      <template #addonAfter>秒</template>
                    </a-input-number>
                    <div class="ttl-presets">
                      <span
                        v-for="preset in tokenTtlPresets"
                        :key="preset.value"
                        class="preset-chip"
                        :class="{ selected: formState.tokenTtl === preset.value }"
                        @click="formState.tokenTtl = preset.value"
                      >
                        {{ preset.label }}
                      </span>
                      <a-button v-if="formState.tokenTtl != null" type="link" size="small" @click="formState.tokenTtl = undefined">恢复默认</a-button>
                    </div>
                  </div>
                  <div class="field-hint"
                    >C 端登录 Token 有效期，留空默认 7 天；{{
                      formState.tokenTtl ? `当前约 ${formatDuration(formState.tokenTtl)}` : '当前使用系统默认（7 天）'
                    }}</div
                  >
                </template>
              </a-form-item>
            </div>
          </div>
        </section>
      </a-form>
    </div>

    <template #footer>
      <div class="drawer-footer-bar">
        <div class="footer-hint">
          <template v-if="!isDetail">
            <span v-if="isUpdate && hasSavedSecret">AppSecret 留空即保留原密钥</span>
            <span v-else-if="!isUpdate">保存后系统自动分配小程序编号</span>
          </template>
        </div>
        <div class="footer-btns">
          <a-button @click="handleCancel">{{ isDetail ? '关闭' : '取消' }}</a-button>
          <a-button v-if="!isDetail" type="primary" :loading="submitting" @click="handleSubmit">保存</a-button>
        </div>
      </div>
    </template>
  </BasicDrawer>
</template>

<script lang="ts" setup>
  import { ref, reactive, computed, nextTick, watch } from 'vue';
  import { ApiOutlined, InfoCircleOutlined } from '@ant-design/icons-vue';
  import { BasicDrawer, useDrawerInner } from '/@/components/Drawer';
  import { useMessage } from '/@/hooks/web/useMessage';
  import { getFileAccessHttpUrl } from '/@/utils/common/compUtils';
  import JImageUpload from '/@/components/Form/src/jeecg/components/JImageUpload.vue';
  import { tokenTtlPresets } from '../miniApp.data';
  import { saveOrUpdate, testWechatConfig } from '../miniApp.api';

  interface TestResult {
    ok: boolean;
    message: string;
    time: string;
    appid: string;
    stale: boolean;
  }

  const emit = defineEmits(['register', 'success']);
  const { createMessage } = useMessage();

  const formRef = ref();
  const isUpdate = ref(true);
  const isDetail = ref(false);
  const testing = ref(false);
  const submitting = ref(false);
  const originalAppid = ref('');
  const hasSavedSecret = ref(false);
  const secretCustomError = ref('');
  const testResult = ref<TestResult | null>(null);

  function getDefaultForm() {
    return {
      id: undefined as string | undefined,
      appCode: '',
      appName: '',
      wechatOriginalId: '',
      appLogo: undefined as string | undefined,
      sortNo: undefined as number | undefined,
      remark: '',
      wechatAppid: '',
      wechatSecret: '',
      status: '1',
      wxLoginEnabled: '1',
      pwdLoginEnabled: '1',
      tokenTtl: undefined as number | undefined,
    };
  }

  const formState = reactive(getDefaultForm());

  const formRules = {
    appName: [
      { required: true, message: '请输入小程序名称', trigger: ['blur', 'change'] },
      {
        validator: (_rule: any, value: string) => {
          if (value && !value.trim()) {
            return Promise.reject('小程序名称不能只包含空格');
          }
          return Promise.resolve();
        },
        trigger: 'blur',
      },
    ],
    wechatAppid: [
      {
        validator: (_rule: any, value: string) => {
          const val = value || '';
          if (val && /\s/.test(val)) {
            return Promise.reject('AppID 中不能包含空格，请检查粘贴内容');
          }
          return Promise.resolve();
        },
        trigger: 'blur',
      },
    ],
    wechatSecret: [
      {
        validator: (_rule: any, value: string) => {
          if (value && value !== value.trim()) {
            return Promise.reject('AppSecret 前后包含空格，请清除空格后再试');
          }
          return Promise.resolve();
        },
        trigger: 'blur',
      },
    ],
  };

  const title = computed(() => {
    if (!isUpdate.value) return '新增小程序档案';
    return isDetail.value ? '小程序档案详情' : '编辑小程序档案';
  });

  const logoPreviewUrl = computed(() => (formState.appLogo ? getFileAccessHttpUrl(formState.appLogo) : ''));

  const appidChanged = computed(() => {
    if (!isUpdate.value) return false;
    return (formState.wechatAppid || '').trim() !== (originalAppid.value || '').trim();
  });

  const needNewSecretWarning = computed(() => {
    return appidChanged.value && !(formState.wechatSecret || '').trim();
  });

  const secretStatusColor = computed(() => {
    if (!isDetail.value && formState.wechatSecret) return 'blue';
    return hasSavedSecret.value ? 'green' : 'default';
  });

  const secretStatusText = computed(() => {
    if (isDetail.value) return hasSavedSecret.value ? '已配置密钥' : '未配置密钥';
    if (formState.wechatSecret) return '本次填写新密钥';
    return hasSavedSecret.value ? '已配置密钥（留空不改）' : '未配置密钥';
  });

  const secretPlaceholder = computed(() => {
    if (isUpdate.value) {
      return hasSavedSecret.value ? '已配置密钥，留空表示不修改；输入新值则替换' : '请输入小程序 AppSecret（未配置密钥）';
    }
    return '请输入小程序 AppSecret（加密存储）';
  });

  const secretHint = computed(() => {
    if (isUpdate.value) {
      return hasSavedSecret.value ? '留空保留库中原密钥，输入新值才会覆盖；不会回显假密码。' : '当前档案尚未保存密钥，填写后将加密入库。';
    }
    return '入库前自动 AES 加密，查询接口永不返回明文。';
  });

  const tokenTtlDisplay = computed(() => {
    if (formState.tokenTtl == null || formState.tokenTtl === '') return '默认（7天 / 604800 秒）';
    return `${formatDuration(Number(formState.tokenTtl))}（${formState.tokenTtl} 秒）`;
  });

  function formatDuration(seconds: number) {
    if (!seconds || seconds <= 0) return '默认 7 天';
    if (seconds % 86400 === 0) return `${seconds / 86400} 天`;
    if (seconds % 3600 === 0) return `${(seconds / 3600).toFixed(1).replace(/\.0$/, '')} 小时`;
    return `${seconds} 秒`;
  }

  function formatNow() {
    const d = new Date();
    const pad = (n: number) => String(n).padStart(2, '0');
    return `${pad(d.getHours())}:${pad(d.getMinutes())}:${pad(d.getSeconds())}`;
  }

  function normalizeSwitch(value: any, fallback = '1') {
    if (value === '0' || value === 0 || value === false) return '0';
    if (value === '1' || value === 1 || value === true) return '1';
    return fallback;
  }

  function handleSwitchChange(field: 'status' | 'wxLoginEnabled' | 'pwdLoginEnabled', checked: string | number | boolean) {
    formState[field] = checked === true || checked === '1' || checked === 1 ? '1' : '0';
  }

  // 凭证修改后把旧测试结果标记为过期，避免误导
  watch(
    () => [formState.wechatAppid, formState.wechatSecret],
    () => {
      secretCustomError.value = '';
      if (testResult.value && !testResult.value.stale) {
        testResult.value = { ...testResult.value, stale: true };
      }
    }
  );

  const [registerDrawer, { setDrawerProps, closeDrawer }] = useDrawerInner(async (data) => {
    const showFooter = data?.showFooter !== false;
    isUpdate.value = !!data?.isUpdate;
    isDetail.value = !showFooter;
    testing.value = false;
    submitting.value = false;
    secretCustomError.value = '';
    testResult.value = null;
    setDrawerProps({ showFooter: true, footerHeight: 64, confirmLoading: false, showOkBtn: false, showCancelBtn: false });

    Object.assign(formState, getDefaultForm());
    const record = data?.record || {};
    originalAppid.value = record.wechatAppid || '';
    hasSavedSecret.value = !!record.wechatSecret;

    if (record && Object.keys(record).length) {
      Object.assign(formState, {
        id: record.id,
        appCode: record.appCode || '',
        appName: record.appName || '',
        wechatOriginalId: record.wechatOriginalId || '',
        appLogo: record.appLogo || undefined,
        sortNo: record.sortNo ?? undefined,
        remark: record.remark || '',
        wechatAppid: record.wechatAppid || '',
        wechatSecret: '', // 编辑与详情均不回显 ****** 假密码
        status: normalizeSwitch(record.status, '1'),
        wxLoginEnabled: normalizeSwitch(record.wxLoginEnabled, '1'),
        pwdLoginEnabled: normalizeSwitch(record.pwdLoginEnabled, '1'),
        tokenTtl: record.tokenTtl ?? undefined,
      });
    }

    await nextTick();
    formRef.value?.clearValidate();
  });

  function handleCancel() {
    closeDrawer();
  }

  function scrollToError(name: string) {
    formRef.value?.scrollToField(name, { behavior: 'smooth', block: 'center' });
  }

  async function handleSubmit() {
    if (submitting.value || isDetail.value) return;

    try {
      await formRef.value?.validate();
    } catch (err: any) {
      const firstField = err?.errorFields?.[0]?.name;
      if (firstField) {
        scrollToError(Array.isArray(firstField) ? firstField[0] : firstField);
      }
      return;
    }

    if (needNewSecretWarning.value) {
      secretCustomError.value = 'AppID 已修改，请补填新的 AppSecret 后再保存';
      createMessage.warning('AppID 已修改，旧 Secret 不能配新 AppID 使用，请补填新的 AppSecret');
      scrollToError('wechatSecret');
      return;
    }

    if (isUpdate.value && !formState.id) {
      createMessage.error('缺少档案 ID，无法提交编辑，请关闭后重试');
      return;
    }

    submitting.value = true;
    try {
      const params: Recordable = {
        appName: (formState.appName || '').trim(),
        appLogo: formState.appLogo || '',
        wechatOriginalId: (formState.wechatOriginalId || '').trim(),
        wechatAppid: (formState.wechatAppid || '').trim(),
        wechatSecret: formState.wechatSecret || '',
        sortNo: formState.sortNo != null ? Math.trunc(Number(formState.sortNo)) : null,
        status: normalizeSwitch(formState.status),
        wxLoginEnabled: normalizeSwitch(formState.wxLoginEnabled),
        pwdLoginEnabled: normalizeSwitch(formState.pwdLoginEnabled),
        tokenTtl: formState.tokenTtl != null ? Math.trunc(Number(formState.tokenTtl)) : null,
        remark: formState.remark || '',
      };
      if (isUpdate.value) {
        params.id = formState.id;
      }

      const res = await saveOrUpdate(params, isUpdate.value);
      if (!res || res.success === false) {
        createMessage.error(res?.message || '保存失败');
        return;
      }
      // 新增成功时后端 message 含分配编号（如「新增成功，分配编号：app001」），直接完整展示
      createMessage.success({ content: res.message || (isUpdate.value ? '编辑成功' : '新增成功'), duration: 4 });
      closeDrawer();
      emit('success');
    } catch (err: any) {
      createMessage.error(err?.response?.data?.message || err?.message || '保存请求异常，请稍后重试');
    } finally {
      submitting.value = false;
    }
  }

  async function handleTestWechat() {
    if (testing.value) return;
    const appid = (formState.wechatAppid || '').trim();
    if (!appid) {
      createMessage.warning('请先填写微信 AppID');
      scrollToError('wechatAppid');
      return;
    }
    if (needNewSecretWarning.value) {
      createMessage.warning('AppID 已修改，请同时输入新的 AppSecret 再测试');
      scrollToError('wechatSecret');
      return;
    }

    testing.value = true;
    testResult.value = null;
    try {
      const res = await testWechatConfig({
        id: formState.id || undefined,
        wechatAppid: appid,
        wechatSecret: formState.wechatSecret || '',
      });
      testResult.value = {
        ok: !!(res && res.success === true),
        message: res?.message || (res?.success ? 'AppID 与 AppSecret 校验通过' : '测试失败，后端未返回具体原因'),
        time: formatNow(),
        appid,
        stale: false,
      };
    } catch (err: any) {
      testResult.value = {
        ok: false,
        message: err?.response?.data?.message || err?.message || '调用测试接口异常，请检查网络或后端服务状态',
        time: formatNow(),
        appid,
        stale: false,
      };
    } finally {
      testing.value = false;
    }
  }
</script>

<style lang="less" scoped>
  .miniapp-drawer-body {
    padding: 4px 2px 12px;
  }

  .section-card {
    margin-bottom: 16px;
    overflow: hidden;
    background: #fff;
    border: 1px solid #e8ecf1;
    border-radius: 10px;
  }

  .section-header {
    display: flex;
    align-items: center;
    justify-content: space-between;
    min-height: 50px;
    padding: 10px 20px;
    background: #fafbfc;
    border-bottom: 1px solid #f0f2f5;
  }

  .section-title-wrap {
    display: flex;
    align-items: center;
    flex-wrap: wrap;
    gap: 8px;
  }

  .section-index {
    display: inline-flex;
    align-items: center;
    justify-content: center;
    width: 22px;
    height: 22px;
    font-size: 12px;
    font-weight: 600;
    color: #1677ff;
    background: #e8f2ff;
    border-radius: 50%;
  }

  .section-title {
    font-size: 15px;
    font-weight: 600;
    color: #1f2329;
  }

  .section-subtitle {
    margin-left: 4px;
    font-size: 12px;
    color: #8c8c8c;
  }

  .section-body {
    padding: 20px 20px 6px;
  }

  .credential-actions {
    display: flex;
    align-items: center;
    gap: 12px;
  }

  .field-hint {
    margin-top: 6px;
    font-size: 12px;
    line-height: 1.5;
    color: #8c8c8c;
  }

  .detail-value {
    font-size: 14px;
    color: #1f2329;
    word-break: break-all;
  }

  .detail-muted {
    color: #999;
  }

  .mono {
    font-family: Consolas, Monaco, monospace;
  }

  .remark-text {
    white-space: pre-wrap;
  }

  .detail-logo-wrap {
    padding: 4px 0;
  }

  :deep(.detail-logo) {
    object-fit: cover;
    border: 1px solid #f0f0f0;
    border-radius: 8px;
  }

  .logo-upload-box {
    padding-top: 2px;

    :deep(.ant-upload-select-picture-card) {
      width: 80px;
      height: 80px;
    }
  }

  .section-alert {
    margin-bottom: 14px;
    border-radius: 8px;
  }

  .test-error-desc {
    line-height: 1.6;

    .test-error-reason {
      margin-bottom: 6px;
      font-weight: 500;
      color: #cf1322;
    }

    .test-checklist-title {
      font-weight: 500;
      color: #595959;
    }

    .test-checklist {
      padding-left: 18px;
      margin: 4px 0 0;
      color: #595959;

      li {
        margin: 2px 0;
      }
    }
  }

  .test-tip-bar {
    display: flex;
    align-items: flex-start;
    gap: 6px;
    margin-bottom: 14px;
    font-size: 12px;
    line-height: 1.6;
    color: #8c8c8c;

    .test-tip-icon {
      margin-top: 4px;
      color: #1677ff;
    }
  }

  .switch-card {
    height: calc(100% - 14px);
    padding: 14px 16px;
    margin-bottom: 14px;
    background: #fff;
    border: 1px solid #e8ecf1;
    border-radius: 8px;
    transition: all 0.2s ease;

    &.active {
      background: #f8fbff;
      border-color: #b7d8ff;
    }

    &.master-switch.is-off {
      background: #fff7f6;
      border-color: #ffccc7;
    }

    &.is-muted {
      background: #fafafa;
      border-style: dashed;
    }
  }

  .switch-card-head {
    display: flex;
    align-items: center;
    justify-content: space-between;
    margin-bottom: 8px;
  }

  .switch-card-title {
    font-size: 14px;
    font-weight: 600;
    color: #1f2329;
  }

  .switch-status-text {
    margin-bottom: 6px;
    font-size: 12px;
    font-weight: 500;
    color: #595959;
  }

  .text-success {
    color: #389e0d;
  }

  .text-danger {
    color: #cf1322;
  }

  .switch-desc {
    font-size: 12px;
    line-height: 1.55;
    color: #8c8c8c;
  }

  .strategy-alert {
    margin-bottom: 14px;
    border-radius: 6px;
  }

  .ttl-block {
    padding: 12px 16px 0;
    background: #fafbfc;
    border: 1px solid #f0f2f5;
    border-radius: 8px;
  }

  .ttl-form-item {
    margin-bottom: 14px;

    :deep(.ant-form-item-label) {
      align-self: flex-start;
      padding-top: 4px;
    }
  }

  .ttl-row {
    display: flex;
    align-items: center;
    flex-wrap: wrap;
    gap: 12px;
  }

  .ttl-presets {
    display: flex;
    align-items: center;
    flex-wrap: wrap;
    gap: 6px;
  }

  .preset-chip {
    padding: 3px 10px;
    font-size: 12px;
    line-height: 1.4;
    color: #595959;
    cursor: pointer;
    background: #fff;
    border: 1px solid #e5e8eb;
    border-radius: 14px;
    transition: all 0.2s;

    &:hover {
      color: #1677ff;
      border-color: #91caff;
    }

    &.selected {
      color: #1677ff;
      background: #e8f2ff;
      border-color: #91caff;
    }
  }

  .drawer-footer-bar {
    display: flex;
    align-items: center;
    justify-content: space-between;
    width: 100%;
    height: 64px;
    line-height: normal;
  }

  .footer-hint {
    font-size: 12px;
    color: #8c8c8c;
  }

  .footer-btns {
    display: flex;
    gap: 8px;
  }

  :deep(.ant-form-item) {
    margin-bottom: 16px;
  }
</style>
