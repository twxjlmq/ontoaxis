# JPA 查询简化与基础实体整理复查

日期：2026-12-10。结论：通过；代码未提交。

## 需求落实

- AbstractJpaRepository.find直接调用findById(id).orElse(null)，finds直接调用有界findAll。普通查询复用JPA及一级缓存，不再反射复制实体。
- 原先更新前数据库投影独立为私有readBeforeState/readBeforeStates，仅用于写入前历史和版本；save复用已读取的旧状态，减少重复查询。
- ont-basic-service的model包已移除；数据库映射统一为entity包中的14个Sys*实体，@Entity全部采用默认类名，@Table/@Column继续对应原有表与字段。
- 原不可变业务数据为RoleDTO、MenuDTO、OperationTypeDTO、IdentityDTO和RoleDataScopeSnapshotDTO；保持传输/事件快照职责，不混为数据库实体。
- 已同步所有Java调用方、JPQL/HQL名称、实体扫描、VO的fromDTO转换、测试及相关规范/设计，HTTP路由、表结构、权限编码不变。

## 复查重点与证据

- 新回归在修改前失败：普通find未复用托管实例，已有默认实体名与旧JPQL不一致；修改后实际PG18测试通过。
- `mvn -q -f backend/pom.xml verify`退出0；Surefire共208项，失败0、错误0、跳过0。日志`.local/jpa-entity-verify.log`。
- 测试覆盖默认实体名与真实JPQL、find/finds一级缓存实例、已修改托管实体的数据库旧快照、版本、CRUD事件、菜单聚合、角色授权、首次初始化、回滚与辅助审计故障隔离。
- `node frontend/tools/contracts.mjs --check`退出0，OpenAPI与TypeScript一致；日志`.local/jpa-entity-contract.log`。
- `python scripts/check-boundaries.py`通过，增加无model包、实体/DTO职责和默认实体名约束；命名例外须说明理由。
- `python scripts/check-migrations.py`18个脚本通过；Spring Java Format及git diff --check通过。

本次没有修改数据库DDL或清理开发数据库；测试使用专用Testcontainers。未做前端视觉回归，接口契约已验证。未执行git提交。移动清单和原文件备份在忽略目录`.local/jpa-entity-query-backup`。
