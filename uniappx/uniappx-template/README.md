# MP100 uni-app x 基础模板

供 100+ 微信小程序复用的最小 uni-app x（Vue 3 + UTS）起始工程，位于 `mp100-boot/uniappx/` 下（与 `jeecg-boot`、`jeecgboot-vue3` 同级），已按项目根目录 `AGENTS.md` 的 C 端契约对接统一后端：

- 请求头统一携带 `App-Token`（与后台 `X-Access-Token` 隔离）
- 接口路径前缀 `/{appCode}/client/...`
- 微信静默登录（`wx.login` + `code2session`）、账号密码登录、退出登录、登录态自检、公开配置
- 统一解包 jeecg `Result`（`success/code/message/result`），401 自动清空本地 Token

## 复制使用步骤

1. 在 `mp100-boot/uniappx/` 下把本目录整体复制并改名，如 `app002-shop`（以后每个小程序一个目录，均放在 `uniappx/` 下）
2. 改 `common/config.uts`：
   - `APP_CODE` 改为后台「小程序管理」分配的编号（`app001`、`app002` ...）
   - `BASE_URL` 确认指向你的后端；生产必须是 https 域名，并把 `IS_DEV` 改为 `false`
3. 改 `manifest.json`：`name`（应用名）、`mp-weixin.appid`（微信小程序 AppID）
4. 后台「小程序管理」为该 appCode 建档，填写相同 AppID / AppSecret，并「测试微信配置」确认密钥正确
5. 用 HBuilderX 打开项目 → 运行到微信开发者工具（本地联调时开发者工具需勾选「不校验合法域名」）

## 目录说明

| 文件 | 说明 |
| --- | --- |
| `common/config.uts` | 小程序编号、后端地址、Token 缓存键 |
| `common/request.uts` | `uni.request` 封装：自动带 `App-Token`、解包 Result、401 清理 Token |
| `common/auth.uts` | 登录相关：公开配置、wxLogin、密码登录、退出、checkToken |
| `pages/index/index.uvue` | 首页：接口连通性自检 + 登录入口 |
| `pages/login/login.uvue` | 登录页：微信登录 / 账号密码登录（按后台开关渲染） |
| `pages/mine/mine.uvue` | 我的：登录态校验、退出登录 |
| `main.uts` / `App.uvue` | 应用入口（App.uvue 的 style 为全局公共样式） |

## 已对齐的后端接口

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| GET | `/{appCode}/client/common/config` | 公开配置（免登录），返回登录方式开关 |
| GET | `/{appCode}/client/common/checkToken` | 校验 Token，返回 `userId` |
| POST | `/{appCode}/client/auth/wxLogin` | body `{ code }`，result 至少包含 `token` |
| POST | `/{appCode}/client/auth/passwordLogin` | body `{ username, password }`，result 至少包含 `token` |
| POST | `/{appCode}/client/auth/logout` | 退出登录 |

> 注意：登录类接口由各 `appXXX` 模块的 `AuthController` 提供（`new_app.py` 脚手架生成）。后端尚未生成该模块时这些接口 404 属预期，可先用首页的「拉取小程序公开配置」验证前后端互通。

## 常见调整点

- 修改页面标题 / tabBar：`pages.json`
- 修改全局配色与按钮样式：`App.uvue` 的 `<style>`
- 需要按平台差异渲染：使用 `#ifdef MP-WEIXIN` / `#ifndef MP-WEIXIN` 条件编译（模板中已有示例）
