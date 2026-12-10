# ADR-0038：JPA 原生仓储契约与基础服务

状态：采纳。依据用户明确的 JPA 实现要求，替代 ADR-0036 中 save 仅新增及两层 JPA CRUD 基类的约定。

BaseRepository 继承 JpaRepository，ID 边界为 String；实体实际 UUID/复合键映射保持不变。AbstractJpaRepository 统一实现实体 CRUD，删除 AbstractJpaCrudRepository；JPA 保存遵循返回实体的新增/合并语义。显式 update 作为项目补充，要求目标已存在。

通用实现内部复用 SimpleJpaRepository，统一覆盖 save/saveAll/刷新及全部删除入口。保留现有不可变历史快照、版本和聚合关联写入规则。特殊复合键与参数化查询使用 JpaOperations 技术支持，不伪造主键，不迁入 Service。

新增 AbstractService 实现 BaseService，提供纯仓储委托；有业务不变量的服务保留具体完整用例，不为统一继承而暴露无校验 CRUD。事件只由仓储生成，辅助审计继续独立消费 Spring 原生事件。

不采用仅 @DomainEvents 的方案：其需要实体准备事件，不能自动提供历史快照或覆盖 deleteById。不采用仅实体生命周期回调的方案：它不能覆盖批量 SQL 和聚合关联历史。当前统一入口明确其覆盖范围，脏检查和显式批量 SQL 不自动通知。

代价：为了删除快照与版本，事件仓储的 InBatch 删除实际走有界逐实体语义，不保留单语句批量删除性能；SQL 密集处理仍使用专用用例。详见[通用仓储设计](../design/repository-crud.md)。
