# 角色授权、菜单管理与登录工作台

> 当前菜单类型已改为显式menuType枚举：APPLICATION应用、DIRECTORY目录、PAGE页面；按钮仍归页面operations。原DIRECTORY/ENTRY及由父级推断应用的方案已替代，字段约束与开发库说明以[菜单枚举设计](menu-types-and-enum-validation.md)为准。

- 范围：ACL-02/04/07 与 SYS-01 的首期功能管理闭环。
- 设计依据：[功能及数据权限](authorization.md)、[菜单权限](menu-authorization.md)。
- 验证结果：见本次交付复查；数据集、本体对象的数据范围与字段授权不属于本次已实现能力。

## 用户使用流程

使用正常 PostgreSQL 数据源启动后端，Flyway按全局版本应用各模块建表与初始化脚本，启动同步可信模块声明的权限目录。首次管理员仍由已配置的可信用户名初始化；不需要复制 Keycloak UUID。已有管理员登录后，工作台提供角色授权与菜单管理入口。

1. 在角色管理中创建普通角色，设置名称及启停状态；角色编码创建后保持稳定。
2. 为角色按菜单和其配置操作选择已注册的功能权限；权限编码由拥有模块声明，不能通过任意新增编码开放接口。
3. 管理员打开角色成员，按姓名或用户名搜索 Keycloak 用户，也可以选择部门浏览该部门及全部下级部门的人员。未登录过本枢的用户同样可选。
4. 可跨搜索结果、部门和分页选择多名用户，一次分配角色。服务器逐一核实用户，持久授权绑定 issuer + sub。选择部门只筛选用户，不会给整个群组授予角色。
5. 在菜单管理中维护目录及已注册页面的名称、图标、排序和启停。用户导航由后端过滤；管理工具保留受保护的固定入口，便于导航误配置后恢复。

用户资料、部门和群组归属均由 Keycloak 管理。角色成员和自定义数据范围从[实时目录](identity-platform-directory.md)选择用户和部门，分配时无需手填用户标识。

## 模块与安全边界

| 所属 | 责任 |
|---|---|
| platform | OIDC 验证后的最小身份观察扩展、可信模块能力注册、安全链和受控 API 错误 |
| access | 身份显示映射、角色 CRUD、角色权限及成员关联、权限委派校验、角色审计事件组装 |
| system | 菜单配置 CRUD、菜单树验证、当前用户导航及统一管理操作审计设施 |
| frontend app | 组合登录、工作台、受控路由与模块页面 |
| platform | 同源 Cookie、每次写入获取 CSRF、统一失效事件与安全提示 |

角色页面使用 system:sysRole:read，新增、修改、删除、授权和成员配置分别使用独立操作码；菜单页面使用 system:menu:read，新增、修改和删除分别使用独立操作码。完整对应关系见[页面与按钮权限](menu-operation-permissions.md)。拥有角色管理权限并不自动允许委派所有权限；操作者只能管理自身可委派范围，管理员成员分配另有管理员身份约束。内置管理员角色不能通过普通 CRUD 停用、删除或修改权限；禁止撤销最后一个管理员关联。

Controller入口以RequiresPermission声明功能编码及目标参数/数据来源，access统一读取可信目标事实并检查数据范围或管理约束；Service不声明权限或读取调用者权限。已检查目标版本通过服务端参数进入业务用例，在目标数据保护下比较，变化返回409。事务与必要的角色行/菜单树保护由完整业务用例负责，无全局授权锁；查询与后续入口刷新权限，不信任客户端自报能力。

版本冲突及引用冲突返回 409。创建、修改、删除、权限保存及成员变更由各自完整业务事务提交，业务失败回滚；成功后通知独立审计消费者，其失败不影响业务。普通未授权返回 403，未登录返回 401，未知目标返回 404。错误响应不回显 SQL、token、客户端 secret 或完整身份 claims。

## 可信目录与菜单规则

