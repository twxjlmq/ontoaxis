# Workshop 功能对照与验收清单

[业务应用需求](../requirements/workshop.md) · [编辑器及运行设计](workshop.md) · [交付计划](../requirements/delivery.md)

对照 [Palantir Workshop 概览](https://www.palantir.com/docs/foundry/workshop/overview/)及[入门示例](https://www.palantir.com/docs/foundry/workshop/getting-started/)的公开文档。按公开功能入口和控件目录逐类追踪，租户私有预览能力及各组件每个参数组合不在核对范围。阶段是 OntoAxis 的开发顺序，不能用来推断 Palantir 的版本。开始时前后端仅有模块骨架。交付结论以文末实测记录为准。

## 应用能力

| 编号 | 官方功能和证据 | 本地对应、验收操作 | 尚需独立实施的部分 |
|---|---|---|---|
| W01 | [创建模块](https://www.palantir.com/docs/foundry/workshop/getting-started/)、示例、设计实践 | 一期，搜索列表、新建、改名、复制、删除，打开后看到编辑器 | Foundry 文件、项目和应用门户集成、示例库 |
| W02 | [布局](https://www.palantir.com/docs/foundry/workshop/concepts-layouts/)中的页头、页面、分区和落点 | 一期，左右面板与中间画布联动，增删页面和分区、调整布局、添加和移动组件。增强支持嵌套、宽高、条件显示、折叠、抽屉与弹窗 | 垂直页头、比例尺寸、独立样式和高级边框设置 |
| W03 | [组件选择和配置](https://www.palantir.com/docs/foundry/workshop/concepts-widgets/) | 一期，从分区加号按分组浏览和搜索组件，选中后右侧改标题和绑定，画布即时反馈 | JSON 编辑、任意自定义组件和跨模块剪贴 |
| W04 | [变量](https://www.palantir.com/docs/foundry/workshop/concepts-variables/)与依赖关系 | 一至二期，命名变量，复用对象集合、选择结果及标量值，校验引用。增强支持变量转换、依赖图及文本插值 | 文件夹、结构体、数组、单节点性能指标和覆盖策略 |
| W05 | 集合过滤变量、属性派生、时间序列、Ontology 接口和不支持的属性 | 二期，选择已发布类型，仅列可用字段，筛选后同步列表和选择。同类型对象集合支持交、并、差集、多选输出和固定版本的已保存集合 | 接口多态、派生字段及时间序列专用组件 |
| W06 | [事件](https://www.palantir.com/docs/foundry/workshop/concepts-events/)、[变量控制布局](https://www.palantir.com/docs/foundry/workshop/variable-backed-layouts/) | 二期，筛选、选行、翻页、刷新、导航，改变来源须清理过期选择。增强支持按钮组、输入变化、选行与动作成功事件链、条件和浮层 | 循环布局、变量选页与标签、跨应用事件 |
| W07 | [函数应用](https://www.palantir.com/docs/foundry/workshop/functions-use/) | 三期，选择发布函数并映射参数，在当前身份下计算，调用来源可查 | 自定义聚合、函数着色、自动重算及函数驱动动作 |
| W08 | [动作应用](https://www.palantir.com/docs/foundry/workshop/actions-use/) | 三期，选动作并生成标准表单，预检和提交沿用动作权限及审核 | 批量动作、任意内嵌表单布局和外部系统事件 |
| W09 | [权限](https://www.palantir.com/docs/foundry/workshop/concepts-permissions/)、只读仪表板 | 一至三期，区分编辑、发布和运行，应用不能扩大对象或动作权限 | 目录继承、应用门户分发及跨所有者协作 |
| W10 | [发布与版本](https://www.palantir.com/docs/foundry/workshop/versions/)、[变更记录](https://www.palantir.com/docs/foundry/workshop/changelog/) | 一至三期，草稿预览、稳定发布、历史版本、回退后重新进入运行页 | 每次保存的完整历史、差异比较、分支合并 |
| W11 | [模块接口](https://www.palantir.com/docs/foundry/workshop/module-interface/)、[路由](https://www.palantir.com/docs/foundry/workshop/routing/)及状态保存 | 三期，应用路由和运行时页切换 | 外部参数、路由变量、深链状态和个人书签 |
| W12 | 嵌入资源、模块和组件、跨应用拖放、应用配对和命令 | 后续，验证宿主与嵌入页权限交集及输入输出隔离 | 整组待开发，不接受任意脚本或外部地址 |
| W13 | 自动刷新、性能和计算分析、使用指标、组件显示优化 | 二期，按页有界查询、显式刷新 | 定时刷新、组件懒加载策略、资源分析和使用看板 |
| W14 | 翻译、颜色、字体、Kiosk、脱敏模式、Marketplace | 一期沿用平台明暗主题 | 应用级外观、国际化、展台、界面遮盖和市场打包 |
| W15 | Mobile、启动器、网络认证、移动设计 | 小屏适配单独验证 | 原生移动端、设备权限及离线场景 |
| W16 | Scenarios 旧版，域、保存、加载和应用场景 | 保留对照，不排入本期 | 需另定模拟数据隔离策略 |
| W17 | SQL 查询变量 | 项目不开放，运行只用已有对象和函数契约 | 禁止配置任意 SQL 或凭据 |

## 控件目录

来源为[官方组件目录](https://www.palantir.com/docs/foundry/workshop-widgets/overview/)。下表按用途逐项列出对照。第三列即使能通过组合达到类似效果也不计入已交付控件。

| 分类 | 本轮对照目标 | 其余控件 |
|---|---|---|
| 核心展示 | 对象表格、对象列表、透视表、指标卡、选中对象详情、动作按钮、按钮组 | 完整 Object View、按钮组的全部事件 |
| 过滤与选择 | 属性过滤列表、对象下拉、多对象选择、字符串单多选、复选框、日期及日期时间单值与范围 | 探索筛选标签、探索搜索框、显著词条 Beta、用户选择 |
| 事件、动作和编辑 | 标准动作表单弹窗、页面标签、事件链、数值输入、文本输入 | 内联动作表单、动作日志时间线、评论、编辑历史、步进器、独立标签组件 |
| 文字 | 标题、带变量的文本、属性列表 | 数据新鲜度、Compass 资源链接、链接、Markdown、对象集合标题、资源列表 |
| 可视化 | 当前页柱状图、全集合双轴多图层 XY 和饼图、图例与选择联动 | 自由分析、甘特、地图及旧版地图、状态追踪、时间序列分析、时间线、Vega、瀑布图和完整 XY 图配置 |
| AI 和观测 | [助手组件](chatbot-studio.md#嵌入-workshop)已接入 | 文本及集合联动、来源定位。其他 AI 生成内容、分析助手和可观测图表待接入 |
| 媒体 | 后续接入 | 音频与转录、录音、图像标注、图片、媒体预览、旧版媒体上传、PDF、电子表格、视频 |
| 扩展 | 待安全评估 | 嵌入模块、自定义组件、内嵌网页 |
| 移动 | 后续接入 | 当前位置、移动导航、二维码扫描 |
| 旧版场景 | 本期未纳入 | 场景管理器、选择器、概要 |

对象关系图是 WKS-01 的本地需求，复用已授权的关系遍历。Logic 结果展示和[把成功的标量结果写入可写变量](workshop.md#保存的集合与函数结果)是对函数变量用法的本地适配。两者都不作为官方同名控件。第四阶段的模板、待办工作台按 WKS-04 单独验收。

## 首次交付实测与差异

下表记录 2026-12-18 已有实现的范围。实施过程及分层测试见[交付复查](../reviews/2026-12-18-workshop.md)。验收依据为公开资料和本地应用行为，尚未在同一租户逐屏、逐参数比对。

| 阶段 | 已实现和验证的主要路径 | 使用边界 |
|---|---|---|
| 一期 W01—W03 | 应用列表与草稿生命周期，左侧布局树、变量、模块设置，中间分区与页面，右侧选中项配置。支持搜索添加、拖动排序、调整位置、预览 | 每个分区 1 至 4 列，布局采用分区内排序，尚无嵌套分区与浮层 |
| 二期 W04—W06、W13 | 对象集合与字符串、数字、布尔变量，筛选列表、对象表格、详情、指标卡、柱状图、文本、关系图。验证筛选、选行和跨页联动 | 指标是集合总数，柱状图按当前页分组，关系图只展示一跳。事件由组件内置，尚无通用事件编辑器 |
| 三期 W07—W11 | Logic 函数、动作两类组件，草稿试算、发布、运行、版本回退、引用保护、撤权拒绝。浏览器验证动作预览、提交和刷新 | 仅本人应用。试算需要已保存的定义和运行授权。预览不可提交动作。版本历史只保存发布快照 |
| 四期 WKS-04 | 空白起步、待办工作台、对象分析，生成后可继续编辑。窄屏验证模板选择与放弃修改 | 待办模板绑定指定类型和处理动作，由用户按业务状态筛选，不读取审批收件箱。对象分析需指定分组属性 |
| 后续 W12、W14—W17 及各行差异 | 平台主题沿用，嵌入、完整移动端与旧版场景等未验收。任意 SQL 保持禁用 | 增强进展见下表，之后可继续扩充分析与输入控件 |

## 高级布局、变量与事件增量

详见[设计与约束](workshop.md#高级布局变量与事件)和[验收记录](../reviews/2026-12-18-workshop-advanced.md)。本次对照公开操作路径，控件标题及文案沿用本枢中文界面。

| 对照项 | 操作路径 | 当前边界 |
|---|---|---|
| W02、W06 布局 | 布局树添加浮层，画布新增子分区，右侧选择上级、尺寸、折叠、条件与状态变量。预览打开、关闭、展开并检查回写 | 四层嵌套，抽屉与弹窗位于根层，宽高自适应或固定像素 |
| W04 变量 | 左侧搜索变量，配置输入来源、转换、结果和依赖，文本组件插入变量 | 此阶段支持四类变量，后续增加字符串数组，Logic 绑定仍使用保存的静态值及对象属性 |
| W05 集合 | 配置同类型的两个集合求交、并或差，调整源集合的筛选后跨页查看结果 | 当前支持同类型筛选范围组合，不含跨关系集合遍历 |
| W06、W08 事件 | 选中按钮、对象表格或动作，右侧添加事件、配置可选条件、拖动排序。预览检查顺序和布局变化 | 全部为应用内部事件，支持三种触发入口与九种操作。应用间跳转、外部系统事件尚未实现 |

## 组件库增量

各项覆盖范围见下表。参见[实现设计](workshop.md#组件库扩充)及[交付复查](../reviews/2026-12-18-workshop-widgets.md)。

| 参考组件 | 已接入的配置和交互 | 当前边界 |
| --- | --- | --- |
| [Object List](https://www.palantir.com/docs/foundry/workshop-widgets/object-list/)、[Object Dropdown](https://www.palantir.com/docs/foundry/workshop-widgets/object-dropdown/) | 选择对象集合、属性和选中事件，卡片和单选下拉联动详情，支持远程搜索 | 单选与同一来源的表格共用当前对象 |
| [Objects Selector](https://www.palantir.com/docs/foundry/workshop-widgets/object-selector/) | 搜索、跨页勾选、清空、关闭面板触发变化事件，结果可供其他组件使用 | 每个选择器输出到独立的同类型集合，最多 200 个对象 |
| [String Selector](https://www.palantir.com/docs/foundry/workshop-widgets/string-selector/)、[Date Input](https://www.palantir.com/docs/foundry/workshop-widgets/date-input/)、[输入控件](https://www.palantir.com/docs/foundry/workshop-widgets/overview/) | 字符串下拉、日期、单行或多行文本、数字、复选框绑定运行变量 | 固定或动态选项，单选与多选，单日或日期区间 |
| [Button Group](https://www.palantir.com/docs/foundry/workshop-widgets/button-group/) | 配置按钮顺序、样式、禁用条件及各自的事件链 | 最多 12 个按钮，仅应用内事件，业务动作保留原表单 |
| [Pivot Table](https://www.palantir.com/docs/foundry/workshop-widgets/pivot-table/) | 行和可选列、交换行列、排序、分页、计数及数值汇总 | 至多两个分组属性和一个度量 |
| [XY Chart](https://www.palantir.com/docs/foundry/workshop-widgets/xy-chart/)、[Pie Chart](https://www.palantir.com/docs/foundry/workshop-widgets/pie-chart/) | 柱状、折线、面积、饼图和环图，支持查看分组数据和选择筛选 | XY 可多度量或按属性分段，图表和透视表最多 500 个分组，超出时要求收窄筛选 |

## 高级配置和交互增量

| 参考 | OntoAxis 的对应操作 | 当前边界 |
| --- | --- | --- |
| [Date Input](https://www.palantir.com/docs/foundry/workshop-widgets/date-input/) | 单日期或范围，起止变量、初值、清空和筛选 | 使用两个 ISO 日期字符串，目标为 DATE 属性。日期时间见下文 |
| [String Selector](https://www.palantir.com/docs/foundry/workshop-widgets/string-selector/) | 静态或字符串数组生成选项，单选与多选，下拉框、单选按钮、复选框，事件赋值和重置 | 对象属性生成选项为本地扩展。数组最多 100 项，未实现自由设置网格列数 |
| [XY Chart](https://www.palantir.com/docs/foundry/workshop-widgets/xy-chart/) | 在同一横轴添加系列，或按第二属性分段，图例显隐、键盘选择和下游筛选 | 主图层最多四个度量，双轴与附加图层见下文 |
| [Pie Chart](https://www.palantir.com/docs/foundry/workshop-widgets/pie-chart/) | 选择分组筛选另一集合，清除后恢复，选择变化可触发事件 | 每张图同时选择一个分组，不含框选与多选 |

详见[配置语义](workshop.md#高级组件配置与联动)和[本轮复查](../reviews/2026-12-18-workshop-interactions.md)。

## 双轴、图层及日期时间增量

| 公开功能参考 | 已实现 | 本期边界 |
|---|---|---|
| [XY Chart](https://www.palantir.com/docs/foundry/workshop-widgets/xy-chart/) | 右侧按图层配置对象集合、图形、轴、系列和联动目标，支持柱线面积和散点混合、左右独立线性或对数刻度与轴标题 | 最多四层，时间序列集合仍待本体支持 |
| [Date and Time Picker](https://www.palantir.com/docs/foundry/workshop-widgets/date-time-picker/) | 选择时刻、时区、时制与精度，可允许查看者切换显示时区 | 使用本地时区或指定 IANA 时区，尚未绑定动态时区变量 |
| [Date Input](https://www.palantir.com/docs/foundry/workshop-widgets/date-input/) | 沿用起止变量和区间交互，将日期范围扩展到日期时间范围 | 日期时间区间是本项目扩展，筛选目标为 DATETIME |

函数聚合可用于主层或附加层。已支持固定 Logic 发布版本、二维或三维输出和静态参数、对象属性或集合绑定。纯函数键按类别定位。参见[函数图层与数值轴](workshop.md#函数图层与数值轴)及[本轮验证记录](../reviews/2026-12-18-workshop-xy.md)。

参见[设计与兼容性](workshop.md#双轴图层和日期时间)及[验证记录](../reviews/2026-12-18-workshop-layers.md)。

## 对象集合入参增量

对照 [Workshop 函数输入](https://www.palantir.com/docs/foundry/workshop/functions-use)和[对象集合聚合](https://www.palantir.com/docs/foundry/functions/api-object-sets)，按函数参数选择已有的同类型集合或就地新建，支持筛选、选择、交并差运算和空集。函数图层使用完整集合的二维或三维聚合，普通函数组件还可显示计数。当前仅支持内置只读集合统计。参见[绑定设计](workshop.md#函数的对象集合参数)和[验证记录](../reviews/2026-12-18-logic-object-sets.md)。
