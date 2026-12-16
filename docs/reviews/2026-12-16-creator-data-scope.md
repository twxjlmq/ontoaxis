# 按创建人过滤数据的交付复查

依据 [ADR-0041](../adr/0041-creator-data-scope.md)、[角色数据范围](../design/role-data-scope.md) 和[验证与交付](../standards/verification.md)检查。

## 入口与数据范围

| 入口 | 归属依据 | 复查场景 |
|---|---|---|
| system:operation-log:read | 操作人身份源和主体 | 搜索、分页、总数、伪造查询参数、调部门后旧记录不可见 |
| system:login-log:read | 登录主体 | 本部门、排除下级和匿名记录 |
| system:security-log:read | 操作人身份源和主体 | 仅全量审计范围可见匿名登录失败 |
| system:machine-application:read 的应用列表 | 负责人的身份源和主体 | 本人范围不可查看他人应用，自定义用户命中后可见，个人令牌不进入列表 |

角色配置与目录候选继续使用管理权限，个人令牌及消息仅限本人。新增业务资源仍须在所属模块接入，不因标有功能权限注解自动获得过滤。只有创建人 ID 的单身份域资源用可信配置绑定数据来源，多身份域资源必须按行校验身份源。

## 证据

- JDK 25 下执行 mvn -o -f backend/pom.xml verify。235 项通过。包含隔离 PostgreSQL、Spring MVC 代理入口、注解参数与版本校验、权限撤销、请求复用、事务回滚、审计隔离、OpenAPI 快照。
- AccessManagementTest 使用临时表验证 jOOQ 五种范围、分页、统计、更新、删除和跨来源拒绝。用实际 JPA 实体映射验证仅按创建人 ID 过滤，不改变该配置表的业务授权。单条测试验证伪造归属、直接换 ID、撤权和版本冲突。
- AuthorizationRuntimeContextTest 验证多角色、多部门重叠、无部门、不同操作隔离、禁用的自定义用户、身份源不一致、超限和请求切换。
- 目录协议测试验证直属与下级、跨页完整读取、未知状态、超限、上游中途失败和总预算。目录读取在进入业务查询事务前完成。未增加授权锁、跨模块读表、持久化部门副本或跨请求缓存。
- 最后一次目录调整后执行 mvn -o -f backend/pom.xml -pl app -am -Dtest=KeycloakCredentialIT,KeycloakIdentityPlatformDirectoryTest -Dsurefire.failIfNoSpecifiedTests=false test。18 项通过，其中 16 项与常规验证重叠。隔离 Keycloak 26.8.2 及 PostgreSQL 实测发现，目录成员摘要、完整成员信息及按 ID 查询均可能缺失服务账号关联。修复后验证直属与下级、停用用户和默认服务账号不混入，同前缀普通账号可按 ID 查询。前缀处理边界见[身份目录](../design/identity-platform-directory.md)。
- python scripts/check-boundaries.py 和 git diff --check 通过。

## 边界

未连接部署环境或读取真实组织数据。未测生产规模性能。未新增批量写、字段授权、图查询和导出入口，本次结果不代表相关业务模块已完成验收。
