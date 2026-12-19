# 本枢（OntoAxis）需求索引

- 版本：1.18
- 日期：2026-12-18
- 正式名称：本枢本体平台｜OntoAxis
- 定位语：连接数据、知识与行动。
- 状态：需求初稿；按功能拆分，待范围确认与实施验证
- 技术依据：[技术选型 v2.21](OntoAxis_技术选型.md)

- 数据库基线：PostgreSQL 18，同一实例分离业务库与身份库，见 [ADR-0009](adr/0009-compose-postgresql18.md)。
- 详细设计入口：[基础模块设计索引](design/README.md)。
- 开发流程：[开发 SOP](OntoAxis_开发SOP.md)。
- 编码依据：[分篇编码规范](standards/README.md)

## 按需阅读

1. 首次了解项目，阅读[项目总览](requirements/overview.md)，其中保留建设目标、角色、业务闭环与 Palantir 能力对照。
2. 编码时只加载当前功能需求与适用的[公共契约](requirements/contracts.md)，并读取技术选型和 AGENTS 要求的相关章节。
3. 涉及跨模块接口或行为变化时，再加载对应关联需求；不要默认读取全部模块文件。
4. 验收时读取模块内验收标准，以及[交付与待确认事项](requirements/delivery.md)中的相关场景与阻断决策。
5. 涉及性能、安全、部署与恢复时，按需读取[非功能需求](requirements/nonfunctional.md)。

本文件仅作为索引，不再维护完整需求副本。既有需求编号保持稳定，优先级/行为变更须同步需求与交付追踪；
各模块文件是对应需求的唯一维护位置，公共契约、非功能要求和全局验收各保留一份。
文件拆分不代表新增后端模块或前端包；本体四类需求仍同属 ont-object，审批与治理按既定配套能力归属。

## 功能需求

| 功能 | 实现归属 | 需求编号 | 按需加载 |
|---|---|---|---|
| 数据连接与接入（Data Connection） | ont-dataconnection | ING | [dataconnection](requirements/dataconnection.md) |
| 数据管道：清洗与转换（Pipeline） | ont-pipeline | CLN | [pipeline](requirements/pipeline.md) |
| 逻辑数据集 | ont-dataset | DST | [dataset](requirements/dataset.md) |
| 本体管理：对象类型 | ont-object | OTY | [object-types](requirements/object-types.md) |
| 本体管理：关联类型 | ont-object | LNK | [link-types](requirements/link-types.md) |
| 本体管理：动作类型 | ont-object | ACT | [action-types](requirements/action-types.md) |
| 本体管理：对象实例与查询工作台 | ont-object | OBJ | [objects](requirements/objects.md) |
| Logic 函数 | ont-logic | FUN | [logic](requirements/logic.md) |
| 自动化 | ont-automation | AUT | [automation](requirements/automation.md) |
| Workshop 业务应用搭建 | ont-workshop | WKS | [workshop](requirements/workshop.md) |
| AIP 与模型业务协作 | ont-aip、ont-llm、ont-mcp | AIP | [aip](requirements/aip.md) · [AIP Observability](design/aip-observability.md) |
| 系统基础能力与 Keycloak 职责 | ont-basic-service；关联 access/platform 及业务模块 | SYS | [system](requirements/system.md) |
| 身份接入与访问管理 | ont-access | ACL | [access](requirements/access.md) |
| 审批与人工协同 | ont-automation 的审批子域 | APR | [approval](requirements/approval.md) |
| LLM Wiki 独立模块：语义补充与知识沉淀 | ont-wiki | KNW | [wiki](requirements/wiki.md) |
| 血缘、版本与运行治理 | 跨模块治理（不新增独立模块） | GOV | [governance](requirements/governance.md) · [工作流血缘对照](design/workflow-lineage-checklist.md) |

## 公共需求

| 内容 | 文档 | 何时读取 |
|---|---|---|
| 项目定位、角色、业务闭环与能力对照 | [项目总览](requirements/overview.md) | 首次接触、评审范围与跨模块流程 |
| 发布、版本、幂等、身份与数据边界 | [公共约定与契约](requirements/contracts.md) | 编码及接口、模型、状态变更 |
| 原始表结构、清洗 SQL、按需执行与对象同步 | [执行契约](requirements/data-build.md) · [ADR-0043](adr/0043-logical-datasets.md) | 发布定义、质量校验、对象提交、重试与游标恢复 |
| 对象查询与轻量级图投影 | [查询设计](design/object-query-and-graph-projection.md) · [ADR-0042](adr/0042-lightweight-graph-projection.md) | 对象、关联、权限、查询性能与恢复验收 |
| 后台任务、待办、通知、文件与审计分工 | [运行与产物](requirements/runtime-artifacts.md) | 耗时操作、导出、附件、通知与审批协作 |
| 资源登记、引用、字典版本与隔离边界 | [资源生命周期](requirements/resource-lifecycle.md) | 资源创建/引用/删除、配置与字典变更 |
| 完整运行资产恢复 | [备份与恢复](requirements/recovery.md) | 部署、清理保留、身份库/文件/秘密与恢复验收 |
| 容量、性能、安全、部署与恢复 | [非功能需求](requirements/nonfunctional.md) | 查询、写入、安全、运维与性能设计 |
| 建议分期、端到端验收、待定项与维护规则 | [交付与确认](requirements/delivery.md) | 排期、验收及遇到未确认业务决策 |

## 维护规则

- 保持 ING、CLN、DST、OTY、LNK、ACT、OBJ、FUN、AUT、WKS、AIP、SYS、ACL、APR、KNW、GOV 编号稳定。
- 修改模块需求时同步相关契约与验收；跨模块行为变更要检查受影响的调用方文件。
- 不在本索引、ADR 或其他模块复制整段需求；使用链接引用唯一来源。
- 候选框架、示例业务与待定决策仍按原有确认边界处理，本次拆分不改变选型或功能范围。
