# AGENTS.md

本枢（OntoAxis）是后端模块化单体、前后端独立部署的可执行本体系统。本文件仅负责按需加载，不复制详细规则。

## 加载方式

- 本项目不适用 coding-implementation 技能；以用户明确要求、项目技术选型和分篇规范为依据。
- 先识别任务和影响范围，再读取下表命中的文件/章节；不默认加载整份技术选型、全部规范或所有模块需求。
- 代码变更先读技术选型 §11 和[优先复用与简洁实现](docs/standards/design.md#优先复用与简洁实现)，再按任务补读。纯文档或说明任务只读相关来源，不执行无关的构建检查。
- 表中的“选型”指 [技术选型](docs/OntoAxis_技术选型.md)，按章节定位读取；架构边界以其 §11 为准。

## 任务入口

| 任务 | 加载内容 |
|---|---|
| 功能实现或业务行为调整 | 从[需求索引](docs/OntoAxis_需求文档.md)选择当前模块；涉及契约时读[公共契约](docs/requirements/contracts.md) |
| Java 代码 | [后端规范](docs/standards/backend.md)；新增或修改业务分支、外部调用与异常处理时核对[日志与可排查性](docs/standards/backend.md#日志与可排查性) |
| Spring 组件装配、配置类或事务调整 | [Spring、事务与资源](docs/standards/backend.md#spring事务与资源)；[业务事务与并发控制](docs/standards/backend.md#业务事务与并发控制)；交付时执行[事务与装配检查](docs/standards/verification.md#事务与装配检查) |
| Vue、TypeScript、样式与交互 | [前端规范](docs/standards/frontend.md)；包结构读选型 §3.1—§3.3 |
| 新增能力、模块或重构 | [设计原则](docs/standards/design.md)；模块依赖读选型 §2.4—§2.6 |
| API 或生成契约 | 选型 §3.4—§3.6；按改动补读前/后端规范 |
| 存储、查询、事务或图投影 | 选型 §4、§5.7；[安全性能规范](docs/standards/security-performance.md) |
| 身份、角色、密钥或授权 | [访问管理需求](docs/requirements/access.md)；选型 §5.1、§5.13、§5.15；安全性能规范 |
| LLM Wiki、AIP 或审批 | 需求索引中的对应功能文件；模块边界读选型 §5.12/§5.14 |
| 外部输入、异步、缓存或资源限制 | 安全性能规范；性能目标读[非功能需求](docs/requirements/nonfunctional.md) |
| 新依赖、技术选型或架构调整 | 选型 §5.10、§9，以及 docs/adr/ 中相关决策 |
| 功能完成、修复或交付评审 | [验证与交付](docs/standards/verification.md)；模块验收及相关端到端场景 |

## 范围变化与交付

- 修改跨模块契约或行为时补读受影响的调用方需求；范围未变化时复用已读内容，不反复加载。
- 每个独立功能完成后执行项目复查，发现问题修正并复验；未验证项明确记录，不以编译通过代替业务验收。
- 未定业务或架构事项查选型 §10 与[交付待确认项](docs/requirements/delivery.md)；仅阻断依赖该决策的工作。
- 详细规则只在归属文档维护；新增入口须说明触发场景，不向本文件堆叠实现细节。
