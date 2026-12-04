# 本枢 · OntoAxis

连接数据、知识与行动。以本体对象、关联和动作为核心，将数据接入、清洗、数据集、函数、自动化、知识与 AI 组合为可执行业务系统。

当前交付是工程骨架：模块、依赖、启动入口、前端占位页与构建链路。已实现首个 Keycloak 登录/当前用户/退出闭环及会话生成契约；其他业务功能和数据库迁移仍未实现。
前端 Vue 与后端 Spring Boot 独立构建、独立部署；Nginx 提供静态页面并代理后端接口，浏览器保持同源访问。

## 环境

- JDK 25、Maven 3.9+；backend/pom.xml 固定 Spring Boot 4.2.0，受管依赖随 BOM。
- Node.js 24、pnpm 11.9.0；前端直接依赖精确锁定，安装使用 pnpm-lock.yaml。
- PostgreSQL 18、Keycloak、Trino、Neo4j 的本地部署见 [部署说明](docker-compose/README.md)。数据库扩展与应用集成仍需分别验证。
- 本机 Maven 缓存可用 D:/maven/repository，构建无需将这个个人路径写入项目。

## 源码目录

```text
ontoaxis/
├── backend/             Maven 父工程、ont-* 模块与 app
├── frontend/            pnpm workspace、apps 与 packages
├── docker-compose/      基础服务部署
├── docs/                需求、设计、规范与决策
├── scripts/             项目级检查
└── README.md
```

前后端源码、构建和部署独立；后端保持模块化单体。部署决定见 [ADR-0012](docs/adr/0012-separate-frontend-backend-deployment.md)。

## 后端模块

| 模块 | 职责 |
|---|---|
| ont-core | 纯 Java 领域基元 |
| ont-platform | 技术设施、安全、存储与任务扩展点 |
| ont-access | 身份引用、业务角色、权限与凭据 |
| ont-system | 菜单、字典、参数、偏好与通知 |
| ont-dataconnection | 数据连接、采集与受控执行 |
| ont-pipeline | 清洗规则、转换与质量 |
| ont-dataset | 数据契约、构建与快照发布 |
| ont-object | 对象/关联/动作、查询与图投影 |
| ont-logic | 业务函数 |
| ont-automation | 自动化、审批请求与待办 |
| ont-wiki | 独立知识生命周期与检索 |
| ont-workshop | 业务应用与页面配置 |
| ont-aip | 模型编排与工具适配 |

后端项目版本统一由 backend/pom.xml 的 revision 属性定义，默认 0.1.0-SNAPSHOT；子模块父版本及内部依赖均引用 ${revision}。
可从根目录运行 `mvn -f backend/pom.xml "-Drevision=0.2.0-SNAPSHOT" package` 临时覆盖，第三方依赖及插件版本仍按原有 BOM/精确锁定规则管理。

app 是唯一启动装配模块，后端共 14 个模块，不含父聚合工程。模块依赖显式写在各 pom 中；core 无第三方依赖。
业务模块禁止跨模块查表/引用实现，platform 不依赖业务模块，Wiki 不依赖 AIP。

## 开发与构建

以下命令除明确 cd 外均从仓库根目录执行。确认 JAVA_HOME 指向 JDK25，并检查 mvn -v 输出。

```powershell
mvn -f backend/pom.xml clean verify
cd frontend
pnpm install --frozen-lockfile
pnpm dev
```

前端有 4 个平台包和 11 个业务包，业务包之间无依赖；app 组合模块注册入口。
前端构建：`pnpm --dir frontend build`，产物为 `frontend/apps/ontoaxis-web/dist`，由独立 Nginx 托管。

后端独立打包（仓库根目录执行，不需要前端依赖）：

```powershell
mvn -f backend/pom.xml clean verify
```

后端产物为 backend/app/target/ontoaxis-app.jar，不包含前端资源；Maven 不调用 pnpm。独立 Dockerfile、Compose 与发布步骤见[独立部署说明](docs/design/separate-deployment.md)。

## 本地测试登录（无需数据库）

