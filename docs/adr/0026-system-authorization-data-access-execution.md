# ADR-0026：系统授权数据与访问控制执行分离

- 日期：2026-12-08
- 状态：已接受，已实施并通过架构复查
- 替代：先前把角色及授权配置归入ont-access、ont-basic-service直接依赖ont-access的职责划分。

## 决定

ont-basic-service统一拥有角色、权限目录、身份角色关联、角色权限关联、身份显示映射、数据范围配置及其仓储、DDL和管理接口。首次系统初始化及管理员角色赋予也由system拥有。

ont-access专门执行身份接入、登录准入、登录后权限上下文初始化、请求及方法拦截、实时授权和数据范围解析。Keycloak出站目录实现属于身份接入，跨模块只暴露中立目录接口，不让system依赖access的具体类。

两模块只依赖ont-core/ont-web，不相互依赖。platform提供必要的授权数据提供端口、当前身份、身份目录及权限判定接口和不可变快照，禁止搬入业务CRUD或仓储。app组装数据提供者、执行实现和最终安全链。

system的Controller入口使用中立RequiresPermission声明所需操作，业务Service无权限注解或调用者判断，不调用access服务。技术数据提供者可批量读取自己拥有的授权数据，这不等于业务代码手写鉴权。

## 权限上下文

登录完成时初始化当前身份授权上下文；接口请求拦截刷新请求级快照，提供给当前请求中的方法拦截与展示能力查询复用。不能把登录时的权限永久保存在会话且忽略后续撤权。首期每请求读取一次有界有效授权，避免引入未验证的跨请求缓存；写入口重新读取并校验权限，事务及必要并发保护由完整业务用例负责。

快照保存角色、有效功能编码和角色数据范围策略，部门归属与后代仍由access通过受控实时目录解析，不能把快照当作永不过期的身份平台事实。未知状态失败关闭。

## 迁移与兼容边界

> 首次发布前已将下述迁移合入[初始脚本](../design/database-scripts.md)。当前直接初始化细分权限和路由，以下保留原决策背景。

历史SQL文件按原字节从access移动到system，不改已执行校验和、不重置数据库。新增迁移仅重命名access:sysRole:*细粒度编码为system:sysRole:*并保留原关联，以及入口access.roles改system.roles；旧笼统管理权限不得扩权为全部新操作。

前端role目录从access迁system，app从system组合页面；管理API归/api/system，登录会话及本人有效权限查询保持运行时入口。操作类型目录和动态菜单配置作为后续独立功能，见[配置设计](../design/operation-type-menu-configuration.md)。

## 验证

模块POM和源码不允许双向直接依赖；access不拥有业务表DDL/角色CRUD仓储。登录、首次管理员初始化、只读/新增权限隔离、授权撤销、写事务与审计、数据范围及API序列化必须回归。

重构验收：后端clean verify通过134项测试，历史13份迁移SHA256一致，源码/POM互相依赖为零；前端构建及边界检查通过。详见[后端复查](../reviews/2026-12-08-authorization-ownership-backend.md)与[前端复查](../reviews/2026-12-08-frontend-system-sysRole-boundary.md)。

## 授权、事务及并发职责（当前决定）

AuthorizationDataProvider只提供授权快照，NavigationDataProvider只提供菜单数据；access只执行授权判断，不获取全局授权锁、不检查或管理业务事务。所有读写入口统一使用请求级授权快照，撤权对下一请求生效。各完整业务用例用@Transactional默认REQUIRED管理必要事务，以原子SQL、约束、版本或限定资源的锁保护自身不变量，内部步骤不重复检查事务或锁。

撤权后新请求拒绝；已经通过检查的在途操作允许完成，不承诺中断正在执行的事务。不得用全局程序锁或Redis锁替代原全局数据库授权锁。当前决定见[ADR-0028](../adr/0028-business-owned-transactions-concurrency.md)。

访问声明位置及调用者策略分离由[ADR-0029](0029-entry-authorization-business-services.md)进一步明确；非HTTP只记录职责，按具体实现的数据决定。
