# 前端外观主题

默认跟随操作系统外观，提供浅色、深色、跟随系统三种选择。登录页右上角及工作台顶栏使用同一个主题菜单，选择即时生效。

## 状态与职责

- [根组件](../../frontend/apps/ontoaxis-web/src/app.vue) 在首次渲染前调用 [VueUse useDark](https://vueuse.org/core/useDark/)，通过 `storageRef` 绑定[共享偏好](../../frontend/apps/ontoaxis-web/src/theme/use-theme-preference.ts)。登录页和工作台的外观菜单只更新这份偏好。监听随组件生命周期清理。
- `useStorage` 负责读写 `localStorage` 的 `ontoaxis.theme`，并同步同源标签页。序列化时保留原有的 `system`、`light`、`dark`。读取 `system`、空值或未知值时使用 VueUse 的 `auto`，由系统外观决定深浅。
- 手动选择直接保存 `light` 或 `dark`。即使当时与系统同色，后续系统变化也不会覆盖手动选择。清除偏好后回到跟随系统。浏览器禁用存储时，当前页面仍能切换。
- 主题属于设备偏好，不读取身份、会话或令牌，不写入业务数据库。

## 样式与组件

应用入口只引入 [styles/element/index.scss](../../frontend/apps/ontoaxis-web/src/styles/element/index.scss)。按 [Element Plus 自定义主题](https://element-plus.org/zh-CN/guide/theming) 用 `@forward ... with` 配置 `common/var.scss` 的色板、文字、字体、控件尺寸、圆角、阴影、卡片和表格变量，再加载 `theme-chalk/src/index.scss`。仅声明与默认值不同的项目设置。

按 [Element Plus 暗黑模式](https://element-plus.org/zh-CN/guide/dark-mode) 在 [暗黑主题](../../frontend/apps/ontoaxis-web/src/styles/element/_dark.scss) 中先配置 `dark/var.scss`，再加载 `dark/css-vars.scss`。VueUse 切换 `html.dark`，官方样式同步设置 `color-scheme`，原生控件和滚动条随之变化。

页面、列表、表单、账户菜单和公共弹窗继续使用 `--el-*` 颜色变量。根元素主题保证传送到 `body` 的弹窗和下拉菜单同样生效。应用栏和侧栏随浅色、深色主题变化，当前页面用蓝底白字标识。

卡片边框、圆角、间距、深色底色和表头背景由统一主题生成。窄屏通过 `--ont-card-padding` 调整间距。表格占满卡片内容区时通过 `body-class="ont-card-table"` 去掉内边距。

应用根组件通过 [ElConfigProvider](https://element-plus.org/zh-CN/component/config-provider.html) 统一关闭卡片阴影。可点击的导航卡片使用 `shadow="hover"` 提示交互，保留路由链接的键盘焦点。

主题入口为可键盘操作的图标按钮，下拉展示当前选择。登录页提供工具栏插槽，业务模块不依赖应用主题实现。图标复用现有依赖，不新增框架或运行时请求。

本枢页面主题不改变独立部署的 Keycloak 登录页面，身份平台主题由 Keycloak 自己管理。

## 配色与布局

- 参考 Apple [颜色](https://developer.apple.com/design/human-interface-guidelines/color)和[侧栏](https://developer.apple.com/design/human-interface-guidelines/sidebars)的设计原则。浅色使用近黑标题、深色正文、白色面板和浅灰蓝画布。深色采用分层深色背景，文字链接用亮蓝，实心主按钮和导航选中项保持深蓝底白字。
- 参考 [shadcn/ui 侧栏](https://ui.shadcn.com/blocks/sidebar)和 [Tabler 表格](https://preview.tabler.io/tables.html)的导航分组与表格排版。保留常驻应用栏、当前应用菜单和主内容区。窄屏使用抽屉，工具栏可换行。登录页和首页问候区共用本地渐变背景，列表与表单使用实色面板。
- 默认控件高 36px，控件、卡片和弹窗圆角分别为 9px、16px 和 20px。使用系统字体，不下载字体。悬浮阴影主要用于菜单、可点击卡片和弹窗。
- 页面操作共用 Element Plus 组件。复合输入框内的按钮在主题入口恢复 `inline-flex`，保持图标和文本垂直居中。主按钮、当前导航和列表说明在两种外观下的文字对比度回归目标为 4.5∶1。

## 验收

浏览器用例 `theme.spec.ts` 覆盖默认深浅跟随、系统实时变化、手动覆盖、刷新保留、恢复跟随、跨标签同步、非法配置和清除配置、主题存储失败、键盘操作、移动端，以及登录卡片、工作台、列表、公共弹窗和账户面板的实际颜色。
