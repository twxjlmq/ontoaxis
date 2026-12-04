# ADR-0008：需求评审后的模块协作与运行边界收敛

- 日期：2026-12-03
- 状态：已采纳文档职责与协作基线；工程实现和兼容性待验证。
- 依据：用户要求按[一致性评审](../reviews/2026-12-03-requirements-architecture-review.md)建议修改调整。
- 关联：[技术选型](../OntoAxis_技术选型.md)、[公共契约](../requirements/contracts.md)。
- 部分取代：ADR-0007 中尚未细化的任务/审批协作口径；其他既有身份、系统、Wiki 与单体部署边界继续有效。

## 决策

1. dataset 协调数据构建和发布；pipeline 只编译执行规则并产生质量报告；dataconnection 管输入与 Trino 执行。
   使用[数据构建契约](../requirements/data-build.md)的接收端或受限临时产物协议，前序模块不反向依赖 dataset 或写正式快照表。
2. 各业务模块拥有自己的 HTTP 控制器和公开服务；app 装配全部端点并汇总 OpenAPI，AIP 只拥有 AI 产品接口、工具/MCP 与模型适配。
3. 审批请求、待办、审批适配与运行数据归 ont-automation，包括固定审核及后续受控引擎适配。
   object 声明审批门禁端口，automation 提供适配、app 装配；object 不导入 automation，不形成双向模块依赖。
4. platform 提供通用持久任务设施并定义处理器端口；业务模块拥有处理逻辑和结果，system 展示受控摘要。
   system 站内通知最小能力为 P0，随 M3/R2 交付，不将待办和通知混成同一状态。
5. Wiki 使用模型端口获取嵌入，自己的 jOOQ DAO 管正文、版本、向量与授权检索；不默认接入 PgVectorStore 持久化。
6. 一个 PG 实例内使用分权的业务逻辑库与 Keycloak 身份逻辑库；备份覆盖必要文件、配置和秘密恢复机制，见[恢复契约](../requirements/recovery.md)。
7. Keycloak 故障时不无条件接受有效 JWT：只有密码学验证、本地门禁、策略和必要身份状态新鲜度均满足契约才允许相应操作。
8. 资源与配置生命周期按[资源契约](../requirements/resource-lifecycle.md)分类；保留固定计算字典版本，动作日志只作为对象动作审计的权威来源。

## 代价与依赖

不新增模块、前端包或常驻进程。审批页面归 packages/automation，system 与 app 组合入口。
pipeline、object、automation 对 system 的字典/通知需求在模块表登记；dataset 对 dataconnection 的输入/游标确认契约显式登记。
platform 定义端口而非依赖业务实现；适配器由 app 装配，但业务规则与数据仍留在拥有模块。
额外成本是任务元数据、输入冻结、引用登记、恢复清单与故障验证，不能只完成页面而省略这些约束。

对象主键、命令侧模型、业务合并、执行语言、身份窗口、数据隔离单元、保留期限与恢复目标仍保持待定。
本 ADR 不批准多租户功能、具体 Flowable/jCasbin 版本、通知外部渠道或任意新依赖。

## 验证

执行模块依赖检查、生成契约检查，以及 staging/重试/发布、断开身份源、任务接管、并发引用删除、
字典版本、知识撤权和全资产恢复的相关场景。当前仅文档修改，不宣称这些运行验证已通过。
