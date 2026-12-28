export interface PlatformFieldSchema {
  key: string;
  label: string;
  component: 'Input' | 'InputPassword' | 'InputNumber' | 'Switch';
  placeholder?: string;
  defaultValue?: any;
  requiredOnEnable?: boolean;
}

export interface PlatformFormMeta {
  title: string;
  tip: string;
  switchLabel: string;
  fields: PlatformFieldSchema[];
}

function buildLoginMeta(title: string, tip: string, clientIdLabel: string, clientSecretLabel: string, requireAgentId = false): PlatformFormMeta {
  const fields: PlatformFieldSchema[] = [
    { key: 'clientId', label: clientIdLabel, component: 'Input', requiredOnEnable: true, placeholder: '请输入应用 Client ID / AppID' },
    { key: 'clientSecret', label: clientSecretLabel, component: 'InputPassword', requiredOnEnable: true, placeholder: '请输入应用 Client Secret' },
  ];
  if (requireAgentId) {
    fields.push({ key: 'agentId', label: 'AgentId', component: 'Input', requiredOnEnable: true, placeholder: '企业微信应用 AgentId' });
  }
  fields.push(
    {
      key: 'redirectUri',
      label: '回调地址 redirectUri',
      component: 'Input',
      placeholder: '可选，留空自动按当前后端访问地址拼接回调地址',
    },
    { key: 'ignoreCheckState', label: '忽略 state 校验', component: 'Switch', defaultValue: false, placeholder: '' }
  );
  return {
    title,
    tip: tip + '（出于安全建议保持 state 校验开启）',
    switchLabel: '启用该登录方式',
    fields,
  };
}

