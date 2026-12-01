-- ============================================================
-- 在 MySQL 里执行这个文件，把库先建出来（表结构程序启动时自动建）
-- 用法：
--   mysql -u root -p < mysql-init.sql
-- 或者在 Navicat / IDEA 的数据库面板里直接执行下面这一句
-- ============================================================

-- 数据库名要和 application-mysql.yml 里 url 的 /travel_planner 保持一致
CREATE DATABASE IF NOT EXISTS travel_planner
    DEFAULT CHARACTER SET utf8mb4
    COLLATE utf8mb4_general_ci;
