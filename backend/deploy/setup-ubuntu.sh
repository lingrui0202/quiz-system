#!/bin/bash
# 在 Ubuntu 22.04 里把 Quiz 系统整套装起来。
# 用法（文件先传到 /tmp/deploy）：sudo bash /tmp/deploy/setup-ubuntu.sh
#
# 做这些事：
#   1. 换国内 apt 源（archive.ubuntu.com 在国内很慢）
#   2. 装 JDK17 / MySQL / Nginx
#   3. 建库建表、灌初始数据
#   4. 放 jar、注册 systemd 服务
#   5. 放两个前端 + Nginx 反代配置
set -euo pipefail

DEPLOY=/tmp/deploy
APP_DIR=/opt/quiz-java
WEB_ROOT=/var/www

echo "== 1/6 换 apt 源 =="
if [ -f /etc/apt/sources.list ] && grep -q "archive.ubuntu.com" /etc/apt/sources.list; then
  cp /etc/apt/sources.list /etc/apt/sources.list.bak
  sed -i 's|http://archive.ubuntu.com/ubuntu/|https://mirrors.aliyun.com/ubuntu/|g; s|http://security.ubuntu.com/ubuntu/|https://mirrors.aliyun.com/ubuntu/|g' /etc/apt/sources.list
  echo "  已换成阿里云源"
else
  echo "  源已经是别的，跳过"
fi

echo "== 2/6 装软件（jdk17 / mysql / nginx）=="
export DEBIAN_FRONTEND=noninteractive
apt-get update -qq
apt-get install -y -qq openjdk-17-jre-headless mysql-server nginx >/dev/null
java -version 2>&1 | head -2

echo "== 3/6 建库 + 灌数据 =="
mysql -u root <<'SQL'
CREATE DATABASE IF NOT EXISTS quiz_db DEFAULT CHARACTER SET utf8mb4 DEFAULT COLLATE utf8mb4_unicode_ci;
CREATE USER IF NOT EXISTS 'quiz'@'localhost' IDENTIFIED BY 'quiz123456';
CREATE USER IF NOT EXISTS 'quiz'@'127.0.0.1' IDENTIFIED BY 'quiz123456';
GRANT ALL PRIVILEGES ON quiz_db.* TO 'quiz'@'localhost';
GRANT ALL PRIVILEGES ON quiz_db.* TO 'quiz'@'127.0.0.1';
FLUSH PRIVILEGES;
SQL
mysql --default-character-set=utf8mb4 -u root quiz_db < "$DEPLOY/schema.sql"
mysql --default-character-set=utf8mb4 -u root quiz_db < "$DEPLOY/seed.sql"
mysql --default-character-set=utf8mb4 -u root quiz_db -e "SELECT COUNT(*) AS questions FROM t_question; SELECT COUNT(*) AS users FROM t_user;"

echo "== 4/6 放后端 jar 并注册服务 =="
mkdir -p "$APP_DIR"
cp "$DEPLOY/quiz-java-1.0.0.jar" "$APP_DIR/"
id -u quiz >/dev/null 2>&1 || useradd --system --home "$APP_DIR" --shell /usr/sbin/nologin quiz
chown -R quiz:quiz "$APP_DIR"
cp "$DEPLOY/quiz-java.service" /etc/systemd/system/quiz-java.service
systemctl daemon-reload
systemctl enable --now quiz-java
sleep 8
systemctl --no-pager --lines=5 status quiz-java | head -12

echo "== 5/6 放两个前端 =="
rm -rf "$WEB_ROOT/quiz-admin" "$WEB_ROOT/quiz-user"
mkdir -p "$WEB_ROOT/quiz-admin" "$WEB_ROOT/quiz-user"
cp -r "$DEPLOY/quiz-admin/." "$WEB_ROOT/quiz-admin/"
cp -r "$DEPLOY/quiz-user/." "$WEB_ROOT/quiz-user/"
chown -R www-data:www-data "$WEB_ROOT"

echo "== 6/6 Nginx 反代配置 =="
cp "$DEPLOY/nginx-quiz.conf" /etc/nginx/sites-available/quiz
ln -sf /etc/nginx/sites-available/quiz /etc/nginx/sites-enabled/quiz
rm -f /etc/nginx/sites-enabled/default
nginx -t
systemctl restart nginx

echo
echo "== 自检 =="
curl -s -o /dev/null -w "  管理端 /        %{http_code}\n" http://127.0.0.1/
curl -s -o /dev/null -w "  用户端 /user/   %{http_code}\n" http://127.0.0.1/user/
curl -s -w "  后端 /api/db/ping  " http://127.0.0.1/api/db/ping | head -c 200
echo
echo "装完了。管理端 http://<虚拟机IP>/  ；用户端 http://<虚拟机IP>/user/"
