# 系统首次初始化与管理员绑定

首次初始化使用已验证 OIDC 身份的 preferred_username 与显式配置的用户名精确匹配。
不按第一次启动、用户数、用户名是否存在或管理员数判断，不创建本地用户目录，也不调用 Keycloak 管理 API。

ont-basic-service 的初始化状态表由迁移种入唯一待初始化记录，记录完成标记、初始化版本和完成时间。
ont-access保存issuer/sub的管理员授权，并经platform公共审计接口委托system保存首次ROLE_ASSIGNED管理操作审计。
系统服务调用 access 公开服务，在同一 PostgreSQL 事务中锁定状态行、建立授权、更新完成状态；业务失败全部回滚，成功后通知辅助审计消费者。
已完成状态不会因重启、配置改名、管理员授权撤销或同名账号重建自动清空；状态记录丢失或数据库故障时拒绝初始化。

登录和管理功能均需连接业务 PostgreSQL。首次初始化需显式开启并配置管理员用户名，不使用免数据库启动配置或内存兜底。
迁移是数据库实际结构的唯一来源；system以JPA实体映射并在启动时校验，JpaSystemInitializationRepository在完整用例事务内锁定状态行。真实PG18测试验证迁移、并发与JPA/jOOQ混合事务回滚，不用H2替代。

## 首次部署配置

参考 [application-initialization.properties.example](../../backend/config/application-initialization.properties.example)，首次创建 `.local/application-login.properties`；已有文件仅合并必要项，不覆盖真实 secret。
正常启动需要业务 PG 连接、OIDC client secret；首次初始化还需管理员用户名，无需指定 Spring profile。

```properties
ontoaxis.system.initialization.enabled=true
ontoaxis.system.initialization.admin-username=ontoaxis
```

Spring Boot 正常启动时自动运行 Flyway 迁移，生成唯一待初始化状态行。
该用户完成正常 Keycloak 登录后，绑定实际返回的 issuer/sub 并在账号信息面板显示“系统管理员”。
前端不提交身份用于授权；当前用户接口的 administrator 字段只供展示，不能作为后端权限依据。
首次绑定后，系统设置中的角色与菜单管理入口按当前有效功能权限展示；Keycloak管理权限不替代本枢业务授权。

启用标志默认关闭，首次部署时显式开启以避免误触发初始化；Compose 应用模板显式开启，用户名通过 ONTOAXIS_INITIAL_ADMIN_USERNAME 设置。
初始化完成后可关闭初始化开关或更改/移除引导用户名，正常数据库模式仍根据已保存的稳定身份授权判断；不会撤销已有管理员或自动产生新管理员。
系统后续升级只执行显式迁移，不重置已完成标记，不提供开放的“重新初始化”接口。
数据库为空且确为全新部署时，Flyway 才创建最初状态行；已迁移库中状态行丢失视为数据异常，不自动补种。

## 状态与事务

| 表 | 归属 | 内容 |
|---|---|---|
| public.sys_initialization_state | ont-basic-service | 固定 id=1、initialized、initialization_version、completed_at |
| public.sys_role | ont-basic-service | 角色定义，预置 system_admin |
| public.sys_subject_role | ont-basic-service | 身份 issuer/sub 与角色的关联 |
| public.sys_permission | ont-basic-service | 功能权限定义 |
| public.sys_role_permission | ont-basic-service | 角色与权限的关联 |
| public.sys_change_audit_log | ont-basic-service | 首次ROLE_ASSIGNED事件的稳定角色ID、操作者及目标身份、权限快照与时间 |

system通过本模块AdministratorService写入角色关联；access通过platform中立身份/授权数据契约读取结果，双方不相互编译依赖。
系统状态行 SELECT FOR UPDATE、授权插入及完成标记更新使用同一业务事务；辅助审计由提交后的消费者独立记录。
完整初始化入口声明@Transactional，状态行锁、管理员关联与完成标记处于同一业务事务，辅助审计在提交后独立消费；管理员转发方法不重复声明事务，完整角色关联用例使用默认REQUIRED并参与外层事务。失败重试可再次竞争待初始化状态，成功后所有后续竞争均跳过。
普通系统参数表以后由 system 按功能建设，初始化状态不放入可任意编辑的键值参数。

## 验证入口

```powershell
mvn -f backend/pom.xml clean verify
pnpm --dir frontend generate:contract
pnpm --dir frontend build
```

后端集成测试需要 Docker，Testcontainers 创建独立 PostgreSQL18 和临时随机凭据，不访问现有业务数据库。
受限网络可在运行测试的终端设置 TESTCONTAINERS_HUB_IMAGE_NAME_PREFIX 为可用的官方镜像代理前缀；不要关闭容器清理或将测试指向真实业务库。

## 通用角色模型

管理员是 sys_role 中 code=system_admin 的内置角色，初始脚本预置该角色及明确的 system:authorization:manage 权限关联，不授予隐式通配权限。
首次用户名匹配后，由 AdministratorService 委托 RoleService 建立 sys_subject_role 关联，审计ROLE_ASSIGNED以ROLE为资源类型、角色ID为资源ID，快照记录角色code与权限集合，随后提交初始化状态。
管理员与普通角色共用 RoleRepository；新增角色只增加定义和关联数据，不增加专用表或专用 Repository。
准入要求至少一个有效本枢角色或明确的旧调试白名单；功能权限通过有效角色、有效权限及两级关联查询。
角色停用、权限停用或关联移除即时影响查询；重复角色关联不重复审计，角色关联及审计由其完整用例声明默认REQUIRED事务，不在内部检查调用方是否已有事务。
当前角色、权限与成员管理接口和页面共用上述角色模型；对象/字段/动作和数据范围仍按对应策略单独校验。

首次授权审计与角色、菜单共用同一表，不再额外写专用安全审计；提交后通知和快照限制见[统一管理操作审计](operation-audit.md)。

## 登录后看不到设置项

系统设置固定入口可见，但角色/菜单配置项由当前有效权限决定。若初始化状态仍为false且ont_subject_role没有记录，仅配置登录白名单不能配置菜单。按上面的初始化模板启用首次初始化、填写已有Keycloak管理员用户名，重启后端后从首页重新登录；首次绑定成功后即可在顶部“系统设置”进入角色及菜单管理。不要继续使用后端重启前已打开的身份平台登录页，不手工插入授权记录或修改初始化标志伪造完成。


初始化配置由Spring Boot在启动时加载，修改本地properties不会热重建初始化服务；须重启后端，再从首页重新发起完整OIDC登录。已有登录会话不会自动再次执行首次绑定回调。排查时依次核对实际运行进程及其配置、初始化状态、稳定身份角色关联和当前有效权限，不能将登录白名单等同管理员角色，也不能只看前端标签推断权限。

开发阶段修改已经执行的建表SQL后，现有本地库可能同时存在缺列与Flyway校验差异；先备份并逐项核对差异，无损补齐真实结构后再处理对应历史校验记录。不能仅修改校验记录来掩盖缺失结构，也不能为了登录排障直接清库或重置已完成初始化状态。
