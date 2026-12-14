# 访问管理持久化职责、身份引用与审计

## 身份引用是什么

“最小身份映射”表示本枢为识别上游账号保存的最少信息，面向使用者称“已登记身份”或“外部身份引用”。sys_identity 的身份业务字段包括 issuer（可信Keycloak签发者）、subject（该签发者内稳定sub）、username（最近验证的登录用户名）、display_name（最近验证的姓名或昵称）。

issuer+subject定位同一个外部账号；display_name优先用于展示，username辅助区分账号与检索，不作为授权主键。用户从Keycloak完成一次身份验证后登记，即使尚未分配角色也可供管理员选择，但登记本身不会给予本枢访问权限。

它不是本地用户账号表：不保存密码、token、完整claims，不创建另一套账号、组织或用户组管理。用户名及姓名/昵称变化在下次可信登录时更新；同名账号删除重建后sub不同，视为不同身份，不能继承旧账号的授权。界面通过选择已登记身份授权，并提供只读subject区分同名身份。

### 为什么需要身份引用表

它主要解决“其他记录中只有用户标识，页面不知道这个标识对应谁”的问题。角色成员、授权目标和审计操作者保存稳定身份引用，需要展示时再解析成可读的姓名/昵称，缺失时回退用户名。因此“身份映射”是身份标识与必要显示信息之间的对应关系，不是把用户名转换成本枢另建的一套用户ID。

| 字段 | 用途 | 示例 |
|---|---|---|
| issuer | 确定身份属于哪个可信签发者 | https://identity.example/realms/ontoaxis |
| subject | 确定该签发者内的具体账号，来自OIDC sub | user-001（示意，不要求一定是UUID） |
| username | 登录用户名，辅助检索和区分重名用户 | zhangsan |
| display_name | 姓名或昵称，优先用于列表和关联展示 | 张三 |

以上均为说明用的虚构值；实际issuer和subject来自后端已验证的OIDC身份，不由浏览器自行声明。

### 如何与角色成员、审计关联

| 场景 | 记录中的稳定身份 | 解析后的用途 |
|---|---|---|
| 角色成员ont_subject_role | issuer + subject | 显示该角色关联的是哪个用户，辅助选择与撤销成员 |
| 统一审计ont_operation_audit操作者 | actor_issuer + actor_subject | 展示是谁执行了角色或授权管理操作 |
| 管理审计的成员操作目标 | target_issuer + target_subject | 展示被分配或撤销角色的用户；非成员操作时目标身份可为空 |
| 首次角色授权ont_operation_audit（ROLE_ASSIGNED） | target_issuer + target_subject | 解释这条首次授权事件涉及哪个外部身份 |

例如，角色关联记录为“issuer=https://identity.example/realms/ontoaxis、subject=user-001、role_id=某角色ID”；身份引用表中同一issuer/subject对应username=zhangsan、display_name=张三。成员列表优先显示张三，授权选择显示张三（zhangsan），而不是只显示不易理解的user-001。角色ID仍关联角色表，用户身份仍关联issuer+subject，二者不能混用。

access模块内部的关联查询示意如下，仅表达解析规则，不作为跨模块直接读表的示例：

```sql
SELECT sr.role_id, sr.issuer, sr.subject, i.username, i.display_name
FROM public.sys_subject_role AS sr
LEFT JOIN public.sys_identity AS i
    ON i.issuer = sr.issuer AND i.subject = sr.subject;
```

必须同时匹配issuer与subject，不能只按subject或username连接。当前已实现的角色成员查询采用这种身份解析方式；其他模块需要显示操作人、创建人等身份时，应通过system公开服务批量解析，不能直接join其数据表。审计页面的身份解析属于后续查询功能，不代表当前已交付审计检索界面。

身份信息缺失时应保留原记录，显示“未知身份”或已有用户名及只读稳定标识；不能因关联不到显示信息就丢弃成员或历史审计。映射是否存在、用户名是什么，都不能代替当前角色权限判定。

### 为什么它不是登录日志

