# 可读性建议逐项复查

2026-12-19 对[模块复查](2026-12-19-module-readability.md)后的 96 项建议逐项追踪了声明和使用位置。共涉及 82 个被提示的源码文件。序号和行号对应修改前的 `pnpm --dir frontend check:readability --review` 输出，链接指向当前文件。

62 项涉及命名，34 项涉及调用嵌套。按[可读性规范](../standards/design.md#调用路径与可读性)分别处理，未改动检测规则、适用目录或阈值。Java 内部方法重命名同步到调用方、测试替身和按名称检查权限的测试。HTTP 路径、OpenAPI 操作标识、Vue 组件事件名和响应字段保留原约定。

| 序号 | 文件及原行号 | 处理 | 复核要点 |
| ---: | --- | --- | --- |
| 1 | [LineagePermissionController.java](../../backend/app/src/main/java/io/ontoaxis/app/controller/LineagePermissionController.java) 55 | 拆分表达式 | 权限分析结果先保存在单独变量中，再包装响应 |
| 2 | [AgentEvalController.java](../../backend/ont-aip/src/main/java/io/ontoaxis/aip/controller/AgentEvalController.java) 103 | `run` → `runAgentEvaluation` | 标明运行助手评估集 |
| 3 | [AgentEvalController.java](../../backend/ont-aip/src/main/java/io/ontoaxis/aip/controller/AgentEvalController.java) 145 | 拆分表达式 | 区分分析文本和 HTTP 响应 |
| 4 | [AgentRunController.java](../../backend/ont-aip/src/main/java/io/ontoaxis/aip/controller/AgentRunController.java) 67 | `run` → `runAgent` | 明确本次请求执行助手对话 |
| 5 | [AiLogicEvalController.java](../../backend/ont-aip/src/main/java/io/ontoaxis/aip/controller/AiLogicEvalController.java) 107 | `run` → `runLogicEvaluation` | 标明运行 Logic 评估集 |
| 6 | [AiLogicEvalController.java](../../backend/ont-aip/src/main/java/io/ontoaxis/aip/controller/AiLogicEvalController.java) 168 | 拆分表达式 | 保留 Logic 目标标志，先取得分析文本 |
| 7 | [AiLogicRunController.java](../../backend/ont-aip/src/main/java/io/ontoaxis/aip/controller/AiLogicRunController.java) 69 | `run` → `runLogicFunction` | 区分函数运行与评估 |
| 8 | [EvalSuiteController.java](../../backend/ont-aip/src/main/java/io/ontoaxis/aip/controller/EvalSuiteController.java) 192 | `run` → `runEvaluationSuite` | 标明多目标套件执行 |
| 9 | [JooqAgentEvalRepository.java](../../backend/ont-aip/src/main/java/io/ontoaxis/aip/repository/impl/JooqAgentEvalRepository.java) 65 | `get` → `loadAgentEvaluation` | 按助手标识读取评估集 |
| 10 | [JooqAgentRepository.java](../../backend/ont-aip/src/main/java/io/ontoaxis/aip/repository/impl/JooqAgentRepository.java) 167 | 拆分表达式 | 助手发布和修订记录分别更新，每次立即核对行数 |
| 11 | [JooqAiLogicEvalRepository.java](../../backend/ont-aip/src/main/java/io/ontoaxis/aip/repository/impl/JooqAiLogicEvalRepository.java) 62 | `get` → `loadLogicEvaluation` | 按函数标识读取评估集 |
| 12 | [JooqAiLogicRepository.java](../../backend/ont-aip/src/main/java/io/ontoaxis/aip/repository/impl/JooqAiLogicRepository.java) 184 | 拆分表达式 | 函数发布和修订记录分别更新，每次立即核对行数 |
| 13 | [JooqChatRepository.java](../../backend/ont-aip/src/main/java/io/ontoaxis/aip/repository/impl/JooqChatRepository.java) 98 | `get` → `loadChatSummary` | 只加载会话摘要 |
| 14 | [JooqEvalSuiteRepository.java](../../backend/ont-aip/src/main/java/io/ontoaxis/aip/repository/impl/JooqEvalSuiteRepository.java) 92 | `get` → `loadEvaluationSuite` | 按可见范围和锁选项读取套件 |
| 15 | [AgentEvalService.java](../../backend/ont-aip/src/main/java/io/ontoaxis/aip/service/impl/AgentEvalService.java) 111 | `run` → `runAgentEvaluation` | 说明校验、执行和记录的对象是助手评估 |
| 16 | [AgentEvalService.java](../../backend/ont-aip/src/main/java/io/ontoaxis/aip/service/impl/AgentEvalService.java) 150 | 拆分表达式 | 按原顺序取得耗时、评估器轨迹及用例结果 |
| 17 | [AgentEvalStorageService.java](../../backend/ont-aip/src/main/java/io/ontoaxis/aip/service/impl/AgentEvalStorageService.java) 36 | `get` → `loadAgentEvaluation` | 保留助手评估的只读事务和隔离级别 |
| 18 | [AgentRunService.java](../../backend/ont-aip/src/main/java/io/ontoaxis/aip/service/impl/AgentRunService.java) 102 | `run` → `runAgent` | 普通对话直接调用轮次实现 |
| 19 | [AgentRunService.java](../../backend/ont-aip/src/main/java/io/ontoaxis/aip/service/impl/AgentRunService.java) 113 | `run` → `runAgent` | 流式对话直接传入文本回调 |
| 20 | [AgentRunService.java](../../backend/ont-aip/src/main/java/io/ontoaxis/aip/service/impl/AgentRunService.java) 357 | 拆分表达式 | 依次处理上下文键、工具读取、序列化和写入 |
| 21 | [AiLogicEvalService.java](../../backend/ont-aip/src/main/java/io/ontoaxis/aip/service/impl/AiLogicEvalService.java) 117 | `run` → `runLogicEvaluation` | 区分标准评估与实验 |
| 22 | [AiLogicEvalStorageService.java](../../backend/ont-aip/src/main/java/io/ontoaxis/aip/service/impl/AiLogicEvalStorageService.java) 36 | `get` → `loadLogicEvaluation` | 保留 Logic 评估的只读事务和隔离级别 |
| 23 | [AiLogicExecutor.java](../../backend/ont-aip/src/main/java/io/ontoaxis/aip/service/impl/AiLogicExecutor.java) 144 | `run` → `executeDefinition` | 默认轨迹和执行计划直接传入实现，省去中间重载 |
| 24 | [AiLogicExecutor.java](../../backend/ont-aip/src/main/java/io/ontoaxis/aip/service/impl/AiLogicExecutor.java) 159 | `run` → `executeDefinition` | 沿用调用方轨迹和请求标识 |
| 25 | [AiLogicExecutor.java](../../backend/ont-aip/src/main/java/io/ontoaxis/aip/service/impl/AiLogicExecutor.java) 165 | `run` → `executeDefinition` | 明确执行已解析的函数定义，保留递归保护 |
| 26 | [AiLogicRunService.java](../../backend/ont-aip/src/main/java/io/ontoaxis/aip/service/impl/AiLogicRunService.java) 90 | `run` → `runLogicFunction` | 无外部请求号时直接进入执行实现，保留事务限制 |
| 27 | [AiLogicRunService.java](../../backend/ont-aip/src/main/java/io/ontoaxis/aip/service/impl/AiLogicRunService.java) 106 | `run` → `runLogicFunction` | 显式请求号传给同一执行实现 |
| 28 | [EvalSourceService.java](../../backend/ont-aip/src/main/java/io/ontoaxis/aip/service/impl/EvalSourceService.java) 143 | 拆分表达式 | 保持指纹各输入的次序及编码 |
| 29 | [EvalSuiteService.java](../../backend/ont-aip/src/main/java/io/ontoaxis/aip/service/impl/EvalSuiteService.java) 79 | `run` → `runEvaluationSuite` | 运行套件并汇总目标与指标 |
| 30 | [EvalSuiteStorageService.java](../../backend/ont-aip/src/main/java/io/ontoaxis/aip/service/impl/EvalSuiteStorageService.java) 66 | `get` → `loadEvaluationSuite` | 读取套件前保留 Logic 可见性判断 |
| 31 | [ChatCompletionsClient.java](../../backend/ont-llm/src/main/java/io/ontoaxis/llm/integration/ChatCompletionsClient.java) 91 | 拆分表达式 | 分别构造指令、消息、请求体和序列化结果 |
| 32 | [ChatCompletionsClient.java](../../backend/ont-llm/src/main/java/io/ontoaxis/llm/integration/ChatCompletionsClient.java) 138 | 拆分表达式 | 拆分工具参数、属性、函数和工具定义，保留必填约束 |
| 33 | [ModelRegistry.java](../../backend/ont-llm/src/main/java/io/ontoaxis/llm/service/impl/ModelRegistry.java) 64 | `get` → `loadProviderVersion` | 按提供方与版本读取模型连接 |
| 34 | [ObjectLineageProvider.java](../../backend/ont-object/src/main/java/io/ontoaxis/object/service/impl/ObjectLineageProvider.java) 97 | 拆分表达式 | 以具名权限集合保留四项权限的联合判断和短路逻辑 |
| 35 | [OntologyScenarioTransactionService.java](../../backend/ont-object/src/main/java/io/ontoaxis/object/service/impl/OntologyScenarioTransactionService.java) 139 | 拆分表达式 | 依次解析模拟对象标识、读取对象和应用预览 |
| 36 | [WikiRetrievalController.java](../../backend/ont-wiki/src/main/java/io/ontoaxis/wiki/controller/WikiRetrievalController.java) 94 | 拆分表达式 | 先取得知识版本比较结果，再包装响应 |
| 37 | [JooqWikiRepository.java](../../backend/ont-wiki/src/main/java/io/ontoaxis/wiki/repository/impl/JooqWikiRepository.java) 111 | 拆分表达式 | 将向量查询的参数顺序集中写明 |
| 38 | [logic-evals.vue](../../frontend/packages/aip/src/logic/logic-evals.vue) 729 | `run` → `runLogicEvaluation` | 确认后执行 Logic 评估，保留确认条件 |
| 39 | [run-panel.vue](../../frontend/packages/aip/src/logic/run-panel.vue) 446 | `run` → `executeLogicFunction` | 明确试跑面板的执行对象 |
| 40 | [agent-conversation.vue](../../frontend/packages/aip/src/studio/agent-conversation.vue) 626 | 拆分表达式 | 更新会话变量时保留返回值、上轮值和默认值的优先级 |
| 41 | [agent-evals.vue](../../frontend/packages/aip/src/studio/agent-evals.vue) 467 | `run` → `runAgentEvaluation` | 明确助手评估入口 |
| 42 | [preparation-fields.vue](../../frontend/packages/aip/src/suites/preparation-fields.vue) 192 | 拆分表达式 | 优先沿用有效的自有绑定，再回退至同名列或空值 |
| 43 | [suggestion-review.vue](../../frontend/packages/aip/src/suites/suggestion-review.vue) 144 | 拆分表达式 | 拆分空列默认值、生成用例和响应式列表 |
| 44 | [suite-metrics.vue](../../frontend/packages/aip/src/suites/suite-metrics.vue) 203 | 拆分表达式 | 按目标筛出结果后汇总指标，再按运行标识索引 |
| 45 | [function-tool.vue](../../frontend/packages/aip/src/tools/function-tool.vue) 214 | `run` → `executeSelectedFunction` | 执行所选函数，保留集合参数绑定 |
| 46 | [query-tool.vue](../../frontend/packages/aip/src/tools/query-tool.vue) 231 | `run` → `loadQueryPage` | 对象和关联共用分页查询，翻页事件同步更新 |
| 47 | [permission-preview.vue](../../frontend/packages/object/src/security/permission-preview.vue) 162 | `run` → `previewPermissions` | 按当前主体预览数据权限 |
| 48 | [knowledge-retrieval.vue](../../frontend/packages/wiki/src/articles/knowledge-retrieval.vue) 261 | `run` → `runKnowledgeOperation` | 检索、索引和比较继续共用知识操作入口 |
| 49 | [OpenApiConfiguration.java](../../backend/app/src/main/java/io/ontoaxis/app/config/OpenApiConfiguration.java) 135 | 拆分表达式 | 以单个安全要求组合会话和防伪请求头 |
| 50 | [ExternalAuthenticationManager.java](../../backend/ont-access/src/main/java/io/ontoaxis/access/security/ExternalAuthenticationManager.java) 83 | 拆分表达式 | 先读取签发方，再配置默认令牌校验器 |
| 51 | [DefaultDataScopeService.java](../../backend/ont-access/src/main/java/io/ontoaxis/access/service/impl/DefaultDataScopeService.java) 143 | 拆分表达式 | 按部门复用成员缓存，合并后检查上限 |
| 52 | [AutomationScheduler.java](../../backend/ont-automation/src/main/java/io/ontoaxis/automation/config/AutomationScheduler.java) 45 | `process` → `dispatchAutomations` | 明确调度器负责派发自动化 |
| 53 | [ActionReviewCallbackService.java](../../backend/ont-automation/src/main/java/io/ontoaxis/automation/service/impl/ActionReviewCallbackService.java) 41 | `handle` → `applyReviewDecision` | 明确记录审核决定并按状态恢复执行 |
| 54 | [DefaultAuthorizationQueryService.java](../../backend/ont-basic/ont-basic-service/src/main/java/io/ontoaxis/basic/service/impl/DefaultAuthorizationQueryService.java) 131 | 拆分表达式 | 区分角色已授予、启用和已声明的权限 |
| 55 | [NotificationController.java](../../backend/ont-basic/ont-basic-web/src/main/java/io/ontoaxis/basic/controller/NotificationController.java) 79 | 拆分表达式 | 先取得未读计数 |
| 56 | [NotificationController.java](../../backend/ont-basic/ont-basic-web/src/main/java/io/ontoaxis/basic/controller/NotificationController.java) 91 | 拆分表达式 | 分开读取通知、转换视图和返回响应 |
| 57 | [RoleDataScopeController.java](../../backend/ont-basic/ont-basic-web/src/main/java/io/ontoaxis/basic/controller/RoleDataScopeController.java) 57 | `get` → `getRoleDataScope` | 角色数据范围查询，保留权限标识 |
| 58 | [DataSourceController.java](../../backend/ont-dataconnection/src/main/java/io/ontoaxis/dataconnection/controller/DataSourceController.java) 225 | 拆分表达式 | 先取得编辑时可回填的账号名 |
| 59 | [DataSourceController.java](../../backend/ont-dataconnection/src/main/java/io/ontoaxis/dataconnection/controller/DataSourceController.java) 281 | 拆分表达式 | 明确测试结果是可见模式数 |
| 60 | [FeishuLoginController.java](../../backend/ont-dataconnection/src/main/java/io/ontoaxis/dataconnection/controller/FeishuLoginController.java) 67 | 拆分表达式 | 单独保存飞书授权登录结果 |
| 61 | [FeishuLoginController.java](../../backend/ont-dataconnection/src/main/java/io/ontoaxis/dataconnection/controller/FeishuLoginController.java) 98 | 拆分表达式 | 明确返回登录就绪状态 |
| 62 | [SourceSyncPlanController.java](../../backend/ont-dataconnection/src/main/java/io/ontoaxis/dataconnection/controller/SourceSyncPlanController.java) 55 | `get` → `getSourceSyncPlan` | 查询来源同步计划 |
| 63 | [OntSourceSyncPlan.java](../../backend/ont-dataconnection/src/main/java/io/ontoaxis/dataconnection/entity/OntSourceSyncPlan.java) 119 | `run` → `toSyncRun` | 从已刷新版本生成本轮输入，不启动同步 |
| 64 | [FeishuClient.java](../../backend/ont-dataconnection/src/main/java/io/ontoaxis/dataconnection/integration/FeishuClient.java) 118 | 拆分表达式 | 单列授权码换取令牌的表单参数 |
| 65 | [FeishuClient.java](../../backend/ont-dataconnection/src/main/java/io/ontoaxis/dataconnection/integration/FeishuClient.java) 128 | 拆分表达式 | 读取刷新令牌后构造刷新表单 |
| 66 | [TrinoMetadataClient.java](../../backend/ont-dataconnection/src/main/java/io/ontoaxis/dataconnection/integration/TrinoMetadataClient.java) 185 | 拆分表达式 | 分别构建限定表名、投影、取样限制和渲染结果 |
| 67 | [OnlineDocumentSyncService.java](../../backend/ont-dataconnection/src/main/java/io/ontoaxis/dataconnection/service/impl/OnlineDocumentSyncService.java) 117 | 拆分表达式 | 直链按目标、凭据、远程文档和内容转换分步处理，保留飞书分支 |
| 68 | [SourceSyncPlanService.java](../../backend/ont-dataconnection/src/main/java/io/ontoaxis/dataconnection/service/impl/SourceSyncPlanService.java) 92 | `get` → `getSourceSyncPlan` | 按来源及端点版本读取计划 |
| 69 | [ActionExecutionController.java](../../backend/ont-object/src/main/java/io/ontoaxis/object/controller/ActionExecutionController.java) 121 | `run` → `getActionResult` | 按请求标识查询动作结果，不执行动作 |
| 70 | [ObjectScheduleController.java](../../backend/ont-object/src/main/java/io/ontoaxis/object/controller/ObjectScheduleController.java) 53 | `get` → `getObjectSchedule` | 查询对象同步计划 |
| 71 | [ObjectSyncController.java](../../backend/ont-object/src/main/java/io/ontoaxis/object/controller/ObjectSyncController.java) 76 | `run` → `syncObjects` | 明确触发对象同步或预览 |
| 72 | [JooqActionRunRepository.java](../../backend/ont-object/src/main/java/io/ontoaxis/object/repository/impl/JooqActionRunRepository.java) 86 | `get` → `loadActionRun` | 读取动作执行记录，保留加锁选项 |
| 73 | [JooqActionTypeRepository.java](../../backend/ont-object/src/main/java/io/ontoaxis/object/repository/impl/JooqActionTypeRepository.java) 132 | `get` → `loadActionType` | 读取动作类型，区分历史版本 |
| 74 | [JooqGraphQueryRepository.java](../../backend/ont-object/src/main/java/io/ontoaxis/object/repository/impl/JooqGraphQueryRepository.java) 236 | 拆分表达式 | 分别标明遍历方向对应的两列和本步连接条件 |
| 75 | [JooqLinkTypeRepository.java](../../backend/ont-object/src/main/java/io/ontoaxis/object/repository/impl/JooqLinkTypeRepository.java) 112 | `get` → `loadLinkType` | 读取关联类型，保留端点锁定流程 |
| 76 | [JooqObjectInstanceRepository.java](../../backend/ont-object/src/main/java/io/ontoaxis/object/repository/impl/JooqObjectInstanceRepository.java) 298 | `get` → `loadObjectInstance` | 按安全投影读取单个实例 |
| 77 | [JooqObjectScheduleRepository.java](../../backend/ont-object/src/main/java/io/ontoaxis/object/repository/impl/JooqObjectScheduleRepository.java) 41 | `get` → `loadSyncSchedule` | 读取指定类型及版本的同步计划 |
| 78 | [JooqObjectTypeRepository.java](../../backend/ont-object/src/main/java/io/ontoaxis/object/repository/impl/JooqObjectTypeRepository.java) 111 | `get` → `loadTypeSummary` | 明确返回对象类型摘要 |
| 79 | [ObjectScheduleService.java](../../backend/ont-object/src/main/java/io/ontoaxis/object/service/impl/ObjectScheduleService.java) 44 | `get` → `getObjectSchedule` | 先读取类型版本，再查询计划 |
| 80 | [ObjectSchema.java](../../backend/ont-object/src/main/java/io/ontoaxis/object/service/impl/ObjectSchema.java) 30 | 拆分表达式 | 分开计算必填属性、构造结构定义及序列化 |
| 81 | [ObjectSyncService.java](../../backend/ont-object/src/main/java/io/ontoaxis/object/service/impl/ObjectSyncService.java) 98 | `run` → `syncObjects` | 默认游标直接交给同步实现 |
| 82 | [ObjectSyncService.java](../../backend/ont-object/src/main/java/io/ontoaxis/object/service/impl/ObjectSyncService.java) 113 | `run` → `syncObjects` | 保留显式增量游标与预览参数 |
| 83 | [TaskSchedulingConfiguration.java](../../backend/ont-web/src/main/java/io/ontoaxis/web/config/TaskSchedulingConfiguration.java) 22 | `process` → `runNextTask` | 定时领取并运行下一项任务 |
| 84 | [WorkshopAppController.java](../../backend/ont-workshop/src/main/java/io/ontoaxis/workshop/controller/WorkshopAppController.java) 96 | `run` → `loadPublishedApp` | 读取已发布的 Workshop 应用 |
| 85 | [WorkshopAppService.java](../../backend/ont-workshop/src/main/java/io/ontoaxis/workshop/service/impl/WorkshopAppService.java) 82 | `run` → `loadPublishedApp` | 加载发布版并保留原有运行授权 |
| 86 | [automation/api.ts](../../frontend/packages/automation/src/rules/api.ts) 225 | `run` → `parseAutomationRun` | 解析自动化运行记录 |
| 87 | [endpoints.vue](../../frontend/packages/dataconnection/src/source/endpoints.vue) 406 | `run` → `executeEndpointAction` | 处理端点操作，保留二次确认 |
| 88 | [dataset/api.ts](../../frontend/packages/dataset/src/definitions/api.ts) 74 | `run` → `parseDatasetRun` | 解析数据集运行记录 |
| 89 | [logic/api.ts](../../frontend/packages/logic/src/functions/api.ts) 111 | `run` → `parseFunctionRun` | 解析函数运行记录，保留响应中的 run 字段 |
| 90 | [use-function.ts](../../frontend/packages/logic/src/functions/use-function.ts) 107 | `run` → `evaluateFunction` | 区分试算、测试及发布版执行，保留组件事件名 |
| 91 | [object/api.ts](../../frontend/packages/object/src/sync/api.ts) 24 | `run` → `parseSyncRun` | 解析对象同步记录，保留状态校验 |
| 92 | [combine-board.vue](../../frontend/packages/pipeline/src/flow/combine-board.vue) 396 | `run` → `handleCombineAction` | 处理关联与合并面板的检查、预览和应用 |
| 93 | [llm-board.vue](../../frontend/packages/pipeline/src/flow/llm-board.vue) 284 | `run` → `handleModelAction` | 处理模型面板的检查、预览和应用 |
| 94 | [transform-board.vue](../../frontend/packages/pipeline/src/flow/transform-board.vue) 446 | `run` → `handleTransformAction` | 处理转换面板的检查、预览和应用 |
| 95 | [use-flow-request.ts](../../frontend/packages/pipeline/src/flow/use-flow-request.ts) 16 | `run` → `requestLatest` | 请求前取消上次读取，只接收最新响应 |
| 96 | [operation-widget.vue](../../frontend/packages/workshop/src/runtime/operation-widget.vue) 119 | `run` → `runWidgetRequest` | 保留组件请求的并发保护和取消处理 |

## 验证记录

| 检查 | 结论和边界 |
| --- | --- |
| 全量扫描与格式 | `pnpm --dir frontend check:readability --review` 与 `pnpm --dir frontend format:check` 通过。1,962 个文件，0 错误、0 建议。规则测试 7 组通过。 |
| 后端 | `mvn -B -o -f backend/pom.xml spring-javaformat:apply test` 首轮 728 项，720 通过，1 失败，7 跳过。权限测试编译后才同步了第 57 项的新方法名。保留原权限值和覆盖集合断言，执行 `mvn -o -B -f backend/pom.xml -Dtest=PermissionInterceptionTest -Dsurefire.failIfNoSpecifiedTests=false test`，该类 16 项全部通过。未重新执行整个后端套件。 |
| 前端与契约 | `pnpm --dir frontend typecheck`、`pnpm --dir frontend test:web`、`pnpm --dir frontend --filter @ontoaxis/app build`、`pnpm --dir frontend check:contract` 通过。生产构建有分块体积提示。 |
| 页面 | Playwright 使用本地 Vite、Chrome 和模拟接口。覆盖 agent-studio、aip-*、api-endpoints、automate、dataset、logic-functions、object-security、pipeline、pipeline-transforms、wiki、workshop-runtime 和 workshop，共 164 项通过。控制台记录了分页参数、可选路由参数、el-card 解析、Vue Flow 署名及 ResizeObserver 通知提示，本轮未改动这些界面行为。 |
| 边界与差异 | `python scripts/check-boundaries.py` 和 `git diff --check` 通过。 |
| 未验证 | 未提供测试源密码及 Neo4j、Trino 联调开关，按项目条件跳过 7 项。浏览器回归未连接真实业务系统。 |
