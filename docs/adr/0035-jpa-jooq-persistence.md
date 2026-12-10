# ADR-0035：JPA与jOOQ按场景协作

当前通知位置已由[ADR-0036](0036-repository-crud-change-events.md)调整为通用仓储；原生Spring事件与辅助审计故障隔离约束保留。


- 日期：2026-12-09
- 状态：已接受，按用户确认实施。
- 更新：技术选型§5.7“所有业务统一jOOQ”的限制，以及以往系统仓储统一生成表的实现说明。

## 决定

系统基础管理使用Spring Data JPA与Hibernate；SQL密集的数据清洗、动态数据查询及批量处理保留jOOQ。图存储继续官方Driver。jOOQ官方将两者描述为可互补，统一技术并非本项目必须条件。

固定系统表由JPA拥有常规持久化，不保留可切换的jOOQ双写实现。Flyway唯一管理结构，Hibernate只validate，关闭Open Session in View。PG复用一个DataSource和JpaTransactionManager，jOOQ使用事务感知连接并以真实回滚测试证明原子性。

实体独立为模块model下的PersistenceModel，可变状态不进入HTTP或变更事件；原有不可变Model快照及Repository业务契约保留。基础CRUD复用Spring Data能力，关联过滤和版本条件用JPQL；确需原子upsert的少数并发幂等语句保留JPA native SQL。

## 取舍

继续全部jOOQ可少维护一种技术，但系统CRUD需重复SQL和映射；全部改JPA则不适合动态SQL编译及大批数据加工。采用明确边界的组合，代价是额外实体映射、flush/缓存规则及混合事务验证。禁止任意交替写同一实体，不以JPA替换现有授权和业务并发规则。

## 验证

保留真实PG18的初始化、角色、菜单、范围、版本及辅助审计回归，新增JPA/jOOQ混合提交与回滚；clean编译不再依赖system生成表。API契约与真实登录/管理闭环不变。

[详细设计](../design/jpa-jooq-persistence.md) · [jOOQ官方章节](https://www.jooq.org/doc/3.21/manual/getting-started/jooq-and-jpa/) · [Spring事务说明](https://docs.spring.io/spring-framework/docs/current/javadoc-api/org/springframework/orm/jpa/JpaTransactionManager.html)
