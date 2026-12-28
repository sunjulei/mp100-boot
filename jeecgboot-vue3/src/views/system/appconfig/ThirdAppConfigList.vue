<template>
  <div class="ding-ding-container" :class="[`${prefixCls}`]">
    <div class="ding-header">
      <ul class="ding-menu-tab">
        <li :class="activeKey === 'ding' ? 'active' : ''" @click="dingLiClick('ding')"><a>钉钉集成</a></li>
        <li :class="activeKey === 'wechat' ? 'active' : ''" @click="dingLiClick('wechat')"><a>企业微信集成</a></li>
        <!--update-begin---author:jeecg ---date:2026-05-13  for：【QQYUN-12767】飞书集成-->
        <li :class="activeKey === 'feishu' ? 'active' : ''" @click="dingLiClick('feishu')"><a>飞书集成</a></li>
        <!--update-end---author:jeecg ---date:2026-05-13  for：【QQYUN-12767】飞书集成-->
        <li :class="activeKey === 'oss' ? 'active' : ''" @click="dingLiClick('oss')"><a>阿里云 OSS</a></li>
        <li :class="activeKey === 'minio' ? 'active' : ''" @click="dingLiClick('minio')"><a>MinIO 存储</a></li>
        <li :class="activeKey === 'aliyun_sms' ? 'active' : ''" @click="dingLiClick('aliyun_sms')"><a>阿里云短信</a></li>
        <li :class="activeKey === 'tencent_sms' ? 'active' : ''" @click="dingLiClick('tencent_sms')"><a>腾讯短信</a></li>
        <li :class="activeKey === 'baidu_api' ? 'active' : ''" @click="dingLiClick('baidu_api')"><a>百度开放 API</a></li>
        <li :class="activeKey === 'gaode_map' ? 'active' : ''" @click="dingLiClick('gaode_map')"><a>高德地图</a></li>
        <li :class="activeKey === 'mail' ? 'active' : ''" @click="dingLiClick('mail')"><a>邮件配置</a></li>
        <li :class="activeKey === 'third_login' ? 'active' : ''" @click="dingLiClick('third_login')"><a>第三方登录</a></li>
        <li :class="activeKey === 'ai_center' ? 'active' : ''" @click="dingLiClick('ai_center')"><a>AI 与向量库</a></li>
      </ul>
    </div>
    <div v-show="activeKey === 'ding'" class="base-collapse">
      <ThirdAppDingTalkConfigForm />
    </div>
    <div v-show="activeKey === 'wechat'" class="base-collapse">
      <ThirdAppWeEnterpriseConfigForm />
    </div>
    <!--update-begin---author:jeecg ---date:2026-05-13  for：【QQYUN-12767】飞书集成-->
    <div v-show="activeKey === 'feishu'" class="base-collapse">
      <ThirdAppFeishuConfigForm />
    </div>
    <!--update-end---author:jeecg ---date:2026-05-13  for：【QQYUN-12767】飞书集成-->
    <div v-if="activeKey === 'oss'" class="base-collapse">
      <ThirdPlatformConfigForm type="oss" />
    </div>
    <div v-if="activeKey === 'minio'" class="base-collapse">
      <ThirdPlatformConfigForm type="minio" />
    </div>
    <div v-if="activeKey === 'aliyun_sms'" class="base-collapse">
      <ThirdPlatformConfigForm type="aliyun_sms" />
    </div>
    <div v-if="activeKey === 'tencent_sms'" class="base-collapse">
      <ThirdPlatformConfigForm type="tencent_sms" />
    </div>
    <div v-if="activeKey === 'baidu_api'" class="base-collapse">
      <SimplePlatformConfigForm type="baidu_api" />
    </div>
    <div v-if="activeKey === 'gaode_map'" class="base-collapse">
      <SimplePlatformConfigForm type="gaode_map" />
    </div>
    <div v-if="activeKey === 'mail'" class="base-collapse">
      <SimplePlatformConfigForm type="mail" />
    </div>
    <div v-if="activeKey === 'third_login'" class="base-collapse">
      <ThirdPartyLoginPanel />
    </div>
    <div v-if="activeKey === 'ai_center'" class="base-collapse">
      <AiConfigPanel />
    </div>
  </div>
