# 本枢 · OntoAxis

连接数据、知识与行动。以本体对象、关联和动作为核心，将数据接入、清洗、数据集、函数、自动化、知识与 AI 组合为可执行业务系统。

当前已实现 Keycloak 登录/退出、首次管理员初始化、工作台、角色授权与成员配置、菜单管理、操作类型、字典管理及系统参数。业务功能覆盖数据接入与加工、本体对象和关联、动作、Logic 函数、自动化与审批。基础配置见[角色和菜单管理](docs/design/access-menu-implementation.md)及[字典与系统参数](docs/design/dictionary-parameters.md)。
前端 Vue 与后端 Spring Boot 独立构建、独立部署；Nginx 提供静态页面并代理后端接口，浏览器保持同源访问。

## 环境

- JDK 25、Maven 3.9+；backend/pom.xml 固定 Spring Boot 4.2.0，受管依赖随 BOM。
- Node.js 24、pnpm 11.9.0；前端直接依赖精确锁定，安装使用 pnpm-lock.yaml。
- PostgreSQL 18、Keycloak、Trino、Neo4j 的本地部署见 [部署说明](docker-compose/README.md)。数据库扩展与应用集成仍需分别验证。

## 源码目录

```text
ontoaxis/
├── backend/             Maven 父工程、ont-* 模块与 app
├── frontend/            pnpm workspace、apps 与 packages
├── docker-compose/      基础服务部署
├── docs/                需求、设计、规范与决策
├── scripts/             项目级检查
└── README.md
```

前后端源码、构建和部署独立；后端保持模块化单体。部署决定见 [ADR-0012](docs/adr/0012-separate-frontend-backend-deployment.md)。

## 运行架构

下图对应前后端独立部署结构。实线表示已有的访问或认证链路，虚线表示尚待业务实现接通的数据链路；基础服务能启动不代表这些业务能力已完成。

```mermaid
flowchart LR
    browser["浏览器"] -->|"页面 / API / 登录回调"| nginx["前端 Nginx<br/>静态 dist + 同源反向代理"]
    nginx -->|"API / OAuth2 / 退出"| app["后端 Spring Boot<br/>app 装配的模块化单体"]
    browser -->|"登录页面"| keycloak["Keycloak<br/>组织身份认证"]
    app -->|"OIDC 授权码换取令牌 / 身份校验"| keycloak
    keycloak -->|"身份数据"| identity["PostgreSQL<br/>keycloak 库"]
    app -->|"初始化 / 角色授权 / 菜单配置"| business["PostgreSQL<br/>ontoaxis 库"]
    app -.->|"对象实例与关联读写、统一查询"| business
    app -.->|"首期轻量级关系投影与路径查询"| neo4j["Neo4j"]
    app -.->|"取数与跨源查询"| trino["Trino"]
    trino -.-> sources["外部数据源"]
```

两个 PostgreSQL 逻辑库位于同一实例，以独立账号隔离。前端不直接连接数据库或持有 Keycloak client secret；登录由后端 OAuth2 Client 完成。
本地开发使用 Vite 代理代替 Nginx，完整部署与身份链路见[独立部署说明](docs/design/separate-deployment.md)和[登录设计](docs/design/login-implementation.md)。

## 后端模块

| 模块 | 职责 |
|---|---|
| ont-core | 基础契约、JPA/jOOQ仓储与通用事件 |
| ont-web | 通用HTTP适配、响应、异常处理、登录协议与权限注解扫描 |
| ont-access | 登录接入、权限上下文、请求拦截与数据范围执行 |
| ont-basic-service | 角色、授权配置、身份显示映射、菜单、字典、参数与通知 |
| ont-basic-web | 基础业务Controller、请求与响应VO及HTTP适配 |
| ont-dataconnection | 数据连接、采集与受控执行 |
| ont-pipeline | 清洗规则、转换与质量 |
| ont-dataset | [逻辑数据集](docs/design/logical-datasets-and-object-storage.md)的输出结构、参数化 SQL、定义版本和按需查询 |
| ont-object | 对象实例同步与存储、关联、动作与统一查询，PG 为主，首期纳入[轻量级图投影](docs/design/object-query-and-graph-projection.md) |
| ont-logic | 业务函数 |
| ont-automation | 自动化、审批请求与待办 |
| ont-wiki | 独立知识生命周期与检索 |
| ont-workshop | 业务应用与页面配置 |
| ont-aip | 模型编排与工具适配 |

