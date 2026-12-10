# JPA与jOOQ分场景持久化复查

- 日期：2026-12-09
- 范围：系统基础数据仓储与实体、Spring装配、PG事务、代码生成移除、设计及规范。
- 依据：[ADR-0035](../adr/0035-jpa-jooq-persistence.md)、[持久化协作设计](../design/jpa-jooq-persistence.md)、[后端规范](../standards/backend.md)。

## 实现与复查

- 通过：角色、权限、成员、身份映射、首次初始化、菜单/路由/操作绑定、操作类型、数据范围/目标及普通操作审计改为JPA；保留既有Repository接口、不可变业务快照及Service职责。
- 通过：可变PersistenceModel明确映射既有public表，复合主键和JSONB映射经真实PG验证；未改表、字段或Flyway脚本，不重置业务数据库。
- 通过：复用Spring Data SimpleJpaRepository、Specification、JPQL及共享EntityManager；少量原子幂等upsert使用参数化JPA native SQL，不保留jOOQ系统写仓储。所有仓储由Spring统一注册注入，异常转换保持一致。
- 通过：同PG统一JpaTransactionManager；新增真实混合回滚与提交测试，验证flush后jOOQ能读到JPA写入、SQL更新后清理上下文不会读旧值。外部资源不承诺共同回滚。
- 通过：初始化、角色/范围版本、并发增量授权、菜单树完整性、撤权、防提权和审计失败隔离保留。初始化固定状态行丢失仍明确失败，不重新补种或授权。
- 通过：移除system代码生成插件和生成表引用，clean后直接编译JPA代码；jOOQ starter和公共设施继续供SQL密集模块使用，尚未实施的Trino/清洗功能未新增虚假实现。
- 通过：技术选型§5.7及§11、非功能与访问需求、数据库/初始化/仓储设计、SOP和编码/验证规范同步，新增可执行边界门禁。
- 通过：新类具有中文说明、作者与版本，配置归config、接口归repository、实现归repository.impl、实体归扁平model；未使用导入及多标签混写注释已整理。已有core空接口草稿只作格式/导入排序，未改变其接口内容。

## 验证证据

- 红灯：新增混合事务测试在旧实现中明确失败，原管理器是JdbcTransactionManager。
- `mvn -f backend/pom.xml clean verify`：退出码0，195项测试，0失败/错误/跳过，包含真实PG18。
- 最后仅调整注释/导入/格式后，`mvn -f backend/pom.xml -DskipTests verify`复核格式、编译及打包：退出码0；不将其作为195项行为测试的替代证据。
- `node frontend/tools/contracts.mjs --check`：退出码0，OpenAPI与TypeScript契约一致。
- 本地隔离真实服务浏览器回归：退出码0；Keycloak登录、独立Nginx、角色CRUD/权限/成员、菜单CRUD/停用父级、CSRF/版本/内置保护、刷新、退出和后端重启后初始化不重复授权通过。使用专用临时PG及容器，不清理实际开发数据库。
- `python scripts/check-boundaries.py`、`python scripts/check-migrations.py`：通过。
- 文档相对文件链接、`git diff --check`：通过。

## 取舍与边界

基础数据拥有一种默认写路径，保留JPA与jOOQ两种技术不意味着任意交替写同一实体。JPA实体不直接序列化到HTTP或通知事件，Open Session in View关闭；批量JPQL/native写入先flush再清理缓存。以后新增实体模块必须声明扫描范围并复验统一事务。

JPA与Hibernate依赖由现有Boot 4.2.0 BOM管理，未新增手工版本或独立连接池。本次未增加清洗、Trino或图库业务功能，未提交Git代码；此前未提交的Spring事件和原生方法授权改动保留。