| 对比 | 外部身份引用sys_identity | 登录日志 |
|---|---|---|
| 记录对象 | 一个外部账号是谁 | 某一次登录或认证尝试发生了什么 |
| 数据组织 | 每个issuer+subject一条记录，后续验证更新用户名与姓名/昵称 | 每次事件独立新增流水 |
| 典型内容 | 签发者、稳定用户标识、最近验证的用户名与姓名/昵称 | 时间、成功/失败、失败原因、来源等 |
| 用途 | 身份关联、名称展示、目录检索及授权选择 | 登录行为追溯、安全排查 |

同一账号多次登录，身份引用仍为同一条记录，不会据此生成多条登录历史。当前sys_identity没有登录时间、登录次数、IP或认证结果字段，不能用它统计或还原登录行为。

登录日志应单独由Keycloak认证事件或经过设计的本枢登录事件记录承担；是否启用、如何接入及如何查询需另行落实，不能从身份引用表推断已经实现。

### 显示名称与历史准确性

用户名来自最近一次已验证的身份信息，可随账号改名而更新。因此用身份引用解析审计操作者，得到的是最近登记的姓名/昵称与用户名，不保证是事件发生时的名字。当前审计保留稳定标识以便追溯；如果将来要求原样展示事发时名称，需要另存操作时的名称快照。

同名账号删除重建后sub变化，必须视为另一身份；新账号不能通过同名继承旧关联。用户名不是关联主键，身份表也不保存密码、token或完整账号资料。对外说明优先使用“外部身份引用”或“用户身份映射”，避免孤立使用“最小身份映射”而不解释用途。

## 授权及管理审计是什么

角色、菜单和后续字典、系统参数等普通管理操作统一写入system拥有的ont_operation_audit，按resource_type、resource_id和operation区分。新增业务表不意味着新增专用审计表。详细契约见[统一管理操作审计](operation-audit.md)。

角色相关记录包括角色创建/修改/删除、权限授予/撤销/完整替换、成员分配/撤销及首次管理员授权。例如“管理员甲给角色R新增权限P”是授权历史，“管理员乙删除角色R”是管理历史；两者都是普通管理操作。

| 资源类型 | 当前记录内容 |
|---|---|
| ROLE | 稳定角色ID、操作者issuer/sub、操作、角色与权限快照、资源版本；成员操作额外保留目标身份 |
| MENU | 菜单ID、操作者issuer/sub、操作、菜单前后快照及时间 |
| ROLE的ROLE_ASSIGNED | 首次授权，操作者和目标均为完成初始化的可信身份；不再额外保存一份首次安全审计 |

同code删除重建的角色由稳定ID区分。审计不设置资源外键，删除资源后仍保留历史。修改菜单只记录MENU事件，不改变角色授权，也不再同时写一份菜单专用审计。

system的通用及具体Repository在实际写入后采集独立前后快照，通过Spring的ApplicationEventPublisher提交变更；SystemChangeAuditLogListener选择白名单并调用ChangeAuditLogService，SQL由system的ChangeAuditLogRepository负责。角色审计与通用审计同归system，执行层access只消费中立授权接口。

成功变更提交后投递给辅助审计消费者：审计写入失败不影响业务提交；无实际变化的幂等增量命令不重复记录。运行日志也是独立的审计信息输出，不承诺每次变更都有数据库历史。

当前角色删除保留删除前快照，其他角色操作保留结果快照；未采集的历史状态保持缺失，不伪造完整前后差异，也不支持恢复任意历史版本。失败/拒绝事件的独立安全审计及审计检索页面尚未实现。

## 仓储按职责拆分

| 仓储 | 持久化职责 |
|---|---|
| RoleRepository | 角色定义、按ID/稳定code读取、属性及版本更新 |
| PermissionRepository | 权限定义与代码声明的目录同步 |
| SubjectRoleRepository | 身份与角色关联、成员查询及幂等增删 |
| RolePermissionRepository | 角色与权限关联、当前有效权限查询及增量变更 |
| IdentityMappingRepository | 按签发者和主体原子更新或新增映射，查询已登记身份及目录分页 |
| 通用及具体Repository | 实际写入后统一发布独立快照，由消费者决定用途 |