参考文件：[backend/config/application-login.properties.example](backend/config/application-login.properties.example)。
从仓库根目录执行，不覆盖已有本机配置：

```powershell
New-Item -ItemType Directory -Force .local | Out-Null
if (-not (Test-Path .local/application-login.properties)) {
    Copy-Item backend/config/application-login.properties.example .local/application-login.properties
}
```

编辑 `.local/application-login.properties`：将 client-secret 替换为 Keycloak client 的秘密，将 allowed-subjects[0] 替换为用户 ID（不是用户名）。
示例的 Keycloak 地址为 localhost:18080/realms/ontoaxis；应用端口8082；Keycloak须登记对应登录/退出回调。
真实配置被忽略，模板不含真实账户密码或secret；用户密码只在 Keycloak 登录页面输入。

完成后端构建后，从仓库根启动；前端另用 Vite 运行：

```powershell
java -jar backend/app/target/ontoaxis-app.jar --spring.profiles.active=login-local
```

另外执行 `pnpm --dir frontend dev`，访问 Vite 终端显示的地址（当前 http://localhost:5175）。IDE 后端设置仓库根目录为 Working directory、login-local 为 Active profiles。后端 8082 不再提供前端静态页面。
配置项来源、Keycloak client 设置及排错见[登录实现说明](docs/design/login-implementation.md)。
本模式只验证登录，不访问数据库；完整数据功能另按部署说明设置 ONTOAXIS_DB_URL/USER/PASSWORD，不要将本地HTTP配置用于生产。
当前后端仅开放登录、CSRF和当前用户；业务管理及外部 JWT/PAT 接口仍默认关闭。

## 前后端分开开发

运行 `pnpm --dir frontend dev`，浏览器使用 Vite 终端显示的地址。
在 `.local/application-login.properties` 设置 `ontoaxis.security.login.success-url=http://localhost:5175/`（按实际端口修改），重启后端后，登录成功会返回 Vite 页面，前端修改实时生效。
不配置该项时返回同源 `/`，适用于生产 Nginx 统一入口；开发时应配置 Vite 返回地址。完整步骤见[登录实现说明](docs/design/login-implementation.md)。

## 代码格式化

```powershell
pnpm --dir frontend format
pnpm --dir frontend format:check
```

初始化 Git 后执行 `pnpm --dir frontend hooks:install`，提交前自动格式化暂存的 Java/前端文件并执行前端类型检查。
安装依赖时也会自动安装钩子；当前未初始化 Git 时会提示跳过。规则、单端命令及 CI 入口见[格式化说明](docs/standards/formatting.md)。

## 骨架检查

```powershell
python scripts/check-boundaries.py
```

检查 Maven 声明依赖方向、core/platform 边界与前端业务包声明依赖；不能替代源码 import/DAO 引用检查。
构建验证记录见 [工程骨架复查](docs/reviews/2026-12-04-project-scaffold-review.md)。

## 已配置与后续验证

基础依赖包括 WebMVC、Validation、Actuator、jOOQ、Flyway、PG Driver、Neo4j Driver、OAuth2 Client/Resource Server。
当前没有两个 DSLContext、图连接配置、迁移脚本或 jOOQ 生成表；这些随具体存储设计接入，不伪造业务模型。
会话契约已接入 OpenAPI 类型生成，登录安全链及 Playwright 用例已接入；测试入口见登录实现说明。
Trino JDBC、Spring AI、springdoc、ArchUnit 和静态检查工具在对应 M0 验证/依赖审查后接入。
jCasbin、Flowable 仍是候选，不提前引入。完成构建不等于数据连接、真实登录或 M0 全部验收通过。

## 文档入口

日常任务按[开发 SOP](docs/OntoAxis_开发SOP.md)执行；任务、复查及交付可使用[模板](docs/sop/templates.md)。

- [需求索引](docs/OntoAxis_需求文档.md)
- [技术选型](docs/OntoAxis_技术选型.md)
- [详细设计](docs/design/README.md)
- [编码规范](docs/standards/README.md)
- [交付验收](docs/requirements/delivery.md)

详细边界和待确认事项以项目文档为准；新功能按需读取对应模块需求，不默认加载全部设计。
