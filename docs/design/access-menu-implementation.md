# 角色授权、菜单管理与登录工作台

- 范围：ACL-02/04/07 与 SYS-01 的首期功能管理闭环。
- 设计依据：[功能及数据权限](authorization.md)、[菜单权限](menu-authorization.md)。
- 验证结果：见本次交付复查；数据集、本体对象的数据范围与字段授权不属于本次已实现能力。

## 用户使用流程

使用正常 PostgreSQL 数据源启动后端，Flyway 自动应用 V003、V004，启动同步可信模块声明的权限目录。首次管理员仍由已配置的可信用户名初始化；不需要复制 Keycloak UUID。已有管理员登录后，工作台提供角色授权与菜单管理入口。

1. 在角色管理中创建普通角色，设置名称及启停状态；角色编码创建后保持稳定。
2. 为角色选择已注册的功能权限；权限编码由拥有模块声明，不能通过任意新增编码开放接口。
3. 待授权用户先尝试从 Keycloak 登录本枢。身份验证成功后，系统登记 issuer、sub 和显示用户名；未分配有效角色时仍拒绝应用准入。
4. 管理员通过用户名搜索已登记身份并为其分配角色。此后用户重新登录即可按授权访问；用户名仅用于显示与选择，持久授权绑定 issuer + sub。
5. 在菜单管理中维护目录及已注册页面的名称、图标、排序和启停。用户导航由后端过滤；管理工具保留受保护的固定入口，便于导航误配置后恢复。

本枢不创建账号、不修改密码、不维护身份组成员；这些由 Keycloak 管理。首期身份选择限已经完成一次可信登录验证的身份，不调用 Keycloak Admin API，不提供任意主体编号输入。

## 模块与安全边界

| 所属 | 责任 |
|---|---|
| platform | OIDC 验证后的最小身份观察扩展、可信模块能力注册、安全链和受控 API 错误 |
| access | 身份显示映射、角色 CRUD、角色权限及成员关联、权限委派校验、管理审计 |
| system | 菜单配置 CRUD、菜单树验证、当前用户导航和变更审计 |
| frontend app | 组合登录、工作台、受控路由与模块页面 |
| kernel | 同源 Cookie、每次写入获取 CSRF、统一失效事件与安全提示 |

角色管理使用 system:authorization:manage，菜单管理使用 system:menu:manage。拥有角色管理权限并不自动允许委派所有权限；操作者只能管理自身可委派范围，管理员成员分配另有管理员身份约束。内置管理员角色不能通过普通 CRUD 停用、删除或修改权限；禁止撤销最后一个管理员关联。

Service 显式调用统一授权服务，避免仅在 Controller 注解保护或依赖 AOP 自调用的旁路。写用例在事务内先获取固定的授权事务锁，再读取当前有效权限和目标版本；菜单写入随后获取菜单树锁。撤权、停用及管理写操作采用相同锁顺序，防止在校验后使用旧授权完成变更。查询和后续请求实时读取数据库，不以客户端缓存作为允许依据。

版本冲突及引用冲突返回 409。创建、修改、删除、权限保存及成员变更与成功审计同事务；失败回滚。普通未授权返回 403，未登录返回 401，未知目标返回 404。错误响应不回显 SQL、token、客户端 secret 或完整身份 claims。

## 可信目录与菜单规则

功能模块通过 ModuleCapabilityProvider 声明 PermissionDefinition 和 NavigationEntry。CapabilityRegistry 在启动时拒绝重复权限、重复页面、重复路径和未知权限引用。首期入口采用非空 ALL 权限集合，不支持任意 URL、脚本或组件路径。

菜单最多 500 个、最多 8 层；父级必须为目录，不能循环，存在子项时不能删除目录。目录停用隐藏整个子树，空目录不出现在用户导航；菜单不可见不代表撤销实际功能权限。前端受控路由与菜单树分开，具备实际权限的用户仍可通过合法深链访问隐藏的页面。

角色与身份列表使用服务端分页；当前权限批量查询，导航不逐条访问授权数据库。不新增 role_menu 表，不以菜单编辑变相改变角色权限。

## 开发与部署

沿用前后端独立部署。开发时启动 Vite，通过同源代理访问后端，前端修改由 Vite 热更新。正常后端使用 PostgreSQL 18 与本地忽略的 OIDC 配置；免数据库 login-local 仅供登录调试，不能提供角色或菜单管理，相关接口失败关闭。

数据库表仍统一位于 public Schema，新增迁移不改写既有 V001/V002。jOOQ 从各模块 DDL 在构建时生成表类型；Maven clean 后通过 compile/verify 重建，不提交生成 Java 文件。

## 本次范围以外

RequiresPermission 注解及表达式解析、业务对象/数据集的实例与字段授权、数据范围编译、身份组自动映射、Keycloak 用户目录主动同步、Workshop 动态入口、外部凭据和审计检索页面，仍按对应设计后续实现。当前管理入口的显式 Service 鉴权不代表这些能力已完成。

## 验收命令

后端执行 `mvn -f backend/pom.xml verify`；前端执行 `pnpm --dir frontend build`。项目完整格式检查为 `pnpm --dir frontend format:check`。
模拟交互用例：`pnpm --dir frontend exec playwright test --config playwright.config.ts management.spec.ts`，运行前需要启动 Vite，测试在浏览器模拟接口，不代替后端鉴权验收。

真实管理用例保留在 `frontend/apps/ontoaxis-web/e2e/management-real.spec.ts`。仅对专用测试部署设置 ONTOAXIS_TEST_MANAGEMENT=true、ONTOAXIS_TEST_BASE_URL 及 ONTOAXIS_TEST_USERNAME/ONTOAXIS_TEST_PASSWORD 环境变量后执行；不要将密码保存到仓库。用例建立并清理自己的角色和菜单，不修改现有管理目录。默认不执行这个会写入数据库的用例。

本次隔离端口验收使用真实 Keycloak，沿用已登记的精确8082回调；测试通过 ONTOAXIS_TEST_CALLBACK_ORIGIN 与 ONTOAXIS_TEST_IDP_ORIGIN 在本机浏览器桥接临时入口，未修改真实 client。常规部署的 Keycloak 回调应直接匹配统一入口，无需桥接；此选项不是产品运行配置。
