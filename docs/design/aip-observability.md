# AIP Observability 执行历史与性能

[AIP-06](../requirements/aip.md) · [工作流血缘](workflow-lineage.md) · [Palantir 产品说明](https://www.palantir.com/docs/foundry/aip-observability)

## 功能对照

| 公开操作 | 本地操作 | 当前限制 |
|---|---|---|
| [执行历史](https://www.palantir.com/docs/foundry/aip-observability/run-history) | 从 AIP 菜单、助手或 AIP Logic 节点进入，筛选、翻页、刷新和重置，点击资源名或 Trace 查看单次执行 | 当前身份可见的本人运行，按开始时间查询近 1 至 30 天 |
| [性能监控](https://www.palantir.com/docs/foundry/aip-observability/performance-monitoring-and-optimization) | 点击执行数、失败数、P95、模型请求、已报告 Token 卡片切换 UTC 日趋势，检查逐日值 | 性能分析还可按模型填写单价，按已上报用量估算，缺失部分单列 |
| [Trace](https://www.palantir.com/docs/foundry/aip-observability/trace-view) | 从请求定位父子执行段、瀑布图和原始步骤，关闭后保留筛选 | 覆盖已接入的本系统执行入口，不接收第三方分布式追踪 |
| [日志与调试](https://www.palantir.com/docs/foundry/aip-observability/service-logs-and-debugging) | 按服务类型、等级、时间、请求或错误查事件，点击定位对应执行段 | 只读执行事件，未导入服务器文本日志或外部遥测 |
| [日志授权](https://www.palantir.com/docs/foundry/aip-observability/log-permissioning) | 观测权限与资源读取权限取交集，原始 Trace 另由资源模块鉴权 | 未开放跨用户日志与平台角色模拟 |

## 查询和权限

`GET /api/aip/observability/executions` 使用当前授权。V135 登记菜单和 `aip:observability:read`。按需授予 `aip:agent:read` 或 `aip:logic:read`，缺少对应资源权限时该类记录不参与聚合。仅有血缘权限不能查询执行历史。按身份源、主体、执行人和未删除资源过滤，只返回定位信息、版本、状态、时间、错误码和用量。列表中没有提示词、回答、对象值、密钥或原始日志。

| 参数 | 口径 |
|---|---|
| kind、resourceId | AGENT 或 AI_LOGIC，以及可选的精确资源标识。图上可直接带入，重置可解除范围 |
| keyword、status | 资源名、请求 ID、错误码的字面片段，状态为 SUCCEEDED、FAILED 或 RUNNING |
| days、release | 默认最近 7 天。正数指定发布版本，0 筛选试跑，未传则包含所有版本。版本零的名称按当前定义显示 |
| minMs、maxMs | 非负毫秒，包含上下界，支持单边。反向区间前端提示，服务端拒绝 |
| model | 精确匹配已记录的模型名。不同服务商同名模型会合并。模型筛选只统计匹配的直接调用，但保留所属运行的完整耗时 |
| page、pageSize | 按开始时间倒序，以类型、资源和请求号稳定排序。分页只影响执行明细 |
| includeResources | 默认关闭。还需 lineage:graph:read。按最近运行排序返回资源汇总，最多取血缘模块配置的节点上限，缺失资源保持未知 |

## 如何解释指标

PostgreSQL 同一条查询返回总览、分日数据、分页记录及可选的图例数据。滚动时间窗口可能跨越首尾两个不完整的 UTC 自然日。只对已结束的运行计算离散 P95，无样本时显示横线。已超时的运行按失败统计，耗时算至过期时间，查询不写回运行状态。

父函数调用助手时，两条运行都可以查看。父函数保留包含子调用的耗时。助手模型请求由助手记录计量，AIP Logic 只累计直接 LLM 步骤的模型请求。复制进父链的助手片段仅用于排查。没有调用、没有上报、部分上报和已上报零值分别显示。评估和调试产生的实际运行可以追踪，工作流图上的评估通过率则只采用当前修订完整常规运行。

排查慢请求时，先按耗时下界和版本缩小范围，再打开 Trace 区分模型、检索和工具阶段。若模型耗时来自子助手，在助手历史中核对其用量。Automate、动作和普通 Logic 的独立执行在「全链路追踪」中查询。

## 全链路追踪

从运行历史打开对应链路，或进入「全链路追踪」筛选近 1 至 30 天的请求。左侧树表示调用关系，时间条按开始偏移和耗时对齐。搜索、仅看失败、定位失败、最慢步骤均保留上下文。选择执行段查看请求、版本、错误及父段。对助手和 AIP Logic 可继续查看业务 Trace。异步的等待和执行可能超出父段时间。曾失败表示范围内至少一次执行失败，重试成功后仍保留前次记录。

| 证据 | 记录方式 |
|---|---|
| Workshop → 函数、动作、助手 | 服务端先核对应用、版本和组件绑定。普通独立执行入口保留，不能自报上游执行段 |
| 动作 → 对象事件 → 自动化 | 上游标识随事件、自动化运行和待审批动作持久化。恢复、重试记录各次实际调用，按原执行身份校验来源 |
| 自动化 → Logic、动作、助手 | 仅关联已执行步骤。定时或独立触发可独立成链 |
| AIP Logic → 助手 → 模型 | 模型只记录真实调用，节点细节保留在原始 Trace。确认本体编辑经服务端校验后关联预览，原子提交按一次操作记录 |

记录端在同步调用中使用 ScopedValue，退出时恢复调用上下文。跨事务只保留可验证的标识。观测记录独立提交，写入异常不能重试业务或吞掉业务异常。V136 至 V139 引入执行段和异步来源，V142 增加模型用量。旧请求没有来源时不按时间或相同对象补链。开始后超过 24 小时仍未闭合的段按 TRACE_INCOMPLETE 展示，不修改业务运行结果。

### 查询边界

- GET `/api/aip/observability/traces` 按匹配执行段筛选链路，默认近七天。摘要取时间范围内的可见段，起点可能晚于原始请求。
- GET `/api/aip/observability/traces/{traceId}` 查看时间线。GET `/api/aip/observability/traces/lookup` 通过 kind、resourceId、requestId 反查助手或 AIP Logic 的链路。详情最多返回 500 段，超限提示截断。
- GET `/api/aip/observability/logs` 派生开始、完成和异常事件。INFO、ERROR 仅过滤事件明细。错误按类型与错误码分组，可打开最近一条链路。错误分组、模型用量各取前 50 组。输入和输出按每百万 Token 单价分别计算，单价仅在当前页面有效，估算金额不作账单。
- 需要 `aip:observability:read`，按签发者和执行人筛出候选资源，再由资源模块核对可见范围，使用同一数据库快照过滤后聚合。候选集不受血缘节点上限影响。模型依赖直接所属的助手或函数。不可见父段的标识不下发。执行段不存提示词、响应、账号凭据、对象字段或异常原文。
