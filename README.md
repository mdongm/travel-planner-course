# 旅行方案智能规划平台

《Web 全栈开发综合设计》课程设计项目。面向自助旅行场景：用户填写出发地、日期、天数、人数、预算和偏好，平台自动生成逐日行程，给出景点顺序、交通方式与通勤耗时、就餐推荐、住宿区域建议和预算分配；行程可交互修改（拖拽排序、增删、替换、锁定后重新生成），并能生成美食清单、出行贴士、打包清单，支持分享协作、地图查看、数据统计和管理员后台。

---

## 技术栈

| 层 | 选型 | 说明 |
|---|---|---|
| 语言 / 运行时 | Java 17（JDK 17 及以上，本机用 JDK 21 验证） | |
| 后端框架 | Spring Boot 3.3.5 | Spring MVC + 内嵌 Tomcat |
| 数据访问 | Spring JdbcTemplate + 手写 SQL | 不引 MyBatis，SQL 全部可见、可直接改 |
| 数据库 | H2（默认，免安装）／ MySQL 8（可选） | 建表脚本为同一份 `schema.sql` |
| 密码加密 | spring-security-crypto 的 BCryptPasswordEncoder | 只引 crypto 模块，不引整套 Spring Security |
| 前端 | 原生 HTML + CSS + JavaScript（fetch） | 无框架、无构建步骤，双击即可看懂 |
| 地图 | 页面内 SVG 自绘 | 见下方「外部接口」说明 |

---

## 快速开始（Windows）

### 前置条件

- **JDK 17 或更高**（命令行执行 `java -version` 能看到版本号）
- **Maven 3.6+**（执行 `mvn -v`；用 IntelliJ IDEA 的话自带 Maven，可跳过）
- 首次构建需要联网（下载依赖）

### 方式一：打包后直接运行（推荐演示时用）

```powershell
cd E:\DSH2\travel-planner
mvn -DskipTests package
```

构建成功后在项目根目录双击 **`启动.bat`**，或在命令行执行：

```powershell
java -jar target/travel-planner-1.0.0.jar --spring.datasource.url="jdbc:h2:mem:travel;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1"
```

浏览器打开 <http://127.0.0.1:8080>。

> `启动.bat` 用的是**内存数据库**：每次启动自动建表并写入成都、西安两个城市的演示数据，关掉窗口数据就清空。答辩演示时每次都是干净数据，不会出现上一位同学留下的垃圾行程。

### 方式二：在 IntelliJ IDEA 里运行（开发时用）

1. IDEA 打开 `E:\DSH2\travel-planner` 目录，等它自动导入 Maven 依赖
2. 运行 `src/main/java/com/travel/TravelPlannerApplication.java` 的 `main` 方法
3. 这种方式默认用**文件数据库**（`data/travel.mv.db`），数据会保留

### 演示账号

| 角色 | 用户名 | 密码 | 能看到什么 |
|---|---|---|---|
| 平台管理员 | `admin` | `admin123` | 全部功能 + 管理后台 `/admin.html` |
| 普通用户 | `demo` | `demo123` | 除管理后台外的全部功能 |

账号由 `DataInitializer` 在数据库为空时自动创建，无需手工执行 SQL。

---

## 十个模块在哪里

| 模块 | 页面 | 访问地址 |
|---|---|---|
| 1 用户与角色权限 | `login.html`、`profile.html` | `/login.html`、`/profile.html` |
| 2 目的地与资源库 | `index.html`、`city.html` | `/index.html`、`/city.html?id=1` |
| 3 智能行程生成 | `plan-new.html` | `/plan-new.html` |
| 4 交互式行程编辑 | `plan.html` | `/plan.html?id=1` |
| 5 美食清单与出行贴士 | `foods.html` | `/foods.html?planId=1` |
| 6 打包清单生成 | `packing.html` | `/packing.html?planId=1` |
| 7 行程管理与协作 | `my-plans.html`、`share.html` | `/my-plans.html`、`/share.html?planId=1` |
| 8 地图与路线可视化 | `map.html` | `/map.html?planId=1` |
| 9 数据统计与内容运营 | `stats.html` | `/stats.html` |
| 10 平台管理员后台 | `admin.html` | `/admin.html`（需 admin 登录） |

> 页面里的 `id=1` / `planId=1` 是演示数据里第一条行程的编号。先生成一次行程，再用「我的行程」点进去，地址会自动带上正确的编号。

---

## 目录结构

