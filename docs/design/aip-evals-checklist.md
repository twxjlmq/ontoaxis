# AIP Evals 功能对照与分期验收

[业务需求](../requirements/aip.md) · [实现设计](aip-evals.md) · [Palantir 概览](https://www.palantir.com/docs/foundry/aip-evals/overview/)

以 Palantir 公开文档中可核实的功能为范围。AIP Evals 管理套件和评估，通用 Trace 视图归 AIP Observability。阶段一至三为助手评估，阶段四至八见 [Logic 评估与节点追踪](aip-logic-evals.md)。每项列出本地支持范围及仍依赖平台的能力。 阶段九至十三见 [多评估集、多目标、联合判定与隔离场景](aip-eval-suites.md)。

| 编号 | 官方功能与交互 | 本地对应、差异与验收 |
|---|---|---|
| E01 | [创建套件](https://www.palantir.com/docs/foundry/aip-evals/create-suite/)与独立应用，集成到 Logic 和 Chatbot Studio | 助手和 Logic 保留原内嵌套件及记录。独立 AIP Evals 提供多个命名套件，支持搜索、创建、编辑、删除、运行和分页历史。同一资源可参与多个套件 |
| E02 | 目标包括 Logic、Chatbot、代码函数及 Agent Stack，套件可含多个目标 | 独立套件支持多个固定发布版 Logic 和只读助手，可混用或选同一函数不同版本，每个目标独立映射参数和指标。按目标串行，暂不支持代码库及 Agent Stack |
| E03 | 手工添加用例、用例建议名称、列配置，映射输入和期望输出 | 独立套件支持编辑、增减和重排测试列，按参数名映射，预期按指标取列。原助手支持批量录入。自动命名和更多列类型后续 |
| E04 | 使用对象集合生成用例，配置属性映射和准备操作，[评估场景中的对象创建、编辑和删除](https://www.palantir.com/docs/foundry/aip-evals/ontology-edits/) | 保留合成场景。AIP Logic 的动作块在真实本体事务中模拟，支持对象和关联变更、后续场景读取及逐步断言。准备函数、助手、确定性 Logic 和对象查询共享每例每目标每次迭代的模拟快照，准备及目标 Trace 独立。仅支持同步调用范围 |
| E05 | [AI FDE 生成用例和评估器](https://www.palantir.com/docs/foundry/announcements/2025-09/) | 可确认外发后生成、选择并修改用例及内置评估器草稿。还可生成受控 Logic 函数及测试，审核后保存、测试、确认发布并绑定。未开放任意代码执行 |
| E06 | 多个评估器，布尔或数值指标、通过条件，也可不配评估器人工检查 | 独立套件允许多个评估器，布尔目标可设真或假，数值按阈值判定。一条用例可仅检查隔离场景，原文人工复核后续 |
| E07 | 内置字符串精确匹配、大小写及空白选项、整串正则、编辑距离 | 阶段二对文本助手实现，非法配置在外发前拒绝 |
| E08 | 关键词、长度、通用精确匹配、布尔、字符串与数字数组、顺序选项、对象及集合、数值及日期范围、语义相似度、ROUGE 系列、场景变更 | 阶段二支持 ROUGE-1。其他输出类型、分词选项、语义模型后续，本体断言见 E04 |
| E09 | LLM 裁判、自定义发布评估函数、多指标返回和额外调试输出 | LLM 裁判和确定性函数可作为独立指标组合，分别查看耗时、用量和错误。支持生成并发布单个布尔或数值结果的确定性函数。任意 TypeScript 和单个函数返回多指标结构体后续 |
| E10 | [中间参数](https://www.palantir.com/docs/foundry/aip-evals/intermediate-parameters/)用于评估 Logic 块输出 | Logic 可为同一次运行配置多个中间步骤和最终输出指标，在内存独立评分。助手仅检查最终回答 |
| E11 | [运行](https://www.palantir.com/docs/foundry/aip-evals/run-suite/)选择目标和版本，运行完整套件或单条用例 | 固定发布版，运行前选择全部或部分目标，可单例或整套，逐次复核调用授权。多目标与多步骤组合实验分开执行 |
| E12 | 多次迭代、并行度、批次上限及波动分析 | 每例 1 至 3 次独立执行，分次显示结果。单次最多 24 次目标调用，组合实验共用此限制。并发配置后续 |
| E13 | [Results](https://www.palantir.com/docs/foundry/aip-evals/analyze-run-results/) 选择运行，汇总、Test cases 表格、通过状态 | 两类目标均支持分页历史、按运行 ID 定位、成功、未达标和异常筛选、逐例调试和下载摘要 |
| E14 | [指标面板](https://www.palantir.com/docs/foundry/aip-evals/metrics-dashboard/)与逐例比较 | 独立评估集按目标及指标对比最多四轮运行，可下钻逐例查看。内嵌评估支持同修订多轮比较 |
| E15 | 行悬停 Debug，嵌入式结果点击调试图标，双击进入 | 助手和 Logic 复用用例调试视图，支持行操作和双击，关闭后保留结果选择 |
| E16 | 调试中检查测试函数输入输出、错误、评估器预期和实测 | 按修订显示允许查看的用例配置、指标与错误。评估器与被测目标独立诊断。历史不保存原始答复、业务字段值或异常栈 |
| E17 | 原生 Logic 调试器、代码预览、Agent Manager 会话、工具详情 | Logic 可从步骤和结果打开调试，检查节点与内嵌助手调用。外部代码预览和 Agent Manager 后续 |
| E18 | [Trace 视图](https://www.palantir.com/docs/foundry/aip-observability/trace-view/) 层次、分类、时间轴、逐段耗时和选择详情 | 助手和 Logic 显示真实父子段、模型、工具、条件和输出。支持搜索、只看失败、定位最慢步骤、返回父级，旧记录明确无轨迹 |
| E19 | 原始参数、输出、模型交互、用量、错误及分布式标识 | 按请求 ID 查询参数名、摘要、已报告的 Token 和错误。未发送的本地拒绝不计调用。无跨服务 B3、思维链或原始提示词回放 |
| E20 | [可观测性日志](https://www.palantir.com/docs/foundry/aip-observability/service-logs-and-debugging/) 授权、搜索与过滤 | [执行历史](aip-observability.md)按本人助手和 AIP Logic 运行筛选、统计、查看 Trace。全平台遥测与服务日志权限体系待接入 |
| E21 | [Experiments](https://www.palantir.com/docs/foundry/aip-evals/experiments/) 模型和提示参数网格、组合试验、按参数分组比较 | Logic 一至四个模型块联合选择模型与提示，预览 2 至 6 个组合，按实验筛选，按步骤模型或提示词序号分组查看聚合指标并比较运行。暂不支持任意自定义参数 |
| E22 | [结果分析器](https://www.palantir.com/docs/foundry/announcements/2025-11/) 聚类失败与分析原因 | 阶段八按条件与错误分组查看失败，确认后可用模型分析指标摘要。没有自动改写函数或重跑 |
| E23 | [结果写入数据集](https://www.palantir.com/docs/foundry/aip-evals/results-dataset/) 项目身份下完整套件运行，含输出、错误、指标及元数据，单例运行不写入 | 阶段八使用专用评估表持久化运行和指标，支持分页与摘要导出。逻辑数据集只存结构与 SQL，尚无项目身份写入结果数据集 |
| E24 | Workflow Lineage 关联套件、成功率及上下游影响 | [工作流血缘](workflow-lineage.md)展示内嵌套件及独立评估集、目标、准备函数及评估器的可见依赖，显示助手与 AIP Logic 的评估通过率，按当前套件修订最近整套运行着色并打开对应结果。排除单例与实验 |
| E25 | [AI FDE 对话式创建、运行、检查结果和诊断失败](https://www.palantir.com/docs/foundry/announcements/2026-04/) | 支持在套件中生成草稿和独立分析失败。未接入对话式自动创建、执行及诊断全流程 |
| E26 | [用户身份及项目身份执行](https://www.palantir.com/docs/foundry/aip-evals/run-suite/)，影响可见范围和结果写入 | 沿用发起人资源和模型权限。项目身份后续 |
| E27 | [测试函数和评估函数的输入映射](https://www.palantir.com/docs/foundry/aip-evals/create-suite/)，函数返回值、用例列及可选指标 | 多目标分别映射不同输入签名。自定义评估函数绑定实测、预期，适用范围可选全部或部分目标。尚无可选指标聚合 |
| E28 | 布尔目标、最大化设下限、最小化设上限，所有指标和全部迭代均通过才算用例通过 | 联合判定要求目标的全部适用指标与全部迭代通过。布尔可反向设目标，异常不可反转。编辑距离设上限，ROUGE-1 设下限，自定义数值上下界包含端点 |
| E29 | [已发布的 Agent Manager 助手](https://www.palantir.com/docs/foundry/announcements/release-notes?filters=aip)在隔离场景运行，按会话钻取并检查对象变更 | 已发布助手函数可读取准备动作产生的对象和关联，按运行查看轨迹。助手不会自动执行动作建议 |

本项目扩展包括工具必须或禁止调用、调用顺序、知识及 PDF 页码断言、估算单价和本地批量录入。定时回归、发布阻断、失败告警属于运维需求，尚未核实为上述官方页面内置操作。通过率不能替代事实准确性或引用蕴含关系评估。
