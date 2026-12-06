# 应用安全链装配归属复查

## 范围及职责

按用户确认，将LoginSecurityConfiguration从platform.config移到app.config。它决定URL匹配、浏览器与外部凭据拒绝链顺序、默认拒绝、登录退出和CSRF最终接线，属于应用装配；platform保留AdmittedOidcUserService、IdentityAdmissionFilter及身份扩展契约，access继续实现准入/角色业务。

LoginRedirectProperties留platform作为复用的安全目标校验契约，由app注册绑定，去掉对应用配置类的Javadoc引用。模块内部其他配置不批量上收。生产配置Bean方法保持包内可见，相关LoginRedirectTest迁到app.config，未为测试扩大生产可见性。

## 检索和一致性

检索旧配置FQN、启动类、登录安全测试、跳转属性与根入口以及模块职责文档；迁移源实现并更新实际引用，无旧配置兼容壳。最终两个FilterChain Bean名、Order、路径、会话/CSRF、OIDC处理器与整数响应原样保持。依赖图不增加platform到app的反向边。

## 验证结果

- JDK25、指定Maven缓存、隔离PG18执行backend clean verify：86项，0失败、0错误、0跳过；原登录/CSRF/准入、外部凭据拒绝、固定跳转、角色及事务测试通过，迁移后的跳转测试按app.config发现。
- 真实Keycloak+独立Nginx+隔离PG回归通过：登录、角色CRUD/权限/成员、CSRF/版本/内置保护、菜单、刷新退出及后端重启；仓库真实服务Playwright用例通过，证明应用扫描与安全链实际装配正常。
- ZIP检查证明LoginSecurityConfiguration只打入app的BOOT-INF/classes/io/ontoaxis/app/config，platform JAR不含旧类；所有手写Java无旧FQN引用，clean后没有依赖旧class残留。
- check-boundaries.py新增最终SecurityFilterChain Bean只能app拥有、platform不能引用app或定义access/system业务路径策略的检查，整体通过；check-deployment-artifacts.py通过。
- Spring格式、Maven validate、git diff --check及更新文档本地链接通过。最后仅整理两个迁移文件的导入分组，不重复已通过的完整行为测试。
- 身份详细设计、技术选型、后端规范和ADR-0023同步技术机制与最终策略的界限。

没有前端、HTTP契约、DDL或业务行为变化，不重复前端构建；没有操作原业务数据库，未提交代码，此前所有未提交工作保留。
