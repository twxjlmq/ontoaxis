# access接口与实现分包复查

## 调整与复用

按用户要求，access的6个Jooq仓储/授权锁实现迁入repository.impl，9个服务实现迁入service.impl（含准入与新DefaultIdentityDirectoryService）。接口及公开结果留在原包；3个无接口协作类OidcIdentityProvider、PermissionCatalogService、RoleDelegationPolicy归service.support，不创建空接口。

检索所有生产与测试的旧FQN、同包隐式引用、装配配置、组件扫描与Controller后，直接移动原实现并更新package/import，没有保留旧包包装壳或复制SQL。补齐IdentityDirectoryService接口，继承IdentityObservationService，原实现更名DefaultIdentityDirectoryService；配置返回接口、构造具体实现。Controller不引用impl，@Transactional保留原实现方法。

## 检查与验证

- 旧生产/测试Java FQN扫描无残留，repository/service根包无Jooq/Default实现；新增impl/support与接口源码的导入均存在、作者乌草坡、since0.1.0、行宽及格式检查通过。包说明package-info不属于类头检查范围。
- check-boundaries.py增加access归属规则：Jooq实现必须repository.impl，Default接口实现必须service.impl，Controller不能直接依赖服务impl、非装配业务不能依赖仓储impl。规则与现有模块边界一同通过。
- JDK25、指定本地Maven缓存及隔离PG18执行backend clean verify，86项测试，0失败、0错误、0跳过。覆盖新接口配置识别、可信身份观察、角色授权/成员、并发撤权、最后管理员与审计回滚。
- 真实Keycloak+独立Nginx+隔离业务PG启动通过：登录准入、身份映射回调、角色/权限/成员、菜单、CSRF/版本/内置保护、刷新退出与后端重启回归通过，已有真实服务Playwright用例通过。确认包迁移后的自动扫描与Spring代理可用。
- check-deployment-artifacts.py、git diff --check及更新文档本地链接通过。没有改HTTP路径、请求响应、前端或SQL，不重复前端构建。
- 后端规范、访问管理服务设计及持久化说明同步包目录与接口依赖要求；其他模块没有批量移动。

本次未操作原业务数据库、未提交代码；此前未提交的API、响应继承、前端及包名调整保留。
