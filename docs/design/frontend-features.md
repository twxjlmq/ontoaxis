# 前端功能目录

模块src按功能组织，应用继续通过模块src/index.ts消费公开导出，不依赖功能私有文件。当前功能归属布局：

```text
frontend/packages/access/src/
├── login/                # 登录页及请求
├── api/authorization.ts  # 本人有效权限运行查询
└── index.ts

frontend/packages/system/src/
├── sysRole/                 # index、edit、authorization、members、api
├── menu/                 # 列表、编辑、操作配置及api
├── operation-type/       # 统一操作类型列表、编辑及api
└── index.ts
```

列表使用index.vue；有独立页面壳时可使用list.vue。现有新增/编辑共享edit.vue，后续实现独立详情时使用view.vue，不预建空页面。授权、成员组件属于角色功能，不在src根目录平铺。组件通过defineOptions使用明确的多词名称，避免所有Index/Edit组件在调试或缓存中无法区分。

API与其功能就近维护，当前权限等跨功能基础请求可保留模块src/api。角色成员候选身份查询由角色api消费，尚无独立身份管理页面；后续新增身份功能再按明确消费与所有权提取共享契约，不复制请求实现。所有请求仍使用platform，类型仍来自contract。

access公开LoginPage及fetchCapabilities，system公开RolesPage、MenusPage、OperationTypesPage及导航配置消费能力；应用路由、模块注册、HTTP地址和交互行为没有因目录变化而改变。原平铺文件和旧management/session API路径移除，无兼容转发壳。测试仍在应用e2e目录验证跨模块行为，模块自身测试按功能职责就近组织。

## 应用布局

apps/ontoaxis-web/src/layout下的application-rail、application-home、application-navigation和use-workspace分别负责常驻应用栏、首页、可见菜单投影与授权刷新。workspace-page仅编排布局，独立样式归workspace-shell.css；登录组件通过authenticated插槽直接输出全屏工作台，不再嵌套登录卡片。

页面仍只在标准router/index.ts注册一次；application查询参数维持跨页面的应用上下文，不能用它证明权限。@ontoaxis/ui提供OntIcon白名单渲染，显式复用已存在且锁定的@element-plus/icons-vue 2.3.2，不动态加载任意图标组件。实现边界见[应用工作台](application-workspace.md)。

## 固定系统设置

apps/ontoaxis-web/src/settings/index.vue组合已有角色和菜单管理能力，路由/settings；顶部和左下都有固定入口，不依赖动态菜单。已登录但无管理权限时展示提示，卡片依原功能权限过滤，不能借authenticatedOnly壳进入受保护页面。产品显示品牌统一OntoAxis，详见[工作台设置入口](application-workspace.md#品牌和系统设置入口)。

菜单不再选择entryCode，改为手填routePath及配置操作绑定；按钮与导航契约见[操作类型与菜单配置](operation-type-menu-configuration.md)。
