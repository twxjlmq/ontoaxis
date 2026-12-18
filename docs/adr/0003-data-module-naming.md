# ADR-0003：Data Connection 与 Pipeline 模块命名

- 日期：2026-12-03
- 状态：已采纳
- 依据：用户明确指定数据接入使用 ont-dataconnection，数据清洗使用 ont-pipeline，并尽可能对标 Palantir 对应模块
- 关联：[需求文档](../OntoAxis_需求文档.md)、[技术选型](../OntoAxis_技术选型.md)

## 决策与职责

| 业务职责 | 后端 | 前端 | 公开服务 |
|---|---|---|---|
| 数据连接、认证、结构发现、采集与批次 | ont-dataconnection | packages/dataconnection / @ontoaxis/dataconnection | DataConnectionService |
| 数据转换、清洗、关联、去重、质量规则与管道运行 | ont-pipeline | packages/pipeline / @ontoaxis/pipeline | PipelineService |

对应 Palantir 的 Data Connection 与 Pipeline Builder 能力方向；
不表示接口兼容或引入其分布式计算基础设施。数据集职责后续由 [ADR-0043](0043-logical-datasets.md) 调整为发布结构和 SQL 定义，保留粒度与契约管理。

## 影响与验证

同步后端模块、前端目录与包名、契约子路径、服务接口、依赖表、架构图和脚手架示例。
模块数量、依赖方向与单体部署方式保持不变；需求编号 ING/CLN 保持稳定。
当前没有代码工程，仅更新设计文档；后续脚手架与接口生成直接采用新名，不保留第二套同义模块。
验收检查 Markdown 中旧名称无残留，依赖关系与数量一致，文件引用有效。
其他模块如需更名，按实际职责另行确认，不为名称相似度擅自扩大功能范围。
