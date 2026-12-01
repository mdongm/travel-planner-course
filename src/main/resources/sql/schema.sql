-- ============================================================
-- 旅行方案智能规划平台 建表脚本
-- 说明：语法同时兼容 H2（MODE=MySQL）和 MySQL 8.0。
--      所有表名都以 t_ 开头，字段用下划线分隔，方便初学者看懂。
--      程序启动时 Spring 会自动执行本文件（IF NOT EXISTS，可重复执行）。
-- ============================================================

-- 1. 用户表
CREATE TABLE IF NOT EXISTS t_user (
    id            BIGINT AUTO_INCREMENT PRIMARY KEY,
    username      VARCHAR(50)  NOT NULL,
    password      VARCHAR(100) NOT NULL,           -- BCrypt 加密后的密码
    nickname      VARCHAR(50),
    email         VARCHAR(100),
    phone         VARCHAR(20),
    role          VARCHAR(20)  NOT NULL,           -- TOURIST 游客 / ADMIN 平台管理员
    status        INT          NOT NULL DEFAULT 1, -- 1 正常 0 禁用
    preference_tags VARCHAR(255),                  -- 兴趣标签，逗号分隔：自然风光,人文历史
    pace          VARCHAR(20),                     -- 行程节奏：relaxed 轻松 / normal 适中 / packed 紧凑
    crowd         VARCHAR(20),                     -- 出行人群：solo 独行 / couple 情侣 / family 家庭 / kids 亲子 / elderly 带老人
    diet_taboo    VARCHAR(255),                    -- 饮食禁忌
    created_at    TIMESTAMP    DEFAULT CURRENT_TIMESTAMP,
    updated_at    TIMESTAMP    DEFAULT CURRENT_TIMESTAMP
);
CREATE UNIQUE INDEX IF NOT EXISTS uk_user_username ON t_user (username);

