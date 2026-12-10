# 通用实体、仓储CRUD与变更通知复查

- 日期：2026-12-09
- 范围：core实体和仓储接口、JPA公共实体/CRUD、系统仓储及服务、事件与审计、回归及规范。
- 依据：[ADR-0036](../adr/0036-repository-crud-change-events.md)、[通用仓储设计](../design/repository-crud.md)、[后端规范](../standards/backend.md)。

## 实现与检查

- 通过：完善Entity/BaseEntity、创建/更新信息、BaseRepository及CrudRepository；core保持纯Java，创建时间读取统一getCreateTime。提供纯Java可选记录对象和JPA可选记录映射。
- 通过：单UUID实体复用String边界主键映射，现有数据库仍使用UUID；菜单保留字符串，复合关联键保留真实Key。实体及快照职责分离，不新增既有业务表字段或修改Flyway脚本。
- 通过：实际角色、菜单、操作类型仓储实现core通用CRUD，不是仅添加无人使用的父类；新增、更新、批量及删除重载从仓储统一触发Spring事件。
- 通过：权限变更、成员分配/撤销、首次管理员关联及数据范围配置在所属仓储写入后复用通知入口。移除AbstractCrudService及RoleChangeService，Service不注入发布器、不发送通知。
- 通过：通用CRUD作为完整持久化用例加入REQUIRED事务；批量失败整体回滚、缺失删除不通知。批量主记录统一预读/刷新，菜单关联批量装配；不增加事务存在性检查、手工同步或全局锁。
- 通过：更新前数据库投影不读取已修改托管实例作为旧值；事件只携带模块显式不可变快照。主键、真实版本及权限前后集合在仓储冻结，消费者不重查后续状态。
- 通过：创建/更新信息从明确可信来源填入，更新保留数据库原创建信息；无来源内部CRUD仍发布日志事件但不伪造actor或数据库审计。可选记录实体不强制加到现有系统表。
- 通过：显式相同值或关联更新按原有约定推进Version；更新/实体删除拒绝陈旧版本，JPA乐观并发错误安全返回409。
- 通过：Auditable、消费者白名单、独立REQUIRES_NEW审计及原生提交后监听保留；审计失败不回滚业务，审计表不递归审计。生产接口与用户权限规则未放入通用仓储。
- 通过：命名、config/repository/model归属、作者/版本、方法注释、导入及格式检查；不添加inheritDoc占位注释。当前技术规范及设计已同步。

## 验证证据

- 红灯：实际角色仓储在旧实现中不是core.CrudRepository，新增集成断言明确失败。
- `mvn -f backend/pom.xml clean verify`：退出码0，203项测试，0失败/错误/跳过。包含实际PG18、直接仓储CRUD与批量、读取上限、陈旧对象、托管对象旧快照、创建信息保护、初始化、角色授权/菜单与审计故障隔离。
- 最后清理Service裸块和不再使用的装配参数后，`mvn -f backend/pom.xml -DskipTests verify`：退出码0，复核格式、编译和最新打包；不替代上述行为测试证据。
- `node frontend/tools/contracts.mjs --check`：退出码0，OpenAPI与TypeScript契约一致。
- 隔离真实服务浏览器回归：退出码0；实际Keycloak登录、独立Nginx、角色CRUD/权限/成员、菜单CRUD/停用父级、CSRF/版本/内置角色保护、刷新、退出及后端重启后重复初始化保护通过，临时容器已清理，未重置开发数据库。
- `python scripts/check-boundaries.py`、`python scripts/check-migrations.py`：通过。
- 未使用导入、文档文件链接及`git diff --check`：通过。

## 边界

通用JPA实现面向有界的单主键标量实体，关联通过所属仓储钩子装配；复合关系仍由具体仓储处理，不建设任意对象图框架或动态SQL持久化替代。直接仓储调用为内部入口，不替代Controller访问控制和业务Service校验。

事件仍是进程内的辅助通知，不提供可靠送达、重试或跨进程广播。本次不提交代码，不重置开发数据库；此前未提交的事件、原生授权及JPA选型改动保留。
