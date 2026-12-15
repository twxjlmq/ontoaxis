# 管理弹窗、输入提示与图标选择

角色新增/编辑、角色授权、角色成员、菜单新增/编辑及图标选择统一使用@ontoaxis/ui的OntManagementDialog。公共组件维护标题、说明、分隔线、可滚动内容区、窄屏宽度和底部操作区，业务页面维护表单、验证、请求与保存状态。

## 展示约定

- 角色、菜单、操作类型、字典和系统参数的编辑弹窗传入 `saveText`，复用统一的取消、保存按钮及图标。`saveDisabled` 控制表单是否可提交，`busy` 控制保存中状态和关闭行为。业务页面响应 `save` 和 `close`，附加提示可放入 `footer` 插槽。未传 `saveText` 的确认、查看、成员等弹窗自行组合页脚操作。

- 标题和说明使用主题的 `large` 和 `base` 字号。表单标签置顶，字段和区块采用统一间距。表单文本输入和选择器显式提供有业务含义的placeholder，仍保留可关联的label，不能以placeholder代替标签。
- 常用提示描述填写示例或字段约束；只读角色编码保留创建后不可修改说明。开关不伪造placeholder，通过标签后的问号说明停用效果。
- 菜单在宽屏按双列表单组织，窄屏自动单列；数字排序、所属应用/分组和已发布页面分别使用合适控件。
- 授权按菜单展示页面与操作权限。已授权但未绑定菜单的权限单独用 `el-card` 展示，内置角色只读。保存继续采用原有差量。
- 管理列表及相关弹窗的操作按钮使用 `OntIcon` 搭配文字。通过 `el-button` 的 `icon` 插槽提供前置图标，加载时由按钮组件显示加载状态。相同操作沿用同一图标，如新增用加号、编辑用方框铅笔、删除用垃圾桶。
- 删除和撤销确认使用 `OntConfirmDialog`，复用 `OntManagementDialog` 的关闭行为和页脚布局。取消保留原有内容，确认时再次检查操作权限。
- 成员配置用两张 `el-card` 展示当前成员和添加成员。部门筛选与全局搜索复用 `ont-form-grid`，宽屏并排，窄屏分行。搜索按钮置于 [复合型输入框](https://element-plus.org/zh-CN/component/input.html#复合型输入框) 的 `append` 插槽，回车和按钮共用表单提交事件。支持按姓名或用户名全局搜索，也可以按部门浏览该部门及全部下级部门的用户。
- 使用 `el-select` 多选用户，切换部门、搜索或翻页保留同一身份源内的选择。停用用户和已有成员不可选。显示已选人数，允许单独移除或清空。分配失败保留选择，已有待添加用户时先确认是否放弃选择再撤销成员。
- 弹窗始终禁止点击遮罩关闭；保存时通过busy继续禁用Esc和关闭按钮，避免提交中意外销毁；错误保留表单并支持重试。普通取消和重新打开仍清理临时编辑状态。

## 图标方案与叶子依赖审查

| 内容 | 决定 |
|---|---|
| 数据 | @iconify-json/lucide 1.2.164，精确锁定 |
| Vue渲染 | @iconify/vue 5.0.6 的公开offline入口，精确锁定 |
| 已有替代 | 既有Element Plus图标只开放9个；继续支持原编码，新选择使用更丰富的Lucide目录 |
| 归属 | 仅ui依赖图标包，业务模块使用OntIcon/OntIconPicker，不导入供应商内部入口 |
| 维护与兼容 | 上游官方Vue3组件及Lucide图标数据；本次已通过Vue3.5类型、Vite生产构建与真实浏览器验证 |
| 许可 | Iconify组件MIT，Lucide ISC及Feather派生图标MIT；完整声明随前端public/third-party-notices.txt分发 |
| 性能 | 目录首次使用时动态加载独立chunk，缓存到会话；每页只渲染60个图标，不将整个集合放到初始入口中 |
| 安全 | 仅渲染打包的可信图标数据，不调用Iconify远程API，不接受用户SVG或远程URL |

这是普通UI叶子依赖与静态数据扩充，不改变核心框架、公开协议或持久层；按技术选型5.10记录审查，不增加常驻服务。

上游依据：[Lucide许可](https://lucide.dev/license)、[Iconify Vue离线用法](https://github.com/iconify/iconify/tree/main/components/vue)。精确依赖与传递依赖在pnpm锁文件固定；更新版本需重新生成并核对目录。

## 选择和持久化

OntIconPicker以确认前的局部selected维护选择；取消或Esc不覆盖原值。支持英文名称与常用中文关键词搜索、分页、预览、选中反馈、空态及加载失败重试；确认后才发出update:modelValue。二级弹窗append-to-body，Esc仅关闭顶层，父编辑内容保留。

新编码采用lucide:图标名称。当前菜单字段长度仍为40，前后端均仅开放不超出40字符的目录项，不截断用户选择。已保存的Setting/User/Menu等原有编码保持可读可改；未知值显示安全回退图标，后端仍拒绝未知编码、脚本、SVG和URL。

后端MenuIconCatalog从本地资源加载白名单，DefaultMenuService继续在权限和菜单命令校验内判定。生成源是锁定的Lucide数据，不维护两份人工清单：

```powershell
python scripts/sync-menu-icons.py
python scripts/sync-menu-icons.py --check
```

更新图标包后先生成资源，前端构建及后端打包时执行check；不能只更新选择器而遗漏服务端校验。运行中的旧后端须重启到新构建才能接受新图标，不需要数据库迁移或重置数据。

## 表单标签说明

角色创建、菜单编辑和成员选择的字段说明使用 UI 公共组件 `OntFormLabel`，放在 `ElFormItem` 的 `label` 插槽中。`label` 是字段名称，`description` 为可选纯文本说明；有说明时标签右侧显示问号，支持鼠标悬停、键盘聚焦。内容由 Vue 转义，禁止传入 HTML。说明浮层限制宽度并自动换行，使用语义颜色兼容深浅主题。

必填标记、校验和控件关联仍归 `ElFormItem`，不要在提示组件中重新实现。保留字段的 `label` 属性；带辅助按钮时给实际控件设置明确的 `aria-label`，避免将问号的名称混入输入框名称。帮助按钮使用 `type="button"`，点击不提交表单。

字段解释使用该组件，不在输入框下重复铺开说明。校验错误、无搜索结果等即时状态仍在表单内可见，不隐藏到提示中。

## 防误关闭

所有公共管理弹窗固定 `close-on-click-modal=false`，包含角色编辑、授权、成员、菜单和嵌套图标选择。角色、菜单删除确认设置 `closeOnClickModal=false`；移动端应用菜单抽屉也不因点击遮罩关闭。空白点击不会丢弃未保存输入。

取消、关闭按钮和未提交时的 Escape 行为保留；提交期间继续禁用关闭、Escape及重复提交。普通下拉菜单、用户头像菜单和说明Tooltip仍遵循点击外部关闭或移出收起的交互，避免把短暂浮层当作编辑窗口处理。

组件API依据：[Element Plus Tooltip](https://element-plus.org/en-US/component/tooltip.html)、[Form 标签插槽](https://element-plus.org/en-US/component/form.html)。
