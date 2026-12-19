# 按依赖顺序复查调用路径与代码可读性

复查日期为 2026-12-19。依据[项目设计原则](../standards/design.md#调用路径与可读性)和[交付复查要求](../standards/verification.md#可读性复查)。

## 范围和方法

从 Maven 聚合顺序与工作区依赖得到复查顺序。先检查基础能力，再追踪使用方，最后检查 app 装配。使用 Java 与 TypeScript 语法树辅助筛选单语句转发、同名重载、嵌套参数、多步骤回调和宽泛的局部函数名。前端扫描包含 Vue 脚本，修改的模板另核对事件名称和引用。生成的接口文件按契约验证。

本次扫描覆盖 1,460 个生产 Java 文件及 504 个手写 TypeScript 或 Vue 脚本文件。人工复核聚焦候选项与实际调用方。语法树无法完整解析动态派发、Spring 代理或所有模板运行时行为，文件覆盖数不代表每行都经过人工验收。

## 后端

| 依赖顺序 | 本次处理和保留的边界 |
| --- | --- |
| ont-core | 明确本地凭据密钥加载语义。模型执行记录分开构造上下文和调用记录器，保留异常传播及作用域恢复。 |
| ont-web | 拆开任务仓储获取、标识校验、按身份查询及详情转换，明确租约执行和隔离区路径解析。 |
| ont-access | 移除角色授权的权限集合转发，明确身份目录读取、标识校验及用户分页。保留身份目录预算和授权快照。 |
| ont-basic-service | 明确菜单字段更新与目录回显，用户群组查询单独取值，保留缺失目录降级。 |
| ont-basic-web | 按操作拆开服务结果、VO 转换和返回。区分审计日志分页与普通页面参数。 |
| ont-mcp | 工具输入定义与响应构造分步执行，错误分类与构造错误响应分开。 |
| ont-dataconnection | 分开 Trino 元数据 SQL 构造与执行，统一表单字段编码，区分所有者查询、版本校验和同步。 |
| ont-llm | 精简对话重载路径，模型启动预算、提供商版本和增量结果组装采用明确名称。 |
| ont-pipeline | 区分节点引用解析、编译、追加查询步骤、已发布执行和质量判断。先得到批次执行结果再判断。 |
| ont-dataset | 明确数据集修订保存、预览与导出共用的查询执行，保留各自校验。 |
| ont-object | 对象类型详情的定义、版本和引用分步查询。拆开映射条件，区分同步读取、模拟修改和仓储行转换。 |
| ont-logic | 函数试跑前分别取得授权、策略和草稿。在预算回调内构造程序并求值。 |
| ont-automation | 区分自动化执行与步骤目标调用，审批申请与结果更新分步完成。 |
| ont-wiki | 知识检索的详情加载与可见性判断分开，明确比较文本准备与模型执行。 |
| ont-workshop | 明确血缘分支变更、布局控制字符校验及应用详情转换。 |
| ont-aip | 助手不同入口直达同一运行方法，区分生成、交付检查和存储。保留受限回答的流式限制、模拟隔离及失败记录。 |
| ontoaxis-app | 血缘节点读取和限量处理分开，权限检查结果采用具名构造方法。同步核对接口和异常栈测试。 |

## 前端

| 包或应用 | 复查与调整 |
| --- | --- |
| contract | 仅含生成的管理与会话契约。保留生成物，通过契约检查验证。 |
| web | 下载前先校验同源 URL，再向 HTTP 客户端传递地址。 |
| ui | 明确图标目录加载、打开筛选弹窗和提交搜索，保留表单原生提交语义。 |
| renderer | 行选择直接发送事件，排序转换仍使用具名方法。 |
| access | 分离授权、凭据查询与响应解析，明确机器工具策略加载和保存。 |
| aip | 拆开助手与 Logic 保存、评估请求及页面状态更新，明确节点折叠操作。 |
| automation | 区分规则版本加载、规则回填、草稿保存和步骤折叠。 |
| basic | 拆开基础管理请求与返回结构校验，保留原有分页、权限与错误语义。 |
| dataconnection | 先获取元数据再解析，保留字段结构校验。 |
| dataset | 区分版本加载和菜单命令，分开请求和结果转换。 |
| logic | 先准备函数输入，再求值。发布完成后再更新编辑状态。 |
| object | 分开关联编辑的数据集加载和绑定，明确对象选择切换。 |
| pipeline | 区分节点替换、预览和草稿保存，保留规则字段更新时的重置逻辑。 |
| wiki | 区分打开文章版本、保存草稿和提交流程操作。 |
| workshop | 区分加载、回填和发布，先处理字面值转义再更新绑定。 |
| ontoaxis-web | 血缘画布先计算布局和展开结果，再修改画布，保留选择及历史状态。 |

## 验证


| 检查 | 结果与依据 |
| --- | --- |
| 后端编译与回归 | 修复后通过。先执行 `mvn -o -T 3 -B -f backend/pom.xml -fae package`，首轮 728 项中 719 项通过、2 项失败、7 项按环境条件跳过。一个断言只允许读取授权快照，遗漏已存在的有效角色主键查询。另一个断言仍检查 Trino 旧方法名。保留精确的方法集合检查及异常栈、敏感内容校验。修正后对受影响的 33 个测试类执行定向打包回归，190 项全部通过，其中包含两个失败用例。没有将两轮相加计数。 |
| 后端覆盖限制 | 未验证。缺少 `ONTOAXIS_TEST_TRINO`、`ONTOAXIS_TEST_NEO4J` 及 `ONTOAXIS_TEST_SOURCE_PASSWORD`，跳过本地 Trino、图投影和数据源注册前连接测试。使用临时 PostgreSQL 的集成用例已运行。 |
| 前端类型与构建 | 通过。`pnpm --dir frontend build` 包含应用和端到端测试类型检查。`pnpm --dir frontend test:web` 的 9 项通过。 |
| Chrome 交互 | 修复验证环境后通过。使用本地生产构建预览，按 Playwright 配置执行，排除真实服务写入用例。390 项中 388 项首轮通过。未关联登录回调的用例需要后端代理，使用项目原有 OpenAPI 测试身份配置启动隔离后端后单独复跑通过。合计 389 项通过。 |
| 真实身份联调 | 未验证。缺少专用测试账号，真实 Keycloak 登录跳过。未在真实管理环境执行创建角色和菜单的测试。其余页面用例主要使用模拟 API。 |
| 项目边界 | 通过。`python scripts/check-boundaries.py`、`python scripts/check-migrations.py`、`python scripts/check-deployment-artifacts.py`、`pnpm --dir frontend check:contract` 和 `git diff --check`。 |

定向回归使用下列命令。

```powershell
mvn -o -T 3 -B -f backend/pom.xml "-Dtest=*TracerTest,*RemoteSourceTest,*Model*Test,*Agent*Test,*MappingTest,*Wiki*Test,*Lineage*Test,*Automation*Test,*Keycloak*Test,DataSourceDiagnosticsTest,AuthorizationRuntimeContextTest,*RoleGrant*Test,LoginSecurityTest,Task*Test,OpenApiContractTest,AccessManagementTest#agentRunLifecycle+agentLifecycle+objectAccessLifecycle+objectWriteLifecycle+automationAdvanced+automationLifecycle+remoteSync+remoteAuthorization+persistentTaskLifecycle+workflowLineage+resolvesLiveGroupGrantsAndSuspension" "-Dsurefire.failIfNoSpecifiedTests=false" -fae package
```