登录回调从已验证的 OIDC 用户提取一次身份，先调用 `syncVerifiedIdentity`，再执行可选的首次初始化和准入检查。Spring Data JPA 生成身份仓储，派生存在性查询并负责分页和计数。用户名、姓名和主体标识按字面子串匹配，`%` 和 `_` 没有通配含义。并发登录由 PostgreSQL 的 `ON CONFLICT` 按签发者和主体处理。

统一管理审计由 basic 的 ChangeAuditLogRepository 负责，业务适配服务不冒充仓储。本模块内部必要只读join允许，但不得把无关领域的持久化重新集中进一个管理仓储。无通用授权事务锁；access在HTTP入口执行访问策略，Service负责纯业务用例、事务及跨仓储编排，目标业务版本保护授权后变化。

## String ID与数据库UUID

手写Controller、Service、Repository及对外结果中的ID统一String。存储仍使用PostgreSQL原生uuid，JPA实现边界严格校验并转换，返回时转换成字符串。非法ID返回受控400；不能通过数据库改varchar来迁就接口类型，也不能要求用户手填UUID。

## 授权命令

- grant：增量新增指定权限。
- revoke：增量撤销指定权限。
- change：把页面读取时的权限集合与当前选择比较，仅原子提交新增项、撤销项；不影响其他操作者新增且本页面未明确撤销的权限。
- replace：明确要求完整替换时使用，必须提供预期版本；旧版本返回409。

前三种操作不要求客户端版本，真实权限变化会递增服务器角色版本，使旧replace不能覆盖增量结果；无实际变化不推进版本、不重复审计。角色成员增量不属于权限集合替换，不推进角色版本。角色属性编辑仍使用版本。

change不允许同一权限同时出现在新增和撤销集合，所有操作都重新校验操作者权限、委派范围和内置角色保护。新增与撤销共享同一业务短事务，并按目标角色行保护并发关联变更，审计消费者失败不回滚业务，业务步骤失败仍整批回滚。页面没有变化时不发送写请求。

服务按业务用例拆分，控制器不再依赖聚合AccessManagementService；具体契约及事务分工见[访问管理服务职责](access-services.md)。初始DDL按表组织，见[数据库脚本组织](database-scripts.md)。

系统基础数据由system的Jpa仓储维护，复用platform.repository.jpa.DefaultJpaRepository；access不访问系统表。不可变业务快照与可变实体分离，详见[JPA与jOOQ协作](jpa-jooq-persistence.md)。

system仓储契约位于repository，Jpa实现位于repository.impl；配置显式装配实现，业务服务仅依赖契约，见[访问管理服务职责](access-services.md)。


## 显示名称同步与缺失规则

可信OIDC身份提取统一使用AuthenticatedIdentity.fromOidcUser：优先name（姓名），为空或全空白时采用nickname（昵称）；两者都没有时display_name存空字符串。username独立保存preferred_username，不将用户名伪装成姓名。Keycloak是资料维护方，本枢登录回调更新显示副本；现有会话及未重新登录的身份不会立即反映上游改名。

姓名/昵称与用户名均限制255字符；姓名不要求唯一。目录分页在数据库按姓名/昵称、用户名和主体标识检索，角色成员保持左关联，名称缺失不丢失成员。名称缺失时界面依次回退username、未知用户；授权选择同时显示姓名及用户名，保留来源和稳定标识区分同名账号。右上账号、头像和首页问候沿用同一姓名优先规则，产品品牌仍为OntoAxis。

变更姓名或用户名不改变issuer+subject、不迁移角色授权；未知签发者不能更新映射。普通关联查询展示最近登记名称，历史名称快照仍属独立审计需求，不能将当前名称当作事件时名称。其他模块仍通过system公开服务批量解析身份，不跨模块直接join身份表。

开发阶段直接完善V005建表定义，不新增兼容升级脚本；已经执行过旧版V005的本地数据库不自动重置或修复，避免丢失现有角色与菜单数据。

当前数据与脚本归属以[access/system边界](access-system-boundary.md)为准：角色及授权持久化统一迁入system，历史SQL保持字节一致。