后端项目版本统一由 backend/pom.xml 的 revision 属性定义，默认 0.1.0-SNAPSHOT；子模块父版本及内部依赖均引用 ${revision}。
可从根目录运行 `mvn -f backend/pom.xml "-Drevision=0.2.0-SNAPSHOT" package` 临时覆盖，第三方依赖及插件版本仍按原有 BOM/精确锁定规则管理。

app是唯一启动装配模块。ont-basic是仅聚合的Maven工程，包含ont-basic-service和ont-basic-web。core提供Spring/JPA/jOOQ基础能力，web提供HTTP支持；基础服务不依赖web，业务模块禁止跨模块查表或引用实现。完整边界见[模块拆分决策](docs/adr/0037-core-web-basic-modules.md)。

### 后端依赖图

箭头表示Maven直接依赖。业务模块的core/web共同依赖在此统一说明，图中仅补画主要业务依赖。基础服务只依赖core；基础Web依赖基础服务与通用Web；app汇总装配所有运行模块。
这些是当前 POM 声明，不表示对应业务已实现，也不允许跨模块访问私有实现或数据表。

```mermaid
flowchart TB
    app["app"] --> core["ont-core"]
    app --> web["ont-web"]
    app --> access["ont-access"]
    app --> basicWeb["ont-basic-web"]
    basicWeb --> system
    basicWeb --> web
    app --> connection
    app --> pipeline
    app --> dataset
    app --> object
    app --> logic
    app --> automation
    app --> wiki
    app --> workshop
    app --> aip
    web --> core
    access --> core
    access --> web

    system["ont-basic-service"]
    system --> core
    connection["ont-dataconnection"]
    pipeline["ont-pipeline"] --> system
    pipeline --> connection
    dataset["ont-dataset"] --> connection
    dataset --> pipeline
    object["ont-object"] --> system
    object --> dataset
    logic["ont-logic"] --> object
    automation["ont-automation"] --> system
    automation --> object
    automation --> logic
    wiki["ont-wiki"] --> object
    wiki --> logic
    workshop["ont-workshop"] --> system
    workshop --> connection
    workshop --> pipeline
    workshop --> dataset
    workshop --> object
    workshop --> logic
    workshop --> automation
    workshop --> wiki
    aip["ont-aip"] --> object
    aip --> logic
    aip --> automation
    aip --> wiki
```

## 前端模块

前端采用 pnpm workspace：`apps/ontoaxis-web` 是唯一应用入口，`packages/` 包含 4 个平台包和 11 个业务包。
业务包公开入口为各自的 `src/index.ts`，由应用组合；业务包之间不互相依赖。

| 应用 / 平台包 | 职责与当前状态 |
|---|---|
| `apps/ontoaxis-web`（`@ontoaxis/app`） | Vue 应用与 Vite 构建入口；组合登录、工作台、角色/菜单路由及模块注册 |
| `@ontoaxis/contract` | OpenAPI / JSON Schema 生成契约；已提供当前会话类型，不手写后端 DTO 副本 |
| `@ontoaxis/web` | 请求调用器、错误处理、登录/退出导航与模块注册契约 |
| `@ontoaxis/ui` | 共用列表、表格、管理弹窗、图标与权限交互 |
| `@ontoaxis/renderer` | 配置驱动的页面/控件渲染能力，当前为空导出骨架 |

