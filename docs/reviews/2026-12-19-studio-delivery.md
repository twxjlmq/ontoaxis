# 从助手到交付演练

## 按顺序验收

| 阶段 | 验证入口 | 本地交付范围及边界 |
| --- | --- | --- |
| 1 | [Chatbot Studio 对照清单](../design/chatbot-studio.md) · [复查](2026-12-19-chatbot-studio.md) | 助手配置、试聊、工具、发布、运行监控、只读函数、Workshop。平台专有项及不完整项按清单末尾核对 |
| 2 | [AIP Logic](../design/aip-logic.md) · [复查](2026-12-19-aip-logic.md) | 串联模型、变量、条件、知识、只读助手和函数。外发前人工确认，不支持循环和无人值守写入 |
| 3 | [知识检索](2026-12-19-wiki-retrieval.md) | 本地文本选段、混合检索、语义对照。模型使用测试替身，未验证 pgvector 扩展部署 |
| 4 | [MCP 接入](../design/openapi-agent-integration.md) · [复查](2026-12-19-mcp.md) | 默认关闭。工具目录和调用按令牌范围过滤。动作仅预检 |
| 5 | [增量同步](2026-12-19-incremental-graph.md) | 整数边界重读、失败重试、关联配对。删除和迟到数据需要全量核对 |
| 6 | [关系图](../design/object-query-and-graph-projection.md) | 一至三跳、方向、终点过滤、个人查询。仅三跳启用投影候选路径 |
| 7 | [数据质量](../design/dataset-quality.md) · [复查](2026-12-19-quality-evals.md) | 批量读取报告、行数检查和 Automate。实际截断产生异常，连续调度两次只得到一条成功通知记录 |
| 8 | [评估集](../design/aip-evals.md) | 仅只读发布助手。比较测试结果、耗时、调用量和估算单价，不保留模型原文 |
| 9 | [字段血缘](../design/workflow-lineage.md) | 发布图、字段来源、修订差异及可见对象属性。连接版本或指纹漂移后标记未知。对象映射不跨越固定修订 |
| 10 | [恢复要求](../requirements/recovery.md) | 真实本地 Trino、隔离 PostgreSQL 与 Neo4j、查询采样、升级和旁路恢复。生产切换尚未执行 |

## 联合回归

- Maven 按阶段选择 49 个测试类，合计 294 项通过，无失败或跳过。包括 14 项跨模块 MVC 生命周期、菜单迁移、权限拦截、质量告警实际调度、图投影、升级及恢复。测试范围限于本次涉及的功能。OpenAPI 和 TypeScript 契约一致。
- Chrome 模拟服务联合回归 86 项通过，覆盖助手、编排、会话、知识、凭据、应用嵌入、对象与关联、自动化、审批、资源图和数据集。最后单独复跑助手与数据集 23 项全部通过，包含窄屏草稿保护、下游不可用及 500 条提示。此数与联合回归有重叠。公共 Web 测试 9 项通过。
- 前端类型检查、Prettier 与生产构建通过。构建提示部分分包超过 500 kB 和 Sass 颜色函数弃用。迁移顺序、业务表审计分类、模块边界与部署产物检查通过。

## 可重复演练

在仓库根目录使用项目指定的 Java、Maven 和可用的 Docker。测试只在临时 PostgreSQL 容器创建库。三跳测试按开关启动临时 Neo4j。下列命令不需要生产库、生产口令或外部模型。

```powershell
$env:ONTOAXIS_TEST_NEO4J = 'true'
$env:ONTOAXIS_TEST_PERFORMANCE = 'true'
mvn -f backend/pom.xml "-Dtest=RecoveryDrillTest,AccessManagementTest#objectGraphLifecycle" "-Dsurefire.failIfNoSpecifiedTests=false" test
```

- `RecoveryDrillTest` 在 V102 同一语句写入样例清单及其修订，再执行 V103 至 V120。写入检查配置，使用容器自带的 pg_dump 创建自定义格式备份并校验目录。备份后调整原库阈值。pg_restore 在同一实例的新数据库内以单事务执行。验证 Flyway 校验和、无待执行迁移、负责人、审计、原版本及阈值，原库保留修改后的值。一次小样本用时为升级 685 ms、备份及校验 302 ms、恢复及验证 955 ms。
- 三跳采样使用同一已授权身份，经 MockMvc 调用实际服务和数据库。每次核对路径、数量和执行通道。4 个节点、3 条边、1 条完整路径、每页 10 条、并发 1。每种方式预热 5 次后采样 40 次。一次联合回归中，PG 的 P50/P95 为 17.335/39.497 ms，Neo4j 候选加 PG 核验为 47.920/57.980 ms。这个样本只验证路径和计时方法，不能据此选择生产查询计划或估算容量。

## 生产验收边界

各模块浏览器用例使用模拟接口，数据库和控制器集成另行执行。模型网关以本机 HTTP 测试服务替代真实供应商，未使用 Palantir 租户做像素验收。未在生产运行升级，也未恢复真实 Keycloak 身份库、密钥和文件卷。上线前按恢复要求核验权限撤销、凭据解密、文件摘要、图重建、任务副作用及 RPO/RTO。
