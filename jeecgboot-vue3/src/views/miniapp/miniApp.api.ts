import { defHttp } from '/@/utils/http/axios';

enum Api {
  list = '/miniApp/manage/list',
  add = '/miniApp/manage/add',
  edit = '/miniApp/manage/edit',
  deleteOne = '/miniApp/manage/delete',
  changeSwitch = '/miniApp/manage/changeSwitch',
  testWechatConfig = '/miniApp/manage/testWechatConfig',
}

export const list = (params) => defHttp.get({ url: Api.list, params });

export const saveOrUpdate = (params, isUpdate: boolean) => {
  const url = isUpdate ? Api.edit : Api.add;
  return defHttp.post({ url, params }, { isTransformResponse: false });
};

export const deleteOne = (params) => {
  return defHttp.delete({ url: Api.deleteOne, params }, { joinParamsToUrl: true, isTransformResponse: false });
};

export const changeSwitch = (params: Recordable) => {
  return defHttp.post({ url: Api.changeSwitch, params }, { isTransformResponse: false });
};

export const testWechatConfig = (params: Recordable) => {
  return defHttp.post({ url: Api.testWechatConfig, params }, { isTransformResponse: false });
};
