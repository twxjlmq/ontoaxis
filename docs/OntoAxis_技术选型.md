---
doc: 本枢（OntoAxis）技术选型
id: ontoaxis-tech-design
version: 2.21
status: 修订基线，待 M0 验证与业务决策
date: 2026-12-18
audience: [开发者, AI 编码代理 Codex / Claude Code]
supersedes: [本体系统工程_技术选型 v1, 公开demo_技术路线 v2, 本文件的 HTML 版本]
---

# 本枢（OntoAxis）技术选型

## 0. 这份文档怎么用

**这是 OntoAxis 技术口径的唯一来源。** HTML 版只作阅读展示，已冻结；任何实现层面的判断以本文件为准，避免两份文档各自漂移。

按需使用：

1. 代码变更先读 §11 的架构边界，再按 AGENTS 的任务入口读取相关章节，无需默认通读 §2—§5。
2. 需求、代码风格、安全性能与交付检查分别使用对应分篇文档；未涉及的模块不加载。
3. 调整选型先核对 §9 与 §5.10 的依据和代价；遇到未定事项只读 §10 的相关条目，阻断相关实现。
4. 文档或解释任务只核对涉及的来源，不机械运行全量构建或加载全部实现规范。

冲突时的优先级：**§11 硬规则 > §2/§3 结构 > §5 组件细节 > §9 历史记录**。

---

编码、命名、设计、安全及性能实现要求见 [编码规范索引](standards/README.md)，按改动范围加载。
本项目不适用 coding-implementation 技能。源码风格采用 Spring Framework / Element Plus 的项目适配基线，
不引入其构建体系或私有组件依赖；决定见 [ADR-0006](adr/0006-coding-standards.md)。

## 1. 项目与约束

### 1.1 一句话

OntoAxis 是一个可执行的本体系统：**把业务里的对象、关联、动作声明成机器能照着判对错的东西**，后端十三个功能与基础模块加一个 app 装配模块构成模块化单体；Vue 前端独立部署。

### 1.2 四个前提（所有技术选择都由它们推出）

| 前提 | 取值 | 它排除了什么 |
|---|---|---|
| 定位 | 对外开源产品 | 不绑内部设施、不用内部中间件 |
| 部署 | 单机私有化，Docker Compose | 不依赖编排平台、不要 K8s 才能跑 |
| 规模 | 对象实例十万级，边百万级 | 不需要分布式组件、不需要分片 |
| 人力 | 一个人开发维护 | 组件数即运维成本，多一个进程就多一份债 |

### 1.3 三条硬约束

- **约束一 · 部署自包含**：Compose 编排基础设施与独立前端/后端。后端保持单 JAR、单进程；前端 Nginx 独立托管 dist 并代理 API/认证路径，浏览器同源访问。不额外增加网关进程。见 [ADR-0012](adr/0012-separate-frontend-backend-deployment.md)。
- **约束二 · 变更入口唯一**。对象及关联的完整事实由 PG 持有。对象模块按命令侧方案提交变更、事件和成功审计。启用 Neo4j 后由投影器异步更新轻量级关系图。
- **约束三 · 组件数即运维成本**：每增加一个常驻组件，必须同时给出健康检查、内存上限、故障降级方式。不是"能少一个就少一个"，而是"加了就得管得住"。

### 1.4 项目标识

| 项 | 值 |
|---|---|
| 中文名称 | 本枢 |
| 英文名称 | OntoAxis |
| 正式名称 | 本枢本体平台｜OntoAxis |
| 定位语 | 连接数据、知识与行动。 |
| 仓库标识（新建工程约定） | `ontoaxis` |
| groupId / 包名 | `io.ontoaxis` / `io.ontoaxis.*` |
| 应用镜像 | `ontoaxis-app` |
| compose 项目名 | `ontoaxis` |
| 许可 | Apache-2.0（Neo4j 为独立进程，GPLv3 不传染） |

---

项目名称与工程标识按 [ADR-0005](adr/0005-project-name-ontoaxis.md) 统一。
上述仓库、包名、镜像与路径是新建工程约定，不表示本地工作区或远程仓库已经更名；
后端 ont-* 模块名、功能边界与单体部署保持不变。

## 2. 架构：模块化开发，单体部署

### 2.1 三句话定死

**代码按模块分，构建成一个包，运行时一个进程。** 模块划分是为了"改一处不牵全身"，不是为了"分头部署"；对外只有一个系统。

### 2.2 拓扑

```mermaid
flowchart TB
  subgraph EXT["① 被接入的源系统（不是本系统资产，不建表/不迁移/不备份）"]
    ERP["ERP · PostgreSQL"]
    PORTAL["供应商门户 · MySQL（仅 demo）"]
    WMS["仓储 · 文件 / HTTP"]
  end

  subgraph SYS["② 本系统（独立前后端镜像 + 四个组件，首期含 Neo4j）"]
    TRINO["Trino coordinator（单节点）<br/>catalog: erp / portal / wms<br/>支持的算子按连接器能力下推，其余由 Trino 执行"]
    APP["ontoaxis-app（一个 jar · 一个进程）<br/>ont-core · ont-web · ont-access · ont-basic-service<br/>ont-dataconnection · ont-pipeline · ont-dataset<br/>ont-object · ont-logic · ont-automation<br/>ont-wiki · ont-workshop · ont-aip<br/>ont-llm · ont-mcp<br/>仅后端代码与依赖"]
    WEB["前端 Nginx · 独立 dist<br/>静态页面 + 同源 API/认证代理"]
    PG[("PostgreSQL 18<br/>类型 / 实例 / 关联 / 事件 / 日志 / 数据集定义 / 词条+pgvector")]
    NEO[("Neo4j 轻量级图投影<br/>实例标识 / 关系 / 必要的索引属性")]
    KC["Keycloak（OIDC）<br/>身份、组、组织与 claims"]
  end

  WEB -->|"API / OAuth2 回调 / 退出"| APP
  ERP --> TRINO
  PORTAL --> TRINO
  WMS --> TRINO
  TRINO -->|"按需查询，分批返回清洗结果"| APP
  APP -->|"对象与关联读写、SQL 查询"| PG
  PG -->|"已提交事件"| APP
  APP -.->|"按需投影与受限路径查询"| NEO
  APP -->|"查词条向量"| PG
  KC -->|"服务端 OIDC 登录；外部 JWT（sub/org/groups/roles）"| APP
```

### 2.3 存储边界（最容易读混的一处）

**部署只使用一个 PostgreSQL 服务实例，业务逻辑库与 Keycloak 身份逻辑库分开、分账号授权。**

- **PostgreSQL 18** —— 一个服务实例承载本枢业务逻辑库 ontoaxis 与隔离的 Keycloak 身份逻辑库 keycloak，分别使用独立账号；本枢事实、配置、任务、数据集定义和知识归业务库，身份库仅由 Keycloak 受支持接口维护，见 [ADR-0009](adr/0009-compose-postgresql18.md)。
- **Neo4j** 首期接入对象关系查询，保存实例节点和关联边的轻量级投影。完整对象属性、关联事实和查询基线留在 PG，详见 [ADR-0042](adr/0042-lightweight-graph-projection.md)。
- **MySQL 8.4** —— **不是本系统的数据库**。只是替"供应商门户"这个外部系统占位，让 demo 里真的存在一个方言不同的源，Trino 的跨源关联才有东西可关。**生产 compose 不含它。**

首期覆盖 Neo4j 正常运行、主动关闭和故障中断三种场景。标准联调环境启动四个服务，图投影和路径查询需单独提供业务验证记录。关闭图库时，核心对象功能仍可使用 PG。

### 2.4 后端模块（13 个功能与基础模块 + app 装配模块）

| 模块 | 职责 | 对外只暴露 | 允许依赖 |
|---|---|---|---|
| `ont-core` | **领域基元**：标识与值对象（ObjectId / TypeKey / OrgId / BatchId）、元模型不可变记录（类型 / 属性 / 关联 / 动作契约）、事件信封、错误码 | 一组 record 与接口 | **仅依赖 JDK**，第三方依赖须 ADR；不依赖 Spring 或其他模块 |
| `ont-web` | **技术设施**：两个 DSLContext 装配、Flyway、事务、OAuth2/OIDC通用技术适配、会话/CSRF基础能力、资源服务器与 claims 映射（最终安全链与URL策略由app装配）、Jackson 配置、健康检查与指标、outbox 投递、持久任务元数据/租约与受控执行设施 | Spring 配置、技术端口与执行设施 | core + 第三方库，不依赖任何业务模块 |
| `ont-access` | 身份接入与访问执行：登录准入、权限上下文、请求/方法拦截与数据范围执行 | 实现platform的权限执行及身份目录端口 | core、platform；不依赖system或其它业务模块 |
| `ont-basic-service` | 系统数据：角色、授权关系、身份映射、数据范围配置、菜单、字典、参数、偏好与通知 | 管理用例及platform授权数据提供端口实现 | core、platform；不依赖access或业务实现 |
| `ont-dataconnection` | Data Connection 数据连接与接入：Trino 查询、连接器、原始表结构、读取批次、来源与时间 | `DataConnectionService` | core、platform 中立契约 |
| `ont-llm` | 模型注册、凭据保护、文本生成、流式对话、向量与用量回执 | TextModelGateway、ChatModelGateway、EmbeddingGateway 和模型管理 API | core、web |
| `ont-mcp` | 无状态 MCP 协议、工具注册、调用授权、结果限制与调用审计 | McpToolProvider、McpTool、McpResource、McpMachineScope | core、access |
| `ont-pipeline` | Pipeline 数据管道：清洗与转换、识别规则、状态映射、去重与合并、规则版本 | `PipelineService` | core、platform、system、dataconnection、llm 接口 |
| `ont-dataset` | 逻辑数据集，输出结构、字段口径、参数化 SQL、定义版本与按需查询 | `DatasetService` | core、platform、dataconnection、pipeline 接口 |
| `ont-object` | 本体对象：类型定义、对象与关联、实例同步、统一查询、轻量级图投影、动作执行 | `ObjectService` / `ActionService` | core、platform、system、dataset 接口 |
| `ont-logic` | Logic 函数：注册、入参校验、沙箱执行、结果缓存 | `FunctionRegistry` | core、platform、object 接口 |
| `ont-automation` | 自动化及审批子域：规则、事件、效果、审批请求/待办、流程适配与恢复 | `AutomationService` / `ApprovalService`；object 审批门禁端口的适配 | core、platform、system、object、logic 公开接口 |
| `ont-wiki` | LLM Wiki：语义知识、候选提炼、审核发布、版本、检索与引用 | `WikiService` / `KnowledgeSearchService` | core、platform、llm、object/logic 公开接口；不依赖 aip |
| `ont-workshop` | 业务应用后端：页面配置、视图聚合 | 页面/应用公开服务及本模块 HTTP 适配 | core、platform、前序模块公开接口；不依赖 aip |
| `ont-aip` | AI 产品会话、助手编排、评估、具体 MCP 工具及动作确认 | 自身产品 HTTP 接口、MCP 工具提供者及确认 API | core、platform、llm、mcp、object、logic、wiki 等公开接口 |
| `app` | 唯一启动与装配：注册模块、最终安全链与URL策略、适配器及跨模块入口，不承载业务规则 | 唯一 main()、汇总 OpenAPI 与部署产物 | 各功能与基础模块的公开接口 |

命名对照：ont-dataconnection / packages/dataconnection 对标 Data Connection，
ont-pipeline / packages/pipeline 对标 Pipeline Builder 的数据管道能力。
Java 服务接口分别使用 DataConnectionService、PipelineService；契约子路径与业务包目录使用相同模块名。
Pipeline 首期覆盖清洗、转换、关联、去重、质量检查与发布运行，不仅表示单个字段的清洗工具。
模块命名借鉴产品职责，不表示兼容 Palantir 的接口或复制其底层计算平台。
决策见 [ADR-0003](adr/0003-data-module-naming.md)。

表中列出主要 Java 服务；业务模块自行拥有对应 HTTP 适配，控制器不代替跨模块服务接口，app 统一装配并汇总 OpenAPI。
新增后端模块时在父 pom 的 modules 中注册，并按本表声明依赖；前端模块接入按 §3.3 执行。
独立模块接入保持现有业务页面稳定，跨模块流程通过 app 的公开入口编排。

