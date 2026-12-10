# 基础实体记录与String标识整体适配复查

日期：2026-12-10。结论：通过，未提交代码，未重建开发库。

## 完成范围

按用户已修改的SysIdentity、SysInitializationState、SysMenu、SysRole整体适配。独立实体按记录需求复用AbstractRecordEntity/AbstractRecordCreatorEntity/AbstractCreateTime。基础数据主键及关联列使用String/varchar(50)，身份保留issuer+subject唯一性，初始化状态和菜单树锁均使用固定String标识1；复合/共享键关联保留真实键与幂等约束。

sys_表名、默认schema、实体表/字段comment及实际PostgreSQL COMMENT保持一致；初始迁移文件名和原生SQL同步。创建信息允许无可信来源时为空，创建时间非空；仓储不伪造操作者。String ID由仓储/SQL缺省生成并支持初始化显式ID，基类不使用会覆盖显式ID的生成器。

元模型历史快照支持继承getter与实体字段映射，普通查询继续复用JPA。接口VO/DTO不变。相关规范、设计和ADR-0039已更新，自动检查覆盖表名前缀、schema、实体及DDL说明。

## 验证

- JDK25下完整Maven verify退出0，209项测试失败0、错误0、跳过0，日志.local/sys-complete-verify.log。
- 末次补齐菜单树锁String标识后，执行MenuManagementTest、SystemInitializationTest及AccessManagementTest的结构验证并完成verify，32项失败0、错误0、跳过0，日志.local/sys-complete-final-verify.log。该次包含最终应用打包和格式校验。
- 实际PG18覆盖CRUD、角色/菜单及数据范围授权、记录信息、独立历史快照、初始化并发、混合JPA/jOOQ提交/回滚和辅助审计异常隔离；数据库元数据验证字段说明，不仅检查注解文本。
- OpenAPI/TypeScript契约check通过，日志.local/sys-complete-contract.log；末次技术锁实体不对外暴露HTTP类型。
- check-boundaries.py与check-migrations.py通过，18个迁移版本唯一且每个表/字段有说明；git diff --check通过。

## 修正及限制

迁移文件改名后的target旧资源导致首轮Flyway版本重复，clean后消除。测试夹具中的UUID转换、菜单无字段列表插入、初始化数值ID比较和旧表名前缀已同步新映射。未关闭任何行为测试，也未绕过Hibernate validate。

开发阶段直接更新初始DDL，旧ont_开发库不提供自动兼容迁移；必须经授权另行备份重建后使用。此次只操作源码、构建产物及隔离测试容器，没有删除开发数据。没有前端视觉改动，未执行浏览器视觉回归。
