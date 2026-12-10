# JPA 基础仓储与服务调整计划

依据用户已明确的实现要求执行，不调整 jOOQ 和数据库业务表。

- [x] 统一 BaseRepository / BaseService 的 JPA 保存返回值与批量契约；增加 AbstractService。
- [x] 删除 AbstractJpaCrudRepository，AbstractJpaRepository 实现 BaseRepository，委托 Spring Data JPA 原生持久化实现；集中覆盖全部保存和删除入口。
- [x] 通用实体 CRUD 与复合键/特殊 SQL 技术操作分离；更新角色、菜单、操作类型及实际调用方。
- [x] 保留不可变快照、可信操作者、事务提交后消费、回滚不消费和辅助失败隔离；说明脏检查及批量 JPQL 的边界。
- [x] 以真实 PostgreSQL 测试原生保存/删除入口、Service 委托、版本与回滚，并执行全量后端、架构和契约检查。

JPA 的 save 同时支持新增和合并；显式 update 只允许已存在目标。SimpleJpaRepository 通过统一共享 EntityManager 使用，不另建连接/事务；entityClass 继续由泛型推导。Service 不发布事件。数据库已有 UUID 字段通过仓储边界适配，外部 ID 保留 String。

交付验证：206 项后端测试全部通过，构建、边界、迁移及契约检查通过；复查见 docs/reviews/2026-12-10-jpa-native-repository-service.md。