export const simplePlatformFormMetas: Record<string, PlatformFormMeta> = {
  baidu_api: {
    title: '百度开放 API 配置',
    tip: '配置百度开放平台的应用凭证，保存后供百度 OCR、语音等能力统一使用。',
    switchLabel: '启用配置',
    fields: [
      { key: 'appId', label: 'App ID', component: 'Input', requiredOnEnable: true, placeholder: '百度开放平台应用 AppID' },
      { key: 'apiKey', label: 'API Key', component: 'Input', requiredOnEnable: true, placeholder: '百度开放平台 API Key' },
      { key: 'secretKey', label: 'Secret Key', component: 'InputPassword', requiredOnEnable: true, placeholder: '百度开放平台 Secret Key' },
    ],
  },
  gaode_map: {
    title: '高德地图 API 配置',
    tip: '用于积木 BI / 大屏地图组件的全局高德配置，保存后立即同步到大屏页面渲染配置。组件设计中单独设置的 key / securityJsCode 优先于全局值；请在高德控制台配置域名白名单。',
    switchLabel: '启用全局高德配置',
    fields: [
      { key: 'apiKey', label: 'Web端 JS Key', component: 'Input', requiredOnEnable: true, placeholder: '高德开放平台 Web端(JS API) Key' },
      {
        key: 'secretKey',
        label: '安全密钥 securityJsCode',
        component: 'InputPassword',
        requiredOnEnable: true,
        placeholder: '高德安全密钥 securityJsCode',
      },
    ],
  },
  mail: {
    title: '邮件服务配置',
    tip: '发件客户端、发件人地址和定时发送开关均动态读取当前配置，保存后立即生效。开启「定时任务发送邮件」后邮件先写入消息表，由定时任务 SendMsgJob 发送（需在定时任务管理中启用）。',
    switchLabel: '启用邮件服务',
    fields: [
      { key: 'host', label: 'SMTP 服务器 host', component: 'Input', requiredOnEnable: true, placeholder: '如 smtp.163.com、smtp.qq.com' },
      { key: 'port', label: 'SMTP 端口 port', component: 'InputNumber', defaultValue: 465, placeholder: '可选，SSL 默认 465' },
      { key: 'username', label: '邮箱账号 username', component: 'Input', requiredOnEnable: true, placeholder: '邮箱地址或账号' },
      { key: 'password', label: '密码/授权码 password', component: 'InputPassword', requiredOnEnable: true, placeholder: 'SMTP 密码或邮箱授权码' },
      { key: 'from', label: '发件人地址 from', component: 'Input', placeholder: '可选，留空使用上方邮箱账号' },
      { key: 'protocol', label: '协议 protocol', component: 'Input', defaultValue: 'smtp', placeholder: '默认 smtp' },
      { key: 'defaultEncoding', label: '默认编码', component: 'Input', defaultValue: 'UTF-8', placeholder: 'UTF-8' },
      { key: 'smtpAuth', label: 'SMTP 身份认证', component: 'Switch', defaultValue: true },
      { key: 'sslEnable', label: '启用 SSL', component: 'Switch', defaultValue: true },
      { key: 'smtpTimeout', label: '超时时间（毫秒）', component: 'Input', defaultValue: '10000', requiredOnEnable: true, placeholder: '如 10000' },
      { key: 'timeJobSend', label: '定时任务发送邮件', component: 'Switch', defaultValue: false },
      { key: 'debug', label: '邮件调试日志', component: 'Switch', defaultValue: false },
    ],
  },
  login_github: buildLoginMeta(
    'GitHub 第三方登录',
    '用于登录页 GitHub 授权登录。回调地址留空时使用 <后端地址>/sys/thirdLogin/github/callback，请与 GitHub OAuth App 的 Authorization callback URL 保持一致',
    'Client ID',
    'Client Secret'
  ),
  login_dingtalk: buildLoginMeta(
    '钉钉扫码登录',
    '用于登录页钉钉扫码登录，独立于「钉钉集成」的消息/同步应用凭证。回调路径为 /sys/thirdLogin/dingtalk/callback，请在钉钉应用后台配置一致',
    'AppKey / ClientId',
    'AppSecret / ClientSecret'
  ),
  login_wechat_open: buildLoginMeta(
    '微信开放平台登录',
    '用于微信开放平台网站应用扫码登录。回调路径为 /sys/thirdLogin/wechat_open/callback，请在开放平台授权回调域配置中放行',
    '微信 AppID',
    '微信 AppSecret'
  ),
  login_wechat_enterprise: buildLoginMeta(
    '企业微信扫码登录',
    '用于企业微信扫码登录，独立于 H5 免登使用的「企业微信集成」配置；需填写 CorpID、Secret 和 AgentId。回调路径为 /sys/thirdLogin/wechat_enterprise/callback',
    '企业 ID CorpID',
    '应用 Secret',
    true
  ),
  login_feishu: buildLoginMeta(
    '飞书扫码登录',
    '用于飞书扫码登录（新版 OAuth2 接口），独立于「飞书集成」的推送/同步凭证。回调路径为 /sys/thirdLogin/feishu/callback，请在飞书开放平台配置重定向 URL',
    'App ID',
    'App Secret'
  ),
  ai_default_chat: {
    title: '默认聊天模型接口',
    tip: '作为未指定模型时的默认聊天接口凭证（OpenAI 兼容协议，provider 保持 OPENAI 即可对接 DeepSeek 等兼容接口）。优先使用「AI模型配置」页模型的业务不受兜底配置影响，保存后立即生效。',
    switchLabel: '启用默认聊天接口',
    fields: [
      {
        key: 'provider',
        label: '协议类型 provider',
        component: 'Input',
        defaultValue: 'OPENAI',
        requiredOnEnable: true,
        placeholder: 'OpenAI 兼容协议填 OPENAI',
      },
      {
        key: 'apiHost',
        label: '接口地址 apiHost',
        component: 'Input',
        defaultValue: 'https://api.deepseek.com/v1',
        requiredOnEnable: true,
        placeholder: '如 https://api.deepseek.com/v1',
      },
      {
        key: 'model',
        label: '模型名称 model',
        component: 'Input',
        defaultValue: 'deepseek-v4-flash',
        requiredOnEnable: true,
        placeholder: '如 deepseek-v4-flash、deepseek-v4-pro',
      },
      { key: 'secretKey', label: 'API Key', component: 'InputPassword', requiredOnEnable: true, placeholder: '请输入模型接口 API Key' },
      { key: 'timeout', label: '超时时间（秒）', component: 'InputNumber', defaultValue: 60, requiredOnEnable: true, placeholder: '60' },
    ],
  },
  ai_default_embed: {
    title: '默认向量模型接口',
    tip: '向量模型负责把文本转成向量（Embedding）。当知识库未指定向量模型，或所选向量模型未激活时，回退使用这里的接口；「AI模型配置」页已激活的向量模型优先。',
    switchLabel: '启用默认向量模型接口',
    fields: [
      {
        key: 'provider',
        label: '提供商 provider',
        component: 'Input',
        defaultValue: 'QWEN',
        requiredOnEnable: true,
        placeholder: '如 QWEN、OPENAI、ZHIPU',
      },
      {
        key: 'apiHost',
        label: '接口地址 apiHost',
        component: 'Input',
        defaultValue: 'https://dashscope.aliyuncs.com/api/v1/services/',
        requiredOnEnable: true,
      },
      {
        key: 'model',
        label: '模型名称 model',
        component: 'Input',
        defaultValue: 'text-embedding-v1',
        requiredOnEnable: true,
        placeholder: '如 text-embedding-v1',
      },
      { key: 'secretKey', label: 'API Key', component: 'InputPassword', requiredOnEnable: true, placeholder: '请输入向量模型接口 API Key' },
      { key: 'timeout', label: '超时时间（秒）', component: 'InputNumber', defaultValue: 60, requiredOnEnable: true, placeholder: '60' },
    ],
  },
  ai_model_draw: {
    title: '文生图模型接口',
    tip: '绘画功能未指定已激活图像模型时使用的文生图接口参数。「AI模型配置」页中已激活的 IMAGE 类型模型可替代这里的默认参数。',
    switchLabel: '启用文生图接口',
    fields: [
      {
        key: 'provider',
        label: '提供商 provider',
        component: 'Input',
        defaultValue: 'QWEN',
        requiredOnEnable: true,
        placeholder: 'OPENAI / ZHIPU / QWEN',
      },
      { key: 'model', label: '模型名称 model', component: 'Input', defaultValue: 'wan2.2-t2i-flash', requiredOnEnable: true },
      {
        key: 'apiHost',
        label: '接口地址 apiHost',
        component: 'Input',
        defaultValue: 'https://dashscope.aliyuncs.com/api/v1/',
        requiredOnEnable: true,
      },
      { key: 'secretKey', label: 'API Key', component: 'InputPassword', requiredOnEnable: true },
      { key: 'timeout', label: '超时时间（秒）', component: 'InputNumber', defaultValue: 60, requiredOnEnable: true },
    ],
  },
  ai_model_pic_draw: {
    title: '图生图模型接口',
    tip: '图生图/图片编辑功能未指定已激活图像模型时使用的接口参数，建议按所选模型要求填写模型名称（如 wan2.5-i2i-preview）。',
    switchLabel: '启用图生图接口',
    fields: [
      { key: 'provider', label: '提供商 provider', component: 'Input', defaultValue: 'QWEN', requiredOnEnable: true, placeholder: '如 QWEN' },
      { key: 'model', label: '模型名称 model', component: 'Input', defaultValue: 'wan2.5-i2i-preview', requiredOnEnable: true },
      {
        key: 'apiHost',
        label: '接口地址 apiHost',
        component: 'Input',
        defaultValue: 'https://dashscope.aliyuncs.com/api/v1/',
        requiredOnEnable: true,
      },
      { key: 'secretKey', label: 'API Key', component: 'InputPassword', requiredOnEnable: true },
      { key: 'timeout', label: '超时时间（秒）', component: 'InputNumber', defaultValue: 60, requiredOnEnable: true },
    ],
  },
  ai_model_voice: {
    title: '语音模型接口（TTS）',
    tip: 'AI语音功能调用的语音合成接口与默认音色参数，保存后立即生效。',
    switchLabel: '启用语音接口',
    fields: [
      { key: 'provider', label: '提供商 provider', component: 'Input', defaultValue: 'ZHIPU', requiredOnEnable: true, placeholder: '如 ZHIPU' },
      { key: 'model', label: '模型名称 model', component: 'Input', defaultValue: 'glm-tts', requiredOnEnable: true },
      { key: 'apiHost', label: '接口地址 apiHost', component: 'Input', defaultValue: 'https://open.bigmodel.cn/api/paas/v4', requiredOnEnable: true },
      { key: 'secretKey', label: 'API Key', component: 'InputPassword', requiredOnEnable: true },
      { key: 'timeout', label: '超时时间（秒）', component: 'InputNumber', defaultValue: 60, requiredOnEnable: true },
      { key: 'voice', label: '默认音色 voice', component: 'Input', defaultValue: 'tongtong', requiredOnEnable: true, placeholder: '如 tongtong' },
      { key: 'speed', label: '默认倍速 speed', component: 'Input', defaultValue: 1.0, requiredOnEnable: true, placeholder: '0.25~4.0，默认 1.0' },
      { key: 'volume', label: '音量增益 volume(dB)', component: 'Input', defaultValue: 0.0, requiredOnEnable: true, placeholder: '如 0.0' },
    ],
  },
  ai_model_video: {
    title: '视频模型接口',
    tip: 'AI视频生成使用的模型接口凭证与模型参数，保存后立即生效；本地视频处理工具路径由服务端环境管理。',
    switchLabel: '启用视频模型接口',
    fields: [
      {
        key: 'provider',
        label: '提供商 provider',
        component: 'Input',
        defaultValue: 'ZHIPU',
        requiredOnEnable: true,
        placeholder: '如 ZHIPU、MINIMAX',
      },
      { key: 'model', label: '模型名称 model', component: 'Input', defaultValue: 'cogvideox-3', requiredOnEnable: true },
      { key: 'apiHost', label: '接口地址 apiHost', component: 'Input', defaultValue: 'https://open.bigmodel.cn/api/paas/v4', requiredOnEnable: true },
      { key: 'secretKey', label: 'API Key', component: 'InputPassword', requiredOnEnable: true },
      { key: 'timeout', label: '超时时间（秒）', component: 'InputNumber', defaultValue: 60, requiredOnEnable: true },
    ],
  },
  brave_search: {
    title: 'Brave Search 联网搜索',
    tip: 'AI 聊天开启联网搜索，或 AI 流程调用 Brave 检索工具时使用此接口配置。未启用该配置时不会挂载 Brave 搜索工具。',
    switchLabel: '启用联网搜索',
    fields: [
      {
        key: 'endpoint',
        label: '接口地址 endpoint',
        component: 'Input',
        defaultValue: 'https://api.search.brave.com/res/v1/web/search',
        requiredOnEnable: true,
      },
      { key: 'secretKey', label: 'API Key', component: 'InputPassword', requiredOnEnable: true, placeholder: 'Brave Search API Key' },
      { key: 'count', label: '返回结果条数（1~20）', component: 'InputNumber', defaultValue: 10, requiredOnEnable: true },
      { key: 'timeout', label: '超时时间（秒）', component: 'InputNumber', defaultValue: 15, requiredOnEnable: true },
      {
        key: 'cacheExpireMinutes',
        label: '结果缓存分钟数（0 关闭）',
        component: 'InputNumber',
        defaultValue: 60,
        placeholder: '默认 60 分钟，0 为关闭缓存',
      },
    ],
  },
  pgvector_store: {
    title: 'pgvector 向量库连接',
    tip: '知识库向量数据的存储位置（PostgreSQL + pgvector 扩展）。修改连接地址、账号、密码或表名后会关闭旧连接并重建向量存储；首次使用某维度模型时会自动建表。',
    switchLabel: '启用向量库连接',
    fields: [
      { key: 'host', label: '主机地址 host', component: 'Input', defaultValue: '127.0.0.1', requiredOnEnable: true, placeholder: '如 127.0.0.1' },
      { key: 'port', label: '端口 port', component: 'InputNumber', defaultValue: 5432, requiredOnEnable: true, placeholder: '5432' },
      { key: 'database', label: '数据库名 database', component: 'Input', defaultValue: 'postgres', requiredOnEnable: true },
      { key: 'user', label: '用户名 user', component: 'Input', defaultValue: 'postgres', requiredOnEnable: true },
      { key: 'password', label: '密码 password', component: 'InputPassword', requiredOnEnable: true },
      {
        key: 'table',
        label: '向量表名 table',
        component: 'Input',
        defaultValue: 'embeddings',
        requiredOnEnable: true,
        placeholder: '默认 embeddings',
      },
    ],
  },
};

export const loginProviderTabs = [
  { key: 'github', label: 'GitHub', type: 'login_github' },
  { key: 'dingtalk', label: '钉钉扫码登录', type: 'login_dingtalk' },
  { key: 'wechat_open', label: '微信开放平台', type: 'login_wechat_open' },
  { key: 'wechat_enterprise', label: '企业微信扫码登录', type: 'login_wechat_enterprise' },
  { key: 'feishu', label: '飞书扫码登录', type: 'login_feishu' },
];
