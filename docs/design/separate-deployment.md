# 前后端独立部署

[ADR-0012](../adr/0012-separate-frontend-backend-deployment.md) · [登录设计](login-implementation.md)

## 运行结构

```text
浏览器 → 前端 Nginx（静态 dist、SPA 页面）
               └→ /api、/oauth2、/login/oauth2、/logout、/mcp → 后端 Spring Boot
                                                                   └→ PostgreSQL / Keycloak 等
```

前端、后端分别构建、发布、重启和回滚；浏览器仍通过一个公开 origin 访问。
后端保持模块化单体。ont-workshop 负责业务页面配置，不再承担静态资源托管。
API/认证请求不走 SPA 回退；index.html 不缓存，带哈希 assets 长期缓存，缺失资源返回 404。
Nginx 访问日志记录请求路径和状态，不记录查询参数；error 日志保留 crit 及以上级别，普通代理失败通过脱敏访问日志状态和后端日志定位，避免错误日志附带认证回调参数。

## 独立构建

从仓库根目录执行，使用 JDK25、Node24 和固定版本 pnpm：

```powershell
pnpm --dir frontend install --frozen-lockfile
pnpm --dir frontend build
mvn -f backend/pom.xml clean verify
python scripts/check-deployment-artifacts.py
```

产物分别为 frontend/apps/ontoaxis-web/dist 和 backend/app/target/ontoaxis-app.jar。
Maven 不运行 pnpm，不包含前端文件；前端构建不写入 backend。
不要继续使用已移除的 -Pweb。首次切换执行 clean 清除旧内嵌产物。

```powershell
docker build -t ontoaxis/frontend:0.1.0-SNAPSHOT frontend
docker build -t ontoaxis/backend:0.1.0-SNAPSHOT backend
```

Dockerfile 只封装已构建的独立产物，避免镜像构建重新编译另一端。
基础镜像锁定版本/摘要；如本地需要公共代理，可通过 NGINX_BASE/JAVA_BASE build arg 指定同摘要的镜像地址，不修改为 latest。
自建镜像本地使用版本标签，发布到仓库后生产部署应进一步锁定不可变摘要。

## Compose 部署

基础设施仍使用 docker-compose/compose.yaml。应用层使用 compose.app.yaml 合并配置，不影响原有仅基础设施启动入口。
从 docker-compose 目录执行：

```powershell
# 按 .env.example 补齐本地 .env 的应用配置，不覆盖已有密码。
docker compose -f compose.yaml -f compose.app.yaml --profile application config --quiet
docker compose -f compose.yaml -f compose.app.yaml --profile application up -d --build
```

应用容器通过同一个 Compose 网络的 backend、postgresql 等服务名通信，后端不发布宿主机端口；前端示例仅发布到 127.0.0.1:8088。
前端资源限制 128 MiB，后端 1 GiB；后端 TCP 存活检查只证明端口打开，不代表数据库或业务完整就绪。
后端失联时 API 返回 502/504，不返回假页面或静态成功；前端仍可展示页面和连接失败提示。
前端 Nginx 使用 Docker DNS 定期解析后端服务名，以支持后端容器独立替换。

生产需要在受控入口启用 HTTPS，再转发到上述本机端口；示例 HTTP Nginx 不包含证书或 TLS 自动化。
若使用已有 TLS 入口，必须由可信入口统一处理转发头，外部访问应使用配置的 HTTPS 公共 URL。
Cookie Secure 默认 true；只有本机 HTTP 验证可显式设置 false。

## 身份平台与公开地址

| 配置 | 示例 / 约束 |
|---|---|
| ONTOAXIS_PUBLIC_URL | https://app.example.com，无末尾 / |
| ONTOAXIS_OIDC_ISSUER | https://id.example.com/realms/ontoaxis，浏览器和后端容器都能解析并访问同一地址 |
| ONTOAXIS_OIDC_CLIENT_SECRET | 仅后端持有真实 client secret，不进入前端镜像 |
| ONTOAXIS_INITIAL_ADMIN_USERNAME | 首次管理员用户名，与可信 preferred_username 精确匹配，不需要用户 UUID |
| ONTOAXIS_INITIALIZATION_ENABLED | Compose 示例默认 true，首次初始化需要业务 PG |
| ONTOAXIS_ALLOWED_SUBJECTS | 可选普通用户准入名单；首次管理员不依赖该名单 |
| Keycloak Valid redirect URIs | https://app.example.com/login/oauth2/code/keycloak，精确登记 |
| Keycloak Valid post logout redirect URIs | https://app.example.com/，精确登记 |

ONTOAXIS_PUBLIC_URL 被传给后端 ONTOAXIS_BASE_URL，用于生成公开回调；Nginx 转发该回调到后端处理。
不要在容器内将 localhost:18080 当作宿主机 Keycloak；也不要让浏览器使用只在容器内可解析的 keycloak:8080。
本机基础设施示例与生产公共域名不是自动可互换的，需按部署环境完成 DNS/TLS/Keycloak 登记。
仅修改成功跳转地址不等于修改 OIDC 回调，不能省略 client 的精确登记。
生产不设置 Vite 成功地址：默认 / 返回前端 Nginx。

## 独立更新与回滚

仅改前端时，重新 pnpm build，构建并发布新前端镜像，执行：

```powershell
docker compose -f compose.yaml -f compose.app.yaml --profile application up -d --no-deps --build frontend
```

后端更新只构建 backend，使用对应的 --no-deps --build backend；前端不重新打包。
发布时保留上一版镜像摘要。前后端接口跨版本兼容按契约要求验证，不能假设独立部署意味着任意版本可混用。

## 本地开发

IDE 启动后端，使用正常数据库模式及现有本地秘密配置，无需指定 Spring profile；另运行 pnpm --dir frontend dev。
浏览器使用 Vite 终端实际地址，当前 5175；本地 success-url 配置为该地址，修改前端立即热更新。
登录失败返回配置的前端并显示通用错误；既有 8082/ 退出回调由后端固定跳转回配置的开发首页。
直接访问未配置开发返回地址的后端 / 为 404，后端根地址不再提供前端页面。

官方依据：[Nginx 镜像模板](https://hub.docker.com/_/nginx)、[Compose 网络](https://docs.docker.com/compose/how-tos/networking/)。