-- 2. 目的地城市表
CREATE TABLE IF NOT EXISTS t_city (
    id         BIGINT AUTO_INCREMENT PRIMARY KEY,
    name       VARCHAR(50)  NOT NULL,
    province   VARCHAR(50),
    intro      VARCHAR(1000),
    cover_img  VARCHAR(255),
    tags       VARCHAR(255),                       -- 城市标签：美食,历史,自然
    season     VARCHAR(100),                       -- 适宜季节
    lat        DOUBLE,
    lng        DOUBLE,
    sort_no    INT DEFAULT 0,
    status     INT DEFAULT 1,                      -- 1 上架 0 下架
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- 3. 景点表
CREATE TABLE IF NOT EXISTS t_spot (
    id             BIGINT AUTO_INCREMENT PRIMARY KEY,
    city_id        BIGINT NOT NULL,
    name           VARCHAR(100) NOT NULL,
    intro          VARCHAR(2000),
    open_time      VARCHAR(100),                   -- 开放时间，如 08:00-17:30
    ticket_price   DECIMAL(10,2) DEFAULT 0,        -- 门票价格（元）
    suggest_minutes INT DEFAULT 90,                -- 建议游玩时长（分钟）
    per_capita     DECIMAL(10,2) DEFAULT 0,        -- 人均消费
    tags           VARCHAR(255),                   -- 标签：自然风光,亲子,夜景
    season         VARCHAR(100),                   -- 适宜季节
    crowd          VARCHAR(255),                   -- 适宜人群
    lat            DOUBLE,
    lng            DOUBLE,
    img            VARCHAR(255),
    sort_no        INT DEFAULT 0,
    status         INT DEFAULT 1,                  -- 1 上架 0 下架
    created_at     TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX IF NOT EXISTS idx_spot_city ON t_spot (city_id);

-- 4. 美食店铺表（模块5 美食清单用）
CREATE TABLE IF NOT EXISTS t_food_shop (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    city_id     BIGINT NOT NULL,
    name        VARCHAR(100) NOT NULL,
    dish        VARCHAR(255),                      -- 招牌菜
    per_capita  DECIMAL(10,2) DEFAULT 0,
    address     VARCHAR(255),
    open_time   VARCHAR(100),
    tags        VARCHAR(255),
    lat         DOUBLE,
    lng         DOUBLE,
    status      INT DEFAULT 1
);
CREATE INDEX IF NOT EXISTS idx_food_city ON t_food_shop (city_id);

-- 5. 住宿区域表
CREATE TABLE IF NOT EXISTS t_hotel_zone (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    city_id     BIGINT NOT NULL,
    name        VARCHAR(100) NOT NULL,
    price_level VARCHAR(20),                       -- 经济 / 舒适 / 高档
    avg_price   DECIMAL(10,2) DEFAULT 0,           -- 人均每晚价格
    intro       VARCHAR(1000),
    lat         DOUBLE,
    lng         DOUBLE,
    status      INT DEFAULT 1
);

-- 6. 交通方式表
CREATE TABLE IF NOT EXISTS t_transport (
    id         BIGINT AUTO_INCREMENT PRIMARY KEY,
    city_id    BIGINT NOT NULL,
    type       VARCHAR(20) NOT NULL,               -- 地铁 / 公交 / 打车 / 步行
    name       VARCHAR(100),
    price_desc VARCHAR(255),
    avg_speed  INT DEFAULT 20,                     -- 速度 km/h，用于估算通勤时间
    status     INT DEFAULT 1
);

-- 7. 行程方案表
CREATE TABLE IF NOT EXISTS t_plan (
    id               BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id          BIGINT NOT NULL,
    title            VARCHAR(100) NOT NULL,
    city_id          BIGINT NOT NULL,
    from_city        VARCHAR(60),                  -- 出发地（用户自己填，平台不查大交通）
    start_date       DATE,
    days             INT DEFAULT 1,
    people           INT DEFAULT 1,
    budget_total     DECIMAL(10,2) DEFAULT 0,
    budget_ticket    DECIMAL(10,2) DEFAULT 0,
    budget_food      DECIMAL(10,2) DEFAULT 0,
    budget_hotel     DECIMAL(10,2) DEFAULT 0,
    budget_transport DECIMAL(10,2) DEFAULT 0,
    pace             VARCHAR(20),
    tags             VARCHAR(255),
    status           VARCHAR(20) DEFAULT 'DRAFT',  -- DRAFT 草稿 / CONFIRMED 已确定
    is_template      INT DEFAULT 0,                -- 1 是模板
    source           VARCHAR(20) DEFAULT 'MANUAL', -- AI 自动生成 / MANUAL 手工
    reason           VARCHAR(1000),                -- 生成依据说明，行程页顶部展示
    generate_millis  BIGINT DEFAULT 0,             -- 这次生成花了多少毫秒
    created_at       TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at       TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX IF NOT EXISTS idx_plan_user ON t_plan (user_id);

-- 8. 行程每日表
CREATE TABLE IF NOT EXISTS t_plan_day (
    id        BIGINT AUTO_INCREMENT PRIMARY KEY,
    plan_id   BIGINT NOT NULL,
    day_index INT NOT NULL,                        -- 第几天，从 1 开始
    plan_date DATE,
    note      VARCHAR(500)
);
CREATE INDEX IF NOT EXISTS idx_day_plan ON t_plan_day (plan_id);

-- 9. 行程节点表（一条记录 = 某天的一个景点安排）
CREATE TABLE IF NOT EXISTS t_plan_item (
    id               BIGINT AUTO_INCREMENT PRIMARY KEY,
    plan_id          BIGINT NOT NULL,
    day_index        INT NOT NULL,
    seq              INT NOT NULL,                 -- 当天内顺序，从 1 开始
    spot_id          BIGINT,                       -- 关联景点；午餐/晚餐这类节点没有景点，为 NULL
    spot_name        VARCHAR(120),                 -- 节点名字；景点走 join 取，餐饮节点存店名
    start_time       VARCHAR(10),                  -- 09:00
    end_time         VARCHAR(10),                  -- 11:30
    duration_minutes INT DEFAULT 90,
    transport_mode   VARCHAR(20),                  -- 从上一个点过来的交通方式
    transport_minutes INT DEFAULT 0,
    locked           INT DEFAULT 0,                -- 1 锁定（重新生成时不动它）
    remark           VARCHAR(500)
);
CREATE INDEX IF NOT EXISTS idx_item_plan ON t_plan_item (plan_id, day_index);

-- 10. 分享链接表（模块7）
CREATE TABLE IF NOT EXISTS t_share (
    id         BIGINT AUTO_INCREMENT PRIMARY KEY,
    plan_id    BIGINT NOT NULL,
    token      VARCHAR(64) NOT NULL,
    permission VARCHAR(10) NOT NULL DEFAULT 'READ', -- READ 只读 / EDIT 可编辑
    created_by BIGINT NOT NULL,
    expire_at  TIMESTAMP,
    status     INT DEFAULT 1,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);
CREATE UNIQUE INDEX IF NOT EXISTS uk_share_token ON t_share (token);

-- 11. 协作成员表（模块7）
CREATE TABLE IF NOT EXISTS t_plan_member (
    id         BIGINT AUTO_INCREMENT PRIMARY KEY,
    plan_id    BIGINT NOT NULL,
    user_id    BIGINT NOT NULL,
    role       VARCHAR(20) DEFAULT 'EDITOR',       -- OWNER / EDITOR / VIEWER
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- 12. 留言表（模块7）
CREATE TABLE IF NOT EXISTS t_comment (
    id         BIGINT AUTO_INCREMENT PRIMARY KEY,
    plan_id    BIGINT NOT NULL,
    user_id    BIGINT NOT NULL,
    content    VARCHAR(1000) NOT NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- 13. 行程版本表（模块7 历史版本）
CREATE TABLE IF NOT EXISTS t_plan_version (
    id            BIGINT AUTO_INCREMENT PRIMARY KEY,
    plan_id       BIGINT NOT NULL,
    version_no    INT NOT NULL,
    snapshot_json CLOB,
    created_by    BIGINT,
    created_at    TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- 14. 打包清单表（模块6）
CREATE TABLE IF NOT EXISTS t_packing_item (
    id         BIGINT AUTO_INCREMENT PRIMARY KEY,
    plan_id    BIGINT NOT NULL,
    user_id    BIGINT NOT NULL,
    category   VARCHAR(20) NOT NULL,               -- 证件 / 衣物 / 电子设备 / 药品 / 洗漱 / 杂物
    name       VARCHAR(100) NOT NULL,
    checked    INT DEFAULT 0,
    sort_no    INT DEFAULT 0
);

-- 15. 打包模板表（模块6）
CREATE TABLE IF NOT EXISTS t_packing_template (
    id         BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id    BIGINT NOT NULL,
    name       VARCHAR(100) NOT NULL,
    items_json CLOB,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- 16. 收藏表（模块1）
CREATE TABLE IF NOT EXISTS t_favorite (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id     BIGINT NOT NULL,
    target_type VARCHAR(20) NOT NULL,              -- SPOT / PLAN / FOOD
    target_id   BIGINT NOT NULL,
    created_at  TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- 17. 行程评价表（模块9）
CREATE TABLE IF NOT EXISTS t_feedback (
    id         BIGINT AUTO_INCREMENT PRIMARY KEY,
    plan_id    BIGINT,
    user_id    BIGINT,
    rating     INT DEFAULT 5,
    content    VARCHAR(1000),
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- 18. 统计事件表（模块9）
CREATE TABLE IF NOT EXISTS t_stat_event (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    event_type  VARCHAR(50) NOT NULL,              -- VIEW_SPOT / GEN_PLAN / SAVE_CLEAN / FEEDBACK
    target_id   BIGINT,
    user_id     BIGINT,
    created_at  TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- 19. 操作日志表（管理员留痕，模块1/10）
CREATE TABLE IF NOT EXISTS t_operation_log (
    id         BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id    BIGINT,
    username   VARCHAR(50),
    action     VARCHAR(100),
    detail     VARCHAR(1000),
    ip         VARCHAR(50),
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- 20. 接口配置表（模块10：AI / 地图 / 天气 接口配置）
CREATE TABLE IF NOT EXISTS t_api_config (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    config_key  VARCHAR(100) NOT NULL,
    config_value VARCHAR(500),
    remark      VARCHAR(255),
    updated_at  TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);
CREATE UNIQUE INDEX IF NOT EXISTS uk_config_key ON t_api_config (config_key);

-- 21. 内容审核表（模块10：不当内容待审）
CREATE TABLE IF NOT EXISTS t_audit_record (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    target_type VARCHAR(20) NOT NULL,              -- COMMENT / PLAN / FEEDBACK
    target_id   BIGINT NOT NULL,
    content     VARCHAR(1000),
    reason      VARCHAR(255),
    status      VARCHAR(20) DEFAULT 'PENDING',     -- PENDING / PASSED / REJECTED
    created_at  TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);
