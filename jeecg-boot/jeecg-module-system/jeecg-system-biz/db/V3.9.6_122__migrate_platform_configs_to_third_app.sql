-- 通用第三方配置表扩展 + 原存储配置迁移 + 移除 admin_storage_config

CREATE TABLE IF NOT EXISTS `admin_storage_config` (
  `id` varchar(36) NOT NULL,
  `storage_type` varchar(20) NOT NULL,
  `endpoint` varchar(500) DEFAULT NULL,
  `access_key` varchar(200) DEFAULT NULL,
  `secret_key` varchar(1000) DEFAULT NULL,
  `bucket_name` varchar(100) DEFAULT NULL,
  `static_domain` varchar(500) DEFAULT NULL,
  `create_by` varchar(50) DEFAULT NULL,
  `create_time` datetime DEFAULT NULL,
  `update_by` varchar(50) DEFAULT NULL,
  `update_time` datetime DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_admin_storage_config_type` (`storage_type`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;

ALTER TABLE `sys_third_app_config`
  ADD COLUMN `config_json` longtext DEFAULT NULL COMMENT '扩展配置JSON（敏感字段加密存储）' AFTER `status`,
  MODIFY COLUMN `agent_id` varchar(64) DEFAULT NULL COMMENT '钉钉/企业微信应用id',
  MODIFY COLUMN `client_id` varchar(255) DEFAULT NULL COMMENT '应用标识/AppKey/兼容扩展标识',
  MODIFY COLUMN `client_secret` varchar(500) DEFAULT NULL COMMENT '应用秘钥',
  MODIFY COLUMN `third_type` varchar(64) DEFAULT NULL COMMENT '第三方类别编码';

INSERT IGNORE INTO `sys_third_app_config`
  (`id`, `tenant_id`, `agent_id`, `client_id`, `client_secret`, `corp_id`, `third_type`, `status`, `config_json`, `create_time`, `update_time`)
SELECT
  IF(s.`storage_type` = 'oss', 'sys_third_oss_cfg', 'sys_third_minio_cfg'),
  0, NULL, NULL, NULL, NULL, s.`storage_type`, 1,
  JSON_OBJECT(
    'endpoint', s.`endpoint`,
    'accessKey', s.`access_key`,
    'secretKey', CASE WHEN s.`secret_key` IS NULL OR s.`secret_key` = '' THEN '' ELSE CONCAT('ENC:', s.`secret_key`) END,
    'bucketName', s.`bucket_name`,
    'staticDomain', IFNULL(s.`static_domain`, '')
  ),
  COALESCE(s.`create_time`, NOW()), NOW()
FROM `admin_storage_config` s
WHERE s.`storage_type` IN ('oss', 'minio')
  AND s.`endpoint` IS NOT NULL AND s.`endpoint` <> ''
  AND s.`access_key` IS NOT NULL AND s.`access_key` <> ''
  AND s.`secret_key` IS NOT NULL AND s.`secret_key` <> '';

DELETE FROM `sys_role_permission` WHERE `permission_id` IN ('admin_storage_cfg_oss', 'admin_storage_cfg_minio')
  OR `id` IN ('admin_storage_cfg_rp1', 'admin_storage_cfg_rp2');
DELETE FROM `sys_permission` WHERE `id` IN ('admin_storage_cfg_oss', 'admin_storage_cfg_minio');

UPDATE `sys_permission` SET `is_leaf` = 0 WHERE `id` = '1629109281748291586';

DELETE FROM `sys_role_permission` WHERE `id` IN ('third_plat_rp_menu', 'third_plat_rp_query', 'third_plat_rp_edit')
  OR (`role_id` = 'f6817f48af4fb3af11b9e8bf182f618b'
      AND `permission_id` IN ('1629109281748291586', '2026102000000000003', '2026102000000000001'));
INSERT IGNORE INTO `sys_role_permission` (`id`, `role_id`, `permission_id`, `operate_date`, `operate_ip`)
VALUES
('third_plat_rp_menu', 'f6817f48af4fb3af11b9e8bf182f618b', '1629109281748291586', NOW(), '127.0.0.1'),
('third_plat_rp_query', 'f6817f48af4fb3af11b9e8bf182f618b', '2026102000000000003', NOW(), '127.0.0.1'),
('third_plat_rp_edit', 'f6817f48af4fb3af11b9e8bf182f618b', '2026102000000000001', NOW(), '127.0.0.1');

DROP TABLE IF EXISTS `admin_storage_config`;