</template>

<script lang="ts">
  import { defineComponent, ref } from 'vue';
  import ThirdAppDingTalkConfigForm from './ThirdAppDingTalkConfigForm.vue';
  import ThirdAppWeEnterpriseConfigForm from './ThirdAppWeEnterpriseConfigForm.vue';
  import ThirdAppFeishuConfigForm from './ThirdAppFeishuConfigForm.vue';
  import ThirdPlatformConfigForm from './ThirdPlatformConfigForm.vue';
  import SimplePlatformConfigForm from './SimplePlatformConfigForm.vue';
  import ThirdPartyLoginPanel from './ThirdPartyLoginPanel.vue';
  import AiConfigPanel from './AiConfigPanel.vue';
  import { useDesign } from '/@/hooks/web/useDesign';

  export default defineComponent({
    name: 'ThirdAppConfigList',
    components: {
      ThirdAppDingTalkConfigForm,
      ThirdAppWeEnterpriseConfigForm,
      ThirdAppFeishuConfigForm,
      ThirdPlatformConfigForm,
      SimplePlatformConfigForm,
      ThirdPartyLoginPanel,
      AiConfigPanel,
    },
    setup() {
      const { prefixCls } = useDesign('j-dd-container');

      //选中的key
      const activeKey = ref<string>('ding');

      /**
       * tab点击事件
       * @param key
       */
      function dingLiClick(key) {
        activeKey.value = key;
      }

      return {
        activeKey,
        dingLiClick,
        prefixCls,
      };
    },
  });
</script>

<style lang="less" scoped>
  .ding-ding-container {
    border-radius: 4px;
    height: calc(100% - 80px);
    margin: 16px;
  }
  .ding-header {
    align-items: center;
    /*begin 兼容暗夜模式*/
    border-bottom: 1px solid @border-color-base;
    /*end 兼容暗夜模式*/
    box-sizing: border-box;
    display: flex;
    height: 50px;
    justify-content: space-between;
    padding: 0 24px;

    ul {
      margin-bottom: 0;
    }
  }
  .ding-menu-tab {
    display: flex;
    height: 100%;
    overflow-x: auto;

    li {
      flex-shrink: 0;
      align-items: center;
      border-bottom: 2px solid transparent;
      display: flex;
      height: 100%;
      margin-right: 24px;

      a {
        /*begin 兼容暗夜模式*/
        color: @text-color !important;
        /*end 兼容暗夜模式*/
        font-size: 15px;
        font-weight: 700;
      }
    }
  }
  .active {
    border-bottom-color: #2196f3 !important;

    a {
      color: #333 !important;
    }
  }
  .empty-image {
    align-items: center;
    display: flex;
    flex-direction: column;
    height: calc(100% - 50px);
    justify-content: center;
    width: 100%;
  }
</style>

<style lang="less">
  /* update-begin-author:liusq date:20230625 for: [issues/563]暗色主题部分失效*/
  @prefix-cls: ~'@{namespace}-j-dd-container';
  /*begin 兼容暗夜模式*/
  .@{prefix-cls} {
    background: @component-background;

    .ding-header {
      border-bottom: 1px solid @border-color-base;
    }

    .ding-menu-tab {
      li {
        a {
          color: @text-color !important;
        }
      }
    }

    .ant-collapse-borderless {
      background-color: @component-background;
    }

    .ant-collapse {
      background-color: @component-background;
    }
  }
  /*end 兼容暗夜模式*/
  /* update-end-author:liusq date:20230625 for: [issues/563]暗色主题部分失效*/
</style>
