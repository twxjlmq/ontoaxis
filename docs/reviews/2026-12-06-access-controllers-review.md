# 访问管理控制器职责拆分复查

## 问题与调整

上一轮仅拆服务，AccessManagementController仍集中角色定义、权限目录、角色权限、成员、身份目录与当前权限六类协议适配，未完整落实单一职责。本次删除聚合控制器，拆为RoleController、PermissionController、RolePermissionController、RoleMemberController、IdentityDirectoryController、CurrentPermissionController。每类只依赖对应服务，请求record随所属资源维护。

检索原控制器、全部引用与相同层MenuController/SessionController后，保留已有服务及Spring ResponseEntity/CacheControl能力；不复制业务校验、SQL、鉴权或事务，不新建通用Controller父类。没有外部Java调用方需要兼容旧嵌套类型；HTTP契约继续保持。

## 检查与验证

| 项目 | 结果及证据 |
|---|---|
| 资源职责 | 6个独立控制器，每类只有一个服务依赖；旧聚合类删除，无包装壳 |
| 路由一致性 | 对照HEAD中旧控制器，原15条GET/POST映射完全一致、无遗漏或重复；全量测试及真实应用启动通过 |
| 请求绑定 | 新AccessControllerRoutingTest覆盖6条读取、9条命令，分页默认值、角色ID、版本、增量集合与成员绑定保留 |
| 校验与响应 | 请求record保留Valid/NotNull/PositiveOrZero，非法版本和null权限列表返回400且未调用服务；原删除JSON和全部成功响应no-store通过 |
| 安全与事务 | 控制器不承担Service规则或事务；原PG鉴权/并发/最后管理员/审计回滚继续通过；真实CSRF与内置保护回归通过 |
| 命名与注释 | 所属controller包、构造注入final、作者乌草坡、since0.1.0、方法/参数/record组件说明及服务链接；Spring格式和行宽检查通过 |
| 文档规范 | 服务职责设计增加6类控制器映射；后端规范明确控制器按资源拆分，禁止仅拆Service后继续聚合Controller；本地链接通过 |

JDK25、指定本地Maven缓存执行backend clean verify，79项测试，0失败、0错误、0跳过；其中新增3项HTTP适配回归。check-boundaries.py、check-deployment-artifacts.py、git diff --check通过。新增文件同时参与源码/路由检查，不只依赖git diff覆盖。

真实Keycloak+独立Nginx+隔离PG验证通过：首次授权、角色CRUD/权限/成员、CSRF/版本/内置保护、菜单CRUD/导航、刷新/退出及后端重启，已有真实服务Playwright用例通过。没有访问或重建原业务数据库；未改前端和HTTP契约，未提交代码。数据权限、其他业务模块及页面重设计不属于本次范围。