`app` 是唯一启动与装配模块，依赖各功能模块，不承载业务实现；总计 17 个 Maven 模块，不含聚合工程。

`ont-access`是访问执行模块，`ont-basic-service`是系统授权数据及配置拥有模块，两者不相互依赖。
platform仅声明中立授权数据、身份与执行契约，app完成两端装配；业务模块以中立注解声明权限，不调用access具体类或跨模块查表。
登录后初始化权限上下文，请求级刷新并复用有效快照，写事务内锁后重新校验；不能永久缓存登录时权限而忽略撤权。
细节与已替代旧职责见[ADR-0026](adr/0026-system-authorization-data-access-execution.md)。

对象同步通过 object → dataset → pipeline → dataconnection 调用，按[定义发布与对象同步契约](requirements/data-build.md)交接。各模块只使用下层公开能力，禁止反向依赖。
automation 拥有审批并实现 object 声明的门禁端口，由 app 装配；object 不导入 automation。
platform 定义任务处理器端口，业务模块注册实现；任务元数据/设施与业务结果分权，见[运行与产物](requirements/runtime-artifacts.md)。
架构调整依据见 [ADR-0001](adr/0001-authorization-boundary.md)、[ADR-0007](adr/0007-system-foundation.md) 与 [ADR-0008](adr/0008-review-boundary-alignment.md)。

### 2.5 后端四条纪律（违反任一条即退化为大泥球）

1. **模块间只调接口，不读对方的表**——跨模块拿数据必须走 Service，禁止在 SQL 里 join 别的模块的表。
2. **依赖单向**——按 §2.4 表格顺序，后面的可依赖前面的，反过来不行。`ont-core` 不认任何模块、连 Spring 都不认；`ont-web` 不认任何业务模块。
3. **跨模块副作用走领域事件**——对象变了，自动化靠订阅事件反应，**不在动作代码里直接调自动化**。
4. **边界用 ArchUnit 卡住**——构建时失败，不靠 code review 提醒。

### 2.6 公共能力与工具类归属

当前已有core基础框架与web协议支持，不新增职责不明的ont-common。问题在于职责与依赖边界，
不在 common、Util 或 Helper 这些名字本身；ArchUnit 可以检查公共模块的准入与依赖规则。

| 能力 | 归属与约束 |
|---|---|
| 单模块的数据转换、校验、辅助计算 | 所属业务模块内部，默认最小可见性 |
| 必须一致的标识、值对象和中立契约 | ont-core，不引入具体业务规则 |
| JPA/jOOQ基础仓储、事务、事件和中立安全契约 | ont-core按职责分包，不引用业务模块或HTTP设施 |
| HTTP响应、Controller支持、异常适配和登录协议 | ont-web，只依赖core，不引用业务实现 |
| 字符串、日期、集合等通用处理 | 优先 JDK 与已有依赖，确有重复且语义一致时提取职责单一的工具类 |

ont-core只收职责明确且多个模块复用的基础契约和技术实现，包括JPA/jOOQ基础仓储、通用事件；不收具体业务实体、规则、Servlet和Controller。
稳定公共实现须有明确拥有者与调用方；业务能力通过拥有模块的公开接口复用，不复制算法或绕过依赖方向。
允许职责明确的 *Util / *Helper 类，优先以能力命名，避免 CommonUtil 等聚合无关方法的类。
无状态纯函数可用静态方法，不强制包装为 Spring Service 或创建接口/实现对；
依赖配置、资源或可替换策略的能力按生命周期建模。新增公共模块必须说明现有归属为何不适用并走 ADR。

### 2.7 为什么不是微服务

一个人维护十个服务，光版本对齐、接口联调、日志串联就吃掉大半时间；单机部署还要多养网关、注册中心、配置中心。微服务解决的是"多个团队各自发布"，不是"系统变大"。当前一个团队都没有，拆分会增加跨进程故障点。**将来真要拆，接口边界可复用，但仍需重新处理远程调用、事务与故障语义。**

---

## 3. 前端：pnpm 工作区，一个模块一个包

后端源码位于 backend/，父聚合工程为 backend/pom.xml；前端源码位于 frontend/。
源码分区及模块依赖保持不变；前后端独立构建部署，见 [ADR-0011](adr/0011-source-layout.md) 和 [ADR-0012](adr/0012-separate-frontend-backend-deployment.md)。

### 3.1 目录（两层，不再往下嵌套）

```
frontend/
  pnpm-workspace.yaml          apps/*  packages/*
  package.json                 packageManager 锁 pnpm 版本
  apps/
    ontoaxis-web/              装配器
  packages/
    contract/  web/  ui/  renderer/
    access/  basic/  dataconnection/  pipeline/  dataset/  object/
    logic/  automation/  wiki/  workshop/  aip/
```

**包名不加前缀、目录不嵌套。** `@ontoaxis/` 这个 scope 已经是命名空间，再套 `feature-` 是第二个命名空间；`packages/web/ui` 这种再分层同样多余——路径短、glob 只有一条。

**平台包默认只有 `contract / web / ui / renderer` 四个；增加平台包须通过 ADR 说明职责、调用方与现有包为何不适用。** 公共包保持职责单一，依赖边界由构建检查与评审共同约束。

前端web与后端ont-web对应各自运行环境的Web基础设施；前端basic对应ont-basic-web的管理页面，后端业务实现仍归ont-basic-service。后端ont-core含持久化等服务端基础能力，前端不机械复制这些实现；contract负责生成契约。应用装配包为@ontoaxis/app，目录仍为apps/ontoaxis-web。

### 3.2 包表（1 个 app + 15 个包）

| 路径 / 包名 | 对应后端 | 装什么、不装什么 |
|---|---|---|
| `apps/ontoaxis-web` | 装配层 | 聚合路由、聚合菜单、挂外壳、加载权限码；**跨模块组合流程也放这里**（如"接入 → 清洗 → 数据集"向导）。**不放单模块的业务实现**。 |
| `packages/contract`<br>`@ontoaxis/contract` | 各模块公开HTTP/Schema契约 | **全部由生成得来**：OpenAPI 类型、对象类型与动作契约的 TS 定义。**零运行时依赖**——只有类型与常量，否则它会变成第二个 platform。 |
| `packages/web`<br>`@ontoaxis/web` | ont-web（技术职责相近） | 模块注册表（`Module` 接口）、权限码表、错误码到提示的映射、同源 HTTP 调用器、CSRF 与会话失效处理、i18n。业务语义不进。 |
| `packages/ui`<br>`@ontoaxis/ui` | — | design tokens、原子组件、表格 / 表单 / 图表封装。**不知道"采购订单"是什么**，只认 props。 |
| `packages/renderer`<br>`@ontoaxis/renderer` | object + workshop | JSON Schema → 表单 / 表格 / 详情 / 关系图。**前端核心资产**，也是"加一个类型不发版"的唯一兑现处。 |
| `packages/access`<br>`@ontoaxis/access` | ont-access | 登录、当前有效权限与个人安全运行入口；角色、身份显示映射和授权配置页面归 system，身份主数据以 Keycloak 为准。 |
| `packages/basic`<br>`@ontoaxis/basic` | ont-basic-web | 角色、授权、身份引用、菜单及操作类型、字典、系统参数、个人偏好、站内通知与运行摘要；app组合系统管理和个人中心，不导入其他业务包。 |
| `packages/dataconnection`<br>`@ontoaxis/dataconnection` | ont-dataconnection | 源与连接配置、抽取批次、失败明细与重试。 |
| `packages/pipeline`<br>`@ontoaxis/pipeline` | ont-pipeline | 规则编辑、试跑与结果对照、规则版本差异。 |
| `packages/dataset`<br>`@ontoaxis/dataset` | ont-dataset | 一行代表什么、字段口径、结构和 SQL 定义版本、实时预览与导出。 |
| `packages/object`<br>`@ontoaxis/object` | ont-object | 对象列表、详情、动作面板、关系图（Cytoscape.js）；页面主体由 renderer 生成，这里只写交互特例。 |
| `packages/logic`<br>`@ontoaxis/logic` | ont-logic | 函数注册、入参表单、试算结果与原数据并排看。 |
| `packages/automation`<br>`@ontoaxis/automation` | ont-automation | 规则编排、运行记录、失败重试/死信、审批请求/待办及历史；与 system 通知入口由 app 组合。 |
| `packages/wiki`<br>`@ontoaxis/wiki` | ont-wiki | 独立知识目录、词条编辑、候选审核、版本、检索与反馈。 |
| `packages/workshop`<br>`@ontoaxis/workshop` | ont-workshop | 画布：排列、绑定、发布；预览直接用 renderer，不另写一套渲染。 |
| `packages/aip`<br>`@ontoaxis/aip` | ont-aip | 对话、工具调用轨迹、结果回填——让人看见模型查了什么、动了哪一步。 |

模块注册入口导出 `routes`、`menu`、`permissions`。app 组合流程确需复用的组件或语义函数，通过受控 `exports` 子路径导出；不得导出 DAO、内部状态或整个源码目录。

数据管道的流程编辑器采用 Vue Flow 2（`@xyflow/vue`），Pipeline、对象关系图和应用层的跨模块血缘视图复用同一版本，按路由加载。画布交互、依赖审查及发布边界见[数据管道与逻辑数据集](design/pipeline-and-datasets.md)。

工作流血缘沿用 Vue Flow，跨模块工作区在应用层组合各模块公开的 LineageProvider。PostgreSQL 中的资源定义与运行记录分别提供静态引用及实际调用证据，血缘图不写入实例图投影。工作流视图与有限范围的变更提案在 PostgreSQL 中按身份和版本保存。跨应用、自动化的函数引用合并通过模块服务在同一事务更新工作稿，发布独立确认。实际执行链路通过核心模块的 ScopedValue 和可选记录接口传递，AIP 独立事务记录执行段，异步来源随业务事件持久化。授权由各资源模块按执行候选标识复核，与图面节点上限解耦。AIP 可观测性按执行人和资源可见范围在聚合、分页前过滤，复用已采集的 Trace，父链复制的助手片段不得重复计入整体用量。详见[工作流血缘对照](design/workflow-lineage-checklist.md)和[执行历史查询与计量](design/aip-observability.md)。

### 3.3 五条包纪律

前三条由工具强制，后两条靠评审：

1. **依赖单向**——十一个业务包只能依赖 `contract / web / ui / renderer` 这四个平台包；**业务包之间不得互相依赖**，代码里就是 package.json 里不出现对方包名。跨模块的组合流程放 `apps`，不制造模块间依赖。pnpm 约束依赖解析；CI 另检查 package.json、源码 import、相对路径与 TS 路径别名，防止声明依赖或绕路径穿透边界。
2. **禁止深路径导入**——每个包只暴露 `exports` 里声明的入口，`@ontoaxis/object/src/…` 这类写法构建期就报错。
3. **独立模块接入 = 新建一个包 + 在 app 的 `modules.ts` 注册**（路由、菜单、权限码）。app 不放单模块业务实现；独立模块接入不改现有业务页面，跨模块流程允许修改 app 中的编排与受影响调用方。
4. **内部包不发布**——`private: true` + `workspace:*`，不推 npm；将来单独发布 `ui` / `renderer`，需补齐许可证、构建产物、公开 API 与兼容性检查。
5. **包名与后端模块同名**，不另起别名、不加前缀——"一个后端模块对应一个前端包"这件事，看目录就能核对，不需要记规则。

### 3.4 API 定义放哪：三段，不交叉

| 层 | 位置 | 管什么 |
|---|---|---|
| ① **契约** | `@ontoaxis/contract`，按模块出子路径 | 接口的**形状**：请求 / 响应 / 错误码 / 对象类型 / 动作契约。**生成的，不手写**。取用方式 `@ontoaxis/contract/dataconnection`、`@ontoaxis/contract/object`。 |
| ② **语义函数** | 各模块功能目录的 `api.ts`；模块基础能力可在 `src/api/` | 把生成的接口包成**本模块的语言**：`fetchSnapshot(batchId)`、`retryBatch(id)`、`precheckAction(objectId, action)`。页面只调这一层。 |
| ③ **调用器** | `@ontoaxis/web` | 唯一的 HTTP 出口：统一 Axios 实例（精确版本见 platform/package.json），同源 Cookie、CSRF、401/403、受控重试与超时、错误码 → 提示文案映射、traceId 透传。**模块包不许自己 `fetch`。** |

