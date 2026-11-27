-- 第九周（2026-11-13）迁移：用户表加角色列。
-- 0 = 普通用户（只能做题），1 = 管理员（能登录管理端）
--
-- 执行：mysql --defaults-file=E:/Dev/tools/mysql-my.ini -u root --skip-password quiz_db < db/migrate-20261113.sql

USE quiz_db;

ALTER TABLE t_user
    ADD COLUMN user_role TINYINT NOT NULL DEFAULT 0 COMMENT '0 普通用户，1 管理员' AFTER email;

-- 现在库里的两个演示账号升级成管理员，否则一个能登管理端的都没有
UPDATE t_user SET user_role = 1 WHERE username IN ('admin', 'lingrui');

ALTER TABLE t_user ADD KEY idx_role (user_role);
