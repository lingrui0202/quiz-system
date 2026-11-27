# Quiz 前后端系统

《Web 开发技术》课程大作业：一个前后端分离的在线答题系统，包含管理端、用户端和 Java 后端，整套部署在 VirtualBox 的 Ubuntu 虚拟机上。

## 目录结构

```
quiz-system/
├── backend/          Java Spring Boot 后端（MyBatis + MySQL + JWT）
│   ├── src/main/java/com/lingrui/quiz/
│   ├── src/main/resources/
│   ├── db/           建表脚本、演示数据
│   └── deploy/       Nginx 配置、systemd 服务、Ubuntu 安装脚本
├── admin/            管理端（Vue 2 + Element UI）
│   └── src/
└── user/             用户端（纯 HTML/CSS/JS，无构建步骤）
```

## 技术栈

| 部分 | 技术 |
|---|---|
| 后端 | Spring Boot 3.3.5、MyBatis 3、MySQL 8、JWT（jjwt 0.12.6）、PBKDF2 密码摘要 |
| 管理端 | Vue 2.6、Element UI 2.15、vue-router、axios |
| 用户端 | 原生 HTML + CSS + ES Module，`fetch` 调接口 |
| 部署 | Ubuntu 22.04、Nginx（静态 + 反向代理）、systemd |

## 功能

**管理端**（只有管理员能登录）

- 用户管理：列表分页、按用户名/邮箱/角色/注册日期查询、新增（可选普通用户或管理员）、编辑、删除、重置密码为 `123456`
- 题目管理：列表分页、按题号/关键词/分类查询、新增、编辑（题干/选项/答案）、删除
- 登录：JWT，普通用户登录管理端会被后端拒绝

**用户端**

- 注册（只能注册普通用户）、登录（JWT）
- 答题：每次随机 5 道，逐题判定，结束后给分数和逐题回顾

**后端**

- `Result{code,message,data}` 统一返回；全局异常处理
- JWT 鉴权拦截器，区分普通用户（0）与管理员（1）
- 逻辑删除（`is_delete`），所有查询自动过滤
- 密码 PBKDF2-HMAC-SHA256，12 万轮 + 随机盐

## 本地运行

```bash
# 1. 数据库（MySQL 8）
mysql -u root < backend/db/schema.sql
mysql -u root < backend/db/seed.sql          # 演示账号 admin / lingrui，密码 123456

# 2. 后端（默认 8081）
cd backend && mvn package && java -jar target/quiz-java-1.0.0.jar

# 3. 管理端（默认 8080，已配 /api 代理到 8081）
cd admin && npm install && npm run serve

# 4. 用户端（需要一个带 /api 代理的静态服务器，仓库里自带）
cd user && node serve-dev.js                 # http://localhost:5056
```

## 部署到 Ubuntu（Nginx 反代）

```bash
# 后端：jar 放 /opt/quiz-java/，用 systemd 常驻
sudo cp backend/deploy/quiz-java.service /etc/systemd/system/
sudo echo "QUIZ_JWT_SECRET=$(openssl rand -hex 32)" > /etc/quiz-java.env && sudo chmod 600 /etc/quiz-java.env
sudo systemctl daemon-reload && sudo systemctl enable --now quiz-java

# 前端：管理端 dist 与用户端源码放 /var/www
sudo cp -r admin/dist/* /var/www/quiz-admin/
sudo cp -r user/* /var/www/quiz-user/

# Nginx：80 端口同时发两个前端，并把 /api 反代到 8081
sudo cp backend/deploy/nginx-quiz.conf /etc/nginx/sites-available/quiz
sudo ln -sf /etc/nginx/sites-available/quiz /etc/nginx/sites-enabled/quiz
sudo nginx -t && sudo systemctl reload nginx
```

部署后：管理端 `http://<host>/`，用户端 `http://<host>/user/`。

## 关于跨域

**后端没有配置 CORS**。Nginx 用同一个 80 端口既发页面又反代 `/api`，浏览器看到的是同源请求，不需要跨域头。这样以后加 HTTPS、做负载均衡都只改 Nginx 一处。

## 演示账号

| 用户名 | 密码 | 角色 |
|---|---|---|
| admin | 123456 | 管理员 |
| lingrui | 123456 | 管理员 |
| teacher | 123456 | 管理员 |
| zhangsan / lisi / wangwu / zhaoliu | 123456 | 普通用户 |

演示数据见 `backend/db/seed-acceptance.sql`（7 个账号、10 道题）。

## 接口一览

| 方法 | 路径 | 说明 |
|---|---|---|
| POST | `/api/auth/login?scope=admin` | 登录；`scope=admin` 时非管理员返回 `invalid account` |
| GET | `/api/auth/me` | 用令牌换当前身份 |
| GET | `/api/users/page` | 分页；支持 `username` `email` `role` `dateFrom` `dateTo` |
| POST | `/api/users` | 用户端注册（固定普通用户） |
| POST | `/api/users/admin` | 管理端新增（可指定角色） |
| PUT | `/api/users/{id}` | 编辑用户 |
| DELETE | `/api/users/{id}` | 逻辑删除 |
| POST | `/api/users/{id}/reset-password` | 重置为 123456 |
| GET | `/api/questions/page` | 分页；支持 `id` `keyword` `category` |
| POST/PUT/DELETE | `/api/questions` … | 题目增改删 |
| GET | `/api/questions/quiz` | 用户端取题（默认 5 道，服务端乱序） |
