# 统一资源行锁复查

日期：2026-12-10。结论：通过；未提交，未操作开发数据库。

## 完成内容

- SysMenuWriteLock/sys_menu_write_lock替换为SysResourceLock/sys_resource_lock。自然主键lock_key最长128字符，继承创建时间，默认schema且表/字段均有描述。
- V008定义共用资源表，V011仅预置menu:tree；不同资源按不同键独立并发，没有新增全系统锁键。
- core公开ResourceLockOperations技术契约，basic的JpaResourceLockRepository拥有实体与参数化JPA行锁实现。菜单仓储注入技术接口并使用menu:tree；其他模块无需跨边界访问basic仓储或表。
- 保留完整业务事务、菜单树/操作类型引用校验及原有并发保护；锁实现不另开短事务、不检查事务存在性、不注入授权层或默认CRUD。
- 资源记录缺失时明确拒绝，异常契约显式声明，避免Spring将状态异常误译为持久化API误用。

## 验证证据

- `mvn -q -f backend/pom.xml verify`退出0，210项测试失败0、错误0、跳过0；日志.local/resource-lock-verify.log。
- 真实PG18独立连接验证：持有menu:tree时，test:other可以加锁；相同键等待并得到55P03锁超时；提交和回滚后均可重新取得锁；缺失记录拒绝继续。
- 原菜单并发成环/容量限制、角色和范围授权、初始化、业务回滚及辅助审计故障回归全部通过。
- Spring Java Format、check-boundaries.py、check-migrations.py及git diff --check通过。迁移文件改名后先执行clean，避免旧target资源造成版本重复。
- OpenAPI/TypeScript契约检查结果见.local/resource-lock-contract.log；本次没有HTTP结构或前端UI改动，不进行视觉回归。

当前采用开发期初始DDL调整，不提供旧锁表兼容迁移，未清理开发数据。规范及docs/design/resource-lock.md已记录使用边界。