**`contract` 不按业务模块分别拆包**：统一生成入口与后端契约快照，避免维护多个生成流程。用 `exports` 子路径实现模块级取用——**包的粒度留给边界，目录的粒度留给分类**。

**生成链路**：各业务模块拥有自己的 HTTP 契约，`app` 装配后使用 springdoc 汇总导出 `openapi.json`（快照提交入库）→ `openapi-typescript` 出类型 → `contract` 更新并提交 → **CI 校验"重新生成无 diff"，不一致即失败**。

当前已落地为 session/management 两份分组快照；Controller 的 Operation/Tag 和 VO 的 Schema 是描述来源。`pnpm --dir frontend generate:contract` 从真实 MVC 装配生成并更新类型，`check:contract` 只检查；普通后端 verify 比较 OpenAPI 快照。无外部服务的生成配置及后续 MCP/CLI 方案见[接口文档设计](design/openapi-agent-integration.md)。

### 3.5 三条不随结构变化的硬线

1. **契约只有一个来源。** 跨端契约由 OpenAPI 与 JSON Schema 生成，禁止手写副本。组件 props、表单状态和模块注册接口可就地手写，不得复制服务端契约。手写等于系统里有了第二份类型定义，破在前端比破在后端更贵——因为没人会去核对。
2. **页面由配置驱动，不为每个类型发一次版。** 后端做到"加一个对象类型不用编译"，前端却要"加一个类型就发一版"，这条能力只兑现一半。**渲染器是核心资产，页面是配置。**
3. **权限只隐藏，不判定。** 前端使用后端下发的有效功能权限与预检查结果控制显隐，不仅凭 JWT 角色推导业务权限；"这张单我能不能改期"一律问后端（`precheckAction` 返回 can / cannot 与原因），**不在前端复刻规则**。预检查只提供提示，执行接口必须依据可信状态重新授权与校验，并处理版本冲突。

### 3.6 生成物的提交方向（一处必须先说清）

- **前端 `contract` 生成物提交入库**，可评审 diff，CI 校验重新生成无差异。
- **后端 jOOQ 表对象不进源码库**，构建期生成。

后端固定系统表由JPA实体映射并由Flyway管理结构；使用生成表的SQL模块从所属DDL构建期生成jOOQ表对象。迁移、映射和SQL在PostgreSQL18验证，前端由已版本化契约生成；前后端可分别构建。当前分工见[ADR-0035](adr/0035-jpa-jooq-persistence.md)。

### 3.7 工作区机制与构建

- pnpm workspace（`apps/*` + `packages/*`），`packageManager` 字段锁 pnpm 版本，Node 24 LTS，**单一 `pnpm-lock.yaml`**。
- 开发期 Vite 通过条件导出直接吃源码，改包不必先 build；发布走 lib mode。
- 类型检查用 `tsc -b` 项目引用，每包一份 tsconfig。
- Maven 与 pnpm 独立构建：后端 JAR 不含前端资源；`pnpm --dir frontend build` 输出 apps/ontoaxis-web/dist，由独立 Nginx 托管。移除 web profile 和 Workshop 静态资源绑定。
- 开发期 Vite 同源代理覆盖 `/api`、`/oauth2`、`/login/oauth2`、`/logout` 等安全路径；后端处理回调，配置与注册 origin 一致，**不引任意 CORS**。

**前端一个 app 加十五个包形成一个前端产物，后端单体独立部署；Nginx 同时承担静态托管与反向代理。**

---

## 4. 存储分工与轻量级图投影

### 4.1 结论

**PostgreSQL 是对象和关联的权威存储，负责详情与常规查询。首期交付 Neo4j 轻量级图投影和受控关系遍历。** [ADR-0042](adr/0042-lightweight-graph-projection.md) 记录选型依据。对象模块提供统一查询服务，Workshop、AIP 和其他调用方无需选择数据库。

对象同步和动作都在 PG 提交。完整实例、属性、关系及历史须可从 PG 恢复。具体采用当前状态加事件或事件加检查点仍按 §10.4 确认。原始表只登记结构，逻辑数据集只发布清洗后的表结构和参数化 SQL，实际业务数据由对象实例保存。详见 [ADR-0043](adr/0043-logical-datasets.md) 和[订单示例](design/logical-datasets-and-object-storage.md)。

### 4.2 查询路由

| 请求 | 执行方式 | 约束 |
|---|---|---|
| 列表、详情、检索、筛选、排序、聚合、导出 | PG 参数化 SQL | 统一执行字段和数据范围授权，分页与计数使用同一条件 |
| 固定关联、反向查询、关系图展示 | PG 关联查询，按需使用有界递归 | 限制起点、深度、扇出与结果，处理环路、历史有效期和重复路径 |
| 首期固定三跳关系查询 | 受限 Cypher 获取路径，PG 批量读取属性。保留等价 PG 查询 | 同一数据集对比授权、版本、去重和分页。图查询不可用时按 §4.4 处理 |
| 复杂多跳、影响面分析等已开放能力 | 经验证后可用受限 Cypher 找路径，再用 PG 批量读取属性 | 要求权限等价、结果完整、版本满足请求。不能先取一页图节点再在 PG 过滤 |

按[对象查询与轻量级图投影设计](design/object-query-and-graph-projection.md)将结构化请求编译为执行计划。禁止直接执行调用方提供的 SQL/Cypher。无需通用 Cypher 转 SQL 引擎。

### 4.3 两边各存什么

**PostgreSQL（权威）**

业务表统一使用 ont_ 系统前缀及完整业务名称；代码模块只表达实现归属。角色/权限使用独立UUID及唯一业务code，关联使用ID外键；见[ADR-0016](adr/0016-system-table-ids-and-commands.md)。

```
ont_type        类型定义：对象/关联/动作，schema、版本、索引声明
对象及关联       完整属性、稳定身份、端点、有效期、版本和来源，物理组织待 §10.4 确认
ont_event       变更事件：event_id、type、key、payload、version、projected_at
ont_action_log  动作执行：谁、何时、对哪个对象、结果、前后快照
原始表                 来源定位、字段及结构指纹，不保存业务行
ont_dataset_manifest  数据集清单、粒度、负责人、当前定义版本引用
ont_dataset_definition  输出结构、参数化 SQL、来源依赖、规则版本及字段口径
对象同步记录           映射版本、读取范围、计数、提交状态与消费方进度
ont_wiki_entry        词条：正文、向量、责任人、变更记录，由 ont-wiki 拥有
                —— 命令侧状态/快照方案待 §10.4 确认 ——
```

**Neo4j（首期交付，运行时可关闭）**

| 内容 | 投影范围 |
|---|---|
| 节点 | 实例稳定标识、类型、版本。业务键和内部身份的约束按 §10.2 确定 |
| 边 | 关联稳定标识、类型、方向、两端实例、版本及有效区间 |
| 附加属性 | 仅投影已明确声明、确有路径过滤或索引需要的字段。PG 索引声明不自动授权复制。禁止整包复制实例属性、审计内容或策略定义 |

### 4.4 一致性与运维

| 场景 | 做法 |
|---|---|
| 未启用 | 使用 PG，不启动投影消费，不因缺少图库阻塞就绪或产生积压告警 |
| 跨库提交 | PG 事务提交后异步投影。图写失败独立重试，不回滚动作，不重发外部效果 |
| 图落后或不可用 | 详情和命令读取 PG 可信状态。路径请求仅在语义和资源上限等价时改用 PG，否则明确返回处理中或能力不可用，禁止用空结果冒充成功 |
| 备份与恢复 | 依[恢复清单](requirements/recovery.md)恢复 PG 和相关资产。启用图时从固定检查点重建并追平，校验端点、版本、投影字段及有效和历史关联 |
| 许可证 | Neo4j 社区版为 GPLv3。应用通过 Bolt 访问它，不构成衍生作品，本体系统仍可 Apache-2.0。做离线安装包把镜像打进去分发时，需随附 GPLv3 许可证与源码获取方式——写进 M6 交付检查表。 |

### 4.5 投影器（仅在启用 Neo4j 时写入图）

```
输入：PG 中待投影事件；按对象身份与对象版本处理，领取任务与图提交分开
1. 为同一对象串行投递；多对象事件明确锁顺序、依赖与事务边界
2. Neo4j 事务中校验 event_id 与对象版本，已应用的事件无操作返回
3. 仅允许期望的下一版本写入，旧事件不覆盖新状态；缺失前序则等待并告警
4. 按声明更新允许的属性和关系，移除失效属性。无投影字段变更也推进版本。关系有稳定身份，valid_to 使用事件时间，禁止使用重试时间
5. 在该 Neo4j 事务内记录已应用事件与投影版本，然后提交
6. 另开 PG 事务回写 projected_at；图提交后标记失败会重复投递，按第 2 步去重
失败：指数退避，达到阈值进入投递死信；同对象后续事件阻塞，其他对象可继续
重建：隔离重建任务使用独立游标与目标库，不清空在线投递标记；验证后受控切换

```

---

### 4.6 命令执行与可信状态

- `precheckAction` 仅提供操作提示。执行时通过 ont-access 重新校验对象、字段与动作权限；业务模块另校验动作条件及预期版本。
- 命令仅依据 PG 的可信状态和预期版本判断，具体读取方案按 §10.4 决策。
- 同一对象的成功变更必须以 PG 事务中的版本约束判冲突。事件与成功动作日志同事务提交。
- 同一幂等键的重复命令返回同一结果；幂等键作用域、有效期与请求体不一致时的行为必须写入接口契约。
- 多对象动作明确原子性、锁顺序和失败语义；外部系统调用不属于 PG 本地事务。
- 拒绝与执行失败也要留审计依据，使用独立失败日志事务，不能随业务回滚丢失。
- 图库未启用、故障或落后不改变动作提交条件。PG 无法提供所需可信状态时拒绝或延后。

### 4.7 事件、投递与恢复

事件 payload 为不可变业务事实；投递状态可独立维护，不能把修改投递标记视为修改业务事实。
事件标记 schema、规则与函数版本；历史定义、转换器和必要输入必须保留到满足恢复要求。
全量快照事件还是增量事件按 §10.4 决策，禁止假设“最后一条事件必然是完整状态”。
投影重放不调用外部副作用、不重新触发自动化；自动化消费维护独立游标与动作幂等键。
启用后监控待投影数量、最老事件年龄、死信、对象版本差与重建进度。初次启用或停用后重新启用，须先从 PG 建立完整基线并追平后续变更。
恢复验收在 PG 比较完整事实，图侧仅核对声明的投影属性、端点、版本、有效与历史关系及禁止复制的字段。

## 5. 技术选择逐项

每一项写三件事：负责什么、**不负责什么**、出问题怎么降级。第二件最容易被忽略。

### 5.1 Keycloak —— 身份认证与账号来源

- **版本**：选择验证通过的稳定版本，精确锁定镜像；接入使用 OIDC 标准与受支持的管理 API。
- **身份归属**：账号、密码、MFA、身份组与身份域角色由 Keycloak 或其上游身份源管理。
  组织属性按明确的 claim/映射接入，不将用户组自动等同于完整组织模型。
- **应用管理**：ont-basic-service 管理身份显示映射、业务角色与应用访问配置；ont-access执行可信身份准入、权限校验及安全诊断；
  查询或维护上游账号时经受控适配器调用 Admin REST API 或跳转控制台，不读写 Keycloak 数据库。
  管理凭据仅在后端使用并最小授权，不能暴露给浏览器。
- **浏览器接线**：后端 Spring Security OAuth2 Client 通过 oauth2Login 作为 confidential client 接入，使用授权码 + 显式 PKCE S256。
  后端处理回调、换令牌及 state/nonce/ID token 验证，secret 与 OAuth token 留在服务端；浏览器通过同源会话 Cookie + CSRF 访问。
  详细设计见[基础模块身份集成](design/foundation-identity.md)，决策见 [ADR-0010](adr/0010-server-oauth2-client.md)；前端不接收密码或处理 Keycloak 登录令牌。