功能权限来自实际 HTTP Controller 方法的 RequiresPermission(value, label)，由 CapabilityRegistry 在单例装配完成后统一收集并校验；相同编码、相同名称合并，冲突定义阻止启动。ModuleCapabilityProvider 和 NavigationEntry 已移除。菜单、前端路由与操作绑定由菜单管理保存，不由权限配置类声明；菜单仅可绑定当前已声明、已启用的权限。详细规则见[权限目录](authorization.md#3-权限编码如何与代码关联)。

菜单最多 500 个、最多 8 层；父级必须为目录，不能循环，存在子项时不能删除目录。目录停用隐藏整个子树，空目录不出现在用户导航；菜单不可见不代表撤销实际功能权限。前端受控路由与菜单树分开，具备实际权限的用户仍可通过合法深链访问隐藏的页面。

角色与身份列表使用服务端分页；当前权限批量查询，导航不逐条访问授权数据库。不新增 role_menu 表，不以菜单编辑变相改变角色权限。

## 开发与部署

沿用前后端独立部署。开发时启动 Vite，通过同源代理访问后端，前端修改由 Vite 热更新。后端统一使用 PostgreSQL 18 与本地忽略的数据库、OIDC 配置；登录、首次初始化和角色/菜单管理使用同一启动方式，不提供免数据库启动配置。

数据库表仍统一位于 public Schema。当前首次正式发布前的开发阶段，已有表的结构及中文描述直接维护在原始建表脚本中；每张表使用独立的create脚本，字段、约束、索引和中文描述随表维护；内置数据单独初始化，映射见[数据库脚本组织](database-scripts.md)。已执行旧脚本的开发库需重建以使用当前定义，不通过 Flyway repair 掩盖结构差异。jOOQ 从各模块 DDL 在构建时生成表类型；Maven clean 后通过 compile/verify 重建，不提交生成 Java 文件。

## 本次范围以外

权限表达式解析、业务对象/数据集的实例与字段授权、数据范围编译、身份组自动映射、Workshop 动态入口、外部凭据和审计检索页面，仍按对应设计后续实现。当前管理入口的 RequiresPermission 拦截只实现功能权限，不代表这些数据权限能力已完成。

## 验收命令

后端执行 `mvn -f backend/pom.xml verify`；前端执行 `pnpm --dir frontend build`。项目完整格式检查为 `pnpm --dir frontend format:check`。
模拟交互用例：`pnpm --dir frontend exec playwright test --config playwright.config.ts management.spec.ts`，运行前需要启动 Vite，测试在浏览器模拟接口，不代替后端鉴权验收。

真实管理用例保留在 `frontend/apps/ontoaxis-web/e2e/management-real.spec.ts`。仅对专用测试部署设置 ONTOAXIS_TEST_MANAGEMENT=true、ONTOAXIS_TEST_BASE_URL 及 ONTOAXIS_TEST_USERNAME/ONTOAXIS_TEST_PASSWORD 环境变量后执行；不要将密码保存到仓库。用例建立并清理自己的角色和菜单，不修改现有管理目录。默认不执行这个会写入数据库的用例。

本次隔离端口验收使用真实 Keycloak，沿用已登记的精确8082回调；测试通过 ONTOAXIS_TEST_CALLBACK_ORIGIN 与 ONTOAXIS_TEST_IDP_ORIGIN 在本机浏览器桥接临时入口，未修改真实 client。常规部署的 Keycloak 回调应直接匹配统一入口，无需桥接；此选项不是产品运行配置。

## ID、编码及授权版本语义

角色和权限具有独立UUID主键；业务code保持唯一，角色页面路径用roleId，内部关联使用role_id/permission_id，业务鉴权仍使用权限code。表名统一ont_系统前缀，代码模块不是角色或菜单的作用域。

角色和菜单删除仅按ID提交，服务端仍校验当前权限、引用及保护规则。角色修改和显式完整权限替换携带version；勾选页面保存已改为一次原子提交新增/撤销差量，不要求客户端版本。显式replace包括取消已有权限，旧版本必须返回409，不进行静默覆盖。

例如甲乙都读取版本1，乙将权限从A调整为A+B并保存为版本2；甲从旧页面保存A+C时，若不检查版本就会无意撤销B。版本检查只在提交时执行，不阻止任一人查看或修改。

成员分配和撤销都是增量命令，不传角色 version，不推进角色版本。分配提交 issuer 和 subjects，兼容旧版 issuer 和 subject。撤销仍按 issuer 和 subject 逐人操作。入口鉴权后，写事务锁定角色、复核版本并保护最后一名管理员。关联唯一约束防重复，只有真实关联变化才记录成功审计。权限grant/revoke/change增量接口已按同样的幂等语义提供；权限真实变化递增服务器角色版本，以使旧replace失效。

仓储职责拆分、String ID及“身份引用”“授权和管理审计”的具体含义，见[访问管理持久化说明](access-persistence.md)。

普通管理审计统一使用ont_operation_audit；角色与菜单分别发送ROLE和MENU事件，首次授权不再双写。业务模块经platform接口发布变更事实，system的独立消费者按标识和白名单记录辅助审计，详见[统一管理操作审计](operation-audit.md)。

管理服务已按角色定义、角色权限、角色成员、身份目录、实时鉴权与启动同步拆分，控制器直接使用对应服务，详见[服务职责](access-services.md)。

## 注解拦截与动态菜单

管理Controller公开入口声明RequiresPermission及明确目标参数/数据来源，access统一检查功能权限、数据范围及委派/admin等声明约束；业务Service无权限注解、调用者判断或安全上下文，只处理版本、最后管理员等业务不变量及事务和资源粒度并发保护。审计actor为可信入口独立参数，详见[权限设计](authorization.md)。

实际页面在Vue Router中实现。菜单管理手填站内routePath、选择页面访问编码，再选择统一操作类型及已注册操作权限。前端不维护第二份page-entries，后端不保存前端页面目录；旧entryCode不再作为路由和鉴权来源。导航由access按有效权限及菜单配置过滤，按钮通过稳定操作标识及同一有效权限控制。具体契约、约束与验收以[新菜单配置设计](operation-type-menu-configuration.md)为准。
