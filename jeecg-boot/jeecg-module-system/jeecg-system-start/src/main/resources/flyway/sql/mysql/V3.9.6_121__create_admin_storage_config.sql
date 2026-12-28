-- 对象存储平台配置表 admin_storage_config + OSS/MinIO 配置按钮权限

CREATE TABLE IF NOT EXISTS `admin_storage_config` (
  `id` varchar(36) NOT NULL COMMENT '主键',
  `storage_type` varchar(20) NOT NULL COMMENT '存储类型：oss / minio',
  `endpoint` varchar(500) DEFAULT NULL COMMENT 'OSS Endpoint 或 MinIO 服务地址',
  `access_key` varchar(200) DEFAULT NULL COMMENT 'AccessKey ID 或用户名',
  `secret_key` varchar(1000) DEFAULT NULL COMMENT 'SecretKey 或密码（AES加密存储）',
  `bucket_name` varchar(100) DEFAULT NULL COMMENT '默认 Bucket 名称',
  `static_domain` varchar(500) DEFAULT NULL COMMENT 'OSS 自定义访问域名',
  `create_by` varchar(50) DEFAULT NULL COMMENT '创建人',
  `create_time` datetime DEFAULT NULL COMMENT '创建时间',
  `update_by` varchar(50) DEFAULT NULL COMMENT '修改人',
  `update_time` datetime DEFAULT NULL COMMENT '修改时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_admin_storage_config_type` (`storage_type`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='对象存储平台配置表';

UPDATE `sys_permission` SET `is_leaf` = 0 WHERE `id` = '1442055284830769154';

DELETE FROM `sys_role_permission` WHERE `permission_id` IN ('admin_storage_cfg_oss', 'admin_storage_cfg_minio')
  OR `id` IN ('admin_storage_cfg_rp1', 'admin_storage_cfg_rp2');
DELETE FROM `sys_permission` WHERE `id` IN ('admin_storage_cfg_oss', 'admin_storage_cfg_minio');

INSERT INTO `sys_permission` (`id`, `parent_id`, `name`, `url`, `component`, `component_name`, `redirect`, `menu_type`, `perms`, `perms_type`, `sort_no`, `always_show`, `icon`, `is_route`, `is_leaf`, `keep_alive`, `hidden`, `hide_tab`, `description`, `status`, `del_flag`, `rule_flag`, `create_by`, `create_time`, `internal_or_external`)
VALUES
('admin_storage_cfg_oss', '1442055284830769154', 'OSS配置', NULL, NULL, NULL, NULL, 2, 'system:ossFile:ossConfig', '1', 10.00, 0, NULL, 0, 1, 0, 0, 0, '配置阿里云OSS连接参数', '1', 0, 0, 'admin', NOW(), 0),
('admin_storage_cfg_minio', '1442055284830769154', 'MinIO配置', NULL, NULL, NULL, NULL, 2, 'system:ossFile:minioConfig', '1', 11.00, 0, NULL, 0, 1, 0, 0, 0, '配置MinIO连接参数', '1', 0, 0, 'admin', NOW(), 0);

INSERT INTO `sys_role_permission` (`id`, `role_id`, `permission_id`, `operate_date`, `operate_ip`)
VALUES
('admin_storage_cfg_rp1', 'f6817f48af4fb3af11b9e8bf182f618b', 'admin_storage_cfg_oss', NOW(), '127.0.0.1'),
('admin_storage_cfg_rp2', 'f6817f48af4fb3af11b9e8bf182f618b', 'admin_storage_cfg_minio', NOW(), '127.0.0.1');