- **API 接线**：外部 `/api/integration/**`、`/mcp/**` 使用独立无状态链，platform 使用 OAuth2 Resource Server 验证 access token 的签名、issuer、audience 和有效期，
  以 issuer + sub 作为可信身份；groups/org/roles 等 claims 的来源、编码和映射必须配置并验证。
  认证后通过 access 检查应用访问状态和业务权限；JWT 有效不代表可以操作所有资源；不能以浏览器会话作为外部认证失败后的兜底。
- **机器接线**：按实际调用方建立独立服务账号/client，使用 Client Credentials；ont-api 仅为接入配置示例，
  不表示全部应用共用一个高权限 secret。access 管应用与身份映射、业务授权和管理入口。
- **个人访问令牌**：是本系统 API 的另一种凭据，由 access 管理，按 §5.15 接入统一认证扩展，
  不能与用户密码、Keycloak client secret 或外部模型密钥混用。
- **业务授权**：对象/字段/动作权限与数据范围由 access 管理；普通请求不逐次回调 Keycloak 获取业务权限。
  管理操作、状态同步与撤权需要的校验另按凭据契约处理，不能以该约定禁止必要的身份生命周期协作。
- **退出与停用**：区分本地退出、OIDC 会话退出、上游账号停用、本地应用停用与凭据撤销。
  JWT 本地验证不会自动感知全部变更，具体令牌窗口与状态策略需验证，不能承诺天然即时撤权。
- **开发与生产**：dev 可替换为内存身份但复用授权，不开放生产认证旁路；
  生产交互登录使用 OIDC，API 可用已批准的个人令牌或机器凭据，各入口仍走同一授权链路。

