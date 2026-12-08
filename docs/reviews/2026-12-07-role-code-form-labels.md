# 角色创建与表单交互交付复查

## 角色编码可选

通过。角色名称必填，编码省略、null、空串或不超过64位的空白均由后端生成 `role_` 加32位随机十六进制值；手填继续限制格式、长度及唯一性。UUID主键、版本、功能权限拦截及事务审计没有变化。生成编码在创建响应、持久化和审计中一致，修改角色名称及状态不改变编码。

management.openapi.json已同步可选及nullable语义，前端类型通过generate:contract重新生成；留空时请求省略编码，未手工修改生成类型。不改数据库结构或既有数据。

新增真实隔离PG用例在修改前因缺省编码被拒绝而失败，修改后验证空值、空串、空白生成且互异、手工编码、重复409、非法400、名称必填、更新后编码稳定及审计一致；HTTP映射测试验证省略编码并返回实际编码。

## 通用标签说明

通过。`OntFormLabel`仅负责标签与说明，不接管业务验证。角色、菜单及成员选择复用该组件；使用公开Element Plus Tooltip及标签插槽，显式支持hover/focus，纯文本转义，原生button不提交表单。字段保留label及控件aria-label，必填星号由FormItem维护。错误信息、无搜索结果等状态继续可见。

通过真实浏览器验证悬停、聚焦、浅/深色、390px宽度、可选编码提交及非法手工编码拒绝。已查看浅色角色、深色菜单、窄屏菜单截图，提示换行且页面无横向溢出。

## 弹窗防误关闭

通过。所有OntManagementDialog固定关闭遮罩点击退出，覆盖角色编辑/授权/成员、菜单编辑及嵌套图标选择；两类删除确认及移动端应用抽屉也设置禁止遮罩关闭。

新增浏览器用例在修改前因遮罩关闭角色编辑而失败。修改后验证未保存名称保留、嵌套图标及父编辑均保留、角色与菜单删除确认不自动消失，取消仍可正常退出。未禁用普通下拉菜单或Tooltip的外部关闭机制。原有Escape及提交时禁止关闭逻辑保留。

## 实际验证

- 后端：`mvn -f backend/pom.xml -Dmaven.repo.local=D:/maven/repository spring-javaformat:apply verify`，111项测试通过，无失败、错误或跳过；PostgreSQL运行于隔离Testcontainers，未修改本地业务库。
- 前端：`pnpm --dir frontend build`，应用/e2e类型及生产构建通过。已有大于500kB分包提示仍存在。
- 浏览器：`pnpm --dir frontend exec playwright test --config playwright.config.ts form-label.spec.ts management-dialogs.spec.ts management.spec.ts theme.spec.ts shared-list-page.spec.ts`，19项通过；覆盖角色菜单CRUD、差量授权、撤权、列表复用、主题及本次交互。
- `pnpm --dir frontend format:frontend:check`、`python scripts/check-boundaries.py`及`git diff --check`通过。
- 人工检查本次Java导入、接口与实现、生成契约、组件导出及调用方一致；无新增运行依赖，不适用升级脚本。
- `.local/form-label-*.png`为忽略的视觉验收产物，不提交。

交付后须重启用户当前后端以加载自动编码行为；前端开发模式刷新即可。未重新执行真实Keycloak登录，本次未改变认证流程。
