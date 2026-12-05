# 建表脚本与访问管理服务拆分复查

## 范围与检索

按用户确认，一表一初始建表脚本，优化原AccessManagementService职责。依据后端、设计、安全性能和交付规范，检查两模块DDL、jOOQ、管理服务/配置/控制器、登录回调及真实测试。原有未提交修改完整保留；本次不提交、不清空原库、不引入兼容迁移。

先检索access已有RoleService/DefaultRoleService、AuthorizationService、IdentityObservationService、职责仓储与RoleAuditService，以及system的授权调用和所有迁移脚本。确认RoleService负责准入/可信初始化，不能代替管理鉴权；复用原SQL仓储和统一审计，不重新开发登录或复制数据访问。原聚合类混合六类真实业务，直接删除而非改名或包装为门面。

## 独立交付一：初始SQL组织

| 检查项 | 结果与证据 |
|---|---|
| 初始表按文件组织 | 9张表各自create文件，字段/约束/索引/中文COMMENT随表；2个initialize文件独立保存种子数据 |
| 全局版本与顺序 | V001至V011跨模块唯一，角色与权限先于关联、表先于数据；新check-migrations.py验证命名与职责 |
| 验证规则先失败 | 新静态规则对旧V001混合四表明确失败；完成拆分后11脚本检查通过 |
| 真实PG与jOOQ | SQL独立拆分后先执行backend clean verify通过；运行时11迁移及每模块DDLDatabase都成功，原业务数据和中文元数据断言通过 |
| 变更策略 | 首次发布前直接整理初始结构，不保留旧DDL补丁；没有自动操作用户原库 |

## 独立交付二：管理服务职责

| 检查项 | 结果与证据 |
|---|---|
| 明确业务入口 | RoleManagementService、RolePermissionService、RoleMemberService及Default实现各有明确用例；控制器直接注入对应接口 |
| 独立基础职责 | DefaultAuthorizationService只鉴权；IdentityDirectoryService实现验证后身份登记；OidcIdentityProvider只解析可信身份；PermissionCatalogService只读声明及启动同步 |
| 实际复用 | RoleDelegationPolicy共享委派规则；RoleAuditService复用原仓储读取当前快照并保存统一事件，提交后输出日志；不新建重复仓储或SQL |
| 原类清理 | backend生产源码及测试无AccessManagementService引用；没有兼容壳或测试聚合门面；clean后不残留旧生成/编译类型 |
| 事务与代理 | 角色写方法、权限grant/revoke/change/replace、成员assign/revoke各有公开代理事务；私有共享方法不假设自调用开启事务 |
| 撤权与并发 | 统一授权锁后重验实时权限；并发权限合并、撤销、新权限保留、CAS和内置保护测试通过 |
| 成员边界 | 分配/撤销使用具名方法；成员幂等、不推进版本、并发最后管理员保护通过 |
| 新直接调用门禁 | 新测试直接调用角色/权限/成员/身份目录，不经Controller；必须返回401且不产生审计，避免仅断言任意异常造成误判 |
| 审计和日志 | 统一审计失败时业务回滚；首次ROLE_ASSIGNED及角色/菜单仍单次记录；提交后结果日志不误报回滚成功，不输出token/完整请求 |
| Spring与注释 | 独立config包装配，无业务注册注解；依赖字段和构造参数完整职责名，导入分组、条件花括号、中文类型/参数/返回说明及组合链接已审阅；作者乌草坡及0.1.0-SNAPSHOT齐全，无inheritDoc占位 |
| 对外契约 | 管理HTTP路径、参数、结果及前端源码未因本次拆分改变；RoleService保留原准入/初始化职责 |

## 实际验证

- JDK25与指定本地Maven缓存：SQL拆分独立clean verify通过；服务重构后clean verify通过，共70项测试，0失败、0错误、0跳过。
- 真实管理PG测试迁移到对应接口后，缺少新服务时编译失败；实现并装配后通过。补强401状态断言后单独复验AccessManagementTest通过。
- 最后仅注释修正与格式整理，spring-javaformat:apply及Maven validate通过，无行为变更，不无依据重复全量测试。
- check-migrations.py、check-boundaries.py、check-deployment-artifacts.py、git diff --check通过；新增服务的作者/版本、行宽及导入引用检查通过。
- 真实Keycloak+独立Nginx+隔离PG回归通过：首次授权、角色CRUD/权限/成员、CSRF/版本/内置保护、菜单CRUD/导航、刷新/退出、重启后重复登录；仓库已有真实服务Playwright用例通过。
- 当前设计、服务职责、脚本组织、规范、SOP与ADR-0019同步；本次设计与ADR本地链接检查通过。历史计划与复查保留当时脚本名称。

## 不适用与限制

未新增前端交互或改变API契约，不重复实现页面，也不执行其他项目的模块命令、ORM或升级目录。数据权限、审计查询页面和字典CRUD不属于本次范围。未做生产负载压测；本次不宣称性能提升。原开发库使用旧迁移时需按开发约定重建，未执行Flyway repair或原库重置。
