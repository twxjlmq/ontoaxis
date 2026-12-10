# 模块重构与合理性复查

结论：修复后通过。采用ont-core基础框架、ont-web公共HTTP支持、ont-basic聚合及service/web子模块，适合当前单服务部署；不继续为尚未实现的业务模块机械拆分子模块。

## 架构判断

- 基础业务与HTTP分离存在实际价值：Repository、Service、DTO、数据库脚本归basic-service，Controller、VO归basic-web。服务不引用VO、Servlet、MVC或ont-web。
- core允许Spring/JPA/jOOQ，但不依赖Web或具体业务；中立权限契约归core，执行归access，基础数据归basic-service。无循环依赖。
- HTTP权限注解扫描留在web，目录通过Supplier接收定义，移除core对HTTP扫描器的引用。
- 其他业务模块依赖basic-service，不通过basic-web复用业务；app负责装配。ont-basic只做Maven聚合，不生成运行时jar。
- 代价是core框架依赖较多，service/web增加构建节点；已有应用原本已使用这些依赖，不因此引入额外服务或连接池。以后按实际变化维护边界，不通过继续细分空模块解决问题。

## 修正事项

- 角色实体保持TRole名称，将JPA实体名和表名与现有SystemRole查询、ont_role脚本对齐；实体扫描同时覆盖entity和model包。
- 实体公开ID保持String，内部按实际PG UUID映射，修正String字段与数据库UUID列不一致。
- Maven、源码引用、模块规范、迁移检查和边界检查同步支持嵌套模块；提交格式化入口支持子模块路径。
- 数据库脚本内容、权限编码、HTTP路径及初始化配置前缀保持原有业务语义；未操作开发数据库。

## 验证证据

- Maven verify：203项测试，失败0、错误0、跳过0。包含真实PG18上的初始化、角色、菜单、授权、版本、通用仓储及审计故障隔离。
- 最终依赖调整后skipTests verify通过，用于确认完整应用仍可打包；不代替前述行为测试。
- OpenAPI/TypeScript契约检查通过，无契约差异。
- check-boundaries.py、check-migrations.py通过；Flyway仍为18个版本。
- git diff --check通过。
- 未执行浏览器视觉回归：本次没有修改页面或交互；HTTP绑定及授权由现有接口测试与契约测试覆盖。

参见[ADR-0037](../adr/0037-core-web-basic-modules.md)。代码未提交。
