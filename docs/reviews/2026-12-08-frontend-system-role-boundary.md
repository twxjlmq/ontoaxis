# 前端系统角色职责迁移复查

日期：2026-12-08
范围：前端角色管理迁入system；access保留登录及本人有效权限读取。本次不实现操作类型目录或新的动态菜单设计。

## 架构与行为

- 通过：角色列表、编辑、授权、成员和数据范围配置整体位于frontend/packages/system/src/sysRole，通过@ontoaxis/system公开导出；应用不穿透业务包私有路径。
- 通过：页面入口为system.roles与/system/roles；角色管理、身份候选、身份平台候选、权限目录和菜单授权目录使用/api/system前缀。
- 通过：access保留LoginPage和fetchCapabilities；本人有效权限仍读取/api/access/current-permission/list。权限上下文由应用提供，业务组件消费同一响应式快照。
- 通过：system:sysRole:*分别控制页面和各操作；菜单页面只控制访问，功能操作排除read项，按角色/菜单资源前缀分组。数据范围editable仍服从服务端结果。
- 通过：已打开弹窗和删除确认后继续检查当前操作权限；不以管理员展示标志绕过有效权限。
- 通过：角色五种数据范围、远程候选、保存版本、目录错误禁用保存和内置角色只读保持；原主题、公共表单说明及遮罩防关闭行为保留。

## 验证证据

- 迁移前pnpm typecheck通过。
- 新增system-sysRole-boundary.spec.ts首先在/system/roles缺少角色页面处失败；迁移后通过，并验证旧/access/roles不再承载角色配置。
- 迁移后pnpm typecheck和pnpm build通过；构建有既有大于500KB分块提示。
- 定向Playwright覆盖32项管理、授权、数据范围、按钮权限、表单、弹窗、列表、深浅主题、窄屏与工作区能力刷新场景。首轮31项通过，另一项旧断言仍直接寻找已迁入公共说明浮层的文案；适配为聚焦“类型说明”并检查tooltip后，workspace-layout三项复验通过。所有相关32项均有通过证据。
- 仓库文本搜索确认旧角色权限码、旧entryCode与旧管理API前缀无产品源码残留；旧/access/roles仅保留于拒绝旧路由的边界测试。

## 真实登录限制

真实登录闭环用例通过；无状态授权回调负向用例访问/login/oauth2/code/keycloak?code=invalid&state=unmatched时发生HTTP响应失败，浏览器返回ERR_HTTP_RESPONSE_CODE_FAILURE。因此本轮未确认该负向场景的产品提示和后续401断言，不能宣称真实登录负向验收通过。未修改登录代码或降低断言绕过，已交由主任务排查当前后端实例。

## 后端运行时只读复查

- 请求过滤器使用finally释放ThreadLocal；当前身份先由可信身份提供端解析，再按issuer及subject匹配请求快照，匿名不能直接复用旧快照。
- 写鉴权先要求事务、获取统一授权锁，再重新读取快照并替换请求上下文。快照集合有防御复制。
- 已向主任务报告：登录successHandler初始化授权失败时，单独clear请求快照不足以清理框架此前保存的认证会话；需后端检查失败时SecurityContext与session失效路径。
- 已向主任务建议补充初始化缺失、初始化/下游异常清理、跨issuer同subject身份切换及匿名场景测试。此处为源码审阅，不代替后端行为测试；未修改后端文件。
