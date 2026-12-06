# 前端功能目录

模块src按功能组织，应用继续通过模块src/index.ts消费公开导出，不依赖功能私有文件。当前已有布局：

```text
frontend/packages/access/src/
├── role/
│   ├── index.vue          # 角色列表与用例编排
│   ├── edit.vue           # 新增与编辑对话框
│   ├── authorization.vue  # 角色权限配置
│   ├── members.vue        # 成员管理
│   └── api.ts             # 角色及其授权/成员选择请求
├── login/
│   ├── index.vue
│   └── api.ts
├── api/
│   └── authorization.ts   # 跨功能的当前有效权限请求
└── index.ts

frontend/packages/system/src/
├── menu/
│   ├── index.vue
│   ├── edit.vue
│   └── api.ts
└── index.ts
```

列表使用index.vue；有独立页面壳时可使用list.vue。现有新增/编辑共享edit.vue，后续实现独立详情时使用view.vue，不预建空页面。授权、成员组件属于角色功能，不在src根目录平铺。组件通过defineOptions使用明确的多词名称，避免所有Index/Edit组件在调试或缓存中无法区分。

API与其功能就近维护，当前权限等跨功能基础请求可保留模块src/api。角色成员候选身份查询由角色api消费，尚无独立身份管理页面；后续新增身份功能再按明确消费与所有权提取共享契约，不复制请求实现。所有请求仍使用platform，类型仍来自contract。

公开LoginPage、RolesPage、MenusPage、fetchCapabilities及fetchNavigation保持；应用路由、模块注册、HTTP地址和交互行为没有因目录变化而改变。原平铺文件和旧management/session API路径移除，无兼容转发壳。测试仍在应用e2e目录验证跨模块行为，模块自身测试按功能职责就近组织。

## 应用布局

apps/ontoaxis-web/src/layout下的application-rail、application-home、application-navigation和use-workspace分别负责常驻应用栏、首页、可见菜单投影与授权刷新。workspace-page仅编排布局，独立样式归workspace-shell.css；登录组件通过authenticated插槽直接输出全屏工作台，不再嵌套登录卡片。

页面仍只在标准router/index.ts注册一次；application查询参数维持跨页面的应用上下文，不能用它证明权限。@ontoaxis/ui提供OntIcon白名单渲染，显式复用已存在且锁定的@element-plus/icons-vue 2.3.2，不动态加载任意图标组件。实现边界见[应用工作台](application-workspace.md)。

## 固定系统设置

apps/ontoaxis-web/src/settings/index.vue组合已有角色和菜单管理能力，路由/settings；顶部和左下都有固定入口，不依赖动态菜单。已登录但无管理权限时展示提示，卡片依原功能权限过滤，不能借authenticatedOnly壳进入受保护页面。产品显示品牌统一OntoAxis，详见[工作台设置入口](application-workspace.md#品牌和系统设置入口)。
