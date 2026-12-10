# 身份平台只读目录复查

范围：独立目录契约、Keycloak出站适配器、管理Service及Controller、配置模板和本地HTTP契约测试。

依据：docs/design/sysRole-data-scope.md、后端规范、权限设计、安全性能规范、验证与交付；Keycloak官方Admin REST参考。

- 修复后通过：真实client_credentials测试发现令牌RestClient缺专用OAuth2响应转换器，已安装专用转换器和错误处理器；不复用网页登录凭据。
- 通过：无配置调用503；输入分页与ID约束；真实HTTP用户分页、停用字段、部门根/子节点、根外404、直接群组不含祖先；远端503与响应体脱敏；超限拒绝、循环拒绝、继承总预算。
- 通过：管理入口Service权限注解，出站接口无管理权限；HTTP禁止重定向、连接3秒/读取5秒、操作10秒预算；根验证逐级查询真实parentId，远端503原样转受控503，不吞异常或空集合兜底。
- 不适用：数据库及迁移，本功能不写本地目录表；真实Keycloak管理权限和secret不在本任务改动。
- 通过：经用户授权在真实Keycloak26.8.2创建ontoaxis-directory及Departments根，配置三个只读角色和kc-admin-api默认scope、显式角色scope并关闭fullScopeAllowed；真实用户分页、计数、群组详情及直接子群组GET均通过，secret只写本地忽略配置。未对实际用户分配部门。

命令：JDK25，mvn -f backend/pom.xml -pl app -am test -Dtest=KeycloakIdentityPlatformDirectoryTest -Dsurefire.failIfNoSpecifiedTests=false -Dspring-javaformat.skip=true。全项目格式verify由主任务统一执行，专用文件单独格式化。