```
travel-planner/
├── pom.xml                     Maven 配置（依赖、插件、编译版本）
├── maven-settings.xml          阿里云镜像配置（加速依赖下载）
├── 启动.bat                    Windows 一键启动脚本（内存数据库）
├── src/main/java/com/travel/
│   ├── TravelPlannerApplication.java   启动类
│   ├── common/                 统一返回体、异常处理、登录上下文、拦截器、XSS 工具
│   ├── config/                 Web 配置（拦截器注册）、演示数据初始化
│   ├── controller/             12 个 Controller，按模块拆分接口
│   ├── dao/                    JdbcTemplate 数据访问，SQL 全在这里
│   ├── model/                  21 个实体类（手写 getter/setter）
│   └── service/                业务逻辑（行程生成算法、权限校验、分享、统计等）
├── src/main/resources/
│   ├── application.yml         主配置（端口、数据库、上传目录、天气额度）
│   ├── application-mysql.yml   切 MySQL 用的配置
│   ├── sql/schema.sql          建表脚本（21 张表，H2 与 MySQL 通用）
│   └── static/                 13 个页面 + css/style.css + js/app.js
├── src/test/java/              20 个单元测试
└── README.md
```

---

## 关于外部接口：哪些是真的，哪些是演示数据

课程评分里最容易被问的就是这句，所以写清楚，**不把模拟说成真实调用**。

| 能力 | 现状 | 说明 |
|---|---|---|
| 天气 | **真实调用** | 优先请求国内天气网免费接口（按城市代码），拿不到再试 Open-Meteo。两个都失败时退回演示文案，并在接口和页面上标记 `weatherReal=false`，页面会显示橙色提示「演示数据，未接真实天气」。每天最多 200 次调用，超出后当天改用演示文案（后台「地图 / 天气接口配置」可看已用次数）。 |
| 地图 | **页面内自绘** | 用 SVG 把经纬度按范围投影成简图，画景点、住宿区域和按天的连线，并列出直线距离与估算通勤时间。**没有接入高德/百度等真实地图 SDK**，接口里 `mapProvider` 字段如实返回「SVG 简图（未接真实地图 SDK）」。 |
| 行程生成 | **本地规则算法** | 按偏好标签打分排序、按节奏决定每天几个景点、同天按距离就近排序、生成时间轴与四块预算。**没有调用大模型**（按指导老师要求，AI 服务这部分不做）。接口返回的 `source` 字段为 `RULE`。 |
| 美食 / 景点数据 | **演示数据** | 成都、西安两个城市的景点、餐馆、住宿区、交通方式是内置的示例数据（店名用真实品牌、票价为常见参考价），不是从某个开放数据集抓取的。 |

---

## 数据库

默认用 H2，**不需要安装任何数据库**。

- 内存模式（启动.bat）：关掉就清空
- 文件模式（IDEA 里跑）：数据存在 `data/travel.mv.db`
- H2 控制台：<http://localhost:8080/h2-console>，JDBC URL 填 `jdbc:h2:file:./data/travel`（或内存模式对应地址），用户名 `sa`，密码留空

**切换到 MySQL 8：**

1. 先建库：执行 `src/main/resources/sql/mysql-init.sql`（只建库，表由程序启动时自动建）
2. 改 `src/main/resources/application-mysql.yml` 里的用户名和密码
3. 启动时加参数：`--spring.profiles.active=mysql`

> MySQL 分支的配置和建表脚本已经写好并做过加载验证，但**没有在真实 MySQL 实例上跑过**（当时机器上的 MySQL 是 5.5，且 root 密码不可得）。

---

## 测试

```powershell
mvn test
```

20 个单元测试，覆盖：

- `ItineraryGeneratorTest`（6）：每天都有景点和午晚饭、同一天时间不重叠、预算四块相加正确、超预算会提示、景点为空会报错、偏好标签影响选点
- `XssUtilTest`（6）：脚本标签识别、危险属性识别、正常文本不误判、转义、手机号打码
- `AuthInterceptorTest`（3）：普通用户访问管理员接口被拒、未登录被拒、放行时能取到用户；三个用例都验证了拦截后线程上下文被清理
- `ValuesTest`（5）：前端传来的布尔值兼容 `true` / `1` / `"yes"`

---

## 已知限制

如实写在前面，避免验收时被当成"藏起来的问题"：

1. **浏览器交互只做过接口层验证**。拖拽排序、弹窗选景点、复制分享链接、星级评分、日历视图切换、文件下载这些，后端接口全部实测通过，但开发环境没有可用的无头浏览器，**页面上的点击过程没有自动化验证**。
2. **地图是示意图，不是导航**。只算直线距离和粗略通勤时间，不返回真实路径规划。
3. **天气有每日调用上限**（默认 200 次），超出后当天降级为演示文案。
4. 分享链接支持「只读」和「可编辑」两种权限；只读链接不能加入协作，也不能写入。
5. 演示数据只有成都、西安两个城市，每城 13 个景点。

---

## 完成度自评

- 十个模块的功能按「基础但完整」实现：没有伪代码、没有空接口、没有只有按钮没有逻辑的页面
- 安全项：BCrypt 存密码、CSRF 令牌校验、按注解做角色权限、前端统一转义 + 后端入库前转义、上传文件白名单校验
- 代码面向大二学生：不用 Lombok、不引中间件，SQL 与页面逻辑都摆在明面上

课程设计说明书、答辩提纲等材料另附。
