# 管理弹窗、输入提示与图标选择

角色新增/编辑、角色授权、角色成员、菜单新增/编辑及图标选择统一使用@ontoaxis/ui的OntManagementDialog。公共组件维护标题、说明、分隔线、可滚动内容区、窄屏宽度和底部操作区，业务页面维护表单、验证、请求与保存状态。

## 展示约定

- 标题18px、说明14px；表单标签置顶，字段和区块采用统一间距。表单文本输入和选择器显式提供有业务含义的placeholder，仍保留可关联的label，不能以placeholder代替标签。
- 常用提示描述填写示例或字段约束；只读角色编码保留创建后不可修改说明。开关不伪造placeholder，用相邻简短说明表达停用效果。
- 菜单在宽屏按双列表单组织，窄屏自动单列；数字排序、所属应用/分组和已发布页面分别使用合适控件。
- 授权按模块分组为权限卡片，显示名称、编码和已选数量；内置角色明确只读。保存继续采用原有差量，不修改并发授权语义。
- 成员配置分为当前成员和添加成员两个区块，检索输入与按钮对齐；姓名、昵称、用户名搜索及稳定身份选择沿用原服务。
- 保存时通过busy禁用遮罩关闭、Esc和关闭按钮，避免提交中意外销毁；错误保留表单并支持重试。普通取消和重新打开仍清理临时编辑状态。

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
