# 基础模块详细设计索引

需求以[需求索引](../OntoAxis_需求文档.md)为准，本文仅作为实现设计入口，按任务加载，不默认读取全部文档。

对象存储、查询路由与图恢复见[统一对象查询与轻量级图投影](object-query-and-graph-projection.md)及 [ADR-0042](../adr/0042-lightweight-graph-projection.md)。

原始表、数据集和对象实例各保存什么，见[逻辑数据集与对象实例存储](logical-datasets-and-object-storage.md)及 [ADR-0043](../adr/0043-logical-datasets.md)。

从原始表搭建清洗流程、配置质量门禁、发布定义和按版本查询，见[数据管道与逻辑数据集](pipeline-and-datasets.md)和[数据集质量检查](dataset-quality.md)。

从数据集生成属性、配置主键和标题键、预览映射及保存更改，见[对象类型与数据集映射](object-types.md)。

应用搭建、对象联动、函数和动作绑定及发布回退，见 [Workshop 功能对照清单](workshop-checklist.md)与[编辑器及运行设计](workshop.md)。

| 设计 | 覆盖模块 | 读取场景 |
|---|---|---|
| [登录与 Keycloak 身份集成](foundation-identity.md) | platform、access；app/platform 接入，system 保持通用管理边界 | OAuth2 Client/Login、回调、会话、CSRF、JWT/PAT 认证隔离、身份映射与退出 |

当前最小闭环实现及未覆盖范围见[登录实现说明](login-implementation.md)。

字典定义、多层选项及参数的声明和生效方式见[字典与系统参数](dictionary-parameters.md)。其余基础能力见[系统需求](../requirements/system.md)。
认证方案变更见 [ADR-0010](../adr/0010-server-oauth2-client.md)，具体实现和版本兼容性仍需验证。

前后端构建、Nginx 统一入口、Docker/Compose 与独立更新见[独立部署说明](separate-deployment.md)。

首次管理员用户名引导、初始化状态表及事务边界见[系统首次初始化](system-initialization.md)。

功能权限编码、Controller入口注解、单资源/字段授权和数据范围查询的详细契约见[权限控制设计](authorization.md)。

菜单配置、当前用户导航、路由守卫和按钮能力见[菜单、路由与按钮权限](menu-authorization.md)。

角色 CRUD、成员选择、角色权限配置与菜单管理的首期落地范围，见[管理功能实现说明](access-menu-implementation.md)。

系统表前缀、ID/code及增量/整批提交版本语义见[ADR-0016](../adr/0016-system-table-ids-and-commands.md)。

访问管理仓储分工、外部身份引用用途及用户ID关联示例、登录日志区别、授权/菜单审计历史与增量接口见[访问管理持久化](access-persistence.md)。

角色、菜单、字典与参数共用的审计字段、设施归属、白名单快照与提交后故障隔离见[统一管理操作审计](operation-audit.md)。

初始建表文件、独立数据脚本、全局Flyway版本及jOOQ执行范围见[数据库脚本组织](database-scripts.md)。

角色、权限、成员、身份目录、实时鉴权及启动同步的服务分工见[访问管理服务职责](access-services.md)。

jOOQ仓储的上下文、可用性、严格UUID及模块缺省行为复用见[jOOQ仓储公共基础能力](jooq-repository.md)。

前端页面、编辑组件与API按功能目录组织，当前角色/菜单/登录的实际布局见[前端功能目录](frontend-features.md)。

前端Axios实例、同源/CSRF、错误隔离、超时与取消见[前端统一HTTP请求](frontend-http.md)。

资源前缀、list动作、公共分页VO及四类整数状态码响应见[API统一契约](api-response.md)。

登录后的常驻应用栏、应用菜单及菜单类型映射见[应用工作台](application-workspace.md)。

系统授权数据与访问执行的当前职责见[access/system边界](access-system-boundary.md)；统一操作类型CRUD、手填菜单路由及动态操作绑定见[操作类型与菜单配置](operation-type-menu-configuration.md)。

HTTP入口访问控制与纯业务Service分离、目标事实及前置版本、可信审计元数据和非HTTP说明边界见[ADR-0029](../adr/0029-entry-authorization-business-services.md)与[后端规范](../standards/backend.md#入口授权与业务服务边界)。

权限注解的四个参数、可选数据来源自动匹配及统一请求快照见[ADR-0031](../adr/0031-minimal-permission-annotation.md)。

通用 CRUD 自动变更通知、Auditable 标识及独立辅助审计消费者见[业务变更通知与可选操作审计](operation-audit.md)和[ADR-0032](../adr/0032-crud-change-notification.md)。

变更通知复用 Spring ApplicationEventPublisher 与事务事件监听的实现约束见[ADR-0033](../adr/0033-spring-transaction-events.md)。

RequiresPermission 的 Spring Security 原生授权管理器、拦截器注册及可信入口上下文生命周期见[ADR-0034](../adr/0034-native-method-authorization.md)。

系统基础数据JPA、SQL密集场景jOOQ、统一PG事务与实体快照边界见[JPA与jOOQ持久化协作](jpa-jooq-persistence.md)。

core实体与通用Repository、仓储触发事件及可选记录信息映射见[通用仓储设计](repository-crud.md)。

[LLM Wiki](wiki.md) · [AIP 智能助手](aip-chat.md) · [Chatbot Studio 功能清单](chatbot-studio.md) · [AIP Logic](aip-logic.md) · [AIP Evals 功能清单](aip-evals-checklist.md) · [助手评估与 Trace](aip-evals.md) · [Logic 评估与节点追踪](aip-logic-evals.md) · [多目标套件与隔离场景](aip-eval-suites.md) · [保存和复用对象集合](saved-object-sets.md) · [数据血缘与影响分析](workflow-lineage.md)
