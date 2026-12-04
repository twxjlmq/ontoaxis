# ADR-0011：前后端源码分区

- 日期：2026-12-04
- 状态：已采纳，用户确认按建议调整。

后端父 pom、13 个 ont-* 模块及 app 位于 backend/；前端 workspace 位于 frontend/。
根目录保留 README、AGENTS、部署目录、docs 和项目级 scripts，不增加根 Maven 聚合工程。

backend/ont-workshop 在 web profile 中调用 frontend 的构建，Vite 输出到其 target/generated-resources/static，
随 app 生成单个可执行 jar。保留 web profile 名称作为构建选项，不代表旧的 web 目录。
前后端包名、模块依赖、生成物策略与安全边界不变，不拆独立部署服务。

根目录构建入口为 mvn -f backend/pom.xml clean package -Pweb；前端命令在 frontend/ 执行。
迁移后的锁文件、依赖检查、完整打包与内嵌静态资源须复验；旧复查记录中的路径描述为当时布局。

部署更新：本文历史上的前端内嵌单 JAR 决定已由 [ADR-0012](0012-separate-frontend-backend-deployment.md) 替代；其他模块与目录职责继续有效。
