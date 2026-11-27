-- 验收演示数据（2026-11-20）
-- 用法：mysql --default-character-set=utf8mb4 -u root quiz_db < seed-acceptance.sql

-- 1) 清掉之前跑自动化测试留下的账号，只保留两个演示管理员
DELETE FROM t_user WHERE username NOT IN ('admin', 'lingrui');

-- 2) 一批普通用户 + 一个额外管理员，密码都是 123456
--    注册时间刻意错开，方便演示按日期区间查询
INSERT INTO t_user (username, password_hash, email, user_role, created_at) VALUES
('zhangsan', 'pbkdf2$120000$KMhAYZdromPd3fxU8iz3cg==$Uxjx2J2lqxAWBcmdoSX7savDybgE73vFnKIfZ+o/L9E=', 'zhangsan@stu.example.com', 0, '2026-10-30 09:15:00'),
('lisi', 'pbkdf2$120000$nHQf+Uy4JEsPkZkjLn6pAg==$xRiA+IQCDbb6xvxruBmFsqtOJ85VZvCvcLyZKXgJdhY=', 'lisi@stu.example.com', 0, '2026-11-05 14:20:00'),
('wangwu', 'pbkdf2$120000$oz7T1BWwj4IreB3dTEv7cA==$C8Yt2jgmE3OIf1HTXZsvWVZH5uPtdgLFyGpc4PZrrQw=', 'wangwu@stu.example.com', 0, '2026-11-12 10:05:00'),
('zhaoliu', 'pbkdf2$120000$Rx3pkSZ4D+jdTY9wcbltew==$kPwFEBrSt4KToQ1pQeb+khlmFXYOVcTnWOlgbFAB3eY=', 'zhaoliu@example.com', 0, '2026-11-18 16:40:00'),
('teacher', 'pbkdf2$120000$9fP2kTyw6hBMV1R06EJgfA==$Fh558j5u11XhL0j65xTPzo8lqJuqUvz7YL7h8lQTLHw=', 'teacher@example.com', 1, '2026-10-23 08:30:00');

-- 3) 补两道 VUE 题，让分类筛选有第四类、分页也有第二页
INSERT INTO t_question (category, content, option_a, option_b, option_c, option_d, answer) VALUES
('VUE', 'Vue 中哪个指令用于表单的双向绑定？', 'v-model', 'v-bind', 'v-on', 'v-for', 0),
('VUE', 'Vue 组件的 data 必须是一个什么？', '对象', '函数', '数组', '字符串', 1);

-- 4) 自检
SELECT '用户' AS 表名, COUNT(*) AS 条数 FROM t_user WHERE is_delete = 0;
SELECT '题目' AS 表名, COUNT(*) AS 条数 FROM t_question WHERE is_delete = 0;
