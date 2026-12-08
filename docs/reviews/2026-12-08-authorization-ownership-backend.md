# 系统配置与访问执行职责重构后端复查

> 本记录的模块归属结论保留；全局授权锁相关实现已由[ADR-0028](../adr/0028-business-owned-transactions-concurrency.md)替代。

范围：系统角色/权限/成员/身份映射/数据范围配置仓储及管理API，访问模块认证、权限拦截和运行时范围/导航执行，中立接口、模块依赖及迁移归属。

- 通过：system与access生产源码互相引用均为零，二者仅消费core/platform中立契约；全部业务授权仓储和生成表归system。access clean后无SQL迁移资源和jOOQ生成目录。
- 通过：历史13份Flyway迁移与变更前备份逐字节SHA256相同。清单在忽略的.local/reviews/authorization-ownership-migration-sha256.json。V014只重命名精确角色操作码和入口编码，隔离PG测试证明权限UUID和已有角色关联不丢失，历史粗权限不扩展。
- 通过：系统技术provider构造有效角色、权限、范围与目标配置快照；访问执行器每请求初始化一次并复用，结束清理；写门禁取得原授权锁后强制重读。目录成员事实仍由访问模块有界实时读取。
- 通过：system菜单CRUD不再按主体过滤导航，导航技术配置经中立端口供access执行层过滤，URL保持兼容；业务Service保持中立权限注解，委派包含关系仍作为业务约束验证。
- 修复后通过：登录认证已保存后若授权初始化失败，access成功处理器明确清空SecurityContext、销毁会话并跳转固定登录错误地址；初始化器为必需组件。请求初始化失败返回脱敏503，业务链不执行。
- 通过：AuthorizationRuntimeContextTest八项覆盖请求复用、跨请求撤权、写锁复验、登录失败会话销毁、过滤器失败、缺组件、匿名/业务异常清理、同subject跨issuer隔离。原只读和仅新增真实PG安全测试继续通过。
- 通过：JDK25执行mvn -f backend/pom.xml clean verify -q，134 tests、0 failures、0 errors、0 skipped。仅移除最后四条未使用导入后执行相关格式校验；未改运行行为。
- 不适用：真实业务库、Keycloak和秘密配置，本次未对它们执行迁移、写入或重置。操作类型/动态菜单增量功能未混入本重构。
