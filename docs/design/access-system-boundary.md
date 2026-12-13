# access与system职责及协作

以[ADR-0026](../adr/0026-system-authorization-data-access-execution.md)为当前基线。

| 职责 | 拥有模块 |
|---|---|
| 登录身份验证、准入和退出协作 | access，最终安全链由app装配 |
| 登录成功后的业务授权检查、请求内授权复用、功能拦截与数据范围执行 | access |
| 角色、权限资源、角色授权、成员关联及数据范围配置 | system |
| 身份引用显示副本、菜单及系统初始化数据 | system |
| 当前身份、有效授权数据提供和执行契约 | platform，仅中立接口与快照 |
| 页面、按钮和当前权限展示 | frontend app组合system管理页面与access登录 |

依赖：access→platform←system，由app完成接口实现装配。授权数据读取由system专门provider承担，Controller入口声明权限，access执行策略，业务Service只处理业务约束，不读取调用者角色或登录上下文。

角色是系统级角色，不是access模块私有角色；本次将管理和持久化统一归system。接口地址/api/system/role及相关授权管理，前端/system/roles；当前用户会话和/api/access/current-permission/list属于access运行时。

请求中的有效权限不可从客户端提交的角色、菜单或administrator字段推导。登录快照不能替代撤权刷新，数据范围必须在分页、统计及更新删除前执行。菜单显示、功能操作权限、数据范围是独立层次。

历史数据库脚本保持字节一致，只更换源码归属；已有业务数据保留。不新增微服务、网关、远程授权服务或另一套身份库。

## 授权、事务及并发职责（当前决定）

AuthorizationDataProvider 提供有效授权数据，NavigationDataProvider只提供菜单数据；access只执行授权判断，不获取全局授权锁、不检查或管理业务事务。有效授权在首次需要时读取并用 Spring MVC 请求属性复用，撤权对下一请求生效。各完整业务用例用@Transactional默认REQUIRED管理必要事务，以原子SQL、约束、版本或限定资源的锁保护自身不变量，内部步骤不重复检查事务或锁。

撤权后新请求拒绝；已经通过检查的在途操作允许完成，不承诺中断正在执行的事务。不得用全局程序锁或Redis锁替代原全局数据库授权锁。当前决定见[ADR-0028](../adr/0028-business-owned-transactions-concurrency.md)。

HTTP入口及业务分离的当前细则以[ADR-0029](../adr/0029-entry-authorization-business-services.md)为准；非HTTP仅说明职责，由具体实现决定访问控制方案。

## platform 契约位置

| 包（相对 io.ontoaxis.platform） | 当前职责 |
|---|---|
| security.authorization | 功能授权、配置快照、导航及 PermissionResourceDataProvider 只读资源事实契约 |
| security.context | 可信入口结果 |
| security.policy | DataScopeMode，不定义系统操作枚举 |
| dto | 有效授权、PermissionResourceDTO、导航及数据范围等扁平传输类型 |
| security.permission | RequiresPermission，声明编码、数据来源、目标参数及可选通用约束 |
| web | InternalRoutePathUtils |

不再保留 EntryPolicy 或按业务操作注册的策略体系。只读资源数据来源不是访问策略：它只返回所属模块的真实记录事实，统一拦截器负责判断。RoleDataScopeDTO 与 RoleDataScopeDetailsDTO、MenuOperationBindingDTO 与 MenuOperationDTO 的语义区分保持。

当前入口模型详见[ADR-0030](../adr/0030-unified-permission-resource-data.md)和[统一鉴权流程](access-services.md#统一功能权限与数据权限)。不改变依赖方向、业务事务、接口 JSON 或非 HTTP 职责。
