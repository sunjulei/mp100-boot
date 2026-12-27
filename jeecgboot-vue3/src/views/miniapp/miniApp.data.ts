import { BasicColumn, FormSchema } from '/@/components/Table';

const switchOptions = {
  options: ['1', '0'],
  labelOptions: ['开', '关'],
  checkedChildren: '开',
  unCheckedChildren: '关',
};

export const columns: BasicColumn[] = [
  {
    title: '编号',
    align: 'center',
    dataIndex: 'appCode',
    width: 100,
  },
  {
    title: '小程序名称',
    align: 'center',
    dataIndex: 'appName',
    width: 170,
  },
  {
    title: '微信 AppID',
    align: 'center',
    dataIndex: 'wechatAppid',
    width: 180,
  },
  {
    title: 'AppSecret',
    align: 'center',
    dataIndex: 'wechatSecret',
    width: 110,
  },
  {
    title: '总开关',
    align: 'center',
    dataIndex: 'status',
    width: 90,
  },
  {
    title: '微信登录',
    align: 'center',
    dataIndex: 'wxLoginEnabled',
    width: 100,
  },
  {
    title: '密码登录',
    align: 'center',
    dataIndex: 'pwdLoginEnabled',
    width: 100,
  },
  {
    title: 'Token有效期',
    align: 'center',
    dataIndex: 'tokenTtl',
    width: 120,
    customRender: ({ text }) => {
      if (!text) return '默认7天';
      const seconds = Number(text);
      if (seconds % 86400 === 0) return `${seconds / 86400}天`;
      if (seconds % 3600 === 0) return `${seconds / 3600}小时`;
      return `${seconds}秒`;
    },
  },
  {
    title: '排序号',
    align: 'center',
    dataIndex: 'sortNo',
    width: 80,
  },
  {
    title: '创建时间',
    align: 'center',
    dataIndex: 'createTime',
    width: 170,
  },
];

export const searchFormSchema: FormSchema[] = [
  {
    label: '小程序编号',
    field: 'appCode',
    component: 'JInput',
    colProps: { span: 6 },
  },
  {
    label: '小程序名称',
    field: 'appName',
    component: 'JInput',
    colProps: { span: 6 },
  },
  {
    label: '微信 AppID',
    field: 'wechatAppid',
    component: 'JInput',
    colProps: { span: 6 },
  },
  {
    label: '总开关状态',
    field: 'status',
    component: 'Select',
    componentProps: {
      placeholder: '全部',
      options: [
        { label: '启用', value: '1' },
        { label: '停用', value: '0' },
      ],
    },
    colProps: { span: 6 },
  },
];

export const tokenTtlPresets = [
  { label: '1 天', value: 86400 },
  { label: '7 天', value: 604800 },
  { label: '30 天', value: 2592000 },
];

// 保留 FormSchema 供表单契约参考：首位必须保留隐藏 id，开关值使用 '1'/'0'
export const formSchema: FormSchema[] = [
  {
    label: '',
    field: 'id',
    component: 'Input',
    show: false,
  },
  {
    label: '小程序编号',
    field: 'appCode',
    component: 'Input',
    componentProps: {
      disabled: true,
      placeholder: '保存后系统自动分配（如 app001），不可修改',
    },
  },
  {
    label: '小程序名称',
    field: 'appName',
    component: 'Input',
    required: true,
    componentProps: { placeholder: '请输入小程序名称，如：鲜花到家' },
  },
  {
    label: '微信 AppID',
    field: 'wechatAppid',
    component: 'Input',
    componentProps: { placeholder: 'wx 开头的小程序 AppID' },
  },
  {
    label: 'AppSecret',
    field: 'wechatSecret',
    component: 'InputPassword',
    componentProps: {
      placeholder: '请输入 AppSecret',
      autocomplete: 'new-password',
    },
  },
  {
    label: '微信原始ID',
    field: 'wechatOriginalId',
    component: 'Input',
    componentProps: { placeholder: 'gh_xxxxxxxxxxxx（选填）' },
  },
  {
    label: '小程序Logo',
    field: 'appLogo',
    component: 'JImageUpload',
    componentProps: {
      fileMax: 1,
    },
  },
  {
    label: '总开关',
    field: 'status',
    defaultValue: '1',
    component: 'JSwitch',
    componentProps: {
      options: ['1', '0'],
      labelOptions: ['启用', '停用'],
      checkedChildren: '启用',
      unCheckedChildren: '停用',
    },
  },
  {
    label: '微信登录开关',
    field: 'wxLoginEnabled',
    defaultValue: '1',
    component: 'JSwitch',
    componentProps: switchOptions,
  },
  {
    label: '密码登录开关',
    field: 'pwdLoginEnabled',
    defaultValue: '1',
    component: 'JSwitch',
    componentProps: switchOptions,
  },
  {
    label: 'Token有效期(秒)',
    field: 'tokenTtl',
    component: 'InputNumber',
    componentProps: {
      min: 60,
      step: 3600,
      placeholder: '默认 604800（7天）',
      style: 'width: 100%',
    },
  },
  {
    label: '排序号',
    field: 'sortNo',
    component: 'InputNumber',
    componentProps: {
      placeholder: '默认按编号顺序排列',
      style: 'width: 100%',
    },
  },
  {
    label: '备注',
    field: 'remark',
    component: 'InputTextArea',
    componentProps: { placeholder: '备注说明（选填）', rows: 2 },
  },
];
