-- 小程序管控平台表 admin_mini_app + 后台菜单与权限
-- 注意：全文（含注释）不得出现 Flyway 的占位符起止符号

CREATE TABLE IF NOT EXISTS `admin_mini_app` (
  `id` varchar(36) NOT NULL COMMENT '主键',
  `app_code` varchar(32) NOT NULL COMMENT '小程序唯一编码（app001，自动生成不可修改）',
  `app_name` varchar(100) NOT NULL COMMENT '小程序名称',
  `app_logo` varchar(500) DEFAULT NULL COMMENT '小程序Logo',
  `wechat_original_id` varchar(64) DEFAULT NULL COMMENT '微信原始ID（gh_xxx）',
  `wechat_appid` varchar(64) DEFAULT NULL COMMENT '微信小程序AppID',
  `wechat_secret` varchar(255) DEFAULT NULL COMMENT '微信小程序AppSecret（AES加密存储）',
  `sort_no` int DEFAULT 0 COMMENT '排序号',
  `status` varchar(1) NOT NULL DEFAULT '1' COMMENT '总开关：1启用 0停用',
  `wx_login_enabled` varchar(1) NOT NULL DEFAULT '1' COMMENT '微信登录开关：1启用 0停用',
  `pwd_login_enabled` varchar(1) NOT NULL DEFAULT '1' COMMENT '账号密码登录开关：1启用 0停用',
  `token_ttl` int DEFAULT NULL COMMENT 'Token有效期（秒），为空默认7天',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  `create_by` varchar(50) DEFAULT NULL COMMENT '创建人',
  `create_time` datetime DEFAULT NULL COMMENT '创建时间',
  `update_by` varchar(50) DEFAULT NULL COMMENT '修改人',
  `update_time` datetime DEFAULT NULL COMMENT '修改时间',
  `del_flag` int NOT NULL DEFAULT 0 COMMENT '删除标志：0正常 1已删除',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_admin_mini_app_code` (`app_code`),
  UNIQUE KEY `uk_admin_mini_app_appid` (`wechat_appid`),
  KEY `idx_admin_mini_app_status` (`status`, `del_flag`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='小程序管控档案表';

DELETE FROM `sys_role_permission` WHERE `permission_id` IN (
  'admin_mini_app_dir', 'admin_mini_app_menu',
  'admin_mini_app_btn01', 'admin_mini_app_btn02', 'admin_mini_app_btn03', 'admin_mini_app_btn04',
  'admin_mini_app_btn05', 'admin_mini_app_btn06', 'admin_mini_app_btn07'
) OR `id` LIKE 'admin_mini_app_rp%';

DELETE FROM `sys_permission` WHERE `id` IN (
  'admin_mini_app_dir', 'admin_mini_app_menu',
  'admin_mini_app_btn01', 'admin_mini_app_btn02', 'admin_mini_app_btn03', 'admin_mini_app_btn04',
  'admin_mini_app_btn05', 'admin_mini_app_btn06', 'admin_mini_app_btn07'
);

INSERT INTO `sys_permission` (`id`, `parent_id`, `name`, `url`, `component`, `component_name`, `redirect`, `menu_type`, `perms`, `perms_type`, `sort_no`, `always_show`, `icon`, `is_route`, `is_leaf`, `keep_alive`, `hidden`, `hide_tab`, `description`, `status`, `del_flag`, `rule_flag`, `create_by`, `create_time`, `internal_or_external`)
VALUES
('admin_mini_app_dir', '', '小程序管理', '/miniAppCenter', 'layouts/default/index', NULL, NULL, 0, NULL, '1', 15.00, 0, 'ant-design:appstore-outlined', 1, 0, 0, 0, 0, '小程序档案与微信配置管控', '1', 0, 0, 'admin', NOW(), 0),
('admin_mini_app_menu', 'admin_mini_app_dir', '小程序档案', '/miniApp/manage', 'miniapp/index', 'miniapp-manage', NULL, 1, NULL, '1', 1.00, 0, NULL, 1, 0, 1, 0, 0, '小程序档案管理页面', '1', 0, 0, 'admin', NOW(), 0),
('admin_mini_app_btn01', 'admin_mini_app_menu', '查询小程序档案', NULL, NULL, NULL, NULL, 2, 'miniApp:manage:list', '1', NULL, 0, NULL, 0, 1, 0, 0, 0, NULL, '1', 0, 0, 'admin', NOW(), 0),
('admin_mini_app_btn02', 'admin_mini_app_menu', '添加小程序档案', NULL, NULL, NULL, NULL, 2, 'miniApp:manage:add', '1', NULL, 0, NULL, 0, 1, 0, 0, 0, NULL, '1', 0, 0, 'admin', NOW(), 0),
('admin_mini_app_btn03', 'admin_mini_app_menu', '编辑小程序档案', NULL, NULL, NULL, NULL, 2, 'miniApp:manage:edit', '1', NULL, 0, NULL, 0, 1, 0, 0, 0, NULL, '1', 0, 0, 'admin', NOW(), 0),
('admin_mini_app_btn04', 'admin_mini_app_menu', '删除小程序档案', NULL, NULL, NULL, NULL, 2, 'miniApp:manage:delete', '1', NULL, 0, NULL, 0, 1, 0, 0, 0, NULL, '1', 0, 0, 'admin', NOW(), 0),
('admin_mini_app_btn05', 'admin_mini_app_menu', '批量删除小程序档案', NULL, NULL, NULL, NULL, 2, 'miniApp:manage:deleteBatch', '1', NULL, 0, NULL, 0, 1, 0, 0, 0, NULL, '1', 0, 0, 'admin', NOW(), 0),
('admin_mini_app_btn06', 'admin_mini_app_menu', '小程序开关控制', NULL, NULL, NULL, NULL, 2, 'miniApp:manage:switch', '1', NULL, 0, NULL, 0, 1, 0, 0, 0, NULL, '1', 0, 0, 'admin', NOW(), 0),
('admin_mini_app_btn07', 'admin_mini_app_menu', '测试微信配置', NULL, NULL, NULL, NULL, 2, 'miniApp:manage:test', '1', NULL, 0, NULL, 0, 1, 0, 0, 0, NULL, '1', 0, 0, 'admin', NOW(), 0);

INSERT INTO `sys_role_permission` (`id`, `role_id`, `permission_id`, `operate_date`, `operate_ip`)
VALUES
('admin_mini_app_rp01', 'f6817f48af4fb3af11b9e8bf182f618b', 'admin_mini_app_dir', NOW(), '127.0.0.1'),
('admin_mini_app_rp02', 'f6817f48af4fb3af11b9e8bf182f618b', 'admin_mini_app_menu', NOW(), '127.0.0.1'),
('admin_mini_app_rp03', 'f6817f48af4fb3af11b9e8bf182f618b', 'admin_mini_app_btn01', NOW(), '127.0.0.1'),
('admin_mini_app_rp04', 'f6817f48af4fb3af11b9e8bf182f618b', 'admin_mini_app_btn02', NOW(), '127.0.0.1'),
('admin_mini_app_rp05', 'f6817f48af4fb3af11b9e8bf182f618b', 'admin_mini_app_btn03', NOW(), '127.0.0.1'),
('admin_mini_app_rp06', 'f6817f48af4fb3af11b9e8bf182f618b', 'admin_mini_app_btn04', NOW(), '127.0.0.1'),
('admin_mini_app_rp07', 'f6817f48af4fb3af11b9e8bf182f618b', 'admin_mini_app_btn05', NOW(), '127.0.0.1'),
('admin_mini_app_rp08', 'f6817f48af4fb3af11b9e8bf182f618b', 'admin_mini_app_btn06', NOW(), '127.0.0.1'),
('admin_mini_app_rp09', 'f6817f48af4fb3af11b9e8bf182f618b', 'admin_mini_app_btn07', NOW(), '127.0.0.1');
