# 管理列表页公共组件

角色管理、菜单管理使用同一列表页布局；角色成员弹窗共用表格与行操作。源码和公开出口归属frontend/packages/ui，业务包从@ontoaxis/ui导入，不互相依赖。

## 组件职责

| 组件 | 统一内容 | 业务调用方负责 |
|---|---|---|
| OntListPage | 标题、描述、筛选/操作工具栏、卡片、加载、错误重试及分页 | 查询条件、请求、权限、业务状态及事件处理 |
| OntDataTable | 表头、行距、空状态和普通/树表格基础展示 | 列定义、字段格式化、树数据、稳定行标识 |
| OntRowActions | 行内操作对齐和间距 | 按钮文案、link/type、禁用条件及命令 |
| OntStatusTag | 启用/停用的文案及颜色 | enabled真实值 |

组件不请求API、不识别角色或菜单编码、不判定权限、不拼接业务路由，不将业务表单转成通用配置DSL。

## OntListPage契约

- title必填，description可选；统一标题字号、字重、说明颜色与间距。
- loading、loadingText、error由页面提供；retry事件由页面接收并重新读取数据。
- 简单关键字查询使用v-model、searchLabel、searchPlaceholder；只有声明searchLabel才显示默认搜索。点击搜索或Enter统一发出search事件，不重复绑定keyup和click请求。
- filters插槽可替代默认搜索区，例如菜单页的刷新按钮；actions插槽放新增等操作，桌面靠右、窄屏自动换行。
- page、pageSize、total为受控分页属性，pageSize默认20；total为0仍展示真实空分页，undefined表示不展示默认分页。page-change只发出目标页码，业务页面更新页码后请求。
- footer插槽可替代分页，例如菜单树显示真实节点总数，不为未分页接口伪造分页。
- OntListPage 使用 `el-card` 的 header、默认和 footer 插槽分别承载工具栏、表格及分页或自定义页脚。没有对应内容时省略卡头或页脚。overlays 插槽放编辑、授权、成员弹窗，位于卡片及加载切换外，不嵌套在筛选 form 内。

## OntDataTable契约

data为带泛型约束的行数组，默认插槽直接组合Element Plus公开ElTableColumn，保留列作用域插槽。普通列表可不指定rowKey；树表格显式指定rowKey和defaultExpandAll，children由业务模块组装，组件不理解菜单层级。emptyText提供具体空状态。

通用字体、表头背景、边框及行距统一在UI组件内维护，表格自行横向滚动；业务页面只保留必要的字段展示样式。新增通用行为先评估明确的props/emits/slot契约，不从业务层穿透私有实现或强行访问内部table实例。

## 当前接入

- 角色页：关键字搜索、受控分页、内置标记和角色命令；姓名/角色编码格式属于业务展示。
- 菜单页：刷新、新增、应用/分组/页面树、状态、行操作及节点总数；不改变原菜单编辑、层级或权限规则。
- 角色成员：共享表格及行操作，弹窗保留成员登记说明与授权选择表单。

## 验收

共享组件变更需验证至少两个调用方：普通分页列表与树列表，覆盖标题/描述/工具栏一致性、Enter单次查询、分页条件保留、空态、失败重试、窄屏、弹窗操作与业务禁用规则。浏览器用例位于shared-list-page.spec.ts及既有管理回归中。

列表中的新增、编辑、授权和成员操作共用[管理弹窗](management-dialogs.md)，统一展示不止覆盖主列表，还覆盖表单及图标选择。
