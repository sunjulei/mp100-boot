<template>
  <div>
    <BasicTable @register="registerTable">
      <template #tableTitle>
        <a-button type="primary" v-auth="'miniApp:manage:add'" @click="handleAdd" preIcon="ant-design:plus-outlined"> 新增小程序</a-button>
      </template>
      <template #bodyCell="{ column, record }">
        <template v-if="column.dataIndex === 'wechatSecret'">
          <a-tag v-if="record.wechatSecret" color="green">已配置</a-tag>
          <span v-else style="color: #999">未配置</span>
        </template>
        <template v-if="['status', 'wxLoginEnabled', 'pwdLoginEnabled'].includes(column.dataIndex as string)">
          <a-switch
            :checked="record[column.dataIndex] === '1'"
            checked-children="开"
            un-checked-children="关"
            :loading="!!switchLoadingMap[record.id + '_' + column.dataIndex]"
            @change="(checked) => handleSwitchChange(record, String(column.dataIndex), checked)"
          />
        </template>
      </template>
      <template #action="{ record }">
        <TableAction :actions="getTableAction(record)" :dropDownActions="getDropDownAction(record)" />
      </template>
    </BasicTable>
    <MiniAppDrawer @register="registerDrawer" @success="handleSuccess" />
  </div>
</template>

<script lang="ts" name="miniapp-manage" setup>
  import { reactive } from 'vue';
  import { BasicTable, TableAction } from '/@/components/Table';
  import { useDrawer } from '/@/components/Drawer';
  import { useListPage } from '/@/hooks/system/useListPage';
  import { useMessage } from '/@/hooks/web/useMessage';
  import MiniAppDrawer from './components/MiniAppDrawer.vue';
  import { columns, searchFormSchema } from './miniApp.data';
  import { list, deleteOne, changeSwitch, testWechatConfig } from './miniApp.api';

  const { createMessage } = useMessage();
  const switchLoadingMap = reactive<Record<string, boolean>>({});
  const [registerDrawer, { openDrawer }] = useDrawer();

  const { tableContext } = useListPage({
    tableProps: {
      title: '小程序档案',
      api: list,
      columns,
      canResize: true,
      formConfig: {
        schemas: searchFormSchema,
        autoSubmitOnEnter: true,
        showAdvancedButton: false,
      },
      actionColumn: {
        width: 150,
        fixed: 'right',
      },
    },
  });

  const [registerTable, { reload }] = tableContext;

  function handleAdd() {
    openDrawer(true, {
      isUpdate: false,
      showFooter: true,
    });
  }

  function handleEdit(record: Recordable) {
    openDrawer(true, {
      record,
      isUpdate: true,
      showFooter: true,
    });
  }

  function handleDetail(record: Recordable) {
    openDrawer(true, {
      record,
      isUpdate: true,
      showFooter: false,
    });
  }

  async function handleDelete(record: Recordable) {
    try {
      const res = await deleteOne({ id: record.id });
      if (res && res.success === false) {
        createMessage.error(res.message || '删除失败');
        return;
      }
      createMessage.success(res?.message || '删除成功');
      handleSuccess();
    } catch (e) {
      // 全局拦截器已提示
    }
  }

  async function handleSwitchChange(record: Recordable, field: string, checked: string | number | boolean) {
    const key = record.id + '_' + field;
    const value = checked === true || checked === '1' || checked === 1 ? '1' : '0';
    switchLoadingMap[key] = true;
    try {
      const res = await changeSwitch({ id: record.id, [field]: value });
      if (res && res.success === false) {
        createMessage.error(res.message || '开关修改失败');
      } else {
        createMessage.success('开关已实时生效');
      }
    } catch (e) {
      // 全局拦截器已提示
    } finally {
      switchLoadingMap[key] = false;
      reload();
    }
  }

  async function handleTestWechat(record: Recordable) {
    const hide = createMessage.loading('正在测试微信配置...', 0);
    try {
      const res = await testWechatConfig({ id: record.id });
      hide();
      if (res && res.success) {
        createMessage.success(res.message || '微信配置校验通过');
      } else {
        createMessage.error(res?.message || '测试失败');
      }
    } catch (e: any) {
      hide();
      createMessage.error(e?.message || '调用测试接口异常');
    }
  }

  function handleSuccess() {
    reload();
  }

  function getTableAction(record: Recordable) {
    return [
      {
        label: '编辑',
        onClick: handleEdit.bind(null, record),
        auth: 'miniApp:manage:edit',
      },
    ];
  }

  function getDropDownAction(record: Recordable) {
    return [
      {
        label: '测试微信配置',
        onClick: handleTestWechat.bind(null, record),
        auth: 'miniApp:manage:test',
      },
      {
        label: '详情',
        onClick: handleDetail.bind(null, record),
      },
      {
        label: '删除',
        popConfirm: {
          title: '确认删除该小程序档案？仅移除档案，不会删除任何业务数据表',
          confirm: handleDelete.bind(null, record),
          placement: 'topLeft',
        },
        auth: 'miniApp:manage:delete',
      },
    ];
  }
</script>
