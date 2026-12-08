# 页面访问与功能操作权限后端复查

范围：角色、成员、权限目录、菜单服务用例门禁，模块能力声明和入口，以及相关测试。

- 通过：角色read/create/update/delete/authorize/members六项权限分离，菜单read/create/update/delete四项分离；入口只要求read，授权和数据范围候选仍要求authorize，成员与已登记身份候选要求members。
- 通过：写用例保留事务、实时授权锁、版本、委派范围和审计；数据范围写入保留系统管理员限制。未增加按管理员标识绕过操作权限。
- 通过：已有V010迁移保持不变，依赖受控启动目录同步授予内置管理员新增权限。普通角色旧权限因有效权限与代码声明目录取交集失效，不自动升级为新权限。
- 修复后通过：独立ApplicationContextRunner不执行ApplicationRunner，真实PG管理测试上下文显式同步目录；初始化孤立测试用例显式模拟目录授予以验证管理员没有隐式全权限。
- 通过：完整backend verify，125项测试，零失败、零错误、零跳过。新增AccessManagementTest.separatesReadAndCreatePermissionsAtServiceBoundary在真实隔离PG验证只读可列表不可写、仅新增可新增不可列表/修改/删除，均直接调用Service代理；新增历史权限不升权断言另行复验。
- 未验证：新的带CSRF HTTP精确操作权限组合未单独新增；已有HTTP路由、CSRF与Service权限拦截测试在完整verify中通过，前端及浏览器验收由集成任务执行。

命令：JDK25，mvn -f backend/pom.xml verify -q；只读/新增边界用例通过-pl app -am test -Dtest=AccessManagementTest#separatesReadAndCreatePermissionsAtServiceBoundary -Dsurefire.failIfNoSpecifiedTests=false复验。未修改真实数据库、Keycloak客户端或密钥。
