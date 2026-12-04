# 工程骨架交付复查

- 日期：2026-12-04
- 范围：README、Maven 模块、前端 workspace、基础依赖、默认拒绝安全链、单 jar 构建。
- 未实现：业务接口、登录、存储配置扩展、迁移、生成契约和业务页面。

本文记录最初骨架布局；前后端目录随后按 [ADR-0011](../adr/0011-source-layout.md) 调整，迁移复验见[目录调整复查](2026-12-04-source-layout-review.md)。

## 已验证

- 使用本机 JDK25 执行 Maven clean verify，全部模块成功；无业务测试用例，不将无测试的构建称为业务验收。
- pnpm install 生成锁文件；pnpm build 的 vue-tsc 和 Vite 生产构建通过。
- Maven clean package -Pweb 成功，检查 app/target/ontoaxis-app.jar 的启动入口与内嵌 Workshop jar 中的 static/index.html。
- 修复首次类型检查发现的 Vite 类型声明作用目录；复验通过。
- 模块依赖检查入口为 scripts/check-boundaries.py；该检查仅约束声明，源码级门禁待接入。

## 依赖口径

Spring Boot parent 固定 4.2.0，JDK release=25；jOOQ、Flyway、PG/Neo4j Driver 和安全依赖随 Boot BOM。
前端直接依赖精确锁定，pnpm11.9.0、Node24；TypeScript5.9.3 与 vue-tsc3.3.14 的实际类型检查通过。
版本信息核对 [Boot 官方资料](https://docs.spring.io/spring-boot/)及 npm registry；构建成功不等于完整 M0 兼容性已验证。

## 未验证与后续

未启动应用连接数据库、Keycloak 或 Neo4j；真实登录、迁移/生成、授权/事务/恢复、UI 浏览器和性能验收均未执行。
安全链明确拒绝全部 HTTP 请求，不能把占位页或已启动的依赖服务理解为认证已经集成。
Spring AI、Trino JDBC、springdoc、代码生成和源码边界工具仍按具体任务接入；不引入未经验证的候选引擎。
