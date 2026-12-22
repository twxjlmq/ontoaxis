# Pipeline Builder 功能对照及验收清单

[管道需求](pipeline.md) · [设计与存储边界](../design/pipeline-and-datasets.md) · [官方总览](https://www.palantir.com/docs/foundry/pipeline-builder/overview)

按 2026-12-18 核对的公开文档整理。以结构化批处理设计器为实施对象。表中“基线”指改造前已能使用的行为，部分支持不等于整个能力已交付。编号对应开发阶段，验收以可操作的页面、保存重开、服务端校验和实际结果为准。平台配套项单列，不能用无效按钮模拟。各执行引擎的可用函数有差异，逐函数范围以[官方函数索引](https://www.palantir.com/docs/foundry/pipeline-builder/functions-index)为准。

## 当前交付范围

以下记录结构化批处理管道的实际能力。后续对照表的基线用于说明改造起点。每阶段的可用范围以本表及末尾的运算明细为准。

| 阶段 | 页面和执行行为 | 验收边界 |
|---|---|---|
| 1 转换与表达式 | 在画布选择上游，打开转换页，按中文名称或英文操作名搜索。支持嵌套、步骤增删与排序、应用、取消、预览及保存重开 | 52 项运算和 6 种取值或引用。表达式最多 10 层、64 项，单节点最多 32 步。无效配置留在编辑页 |
| 2 关联、合并、拆分和输出 | 关联可交换两侧、配置多键与投影。合并按列名对齐并保留重复行。拆分可分别预览 True 和 False。一次部署提交所有数据集定义 | 关联支持内、左、右和全外四种。每次合并 2 至 4 个输入，每图最多 16 个来源及 4 个输出。任一输出不兼容时全部回滚 |
| 3 高级转换 | 支持多指标聚合、窗口、透视、逆透视、JSON 标量提取及数组展开 | 窗口按单个排序列升序计算。透视值须事先确定。改变行数的多步转换只展示结果，避免误配前后行 |
| 4 设计器交互 | 工具栏、节点操作菜单、独立配置页、底部预览、只读伪代码、撤销重做和历史输出定位 | 复制粘贴限当前编辑器。预览由用户触发。文件夹、颜色分组和协作提案仍未提供 |
| 5 参数和复用 | 可定义图内参数、引用其他节点的计算列或整条转换路径。复制与共享引用分别处理 | 文本、数字、布尔三类参数。未定义的参数、名称冲突、引用循环或展开超限会阻断执行。未开放跨管道共享 |

### 验证入口

- [转换编译测试](../../backend/ont-pipeline/src/test/java/io/ontoaxis/pipeline/service/impl/TransformCompilerTest.java)和[参数绑定测试](../../backend/ont-pipeline/src/test/java/io/ontoaxis/pipeline/service/impl/FlowBindingsTest.java)检查列结构、占位符次序、错误输入和引用关系。
- [管道与数据集联调](../../backend/app/src/test/java/io/ontoaxis/app/AccessManagementTest.java)中的 pipelineDatasetLifecycle 使用临时 PostgreSQL 与本地 Trino，覆盖旧绑定接续、双分支、相同记录合并、失败回滚和解除输出绑定后的历史读取。
- [画布测试](../../frontend/apps/ontoaxis-web/e2e/pipeline.spec.ts)和[转换面板测试](../../frontend/apps/ontoaxis-web/e2e/pipeline-transforms.spec.ts)通过模拟接口验证浏览器操作。函数是否可执行还应结合编译器与 Trino 用例判断。

## Use LLM 节点

在上游节点后添加 Use LLM，选择模型和 1 至 10 个输入字段，填写提示词及结果列名。运行预览、部署和读取时沿用现有的管道、数据访问及模型使用权限（`system:llm-provider:execute`）。所有上游来源仍按当前身份校验。提供商配置变更后，设计者须重新选择模型并部署。

模型按行接收提示词与所选字段的名称和值。关联键、其他上游字段和输出列不会因为参与查询而自动传给模型。空选择、重复或已失效的字段会在调用前被拒绝。

## 编辑器和数据流

| 能力与依据 | 基线 | 阶段与验收 |
|---|---|---|
| [首页与导航](https://www.palantir.com/docs/foundry/pipeline-builder/navigation) | 列表、搜索、创建、打开、删除 | 4 保留应用外壳，返回列表时保护未保存修改，部署状态与保存状态分开 |
| 编辑、提案、历史 | 编辑与已部署版本比较 | 4 查看历史不覆盖草稿，分支、合并及提案依赖协作服务 |
| 图形工作区 | 平移、缩放、框选、连接、删除、自动布局、撤销重做 | 4 操作菜单跟随选中节点，优先显示在节点右侧。支持复制粘贴、断线与重连，多选时提供适用操作，只读时无写入口 |
| 输入 | 数据库原始表选列 | 4 搜索、添加、预览、替换输入，结构变更定位失效列。文件、流、对象和上游数据集需独立解析与授权 |
| [Transform](https://www.palantir.com/docs/foundry/pipeline-builder/transforms-transform-data) | 逐个添加固定节点 | 1 选择上游，按类别浏览或搜索，设置列和常量，嵌套表达式，连续增删、重排步骤，预览、应用或取消后返回画布 |
| [Join](https://www.palantir.com/docs/foundry/pipeline-builder/transforms-join-data) | 左、内关联，单键，右表前缀 | 2 左右来源可交换，内、左、右、全外，多组等值键，选列和前缀，预览左右及结果。验证未匹配行与重名冲突 |
| [Union](https://www.palantir.com/docs/foundry/pipeline-builder/transforms-union-data) | 无 | 2 多选或逐一添加输入，核对列名和类型，指明差异，按列对齐并保留重复行。去重另加步骤 |
| [Split](https://www.palantir.com/docs/foundry/pipeline-builder/transforms-split) | 无 | 2 条件为真和其余行分流，空值进入 False 支路，两支可分别预览、接下游与输出 |
| 预览区 | 结构、样例、处理前后、SQL | 4 预览节点和查看结构共用一次预览结果，标题栏搜索列名。切换页签及选择、取消节点时保持面板高度与画布视角，允许拖动调高、调低。保留空态及错误定位，编辑后不显示旧结果，权限撤回清空数据 |
| 输出与[部署](https://www.palantir.com/docs/foundry/pipeline-builder/outputs-deliver-pipeline) | 按输出节点检查并一次部署所有数据集 | 2 选中输出节点列出上游字段和类型。默认跟随上游全部字段，增删、更换来源或改名后按清单顺序预览和部署，可恢复全部。多输出按节点追踪，重命名不新建，无效分支阻止整次部署，重开旧版本仍能复现查询 |
| 质量与检查 | 必填、唯一、失败记录 | 2 分支隔离，错误指向节点，执行失败不覆盖上次可用数据集 |
| [参数与可复用逻辑](https://www.palantir.com/docs/foundry/pipeline-builder/management-overview) | 无 | 5 参数有名称、类型和值，修改后多处引用一起生效，未定义或冲突名称阻断，历史版本固定 |
| [自定义表达式与转换路径](https://www.palantir.com/docs/foundry/pipeline-builder/management-create-custom-functions) | 无 | 5 复用表达式、连续变换和参数，区分复制步骤与共享引用，引用环或缺参报错 |
| 图组织与显示 | 自动布局、侧栏、深浅主题 | 4 检查窄屏和键盘操作。文件夹、颜色分组、伪代码显示分别验收 |

## 转换函数

下表按[转换模型](https://www.palantir.com/docs/foundry/pipeline-builder/transforms-overview)区分生成一列、生成多行及整表变换。每项都要覆盖合法样例、错误类型、空值和版本回读。官方函数索引中没有对应实现的项不得显示为可用。

| 族 | 基线 | 阶段与检查样例 |
|---|---|---|
| 文本 | 过滤包含 | 1 去空格、大小写、长度、拼接、替换、截取及正则，验证嵌套和中文 |
| 数值 | 四则、单位换算 | 1 绝对值、取整、舍入、取余、幂，校验溢出和除零行为 |
| 日期时间 | 转日期 | 1 日期提取、加减、间隔、格式、时区，验证跨日和无效格式 |
| 类型与空值 | 六类转换、填空、字典 | 1 类型转换、空值回退、条件分支及比较，验证不同返回类型 |
| 布尔与过滤 | 单条件 | 1 AND、OR、NOT、空值判断、嵌套条件，只有真值通过 |
| 列操作 | 选列、改名 | 1 新增计算列、移除、保留、重命名、调整顺序，拒绝重名 |
| JSON、数组、结构与生成器 | 无 | 3 提取、拆分、长度、元素、展开，验证行数及空数组 |
| 聚合与去重 | 分组、单指标、排序优先去重 | 3 多指标、去重计数，验证复合分组与空值 |
| 窗口 | 无 | 3 分区、排序、排名、前后值与累计值，验证并列及分区边界 |
| 透视与逆透视 | 无 | 3 固定输出列行转列、列转行，拒绝不确定的部署结构 |
| 其他专业函数 | 无 | 按官方索引跟踪地理、二进制、统计、哈希、模型及引擎专用能力，单独验证 Trino 等价性 |

## 平台配套与差异

- [导航与协作](https://www.palantir.com/docs/foundry/pipeline-builder/navigation)还包括分支、提案审阅、评论、关注、分享、访问标记和资源配置。当前按本系统权限执行，未提供 Foundry 协作或构建集群。
- [输入与输出方式](https://www.palantir.com/docs/foundry/pipeline-builder/overview)包括文件解析、流式、外部计算、模型、对象与关联输出。系统使用 Trino 查询及逻辑数据集，实例写入由对象模块负责。增量重放、物化构建、调度和资源档位需相应运行服务。
- [转换扩展](https://www.palantir.com/docs/foundry/pipeline-builder/transforms-overview)中的 Python、Java 自定义代码需独立隔离环境。界面表达式只允许已实现的受控运算，不接受脚本或自由 SQL。
- 交付复核逐项记录范围和限制。公开资料是交互依据，截图仅用于评审。使用本项目 Vue Flow、组件和主题实现，保持语义、入口顺序和操作反馈一致。

## 逐项核对的其他入口

以下按官方目录检查批处理以外的差异。未接入的入口保持隐藏。标为“部分”的能力仅覆盖表内写明的操作，不能据此推断其余配置可用。

| 官方功能 | 支持范围及缺口 | 补齐时的判定依据 |
|---|---|---|
| [数据输入](https://www.palantir.com/docs/foundry/pipeline-builder/datasets-overview)、[生成数据](https://www.palantir.com/docs/foundry/pipeline-builder/datasets-generated)、[来源同步](https://www.palantir.com/docs/foundry/pipeline-builder/datasets-sources) | 部分，仅数据库原始表。生成测试数据、文件、上游数据集和编辑源同步均未接入设计器 | 新增输入必须能解析结构、检查访问范围、追踪版本和检测循环 |
| [批处理计算模式](https://www.palantir.com/docs/foundry/pipeline-builder/datasets-computation-modes-for-batch)、[采样](https://www.palantir.com/docs/foundry/pipeline-builder/outputs-preview-pipeline) | 部分，按需读取最多 20 行，含 Use LLM 的分支最多试跑 3 行。未提供随机、分层等采样策略或计算模式切换 | 对照样例须使用同一次读取，变更后旧结果失效 |
| [空值规则](https://www.palantir.com/docs/foundry/pipeline-builder/null-handling)、[唯一标识](https://www.palantir.com/docs/foundry/pipeline-builder/unique-id-creation) | 部分，提供空值判断、回退和条件分流，未提供专用 ID 生成向导 | 区分空文本、空值、零和布尔假，标识重复运行保持稳定 |
| [模型辅助](https://www.palantir.com/docs/foundry/pipeline-builder/pipeline-builder-aip)、[LLM 节点](https://www.palantir.com/docs/foundry/pipeline-builder/pipeline-builder-llm)、[训练模型](https://www.palantir.com/docs/foundry/pipeline-builder/transforms-trained-model)、[模式挖掘](https://www.palantir.com/docs/foundry/pipeline-builder/transforms-pattern-mining) | 部分，已接入 [Use LLM 文本处理](aip.md#注册提供商与使用-use-llm)。尚未提供模型辅助设计、训练模型、评估套件和模式挖掘 | 手动试跑最多 3 行，确认数据访问权限、模型权限、注册版本、仅发送所选字段和失败时不重试 |
| [输出类型](https://www.palantir.com/docs/foundry/pipeline-builder/outputs-overview)、[破坏性变更](https://www.palantir.com/docs/foundry/pipeline-builder/breaking-changes) | 部分，仅逻辑数据集。媒体集、虚拟表、本体直写、地理时序同步及标记移除未接入 | 先做变更影响检查，确认不会改写历史或跳过权限 |
| [管道参数](https://www.palantir.com/docs/foundry/pipeline-builder/management-parameter-overview)、[子图](https://www.palantir.com/docs/foundry/pipeline-builder/subgraphs) | 部分，支持文本、数字、布尔参数和图内共享路径。未跨管道发布子图或开放代码 UDF | 多处引用有一致结果，参数随版本冻结 |
| [隐藏节点](https://www.palantir.com/docs/foundry/pipeline-builder/management-show-hide-nodes)、[文件夹](https://www.palantir.com/docs/foundry/pipeline-builder/management-file-tree)、[颜色分组](https://www.palantir.com/docs/foundry/pipeline-builder/management-color-groups) | 未提供可持久化的分组及折叠管理 | 隐藏、移动或改色不改变查询和依赖 |
| [图表](https://www.palantir.com/docs/foundry/pipeline-builder/management-charts)、[文本节点](https://www.palantir.com/docs/foundry/pipeline-builder/management-text-nodes) | 未提供独立图表和注释节点 | 图表预览受来源授权，注释不参与编译 |
| [检查点](https://www.palantir.com/docs/foundry/pipeline-builder/management-checkpoints)、[作业组](https://www.palantir.com/docs/foundry/pipeline-builder/management-job-groups) | 未提供物化检查点、计算资源权限和作业调度 | 须与逻辑数据集不保存业务行的边界一致 |
| [代码导出](https://www.palantir.com/docs/foundry/pipeline-builder/export-pipeline)、[查找替换](https://www.palantir.com/docs/foundry/pipeline-builder/management-find-and-replace)、[批量迁移](https://www.palantir.com/docs/foundry/pipeline-builder/bulk-migrate-pipelines) | 部分，有只读 SQL 和伪代码视图，没有导出工程、全图批量替换和迁移 | 区分配置查看和可重新执行的工程，批量变更先预览受影响范围 |
| [分支与提案](https://www.palantir.com/docs/foundry/pipeline-builder/branches-overview) | 部分，可保存、比较和预览已部署版本，未提供建分支、审批合并、保护与回退分支 | 并发版本冲突时保留原图，未部署修改不影响现有输出 |
| [调度](https://www.palantir.com/docs/foundry/pipeline-builder/schedules-overview)、[质量及测试](https://www.palantir.com/docs/foundry/pipeline-builder/dataexpectations-overview) | 部分，支持必填和唯一性检查，无图内单元测试、健康监测或自动调度编辑器 | 失败定位到具体节点与运行，重新执行不覆盖原记录 |
| [Marketplace](https://www.palantir.com/docs/foundry/pipeline-builder/marketplace-pipeline-builder) | 未接入分发和安装 | 需有可携带的依赖、参数和授权映射 |

## 已接入的运算明细

下列名称用于核对本地前后端契约。选择菜单提供中文名称。未列入的官方函数视为尚未接入，不能把整个分类标记为完成。

| 分组 | 可在转换面板中组合的操作 |
|---|---|
| 输入与共享 | COLUMN、STRING、NUMBER、BOOLEAN、PARAMETER、REUSE |
| 文本 | TRIM、LOWER、UPPER、LENGTH、CONCAT、REPLACE、SUBSTR、REGEXP_EXTRACT |
| 比较和条件 | IF、CASE（最多三个条件和一个默认值）、COALESCE、EQ、NE、LT、LE、GT、GE、CONTAINS、IS_NULL、NOT_NULL、AND、OR、NOT |
| 数值 | ABS、ROUND、FLOOR、CEIL、MOD、POWER、ADD、SUBTRACT、MULTIPLY、DIVIDE。除零、对零取余返回空值 |
| 日期时间 | YEAR、MONTH、DAY、DATE_ADD、DATE_DIFF、DATE_FORMAT、AT_TIME_ZONE。按天计算间隔，时区转换以 UTC 为输入 |
| 转型 | VARCHAR、BIGINT、DOUBLE、BOOLEAN_CAST、DATE、TIMESTAMP |
| JSON 与数组 | JSON_VALUE、SPLIT、SPLIT_PART、ARRAY_LENGTH、ARRAY_CONCAT、ELEMENT_AT。SPLIT 表达式分割字符串，Split 节点按行分流 |
| 整表操作 | DERIVE、FILTER、SELECT、DROP、RENAME、EXPLODE、REUSE。独立节点仍支持优先去重、字典映射、单位换算和质量检查 |
| AGGREGATE、PIVOT、UNPIVOT | 多指标及固定值透视支持 SUM、AVG、COUNT、COUNT_DISTINCT、MIN、MAX，逆透视支持同类型列 |
| WINDOW | ROW_NUMBER、RANK、DENSE_RANK、LAG、LEAD、累计 SUM。支持分区和单列升序 |