| 业务包 | 职责 |
|---|---|
| `@ontoaxis/access` | 登录、当前用户、退出及本人有效权限查询 |
| `@ontoaxis/basic` | 角色、授权、成员、数据范围配置、菜单、操作类型、字典与系统参数 |
| `@ontoaxis/dataconnection` | 数据连接与接入 |
| `@ontoaxis/pipeline` | 清洗规则、转换与质量 |
| `@ontoaxis/dataset` | 数据集结构与 SQL、定义发布及按需预览 |
| `@ontoaxis/object` | 对象类型、关联类型、动作类型及对象操作 |
| `@ontoaxis/logic` | 函数目录、分步调试、单元测试与版本执行 |
| `@ontoaxis/logic` | 业务函数与执行交互 |
| `@ontoaxis/automation` | 自动化、审批与待办 |
| `@ontoaxis/wiki` | 知识编辑、治理与检索 |
| `@ontoaxis/workshop` | 业务页面与应用配置 |
| `@ontoaxis/aip` | AI 交互与工具协作 |

access提供登录及本人权限查询，basic提供角色/成员/授权、数据范围配置和菜单管理；app 组合工作台与受控路由。其他业务包仍为模块骨架，表中职责表示后续功能归属；实例、字段和数据范围授权仍按设计逐模块实现。

### 前端依赖图

箭头表示 workspace 内部直接依赖，省略 Vue、Element Plus 等第三方包。图中的“11 个业务包”为上表业务包的集合，每个业务包当前均声明依赖四个基础包；`app` 直接依赖全部 15 个包。

```mermaid
flowchart TB
    app["@ontoaxis/app<br/>应用装配入口"] --> modules["11 个业务包<br/>access / basic / dataconnection / pipeline / dataset<br/>object / logic / automation / wiki / workshop / aip"]
    app --> contract["@ontoaxis/contract"]
    app --> web["@ontoaxis/web"]
    app --> ui["@ontoaxis/ui"]
    app --> renderer["@ontoaxis/renderer"]
    modules --> contract
    modules --> web
    modules --> ui
    modules --> renderer
    web --> contract
```

前后端通过 HTTP 与生成契约协作，不存在 Java 模块对前端源码包的构建依赖。前端类型来源为 `docs/contracts/session.openapi.json` 与 `management.openapi.json`，统一通过 `pnpm --dir frontend generate:contract` 生成到 contract 包。

## 开发与构建

以下命令除明确 cd 外均从仓库根目录执行。确认 JAVA_HOME 指向 JDK25，并检查 mvn -v 输出。

```powershell
mvn -f backend/pom.xml clean verify
cd frontend
pnpm install --frozen-lockfile
pnpm dev
```

前端有 4 个平台包和 11 个业务包，业务包之间无依赖；app 组合模块注册入口。
前端构建：`pnpm --dir frontend build`，产物为 `frontend/apps/ontoaxis-web/dist`，由独立 Nginx 托管。

后端独立打包（仓库根目录执行，不需要前端依赖）：

```powershell
mvn -f backend/pom.xml clean verify
```

后端产物为 backend/app/target/ontoaxis-app.jar，不包含前端资源；Maven 不调用 pnpm。独立 Dockerfile、Compose 与发布步骤见[独立部署说明](docs/design/separate-deployment.md)。

## 本机配置

从仓库根目录启动时，Spring Boot 自动加载 `config/application.properties`。登录、身份目录、文件存储、数据源和开发日志配置统一在此维护。该文件由 Git 忽略，部署环境可直接注入环境变量。

升级时，若原来的 `.local/application.properties` 仍在，请将其迁移到 `config/application.properties`。若目标文件已存在，按需合并，保留已有凭据。更早版本分散在 `.local` 下的 `application-login.properties`、`application-files.properties`、`application-sources.properties` 也合并到新文件。旧路径不再加载。

### 开发日志

从[本机配置模板](backend/config/application-initialization.properties.example)创建配置后，重启后端即可看到 `io.ontoaxis` 的 TRACE 日志及控制台高亮，无需切换 Spring profile。已有 `config/application.properties` 可补入以下配置。

