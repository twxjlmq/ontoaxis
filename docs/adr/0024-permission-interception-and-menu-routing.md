# ADR-0024：功能权限方法拦截与单一前端路由配置

> 历史决定：Service权限声明及授权事务锁部分已被[ADR-0029](0029-entry-authorization-business-services.md)和[ADR-0028](0028-business-owned-transactions-concurrency.md)替代；以当前规范为准。

- 日期：2026-12-06
- 状态：按用户要求实现。

Service 公开管理入口通过 RequiresPermission 声明稳定功能权限，platform 的 Spring Advisor 统一拦截，access 的 PermissionEvaluator 实现读取当前可信主体及数据库有效权限。复用现有 Spring AOP 基础设施，不增加 AspectJ 或第二套认证。事务顺序0，权限顺序100；写入在事务内加授权锁后复验，再进入业务规则与审计。可信首次初始化、身份观察和目录同步保持原有安全边界。

用户要求避免主动权限调用和重复路由配置。前端仅使用标准 Vue Router 的 name/path/component/meta，name 等于菜单入口编码；导航按名称跳转。不增加 page-entries 文件。后端已发布入口仅包含编码、默认显示元数据和必要权限，不保存前端 path。数据库菜单仍由管理页面配置，服务端按实时授权动态过滤；静态路由注册不代表全量展示导航。

对象实例、字段、查询范围及资源表达式不在本次实现范围。菜单配置不改变授权声明；缺少权限不能因拥有菜单或手输 URL 放行。