官方依据：[OIDC 接入](https://www.keycloak.org/securing-apps/oidc-layers)、
[账号、服务账号与管理能力](https://www.keycloak.org/docs/latest/server_admin/index.html)。

### 5.2 Trino 取数与逻辑数据集

选它不是为"能同时连上几个库"，而是为**清洗需要统一执行跨源关联，并尽可能下推受支持的算子**。这决定了清洗模块是几百行 SQL 编排，还是几千行内存拼装代码。

- **版本**：锁定 M0 验证通过的 Trino 稳定版本与 digest，不使用未核实的“官方年度 LTS”口径。单节点 coordinator 兼任 worker，显式启用并验证任务调度；Apache-2.0。
- **它解决的问题**：一张采购单要变成可用数据，需要三份东西：订单头与订单行在 ERP、门户自编单号的对照表在供应商门户、实收数量与收货批次在仓储。**三份数据分别在三个引擎里，不关联就没有意义**——单号对不上就不知道是谁的货，收货对不上就不知道有没有齐。
- **在清洗里的位置**：规则是"以谁为准、怎么识别、一行代表什么"，规则要落到数据上，就得先有一次跨源关联：用门户对照表统一单号，用仓储收货记录补齐实收，再按 ERP 行项目折算数量。这一步交给 Trino；判断与规则仍是应用侧的事。
- **发布定义**。原始表仅登记结构。Pipeline 根据规则编译清洗后的输出结构和参数化只读 SQL，dataset 校验并原子发布定义版本。原始表和数据集都不创建业务结果表。
- **按需执行**。预览、统计、受控导出或对象同步时，dataset 解析具体定义版本，通过 pipeline 调用 dataconnection。关系源由 Trino 执行。object 取得受控结果后校验完整性与质量，比较差异并在 PG 提交实例、关联和事件。仅同步成功推进相应消费方进度，见[执行契约](requirements/data-build.md)。
- **复现边界**。同一 SQL 在不同时间可能返回不同数据。记录读取窗口、来源与可用版本。只有输入可重读且计算确定时才能复现。Pipeline Builder 的保存和部署分离，部署时原子更新规则和输出数据集。查看历史定义不恢复来源行，也不撤销对象变更。
- **不负责**：不做"以谁为准"的判决（如"单号以门户对照表为准，对不上时回落 ERP 单号并标记 unmatched"——这条判断写在规则里，Trino 只负责把三边候选行取出来）。不做调度、不做增量、不做口径解释。
- **性能约束**。只选取必要列，禁止 `SELECT *`。关联键与时间字段必须有下推条件。交互查询超时不超过 30s、返回上限 10 万行，预览使用更小的预算。对象和关联同步按[分批读取配置](requirements/data-build.md#分批读取配置)执行，默认总超时 90s、最多 10 万行。分批流式返回，限制并发并支持取消。超限或截断不能视为完整同步。Trino 无业务表写权限，不使用 CTAS 保存中间结果。
- **故障处理**。来源或 Trino 不可用时，依赖该来源的执行明确失败，显示失败阶段和最近成功同步时间。保留已有定义与实例，不回退直连，不用旧实例冒充实时预览。
- **前提**：用代表性查询验证跨源关联、连接器能力与运维收益，异构数量不是准入依据。同实例多库也需核对跨库访问需求；不为证明选型而刻意造异构。文件 / HTTP 的连接器、格式、认证与类型映射须在 M0 明确。下推用 `EXPLAIN` 核验。
- **资源**：单节点初始容器预算见 §7，JVM 堆须小于容器上限并预留堆外空间；查询内存候选上限 512M，M0 以代表性查询验证并记录。

### 5.3 Neo4j 轻量级图投影（首期）

- **版本**：Neo4j 经验证的社区版，按具体版本核对官方支持周期，Bolt 驱动，GPLv3。
- **建模**。按 §4.3 建立带类型和稳定身份的实例节点及关系。关系有效期保留历史，附加属性按版本化投影清单配置。
- **查询**。首期实现至少一条有界三跳路径，例如客户经订单、产品找到供应商。启用图且满足权限、完整性和版本要求时执行受限 Cypher，由 PG 批量读取业务属性。详情和普通筛选走 PG。对照实测结果决定后续哪些模板采用图查询。不引入 APOC 作为核心依赖。
- **不负责**：不做审计（日志在 PG）、不做词条检索（PG + pgvector）、不做跨库联合（那是 Trino 的事）。
- **写入**：图库内的实例节点与关联边由投影器统一维护；业务动作不直接改图。索引、约束、重建和修复通过受控管理入口执行，修复以 PG 权威事实为依据；管理入口鉴权并留痕，不能成为第二个事实写入方。ArchUnit 约束 Driver 写入能力的依赖入口。

### 5.4 pgvector —— 词条与文档向量，先用它

- **版本**：pgvector 经验证的稳定版本（候选 0.8+），与 PostgreSQL 18 同实例；PostgreSQL License。**扩展版本与 PG 大版本绑定，一起升级。**
- **用法**：词条正文与向量同表（`wiki_entry`），HNSW 索引，距离用余弦；**维度写进配置并随嵌入模型版本固定**，换模型必须重建列，不做隐式兼容。
- **混合检索**：PG 全文检索（`tsvector`）+ 向量融合；中文分词与混合排序须用样本评估，不能直接相加未归一化分值。几十到几千条词条的规模下，比引专用向量库划算得多。
- **何时换**：召回率、延迟或资源经测量无法满足目标时再评估专用向量库，不把 500 万条当通用分界线。**现在不换的理由不是"装不上"，是规模不匹配。**

### 5.5 通用模型服务与 Spring AI MCP

- **用途**：Spring AI 负责发布 MCP 工具。Pipeline 与 Wiki 使用模型服务完成文本处理，Wiki 自行保存和检索向量。AIP 负责构造对话、选择可用工具及校验调用意图。对象、关联、函数、知识库和动作的 MCP 工具均在 AIP 实现，调用相应业务模块的公开服务。MCP 客户端无需配置系统内的模型。
- **存储边界**：不默认接入 PgVectorStore 的表写入/自动建表；知识、正文/片段、版本与向量只有 Wiki 一条受控存取路径，改变需 ADR。
- **接线**：MCP 用官方 server starter，以[无状态 HTTP](adr/0048-stateless-mcp.md) 接入，当前不开放 stdio；模型连接由 `ont-llm` 统一管理。各业务模块通过文本、对话和向量接口调用模型，供应商通过配置切换。详见[通用模块边界](adr/0049-shared-llm-mcp.md)。
- **风险**：**必须核对具体 Spring AI 发布线对 Boot 4.2 的支持，不能沿用旧版本印象或仅凭 main 分支推断发布版兼容。** 一旦 starter 的自动配置引用了旧版 API，启动就报 `NoSuchMethodError`。**所以 M0 的第一件事是跑一次依赖解析验证，而不是先写业务代码。**
- **降级**：若不兼容——MCP 优先使用兼容的官方 SDK 或调整至已验证发布组合，不自行重写协议栈；嵌入更换接口实现，向量与知识仍由 ont-wiki 校验并持久化。**不让一个库的版本节奏绑架架构。**

### 5.6 Spring Boot 4.2 —— 底座，含三处迁移点

- **组合**：Spring Boot 4.2 + Spring Framework 7 + Spring Security 7 + **Java 25 LTS**。根 pom 精确锁定 Boot parent 或 BOM 版本，受 BOM 管理的依赖省略版本；未受管依赖与构建插件单独锁版本。
- **迁移点一**：Security 7 移除了链式 `and()`，只保留 lambda DSL。所有安全配置从一开始按新写法写，别抄旧项目模板。
- **迁移点二**：Boot 4 线对 Jackson 3 的支持会影响 JSONB 序列化配置（属性读写、时间格式、多态）。**M0 的 spike 里专门验一次对象属性的读写往返**，这是最容易埋坑的地方。
- **迁移点三**：starter 拆分更细，Web / Validation / Actuator 可能不再由父 starter 传递带入；缺依赖会报"类找不到"而不是"自动配置未生效"，排查先看依赖树。
- **不用**：不用 Spring Modulith 做模块边界（Maven 多模块 + ArchUnit 已够，多一个框架多一套规则）；不用 Spring Batch（日千次动作用不上批处理框架）。

### 5.7 业务持久层 —— JPA 与 jOOQ 分场景协作

固定结构的系统基础管理采用 Spring Data JPA + Hibernate，数据清洗、动态数据集查询、批量加工及SQL密集场景采用jOOQ。选择依据是数据模型与访问方式，不按SQL行数机械切换，也不要求所有模块使用同一种实现。启用 Neo4j 时使用官方 Driver。

| 场景 | 默认实现 | 边界 |
|---|---|---|
| 角色、权限、成员、菜单、操作类型、字典、参数、身份映射等系统管理 | JPA | 固定实体，数据库过滤与分页，保留业务用例事务、版本和约束 |
| 初始化状态、管理审计及菜单绑定 | JPA | 保留初始化/菜单树必要行锁、审计独立事务、JSONB快照；不将所有写操作套全局锁 |
| 本体类型、关联类型等稳定配置 | JPA优先 | 元模型定义适合实体；不能据此为运行时每个用户对象类型生成静态Java实体 |
| 清洗规则编译、动态数据集查询、复杂关联聚合、报表、批量加工 | jOOQ | 参数化SQL构建，受控标识符、数据库下推；不把数据载入内存后过滤分页 |
| PG专用查询、命令侧事件与批处理 | 按用例选择jOOQ | 表拥有者明确唯一默认写入方式；必要例外在所属仓储说明 |
| 对象与关联查询 | PG 使用 jOOQ，图查询与投影使用 Neo4j 官方 Driver | 完整属性从 PG 批量读取，图事务独立 |

- **依赖**：使用 `spring-boot-starter-data-jpa`、`spring-boot-starter-jooq`，版本由已锁定的Boot BOM管理；不额外指定Hibernate和Spring Data版本。jOOQ需核对目标版本的OSS许可证及PG/Trino方言支持。
- **单一DDL来源**：Flyway继续拥有表结构、约束、索引、中文COMMENT和种子数据。Hibernate `ddl-auto=validate`，禁止create/update；不以实体注解替代数据库迁移。jOOQ仅在实际使用生成表的模块从所属Flyway DDL生成，产物只进入target。system不再生成或引用jOOQ表类，clean后可直接编译JPA实体与仓储。
- **事务统一**：同一PG数据源使用Spring `JpaTransactionManager`，JPA与jOOQ必须取得同一事务连接。Boot默认接线须通过混合写入提交/回滚测试验证；禁止另配一套PG连接池和独立事务管理器假装原子性。Service完整用例声明 `@Transactional`，底层不检查事务存在性或重复加锁。Trino、Neo4j和外部系统仍是独立资源，不能并入PG本地事务承诺。
- **通用仓储与服务**：BaseRepository 复用 JpaRepository。DefaultJpaRepository 直接继承 SimpleJpaRepository，在原生写入上补充缺省 ID 和独立的新增、更新、删除事件。AbstractService 实现 BaseService 并委托仓储。save 遵循 JPA 新增与合并语义，update 要求目标已存在。覆盖边界及批量删除取舍见[ADR-0038](adr/0038-jpa-native-repository-service.md)。
- **基础实体约定**：基础表使用sys_前缀与默认schema，String/varchar(50)标识，按记录需求复用core实体基类；表和字段在实体及DDL中均有说明。开发期直接调整初始DDL，见[ADR-0039](adr/0039-basic-string-identifiers.md)。
- **实体与快照**：JPA可变实体位于模块扁平entity包，基础模块采用Sys*类名和默认@Entity名称；不可变业务快照和变更事件载荷归*DTO，VO仍独立。使用标量外键及按用例批量查询，避免实体关系无限级联、N+1和向Controller暴露懒加载实体；关闭Open Session in View。
- **并发与缓存**：JPA实体使用适用的 `@Version`，完整替换/显式条件更新仍保留预期版本匹配；普通新增的初始版本由JPA生成，不把客户端版本当新实体状态。JPQL批量写入需显式维护版本，执行前flush、执行后清理旧缓存。jOOQ读取同事务JPA待写数据前需flush；不允许绕过JPA写入已托管实体而继续依赖旧缓存。
- **SQL例外**：基础数据优先JPA CRUD/Specification/JPQL。并发登录身份登记、启动权限同步、幂等关联授权等需要PG原子upsert时，可在所属JPA仓储使用固定参数化native SQL；例外说明并发目的，复用同一事务，不因此保留第二套常规写仓储。可用JPA实现的普通业务不退回成批手写原生SQL。
- **模块归属**：Repository接口归模块repository，实现归repository.impl；通用设施分别归platform.repository.jpa与platform.repository.jooq，均不引用业务表或承担授权。system拥有系统数据，access只通过平台公开契约读事实并执行权限，不直接依赖JPA实体或查询system表。未来其他实体模块显式扩展实体扫描，不能依靠无界全包扫描跨模块关联。
- **验证**：真实PG18检验Hibernate schema validation、迁移、分页/条件、版本冲突、初次并发初始化、撤权、防提权、业务回滚及辅助审计失败隔离；不使用H2替代PG特性。混合使用时还须证明JPA和jOOQ写入共同提交/回滚，以及上下文不会重读旧版本。
- **第三方组件**：流程引擎只通过官方API访问自身内部表；其内部持久化不改变上述业务分工。不得由业务JPA/jOOQ绕过组件API改表。修改默认持久化方式须更新ADR、设计与规范，不能随意引入MyBatis等第三套业务方案。

依据：[jOOQ and JPA](https://www.jooq.org/doc/3.21/manual/getting-started/jooq-and-jpa/)、[JpaTransactionManager](https://docs.spring.io/spring-framework/docs/current/javadoc-api/org/springframework/orm/jpa/JpaTransactionManager.html)；实施见[ADR-0035](adr/0035-jpa-jooq-persistence.md)与[持久化协作设计](design/jpa-jooq-persistence.md)。

### 5.8 其余组件

| 项 | 选择 | 说明 |
|---|---|---|
| 流程 | **动作状态机 + 审批适配接口** | 简单固定审核可用状态与待办；多级、条件分支、会签等优先评估嵌入式 Flowable，详见 §5.12。 |
| 事件 | **PG outbox + 事件表** | 事件与业务写在同一事务；同时充当 Neo4j 投影与重建依据。 |
| 对外接口 | **REST + OpenAPI**，MCP（无状态 HTTP） | REST 给系统集成，MCP 给模型调用，共用同一套对象服务。 |
| 迁移 | **Flyway** | PG 侧版本化迁移；Neo4j 侧版本化管理约束、索引与投影格式，可通过重建迁移；不能因可重建而忽略升级路径。 |
| 测试 | **JUnit + Testcontainers** | 首期覆盖 PG 核心场景、真实 Neo4j 投影、跨库一致性与故障恢复 |
| 可观测 | Micrometer、结构化日志和健康检查 | 仅对已启用的图库检查健康和投影延迟，单独报告加速能力状态 |
| 图可视化 | **Cytoscape.js** | 无框架绑定，事件模型清楚。 |
| 前端栈 | **Vue 3 + Vite + TS + Element Plus** | 见 §3。 |

### 5.9 候选版本基线（M0 验证后锁定）

PostgreSQL 大版本已确认使用 **18**，不再作为待选大版本；决策见 [ADR-0009](adr/0009-compose-postgresql18.md)。
当前开发部署的小版本、镜像 digest 与验证状态以[基础服务部署清单](../docker-compose/README.md)为准，
兼容性、pgvector 扩展和恢复验证仍须通过 M0，不能把已锁定镜像等同于已完成验证。

| 组件 | 基线 | 口径 | 落地注意 |
|---|---|---|---|
| Java | **25 LTS** | 最新 LTS；Boot 4.2 要求 17+ | toolchain 固定 `release=25`，不用 26 EA |
| Spring Boot | **4.2.x 候选** | 核对 Spring AI / springdoc / jOOQ / Flyway 兼容性 | 根 pom 固定精确 parent/BOM 版本 |
| Framework / Security | **7.x** | 随 Boot 4.2 绑定 | Security 7 只支持 lambda DSL |
| Spring Data JPA / Hibernate | **Boot BOM管理** | 固定系统数据实体映射与统一PG事务 | Flyway唯一DDL，Hibernate validate，关闭OSIV |
| jOOQ | **3.21+ OSS 候选** | 按具体版本核对支持矩阵 | PG 18 兼容性需 M0 实测；codegen 不进运行镜像 |
| PostgreSQL | **18.x（大版本已确认）** | 同一实例分离 ontoaxis / keycloak 两库与账号 | 小版本及 digest 按部署清单锁定；pgvector 按 PG 18 构建/选包并验证 |
| pgvector | **0.8+ 候选** | 随 PG 大版本适配 | 版本绑定写进 compose 注释 |
| Neo4j（首期） | **验证通过的社区版** | 核对所选版本支持周期 | 写具体版本号 + digest，不用浮动标签 |
| Trino | **验证通过的稳定版** | 记录官方发布信息与连接器兼容范围 | connector 升级一起回归 |
| Keycloak | **验证通过的稳定版** | 核对发布信息 | 大版本升级后重跑 realm 导入与登录回归 |
| MySQL | **8.4 LTS** | **仅演示环境**，标准版而非 Oracle 版 | **不是本系统组件**，只在 `compose.demo.yaml` |
| Node | **24 LTS** | 仅构建期 | 只进构建镜像，不进运行镜像 |

**候选版本必须验证后精确锁定**：全部容器镜像按 `image@sha256:…` 固定，`compose.yaml` 里不出现 `latest`。**锁定只能防止漂移，不能证明兼容或消除新版本风险。** 选择经验证的版本组合，登记依赖与镜像清单，执行漏洞检查和显式升级。 升级走显式改 digest + 跑回归，不走"重启拉最新"。

---

### 5.10 依赖与安全要求

新增常驻组件、核心框架、持久层或公开协议、安全/许可证边界变化，以及 ont-core 第三方依赖，须 ADR。
普通开发工具或叶子依赖在变更记录中说明用途、替代能力检索、维护状态、许可证和兼容性即可。
ADR 放在 `docs/adr/`，记录背景、候选方案、决定、代价、验证与回退条件；尚未批准的提案不覆盖本基线。

SQL/Cypher 参数值绑定；类型名、字段名、排序及动态 label/关系类型由类型注册表白名单解析，不能直接拼用户输入。
规则编译器限制算子、结果规模、执行时间与关联深度；跨模块 Service 提供批量查询，避免 N+1。
HTTP 重试只用于可安全重试的查询或有幂等保障的命令；不能对所有 POST 自动重试。
MCP 与 REST 共用[对象行权限、属性读写和字段脱敏](design/object-data-security.md)与动作执行入口；模型调用不绕过身份校验、参数验证与审计。
Logic 的语言与执行隔离方式按 §10.6 确认，未完成资源和逃逸验证前不开放用户任意代码执行。

### 5.11 证据与版本锁定

以下官方资料用于 M0 核对，页面可能更新；实施时记录核对日期、精确版本与验证结果。

- [Spring Boot 系统要求](https://docs.spring.io/spring-boot/system-requirements.html)
- [Spring AI 发布线与兼容说明](https://github.com/spring-projects/spring-ai)
- [jOOQ 版本与数据库支持](https://www.jooq.org/download/)
- [PostgreSQL 版本政策](https://www.postgresql.org/support/versioning/)
- [Trino 下推能力](https://trino.io/docs/current/optimizer/pushdown.html)
- [Trino PostgreSQL 连接器](https://trino.io/docs/current/connector/postgresql.html)

M0 版本清单须覆盖 JDK、Boot、Spring AI、springdoc、jOOQ（运行时与生成器）、Flyway、PG、pgvector、
Neo4j、Trino、Keycloak、Node 与 pnpm；jCasbin 候选验证另记录精确版本与适配器。所有直接依赖、插件和容器精确锁定，不能以“最新”作为可复现基线。

### 5.12 审批流程与对象动作协作

**按需求选择实现**：固定的一次提交、一次审核，可用业务状态与持久化待办实现。
明确需要多级审核、条件分支、会签、转办、退回重审或超时处理时，优先评估嵌入式 Flowable，
不把通用流程能力逐项堆进动作状态机。审批量小不代表流转语义简单。
嵌入式引擎随同一应用运行，不要求拆微服务或增加独立流程服务；引入前仍需 ADR 与兼容性验证。
具体流程定义、参与者与候选组、审批通过条件、撤回/驳回策略按业务需求确认。

**职责边界**：

1. 本体定义动作契约、业务前置条件及业务状态变更；业务状态与流程实例状态分别建模。
2. 流程引擎维护流程定义版本、运行实例、用户任务、网关、审批流转与引擎历史。
   审批任务操作校验当前用户是否为合法处理人；引擎历史不替代业务动作审计。
3. 流程适配层通过官方 API 调用引擎，业务模块不直接读写引擎表；
   适配层归 ont-automation 的审批子域，拥有请求、待办与流转记录，通过 ApprovalService 暴露；不预先新增流程模块。
   object 声明审批门禁端口，automation 的只读凭证校验器实现、app 装配；校验器不依赖 ActionService，流程推进执行器才调用动作服务，避免 Bean 构造器循环。object 不反向依赖 automation。
4. 审批完成通过动作服务请求业务变更；携带流程实例、已批准的动作请求、目标对象及版本、
   原始发起人和执行身份，并验证审批与该请求的绑定关系，防止替换参数或伪造完成通知。
5. 动作服务重新校验授权、对象状态与预期版本；状态已变化时返回明确冲突，按业务规则决定重审或终止。
   因业务时点变化而不再合法的动作不能凭“审批通过”强制执行。
6. 流程回调与动作执行使用稳定幂等键；审批通过、业务执行成功、业务执行失败分别可见。
   恢复或回调重试不重复执行动作，流程重放也不能重复触发外部副作用。

**存储与事务**：引擎运行数据在 PG 中按引擎要求管理，迁移使用其受支持的机制，
不由业务 jOOQ DAO 绕过引擎更新。组件内部持久层不改变JPA管理固定系统数据、jOOQ处理SQL密集场景的分工。
只有共用正确接入的事务管理器与数据源并通过回滚验证，才能声明流程操作与业务写入同事务；
不满足时采用持久化消息、幂等重试与补偿，不能因“同 JVM、同数据库”就宣称原子性。
外部 ERP 回写或通知仍按外部副作用处理，不能纳入 PG 本地事务承诺。

**接入验收**：锁定并验证引擎与 Boot/JDK/PG 的兼容版本、内部依赖和表迁移；
验证合法与越权处理任务、流程版本变更、重复回调、业务状态冲突、回滚、故障恢复与升级。
超时、异步执行如实际需要，须显式配置执行器、资源与恢复方式；引入引擎不代表默认开启后台任务。
流程能力按需求选择，不自动捆绑引擎的独立 UI、身份系统或完整产品套件。

- [Flowable 嵌入式引擎说明](https://www.flowable.com/open-source/docs/bpmn/ch02-GettingStarted/)
- [Flowable BPMN 构件](https://www.flowable.com/open-source/docs/bpmn/ch07b-BPMN-Constructs/)

---

### 5.13 身份接入与访问管理模块及策略引擎

**职责分工**：Keycloak 管身份与身份属性；Spring Security 承担请求/方法拦截；ont-basic-service 管理身份映射、业务角色与授权数据，ont-access执行身份准入、功能/数据范围判定；
对象模块校验业务状态与动作前置条件；automation 的审批子域处理审批流转。审批通过不自动获得业务执行权限。
授权执行通过平台契约读取系统JPA仓储提供的事实，不直接使用持久化框架；SQL密集模块保留jOOQ，不增加常驻授权服务。

| 能力 | system配置与access执行的职责 |
|---|---|
| 用户与角色 | system拥有身份引用、访问配置、角色及成员/组映射；access接入可信身份并执行准入；上游来源归Keycloak |
| 访问凭据 | 个人令牌生命周期、机器应用映射与凭据管理入口，详见 §5.15 |
| 功能权限 | 模块、接口、菜单所对应的后端能力与动作访问 |
| 对象权限 | 对象类型与实例的读写、管理及动作执行授权 |
| 数据范围 | 列表、搜索、统计、导出、关系查询的可访问集合 |
| 字段权限 | 字段读取、修改、敏感信息展示；校验请求字段并控制响应投影 |
| 策略管理 | system管理配置、版本、资源注册和变更审计；access执行判定、撤权刷新和安全诊断 |

**候选框架**：优先验证嵌入式 jCasbin 的策略求值；它不是权限管理产品，不替代身份平台，
也不自动提供策略管理页面或任意查询过滤。Spring Security 保留为入口与方法授权基础。
OpenFGA 更适合关系继承授权成为核心的场景，Cerbos 可提供独立策略判定服务；
当前先控制单体部署成本，不默认增加这两类服务。
jCasbin 的具体版本、模型、持久化适配器、维护状态和许可证须完成 M0 验证，再以 ADR 决定是否正式采用。
跨语言文档中的能力不能直接假设为所选 Java 版本已支持。

**模块与数据边界**：

1. 入口适配器提供安全事实，access读取业务模块提供的可信资源描述并执行授权；客户端提交的部门、所有者或资源属性不能直接作为授权依据。
   access不查询其它模块表，通过platform中立provider读取system授权配置；HTTP Controller声明功能权限和目标policy，由access入口拦截执行，业务Service只处理业务，身份目录仍归Keycloak。
2. Keycloak 的用户、组、身份域角色映射到本地授权主体与策略，映射保持单一来源。
   应用业务角色由 system 拥有，明确其与身份角色的映射，不在两边维护同义角色关系。
3. 授权输出为明确的允许/拒绝、原因码、策略版本和受支持的数据范围描述；业务层不依赖 jCasbin 类型。
   拒绝原因按调用方权限裁剪，不能暴露隐藏对象或敏感属性；默认拒绝，未知资源或不支持规则不可放行。
4. REST、MCP、预检查、直接 Service 调用、审批回调和自动化执行共用授权入口；
   自动化与模型工具明确服务身份、原始发起人和可执行范围，不隐式以管理员运行。
5. 前端system包提供角色、授权、身份引用和菜单配置页面，access包提供登录、当前有效权限及个人安全运行入口，由app组合导航；
   其他业务包通过 platform 获取有效权限，业务包间不互相 import。
   platform 负责权限结果的获取与缓存机制，不内置业务策略；动态对象页由后端授权结果控制字段显示。

**查询范围与判定一致性**：

- 单对象 check 与可访问集合查询必须来源于同一策略语义，不能各写一套规则。
  先定义可编译的规则子集与规范化表示，再适配策略求值和查询条件；不开放无法等价转换的任意引擎表达式。
- access 产出受支持、可验证的范围描述；各业务模块在自己的仓储/查询编译器中将其转换为 JPA Specification/JPQL、jOOQ 条件或 Cypher，
  不暴露跨模块生成表对象，也不由 access 拼接业务 SQL。元数据与参数经白名单解析与绑定。
- 可见范围应在分页、计数和聚合之前生效；导出和搜索也使用同一范围。
  禁止先分页再逐条丢弃无权记录，禁止先全量读取再在应用内存过滤。
- 图查询约束起点、遍历节点、边与返回字段；隐藏中间节点是否允许作为可达路径由授权模型显式定义，
  未定义时默认拒绝，不能仅过滤最终节点却泄漏关系或统计。
- jCasbin check 或批量 check 不能直接替代通用查询规划；只开放能够准确编译的数据范围规则。
  无法转换、缺少可信属性或范围超过支持能力时明确拒绝或使用经验证的等价方案，不退化为无限制查询。
- 字段权限同时约束修改请求、响应以及筛选/排序/聚合中的使用，不能只在页面隐藏敏感字段。

**生效与审计**：策略存 PG，发布采用版本化快照并原子切换；缓存键包含主体身份、影响判定的属性/角色版本、资源版本及策略版本；集合范围缓存按其适用上下文区分。
撤销完成的定义、身份角色变化的可见时点、在途请求与 JWT 过期窗口须明确，不能承诺未验证的即时撤权。
执行时重新判定当前有效策略；记录主体、资源、操作、结果、策略版本、原因码与 traceId，避免记录敏感原文。
策略不可用、加载失败或缓存版本不确定时默认拒绝，不因引擎故障改为放行。

**验收（M0 候选验证，M2 实际功能复验）**：

1. 用同一组策略和测试数据比较单对象判定与 PG 可访问集合，包含部门范围、所有者、显式拒绝及组合条件。M0 验证、M2 复验 Cypher 及混合查询等价性。
2. 验证分页、总数、统计、搜索、导出、图遍历与字段权限一致，不泄漏无权数据。
3. 验证越权直调、伪造资源属性、审批回调和自动化身份，以及预检查后授权被撤销的情形。
4. 验证策略发布、撤销、缓存失效、重启恢复、并发切换与故障默认拒绝，记录生效窗口。
5. 验证所选 jCasbin 版本的实际能力与性能；仅 enforce 返回布尔值不构成候选选型验收通过。

官方参考（实施时核对精确版本）：

- [Spring Security 授权架构](https://docs.spring.io/spring-security/reference/7.0/servlet/authorization/architecture.html)
- [Casbin 与语言实现](https://casbin.apache.org/docs/overview/)
- [Casbin 列表过滤限制](https://casbin.apache.org/docs/list-filtering/)
- [OpenFGA](https://openfga.dev/)
- [Cerbos 判定服务与部署](https://docs.cerbos.dev/cerbos-hub/deployments-epdp-rules.html)

---

### 5.14 独立 LLM Wiki 模块

LLM Wiki 使用 ont-wiki 与 packages/wiki 独立开发，拥有知识目录、术语、案例、来源引用、候选审核、
知识版本、发布/废止、检索与反馈。AIP 是知识消费者及候选来源入口，不拥有 Wiki 数据或发布流程。
具体功能与验收见 [LLM Wiki 需求](requirements/wiki.md#llm-wiki-独立模块语义补充与知识沉淀)，
架构决定见 [ADR-0002](adr/0002-independent-llm-wiki.md) 与 [ADR-0008](adr/0008-review-boundary-alignment.md)。

- ont-wiki 依赖 core/platform 与 llm，可通过 object/logic 公开接口校验业务引用，不依赖 ont-aip。
  aip 调用 Wiki 的检索与候选服务，不能直接读取或更新 wiki 表、索引或缓存。
- Wiki 通过 ont-llm 的文本与嵌入接口提炼候选和生成向量，由 app 装配；
  适配器只返回结果，不负责 Wiki 持久化。未知或不可用模型能力返回明确状态，不影响人工知识管理。
- 若对象、函数或动作页面要展示相关知识，app/Workshop 组合服务完成关联，不让前序业务模块反向依赖 Wiki。
  跨模块来源引用经公开接口校验与授权，源撤权/删除时同步收紧知识与引用可见性。
- 前端 wiki 是业务包，与 aip 包保持互不依赖；组合交互通过 app 与公开入口实现，API 统一走 platform。
- 正文、来源、候选、审核、版本和向量均归 Wiki 的 PG 数据所有权；授权决策仍使用 ont-access。
  知识变更不是对象状态变更，不机械套用 ont_event/ont_action_log；Wiki 自身审核与发布保留审计。
- 候选不可自动成为正式知识；发布、引用、撤权和失效处理要贯穿正文、索引、缓存与历史版本。
  手工知识与 LLM 提炼共用审核、发布和检索链路，不重复建立一套 AI 专用知识库。
- 模块独立不等于独立进程，应用部署单元、外围组件与现有存储保持不变。

---

### 5.15 系统基础管理与访问凭据

系统管理业务归新增的 ont-basic-service / packages/basic，身份接入与授权归 ont-access / packages/access，
认证技术接线与通用秘密保护归 ont-web；app 组合统一导航，不新增独立认证服务。
完整分工见[系统基础能力需求](requirements/system.md)；身份契约见 [访问管理需求](requirements/access.md)。
模块决策见 [ADR-0007](adr/0007-system-foundation.md)，身份与凭据边界继续遵循 [ADR-0004](adr/0004-foundational-identity-access.md)。

| 数据或能力 | 权威归属 | 访问边界 |
|---|---|---|
| 菜单、通用字典、参数、偏好、站内通知 | ont-basic-service 的 PG 数据 | 业务规则及任务仍归原模块；system 不跨模块读表 |
| 用户密码、MFA、身份源账号/组 | Keycloak 或其上游 | 受支持 API/账号控制台；本系统不复制密码 |
| 身份映射、业务角色、应用访问状态 | ont-basic-service 的 PG 数据 | 管理入口鉴权；issuer + sub 稳定标识；组/身份角色映射有单一来源 |
| 个人访问令牌 | ont-access 的 PG 数据 | 保存摘要及元数据，原文只在创建/轮换时展示一次 |
| 机器应用与服务账号映射 | ont-access；Keycloak 管机器认证凭据 | 不共享高权限 secret；管理与业务授权分别限制 |
| 外部源与模型 secret | dataconnection / aip 分别拥有使用契约 | platform 提供加密/秘密引用，不能作本系统访问凭据 |
| OIDC Client/Login、会话/CSRF、JWT 与凭据认证扩展 | ont-web提供通用设施，app装配最终安全链 | access 实现需要的凭据生命周期/状态能力，由 app 装配，不形成 platform → access 依赖 |

个人令牌为高熵随机凭据，校验摘要并检查有效期、撤销、所有者状态和限定范围；
有效权限取令牌范围与用户当前权限的交集。个人令牌默认 7 天，最长 30 天，轮换成功后旧值立即失效。
机器 JWT 的签发至到期间隔最长 5 分钟。每次外部请求都须在线核验 Keycloak 身份、本地停用状态和当前授权，未知状态拒绝。
撤销、停用和减权对下一请求生效。签发和轮换的操作约束见[外部访问凭据](design/foundation-identity.md#外部访问凭据)。
外部调用需取回的 secret 使用加密或秘密引用，不能把摘要校验与可解密凭据存储混为一谈。

登录、刷新、退出、上游停用、角色变化、本地停用、个人令牌撤销、机器 secret 轮换分别定义行为。
部署时确认浏览器会话的刷新、退出方式及身份新鲜度。
用户、组和应用管理须区分本地成功与 Keycloak 成功，避免跨系统部分失败被误报为整体成功。
管理权限受委派范围约束；审计不包含密码、token/secret 原文，普通用户只能管理授权范围内的资源。

验收覆盖真实 Keycloak 登录、错误 issuer/audience/签名、刷新失败、本地与 OIDC 退出、账号停用、
角色减权、个人令牌越权/过期/撤销、机器账号轮换、管理 API 失败与凭据日志检查。
这些能力在首个业务闭环前完成基础实现，不推迟到 Workshop/AIP 阶段才接入真实认证。

---

## 6. 数据结构（草案，随 M1/M2 决策定稿）

对象类型、完整实例、关联与动作均由 PG 持有。对象同步的当前状态、事件与来源基线见 [ADR-0045](adr/0045-object-instances.md)。以下为逻辑草案，具体结构以各模块迁移为准。

```sql
-- 类型定义，版本化；schema 为 JSONB
ont_type(id PK, kind, key, version, schema_json, indexed_fields, created_at, updated_at)
  -- kind ∈ {OBJECT, LINK, ACTION}

-- 变更事件，append-only，投影依据
ont_event(event_id PK, type_key, object_key, seq, op, payload_json,
          version, occurred_at, actor, projected_at)
  -- 对象身份 + seq 唯一；事件带 schema_version / rule_version / function_version
  -- projected_at 仅标记已启用图投影的在线确认。未启用时空值不代表积压，独立重建使用独立游标

-- 对象动作执行，只追加，是该类业务审计的权威来源；安全/配置/任务审计各有拥有模块
ont_action_log(id PK, event_id, action_key, object_key, actor, occurred_at,
               result, reason, before_json, after_json, trace_id)

-- 数据集仅存定义。输出结构包含字段、类型、键及业务口径
ont_dataset_manifest(id PK, name, one_row_means, current_version, updated_at)
ont_dataset_definition(manifest_id, version, output_schema, query_sql,
                       parameter_schema, source_refs, rule_version, published_at,
                       PRIMARY KEY (manifest_id, version))

-- ont-wiki 拥有的词条 + 向量（审核、来源、版本等完整结构随需求设计）
wiki_entry(id PK, term, body, embedding vector(dimension), owner, tags,
           created_at, updated_at)
```

身份映射、应用访问配置、业务角色、授权策略及管理变更审计由ont-basic-service在PG管理；ont-access执行授权与安全诊断。个人令牌摘要、机器应用与凭据元数据归 ont-access 管理，授权数据经 ont-core 契约读取，见 [ADR-0040](adr/0040-access-credentials.md)。
菜单、通用字典、系统参数、个人偏好、站内通知和投递记录由 ont-basic-service 在 PG 管理；不跨模块读写表。
不将策略定义写入 Neo4j，也不跨模块关联对象表；凭可信资源描述进行判定。

三个不变的设计细节：

1. **属性存 JSON 不建宽表**——否则每加一个属性都要改表结构与图 schema。
2. **关联带有效起止**——历史关系不覆盖，与第 2 篇讲的"方向与有效期"一致。
3. **动作日志只追加**——审计才立得住。

> 向量列声明维度，HNSW 是另建的索引，不是向量类型参数。

> 对象实例采用内部 UUID，类型与规范化业务键共同唯一。关系引用内部标识，源刷新按业务键匹配。

---

## 7. 非功能指标与资源

| 项 | 目标 |
|---|---|
| 容量 | 对象 10 万、边 100 万、词条 5 千、动作每日 1 千 |
| 对象详情 | P95 < 200ms（PG，含授权） |
| 三跳关系 | P95 < 500ms（首期对比 PG 与 Neo4j + PG，包含授权、路径查询及属性读取） |
| 词条检索 | P95 < 300ms（PG 全文 + 向量融合） |
| 动作执行 | P95 < 1s（不含人工审批） |
| 图投影延迟 | 仅启用时 P95 < 2s，超 30s 告警 |
| 联邦查询 | 超时 30s，返回行数上限 10 万 |
| 内存预算 | app 2G、PG 2G、Keycloak 1G、Trino 2G，合计 7G。首期联调加上 Neo4j 2G，共 9G。另预留 OS、堆外与文件缓存，建议 16G 起并压测验证。演示源另计 |
| 备份 | 业务库与身份库的完整备份/WAL 恢复，以及必要文件、配置、秘密清单；已启用的 Neo4j 按事实重建，详见恢复契约 |

**降级矩阵**

| 组件挂掉 | 影响 | 系统行为 |
|---|---|---|
| Trino | 关系源查询和相关同步暂停 | 保留定义和上次成功实例，源查询明确失败，不推进同步进度 |
| Neo4j（已启用） | 复杂路径加速暂停 | PG 核心查询及动作照常校验。按 §4.4 选择等价查询或明确告知不可用，恢复追平后再启用 |
| Keycloak | 新登录、服务端刷新与机器令牌获取受阻 | 现有浏览器会话仍须有效且通过身份新鲜度/本地门禁；已有外部 JWT 仅在签名/有效期、本地门禁、当前策略和必要身份状态新鲜度均可验证时允许对应操作；未知状态或在线校验操作拒绝/延后。个人令牌不绕过所有者状态与授权检查，具体窗口见 §5.15 |

---

## 8. 里程碑

| 里程碑 | 主题 | 验收标准 | 篇目 |
|---|---|---|---|
| **M0** | 环境与版本验证 | `compose.yaml` 验证 PG 18、Keycloak、Trino、Neo4j 健康，跑通最小事件投影和三跳查询，验证无图库运行；`compose.demo.yaml` 另起 MySQL 与三个源库并灌造数；**pgvector 在 PG 18 上建扩展与 HNSW 索引**；**Spring AI 与 Boot 4.2 依赖解析通过**；**jOOQ 在 Boot 4.2 + PG 18 上跑通（代码生成、`ON CONFLICT`、向量排序）**；对象属性 JSONB 读写往返验证；**全部镜像按 digest 锁定，重建不漂移** | 开工前置 |
| M1 | 基础管理与数据链路打通 | 身份/角色/权限/凭据及菜单/字典/参数/偏好可验收；持久任务和受控文件最小设施；原始表结构 → Pipeline 编译 → 逻辑数据集定义发布 → 按需预览与质量验证；连接器组合按已确认范围验证 | 第 4 篇 |
| M2 | 对象与授权可用 | 三类类型/映射/对象与关系可用；按定义执行对象同步、质量门禁、失败重试、动作幂等并发、PG 查询与关系历史验证，交付 Neo4j 轻量级投影、固定三跳查询、权限等价及故障恢复；资源引用/删除门禁；§5.13 授权、查询范围与撤权复验 | 第 5 篇 |
| M3 | 可编排与人工协同 | 确定性函数、事件自动化、固定人工审核及待办、最小站内通知、运行摘要可用；任务接管/取消/幂等验证，验证图独立重放不触发自动化；未采用复杂引擎时不承诺多级审批 | 第 6 篇 |
| M4 | 应用与人工知识管理 | Workshop 可配置、发布/回退并执行受控动作；Wiki 独立人工编写/审核/发布和授权检索；身份/会话回归；前端打进同一镜像，app 汇总 OpenAPI 不依赖模型启用 | 第 7 篇 |
| M5 | 知识与 AI 协作 | AIP 对象/函数/Wiki 问答、依据与确认/MCP 工具闭环；人工来源提交与知识引用；KNW-04 等 P1 提炼、评估及复杂审批按批准范围分别验证，不以 MCP 可调用代替产品验收 | 第 8 篇 |
| M6 | 可交付 | 完整资产恢复、输入/文件/知识引用及身份对账满足批准 RPO/RTO；升级回退、性能/安全与阶段追踪通过；Compose、许可证及运行手册可交付 | 后记 |

### 8.1 M0 必须补充的端到端验证

在精确版本清单与连接器 spike 之后，使用最小对象与可丢弃数据验证：

1. 登记原始表结构，校验清洗 SQL、Trino 执行计划、定义原子发布及按需取数。改变来源并中断同步，验证无业务行副本、无半批实例可见且进度不提前推进。
2. 提交动作、读取目标版本；并发执行同一预期版本，验证最多一次成功与冲突返回。
3. 不连接 Neo4j，验证 PG 的列表、详情、双向关系、图展示和有界三跳查询，记录授权、执行计划与耗时。
4. 用真实 Neo4j 和可丢弃样例验证 PG 事件投影、受限 Cypher 三跳遍历及 PG 属性批量读取。对比两种计划的路径、字段、计数和分页，注入图库不可用、滞后、图提交后 PG 标记失败和乱序重试。
5. 以独立游标重建，核对投影清单、关系历史和水位。验证重复投递不重复建边，重放不触发自动化或外部回写。
6. 验证执行时重新授权、幂等重试、JSONB 往返、契约生成与后端迁移升级/恢复。
7. 按 §5.13 验证 jCasbin 候选、单对象与查询范围一致性、策略发布与撤权；未验证不视为正式选型。
8. 按 §5.1/§5.15 验证真实认证、个人/机器凭据、账号状态与管理失败，先验证协议再实现完整页面。

需求编号、所有者、里程碑和 E2E 对应关系以[交付追踪表](requirements/delivery.md#需求到交付的追踪)维护；P1/P2 按批准范围另排，不因有编号就宣称已交付。

前置业务决策尚未确认时只做验证候选方案的 spike，不将其作为生产设计已批准的证据。
M2 用实际对象服务复验 PG 和 Neo4j 两条查询路径及故障恢复，保留实际执行计划和结果对照。M6 补齐批准的 RPO/RTO 实测。

**首期验收同时覆盖启用和关闭 Neo4j 的场景。** 容器健康、仅运行 PG 或调用图接口后全部回退到 SQL，均不足以证明实际图查询通过。

---

## 9. 当前技术取舍与重新评估条件

当前默认方案应有实际需求与成本依据；重新评估时记录证据并按 §5.10 审查。技术选型可按 ADR 调整，不将组件名称当作永久禁令。

| 方案 | 判断 | 触发条件（何时才重新评估） |
|---|---|---|
| Neo4j 单库作账本 | 否。属性嵌套、聚合、审计、热备四项都不合适 | 不存在——账本留在 PG |
| 完整属性图投影 | 采用轻量级投影，完整属性由 PG 管理 | 仅在实测需要且授权等价时增补个别投影字段，见 [ADR-0042](adr/0042-lightweight-graph-projection.md) |
| PG 与 Neo4j 对等双写 | 否。必然要对账 | 不存在——改为事件投影 |
| Milvus | 当前规模优先 pgvector | 召回率、延迟或资源目标经测量无法满足；数量只作参考 |
| Kafka | 当前 outbox 足够 | 出现经度量的吞吐、保留期或多消费者隔离需求；重放本身不是触发条件 |
| 微服务 / 网关 / 注册中心 | 否。一个团队都没有，拆分只增加联调与运维 | 出现两个以上能独立发布的团队 |
| Keycloak UMA 做对象权限 | 否。资源要注册、策略要用它的模型表达，对象是动态十万级的 | 不存在——判定回业务侧 |
| Spring Modulith | 否。Maven 多模块 + ArchUnit 已够 | 模块间事件需要框架级追踪 |
| Spring Batch | 否。日千次动作不需要批处理框架 | 出现百万行级离线对账任务 |
| 无边界地交替写同一业务表、额外引入第三套业务DAO | JPA与jOOQ按场景协作，默认写入路径明确 | 依§5.7与ADR-0035统一DDL、事务、实体缓存及模块归属 |
| 无明确职责的公共模块 | 当前公共能力归属 core/platform 或拥有业务的模块 | 新增模块须证明职责、调用方与现有归属不适用；工具类后缀不作为否决条件 |
| jCasbin | 优先验证的嵌入式授权候选，尚未正式引入 | 单对象、查询范围与撤权共同验证后决定，见 §5.13 |
| OpenFGA / Cerbos | 当前不默认增加独立授权服务 | 关系授权或策略治理需求超出当前候选能力，且运维代价可接受时 ADR 评估 |
| 嵌入式 Flowable | 不默认引入，也不禁用 | 明确需要多级、分支、会签、转办或超时等审批能力时，按 §5.12 评估与 ADR 决策 |
| 前端 `feature-` 前缀 / `packages/web/*` 嵌套 | 否。第二个命名空间 / 装饰性层级 | 不存在 |
| 手写跨端契约副本 | 否。契约须生成 | 本地 UI 状态与组件类型不在禁令范围 |
| 回落直连单源取数 | 否。两套取数 = 两套语义 | 不存在 |
| Spring Data Neo4j 实体映射 | 否。同一个理由：类型运行时可变 | 不存在 |

---

## 10. 待确认决策与实现阻断点

技术主干保留，候选版本尚未实测。以下业务决策未确认前，不视为已定稿。**未确认前，相关实现按"待定"处理，不要自行拍板。**

1. **演示环境的源怎么造**
   - **A（推荐）**：PG（ERP）+ MySQL（门户）+ 文件 / HTTP（仓储）。方言、字符集、NULL 与空串语义、日期处理全都不同，第 4 篇"为什么不能直接把三张表连起来"才讲得实。代价是多一个 1G 容器。
   - **B**：PG + 文件 / HTTP。少一个容器，异构仍成立，但少了"同一份数据在不同库里表现不同"这一层，论证会薄一些。
   - **C**：三个 PG 库。先验证跨库访问与代表性查询，再决定 Trino 是否值得保留；替换取数路径须 ADR，不同时维护两套语义。

2. **对象主键（已确定）**：内部 UUID 加类型内业务键唯一约束。已有实例后保护主键及映射兼容性。

3. **嵌入模型**：本机跑（离线、隐私好）还是调外部 API（效果稳、有成本）？建议**接口抽象 + 两套实现**，默认走外部 API，离线场景切本地。

4. **命令侧状态与并发**：同步维护 PG 当前状态，与完整属性变更快照和成功记录同事务提交。多对象动作的事务边界和冲突处理在动作阶段确定。
5. **动作回写与刷新合并**：刷新只更新来源拥有的属性，保留人工与规则拥有的值。完整同范围读取中缺失的实例标为待删除。回写 ERP、迟到数据与外部补偿仍需确认。
6. **Logic 与运行时模型边界（阻断开放执行）**：确定允许的表达式/函数语言、信任级别、超时、内存、
   文件与网络限制；确定 JSON Schema 支持子集、版本兼容与不支持关键字的拒绝行为。
   新类型与已有控件范围内的属性变化无需发版；新增控件/渲染能力仍需发布代码。
7. **恢复目标（阻断 M6）**。确认 RPO、RTO、备份保留期。用代表性数据测量备份恢复时间，启用图时另测图重建耗时，
   不能把“可以重放”当作“能在目标时间内恢复”。

8. **授权模型与引擎（阻断正式接入与对外开放）**：按 §5.13 验证 jCasbin 候选，确认策略组合、拒绝优先级、
   字段与图遍历语义、身份映射与撤权生效窗口；未实现的数据范围规则不开放。
9. **身份与凭据契约（阻断对外开放）**：确认 realm/client 与 claim 映射、账号管理 API 范围、服务端会话/authorized-client 生命周期、
   刷新/退出方式及浏览器会话的上游状态校验策略。个人和机器凭据期限及撤销窗口已明确，见 §5.15。

10. **数据隔离范围（阻断依赖该范围的持久模型与对外开放）**：单组织部署或多组织/空间隔离、资源/配置归属、主体映射与委派范围待确认，不自动新增多租户或共享能力。见[资源契约](requirements/resource-lifecycle.md)。
11. **输入与运行产物保留（阻断相关来源开放及恢复承诺）**。确认来源原件和内容版本、导出及附件的配额、期限、清理和恢复检查点。无可重读输入时不承诺原批次复现。

决策按其阻断范围推进，互不依赖的验证可继续；不允许把待定方案写成既成事实。

---

## 11. 硬规则清单（AI 最容易违反的）

这一节是执行清单。架构边界必须遵守；当前选型的调整按 ADR 执行，命名偏好不替代职责审查。

### 11.1 边界与选型约束

1. **业务持久层按场景分工并统一基础约束**：固定系统数据用JPA，数据加工与SQL密集场景用jOOQ，启用Neo4j时用官方Driver；Flyway独占DDL，同PG统一事务，明确表的默认写入方。变更分工须ADR，见§5.7与ADR-0035。
2. **不要拆微服务**：不加网关、注册中心、配置中心、服务发现。
3. **不要跨模块读表**：不在 SQL 里 join 别的模块的表，不在代码里 import 别的模块的 DAO。
4. **公共能力按职责归属**：允许职责单一的工具类，禁止无明确职责的公共堆放区；归属与准入见 §2.6。
5. **对象与关联以 PG 为准**。首期实现 PG 常规查询和 Neo4j 关系遍历。只有投影器可以按清单将实例节点和关联边写入图中，业务动作不直接改图。索引、约束、重建和修复走受控管理入口。
6. **不要让模块包直接 `fetch`**：一律走 `@ontoaxis/web` 的调用器。
7. **不要手写跨端契约副本**：`contract` 里的一切由生成得来。
8. **授权入口统一**：前端不复制规则；REST/MCP、审批与自动化共用 ont-access，执行时重校验，查询范围须在分页聚合前生效。详见 §5.13。
9. **按需求评估框架与运行组件**：依据 §9/§5.10 审查，不以名称一律禁用；复杂审批优先评估嵌入式流程引擎，见 §5.12。
10. **原始表和数据集不保存业务行**。数据集只发布清洗后的结构和参数化 SQL 及必要元数据。Trino 禁止 `SELECT *`，按需有界读取。对象模块拥有实际实例、关联及同步提交，详见 §5.2 和[执行契约](requirements/data-build.md)。
11. **不要用 `latest` 镜像标签**；全部 `@sha256:` 锁定。
12. **根 pom 固定 Boot parent/BOM 精确版本**；受管依赖省略版本，未受管依赖及插件锁定版本。
13. **不要把 MySQL 当本系统数据库**；它只是 demo 里"别人家系统"的替身。
14. **不要在动作代码里直接调自动化**；发领域事件。
15. **不要写"回落直连单源"的第二套取数逻辑**。
16. **ont-core承载后端基础框架**：允许Spring/JPA/jOOQ，禁止依赖Servlet、Spring MVC、ont-web或业务模块；见ADR-0037。
17. **不要在前端包之间互相 import**（业务包不得依赖业务包）；跨模块流程放 `apps`。
18. **已有渲染能力内新增对象类型不发前端版本**；新增控件或渲染能力仍按代码变更发布。

### 11.2 必须做

1. **PG 是业务事实的权威存储**：对象动作按命令侧方案将状态变更、事件和成功审计同事务提交；配置、数据集定义、对象同步记录和流程运行数据按职责持久化，不能把所有 PG 写入限定为两张表。
2. **启用图时投影幂等与有序**：事件去重、版本防回退、稳定关系身份；`MERGE` / `ON CONFLICT` 只是实现手段，跨库按至少一次投递处理。
3. **JPA实体/jOOQ表对象按模块归属 + ArchUnit 卡边界**：构建期失败，不靠评审；Wiki 数据仅通过 ont-wiki 公开服务访问，aip 不越界读表。
4. **基础框架与HTTP分离**：ont-core提供中立契约、持久化及事件；ont-web提供HTTP支持。基础业务由ont-basic-service承载，Controller/VO由ont-basic-web承载。
5. **定义只有一个来源**：契约从 OpenAPI / JSON Schema 生成；前端生成物提交、后端生成物不提交。
6. **业务包名与后端模块同名**；独立接入通过 `modules.ts` 注册，组合能力通过公开入口复用。
7. **每个新增常驻组件必须同时给出**：健康检查、内存上限、降级行为。
8. **新增依赖按 §5.10 分级审查**，记录维护状态、许可证、体积与兼容性。
9. **命令执行遵循 §4.6**，源刷新、回写与运行时执行按 §10 的业务决策实施。
10. **权限默认拒绝**，单对象判定与查询范围保持一致；策略故障不放行，撤权与缓存须有验证依据。
11. **按分篇编码规范实现与复查**：设计边界、后端、前端、安全性能及验证规则以 standards 对应文件为准，禁止套用不适用技能。

### 11.3 提交前自检

- [ ] 有没有新增跨模块的表 join 或 DAO 引用？
- [ ] 有没有在业务代码里拼 SQL 字符串？
- [ ] 有没有手写本该生成的类型？
- [ ] 有没有让前端判断"能不能执行"？
- [ ] 新增依赖是否按 §5.10 完成审查或 ADR？
- [ ] 独立模块接入是否保持现有业务页面稳定，组合流程是否使用公开入口？
- [ ] 是否验证并发冲突、重复/乱序投影、执行时授权与故障恢复？
- [ ] 是否按 §2.6 明确公共能力归属，避免无关方法聚合与重复实现？
- [ ] 是否按 §5.13 验证查询范围、字段、分页统计、图路径、策略切换与撤权？
- [ ] 是否按 §5.15 验证真实登录、用户/角色/凭据管理、账号停用、机器轮换与秘密不泄漏？
- [ ] 审批接入是否通过引擎 API，验证任务权限、请求绑定、执行重校验与回调幂等？

---

## 12. 附录 A · M0 施工清单（文件级）

源码骨架已按以下分区创建；模块内部迁移、生成器和业务配置仍按 M0/功能设计逐项接入，不视为已实现。

```
ontoaxis/
├── README.md
├── AGENTS.md                            按需加载入口
├── docs/                                需求、设计、规范、ADR
├── docker-compose/                      已创建的四个基础服务配置
├── scripts/                             项目级依赖检查
├── backend/
│   ├── pom.xml                          Java25 / Boot BOM / 模块聚合
│   ├── ont-core/  ont-web/  ont-access/  ont-basic-service/
│   ├── ont-llm/  ont-mcp/
│   ├── ont-dataconnection/  ont-pipeline/  ont-dataset/
│   ├── ont-object/  ont-logic/  ont-automation/
│   ├── ont-wiki/  ont-workshop/  ont-aip/
│   └── app/                             唯一 main() 和应用 jar
└── frontend/                            pnpm workspace（见 §3.1）
```

M0 的完成顺序（相关业务决策未确认时只做可丢弃 spike，不固化领域实现）：

1. 验证 PG、Keycloak、Trino、Neo4j 的启动、健康与 digest 锁定，用官方 Driver 验证认证、读写和断连处理。
2. pgvector 在 PG 18 建扩展 + HNSW 索引
3. Boot 4.2 + Spring AI + jOOQ 依赖解析与最小启动
4. JSONB 往返 + `ON CONFLICT` + 向量排序三件 spike
5. `frontend/` 脚手架：workspace + `platform` 的 `Module` 接口 + 空 `object` 包，跑通"注册一行出现一个空页面"
6. `contract` 生成脚本 + CI 校验"重新生成无 diff"
7. 按 §8.1 做端到端与故障注入验证，记录未验证项，不以健康检查代替业务验收

---

## 13. 附录 B · 术语

| 词 | 本文档中的含义 |
|---|---|
| 类型 / 实例 | 类型是模板（声明字段与约束），实例是具体一条（可被单独指向、单独授权） |
| 系统管理 | ont-basic-service：角色及授权配置、身份映射、菜单、通用字典、参数、偏好与通知；统一入口不改变各模块数据所有权 |
| 身份接入与访问管理 | ont-access：身份接入、权限上下文、拦截判定与访问凭据执行；认证凭据来源遵循 Keycloak/个人令牌契约 |
| 动作类型 | 能对对象做的事，带前置条件与契约；不是随便调接口 |
| 投影器 | 启用图时，按 PG 事件维护 Neo4j 实例标识、必要属性与关联边的唯一业务写入方 |
| 逻辑数据集 | 发布清洗后的输出结构及参数化 SQL，按需查询。定义版本只标识查询逻辑，业务行由对象实例持有 |
| LLM Wiki | ont-wiki 独立知识模块，为 AIP 等提供语义与经过审核的知识；不替代可执行规则 |
| 词条 | Wiki 中的知识记录，包含解释、来源、版本与适用范围，不直接替代业务计算 |
| 契约（contract） | 接口的形状，前端由它生成，不手写 |
| 平台包 | `contract / web / ui / renderer` 四个，默认闭集，变更须 ADR |
| M0 | 环境与版本验证，含 Neo4j 最小投影、路径查询和无图库运行验证 |

---

*本文件为 OntoAxis 技术口径的唯一来源，取代同名 HTML 展示版。变动须改本文件并升 `version`。*

首次管理员使用通用角色/身份角色/权限/角色权限模型，system_admin 是内置角色，不维护管理员专用授权表。见 [ADR-0015](adr/0015-generic-role-authorization.md)。