```properties
logging.level.io.ontoaxis=TRACE
spring.output.ansi.enabled=always
ontoaxis.logging.masking-enabled=false
```

本机模板默认关闭字段脱敏，便于核对[数据库试连输入、解析地址和拒绝原因](docs/design/data-sources.md#试连日志排查)。主机、账号等信息会进入控制台及已启用的文件日志。分享日志前检查内容。需要恢复脱敏时设置 `ontoaxis.logging.masking-enabled=true` 并重启。部署默认开启脱敏，请勿将本机配置带到部署环境。

根日志级别保持 INFO。控制台显示完整类名，WARN 为黄色，ERROR 为红色。终端显示转义字符时将 `always` 改为 `never`，或用 `detect` 自动检测。文件日志使用纯文本。未加载本机配置的部署默认使用 INFO 和 `detect`。

## 首次管理员初始化

参考文件：[backend/config/application-initialization.properties.example](backend/config/application-initialization.properties.example)。
从仓库根目录执行，不覆盖已有本机配置：

```powershell
New-Item -ItemType Directory -Force config | Out-Null
if (-not (Test-Path config/application.properties)) {
    Copy-Item backend/config/application-initialization.properties.example config/application.properties
}
```

编辑 `config/application.properties`：填写 OIDC client secret 及初始管理员用户名；本地业务 PostgreSQL 默认密码为 `123456789`，密码不同再通过环境变量或本机配置覆盖，不需要复制用户 ID。已有本机配置请合并初始化开关、用户名和数据库连接项，不覆盖原有 secret。
示例的 Keycloak 地址为 localhost:18080/realms/ontoaxis；应用端口8082；Keycloak须登记对应登录/退出回调。

角色成员和数据权限另需[配置 Keycloak 只读目录客户端](docs/design/identity-platform-directory.md)。将 [配置示例](backend/config/application-identity-directory.properties.example) 合并到本机配置，在环境中提供独立的客户端 ID 和密钥。当前 Realm 的所有群组按层级作为部门，无需指定根群组或预先导入用户。
真实配置被忽略，模板不含真实账户密码或secret；用户密码只在 Keycloak 登录页面输入。

完成后端构建后，从仓库根启动；前端另用 Vite 运行：

```powershell
java -jar backend/app/target/ontoaxis-app.jar
```

另外执行 `pnpm --dir frontend dev`，访问 Vite 终端显示的地址（当前 http://localhost:5175）。IDE 后端设置仓库根目录为 Working directory，使用正常数据库模式，无需设置 Active profiles。后端 8082 不再提供前端静态页面。
配置项来源、Keycloak client 设置及排错见[登录实现说明](docs/design/login-implementation.md)。
首次登录时以数据库状态行判断是否初始化，匹配管理员用户名后原子绑定稳定身份、写入审计并标记完成；见[系统初始化说明](docs/design/system-initialization.md)。
本地登录与管理功能统一连接业务 PostgreSQL，使用上述初始化配置模板；不要将本地 HTTP 配置用于生产。
登录后通过顶部“系统设置”或左下“设置”进入角色与菜单配置；仅登录白名单不授予配置权限，首次管理员须按上面的初始化配置重新登录完成绑定。

正常数据库模式已开放受权限保护的角色、授权、成员与菜单管理；外部 JWT/PAT 及未实现业务接口继续默认拒绝。

## 对象和关联同步

在「本体管理 → 关联类型」创建[双向关联](docs/requirements/link-types.md)。先同步两端对象，再预览匹配结果并同步关联。在对象浏览器中查看关联对象和关系图。

对象和关联同步的总行数及批大小在 [application.yaml](backend/app/src/main/resources/application.yaml) 的 `ontoaxis.data-read` 中设置。可在本机 `config/application.properties` 覆盖 `ontoaxis.data-read.max-rows` 和 `ontoaxis.data-read.batch-size`。调大行数时一起检查[质量检查和查询资源限制](docs/requirements/data-build.md#分批读取配置)。

本机启动默认使用 PostgreSQL 查询，启用 Neo4j 见[图投影配置](docker-compose/README.md#对象同步和-neo4j-图投影)。执行集成测试时，`ONTOAXIS_TEST_NEO4J=true` 使用隔离的 Neo4j 容器验证投影重放、重建和固定三跳查询。`ONTOAXIS_TEST_TRINO=true` 使用本机 18081 端口的 Trino 验证关系数据集和分批读取，需要 Docker 可用。

## 动作类型与人工变更

在「本体管理 → 动作类型」选择适用对象和操作规则，设置参数及提交条件并保存。在对象浏览器选择类型或打开对象，先检查变更预览，再提交。指定审核人时，处理人在「动作审核」决定通过或拒绝。配置示例、授权、来源约束和冲突处理见[动作类型与对象变更](docs/design/action-types.md)。

## Workshop 业务应用

进入「Workshop → 业务应用」，可从空白应用开始，也可先发布对象类型，使用「对象分析」或「待办工作台」模板。前者选择分组属性，后者选择同类型的处理动作。左侧管理页面、分区与变量，在分区内添加组件，选中组件后在右侧配置绑定。

在分区点击加号搜索组件。以订单分析为例，添加对象选择器，把候选集合设为「订单」，再建同类型集合「已选订单」作为输出。将对象列表、透视表和饼图都绑定到「已选订单」，在预览中跨页选择订单，按状态查看数量或按金额求和。清空后结果为空。新图表统计整个筛选集合，原柱状图仍按当前页统计。

如需联动筛选，在日期组件选「日期范围」并绑定两个字符串变量，选择订单集合和日期属性。添加字符串下拉框，选择固定、变量或对象属性来源，多选时绑定字符串数组。将筛选目标设为订单集合即可同时按日期和选中值过滤。XY 图可以同时展示订单数与金额，也能用状态分段。为图表另选一个同类型的明细集合，点击分组后查看对应明细，再次点击即可清除分组条件。

需要同时看数量和金额时，在 XY 图选择横轴属性，主图层用柱状图按左轴计数，点击「添加图层」，选择金额属性、求和、折线图与右轴。在「坐标轴设置」填写各自的单位并分别设置线性或对数刻度。点击对象集合图层的数据点可筛选该层指定的另一集合。

要按筛选后的订单统计销售额，在 Logic 添加「对象集合」输入并选择订单类型，用「集合三维聚合」按月份分组、按地区分段、对金额求和。发布后在 Workshop 的 XY 图右侧选择「函数聚合」，选定函数版本，把该输入绑定到订单集合变量。保存后预览，改变筛选条件会重算，明细翻页不改变统计范围。参见[集合参数示例](docs/design/logic.md#对象集合入参)。

要叠加计算指标，先在 Logic 用「二维聚合」或「三维聚合」生成分组结果并发布。在 XY 图的图层中选择「函数聚合」，选择已发布函数、绑定输入，再选「散点图」和右轴。保存草稿后点「预览」查看结果。参见[分渠道利润示例](docs/design/logic.md#为-workshop-生成聚合结果)。

需要精确到时刻时，在日期选择器选「日期和时间」和「日期范围」，绑定开始、结束变量及 DATETIME 筛选属性。可指定默认时区并允许查看者切换。初始值写明偏移，例如 `2026-12-18T09:00:00+08:00`。选择起止时刻后点击「应用」，切换时区保留实际时刻。

在布局树添加子分区或浮层，选择抽屉或弹窗并绑定布尔状态变量。可在变量面板设置转换及对象集合运算。选中按钮、表格或动作组件后，在右侧添加事件，拖动卡片调整顺序。例如，给订单表格配置选行事件，打开包含订单详情的抽屉，让两个组件共用同一对象集合。

草稿可预览，保存后可试算绑定的 Logic 函数。发布后从「运行」进入正式版本，选择对象并预览动作，确认后按动作策略提交。回退会生成新的发布版本，保留草稿和已发生的业务操作。应用限本人访问，仍需具备底层资源权限。

参见[功能对照与验收清单](docs/design/workshop-checklist.md)及[编辑器与运行设计](docs/design/workshop.md)。

## Automate 自动化

进入「Automate → 自动化」，选择对象变更、数据集更新、定时触发或定期统计对象集合。可设置冷却窗口，按执行顺序添加 Logic 函数、动作、审批和站内通知。保存并预览草稿后发布启用。在「本体管理 → 审批」分别处理动作审批和自动化审批。

选择带集合参数的 Logic 版本后，可逐项绑定满足条件的对象集合、触发事件的对象或全部可见对象。需要比较审批前后数量时，分别传入触发时的数量和执行时的集合。详见[订单增量示例](docs/design/automate-extensions.md#函数的对象集合入参)。

后台通过 `ontoaxis.tasks.enabled` 启动，批量、租约和重试参数在 `ontoaxis.automation` 下配置。详见[规则配置与失败恢复](docs/design/automate.md)及[定时评估、编排和多级审批示例](docs/design/automate-extensions.md)。

## Logic 函数

从「Logic → 函数」新建草稿，配置输入、计算步骤和输出。在右侧试算并将结果保存为单元测试，再保存草稿、发布并选择固定版本执行。运行历史显示调用来源、耗时和失败位置。计算时限、依赖深度、集合大小、字符总量及并发数在 `application.yaml` 的 `ontoaxis.logic` 下配置。详见[延期风险样例及函数调用契约](docs/design/logic.md)。

## LLM Wiki 知识库

从「LLM Wiki → 知识库」按主题查阅或编写知识。以订单为例，填写逾期口径和来源，关联到期日属性及延期计算函数，提交审核后发布。从业务列表点「相关知识」可反查词条。详见[知识管理](docs/design/wiki.md)。

## AIP Chatbot Studio

在「AIP → AIP Chatbot Studio」新建个人助手。指定模型、指令、可用工具和知识版本，试聊后保存并发布。在 Workshop 添加 AIP Chatbot 组件，或对只读版本启用函数调用。详见[功能对照、操作和权限](docs/design/chatbot-studio.md)。

## 外部工具

MCP 启用、授权与调用示例见[集成文档](docs/design/openapi-agent-integration.md)。默认关闭。发现对象类型、查询可见属性、查看对象、关联、知识、运行标量函数及预检动作均使用已受限的个人或机器凭据，动作预检仅支持个人令牌。

## AIP Logic

从「AIP → AIP Logic」定义文本输入，添加取知识、调用模型或只读函数等步骤，设置返回类型。核对外发范围后试跑，检查每步结果，再保存并发布。详见[AI 函数编排](docs/design/aip-logic.md)。

## AIP 智能助手

进入「AIP → 智能助手」新建会话。可直接检索已发布知识，或显式选择模型，核对本轮问题和引用内容后发送。详见[会话与问答设计](docs/design/aip-chat.md)。

## 前后端分开开发

运行 `pnpm --dir frontend dev`，浏览器统一使用固定开发地址 `http://localhost:5175`，登录发起地址与后端回调均使用 `localhost`，不要混用 `127.0.0.1`，否则会丢失登录会话 Cookie。
在 `config/application.properties` 设置 `ontoaxis.security.login.success-url=http://localhost:5175/`（与前端固定端口保持一致），重启后端后，登录成功会返回 Vite 页面，前端修改实时生效。
不配置该项时返回同源 `/`，适用于生产 Nginx 统一入口；开发时应配置 Vite 返回地址。完整步骤见[登录实现说明](docs/design/login-implementation.md)。

## 代码格式化

```powershell
pnpm --dir frontend format
pnpm --dir frontend format:check
```

初始化 Git 后执行 `pnpm --dir frontend hooks:install`，提交前会格式化暂存的 Java/前端文件、检查暂存源码可读性并执行前端类型检查。
安装依赖时也会自动安装钩子。使用 `pnpm --dir frontend check:readability --review` 查看全量建议。规则、单端命令及 CI 入口见[格式化说明](docs/standards/formatting.md)。

## 模块边界与迁移检查

```powershell
python scripts/check-boundaries.py
python scripts/check-migrations.py
```

第一条命令检查 Maven 和前端包依赖、关键源码引用、Spring 装配、权限入口及事务声明。第二条命令检查 Flyway 迁移脚本。实际代理、授权和数据库回滚行为由后端集成测试验证。

## 已配置与后续验证

基础依赖包括 WebMVC、Validation、Actuator、jOOQ、Flyway、PG Driver、Neo4j Driver、OAuth2 Client/Resource Server。
系统基础数据已接入JPA/Hibernate及Flyway，Hibernate只校验表结构，开发不依赖 basic 的 jOOQ 生成表。jOOQ保留用于数据处理和SQL密集场景；当前未接入Trino等第二DSLContext或图库业务配置，详见[持久化协作设计](docs/design/jpa-jooq-persistence.md)。
会话契约已接入 OpenAPI 类型生成，登录安全链及 Playwright 用例已接入；测试入口见登录实现说明。
Trino JDBC、Spring AI、springdoc、ArchUnit 和静态检查工具在对应 M0 验证/依赖审查后接入。
jCasbin、Flowable 仍是候选，不提前引入。完成构建不等于数据连接、真实登录或 M0 全部验收通过。

## 文档入口

日常任务按[开发 SOP](docs/OntoAxis_开发SOP.md)执行；任务、复查及交付可使用[模板](docs/sop/templates.md)。

- [需求索引](docs/OntoAxis_需求文档.md)
- [技术选型](docs/OntoAxis_技术选型.md)
- [详细设计](docs/design/README.md)
- [编码规范](docs/standards/README.md)
- [交付验收](docs/requirements/delivery.md)

详细边界和待确认事项以项目文档为准；新功能按需读取对应模块需求，不默认加载全部设计。

前端开发端口固定为5175，并启用strictPort；占用时启动直接报错，不自动更换端口。修改端口时须同时修改登录成功返回地址和测试入口，不能仅按终端自动分配的端口访问。

依照[模块拆分决策](docs/adr/0037-core-web-basic-modules.md)，basic 管理授权配置，access 执行访问检查。app 通过 core 中的接口装配两者。角色页面为`/system/roles`，管理API归`/api/system`。

菜单配置采用站内前端路由与统一操作类型，角色按菜单及操作授权。配置数据归 basic，运行时拦截归 access。具体规则见[菜单与操作类型设计](docs/design/operation-type-menu-configuration.md)。

## 接口文档与契约

登录后访问后端 `/swagger-ui/index.html`；OpenAPI 分组为 `/v3/api-docs/session` 和 `/v3/api-docs/management`。设置 `ONTOAXIS_API_DOCS_ENABLED=false` 可关闭在线文档和 UI。

修改接口或 VO 注解后，在项目根目录执行 `pnpm --dir frontend generate:contract`；提交前执行 `pnpm --dir frontend check:contract` 验证 Controller、OpenAPI 快照及前端类型一致。命令不需要运行中的 Keycloak 或业务数据库。详细操作、Swagger UI 的 CSRF 提交及未来 MCP/CLI 接入见[接口文档设计](docs/design/openapi-agent-integration.md)。

## 对象集合与数据血缘

在对象浏览器中[保存筛选条件或选中的对象](docs/design/saved-object-sets.md)，然后在 AIP 中查询，或在 Workshop 和 Automate 中选择固定版本。可对新加入集合的每个订单分别运行函数、发起审批。在[数据血缘](docs/design/workflow-lineage.md)中定位数据集，查看它使用的原始表和依赖它的对象类型与应用。
