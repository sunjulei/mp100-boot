-- Grant admin role the object storage menu and button permissions (moved to system management)
DELETE FROM `sys_role_permission` WHERE `id` IN ('ossf0000000000000000000000000001','ossf0000000000000000000000000002','ossf0000000000000000000000000003','ossf0000000000000000000000000004','ossf0000000000000000000000000005') OR (`role_id` = 'f6817f48af4fb3af11b9e8bf182f618b' AND `permission_id` IN ('1442055284830769154','1593173018886709250','2026102600000000015','2041551000000000002','2041551000000000003'));
INSERT INTO `sys_role_permission` (`id`, `role_id`, `permission_id`) VALUES ('ossf0000000000000000000000000001', 'f6817f48af4fb3af11b9e8bf182f618b', '1442055284830769154');
INSERT INTO `sys_role_permission` (`id`, `role_id`, `permission_id`) VALUES ('ossf0000000000000000000000000002', 'f6817f48af4fb3af11b9e8bf182f618b', '1593173018886709250');
INSERT INTO `sys_role_permission` (`id`, `role_id`, `permission_id`) VALUES ('ossf0000000000000000000000000003', 'f6817f48af4fb3af11b9e8bf182f618b', '2026102600000000015');
INSERT INTO `sys_role_permission` (`id`, `role_id`, `permission_id`) VALUES ('ossf0000000000000000000000000004', 'f6817f48af4fb3af11b9e8bf182f618b', '2041551000000000002');
INSERT INTO `sys_role_permission` (`id`, `role_id`, `permission_id`) VALUES ('ossf0000000000000000000000000005', 'f6817f48af4fb3af11b9e8bf182f618b', '2041551000000000003');
