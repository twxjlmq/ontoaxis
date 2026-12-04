# ADR-0012：前后端独立构建与部署

- 日期：2026-12-04
- 状态：已采纳；用户明确要求前后端分开部署。
- 替代：ADR-0011 中的前端静态资源内嵌与 web profile 构建决定；ADR-0007 中应用部署单元的描述。模块职责及后端单体结构不变。

## 背景

前端修改与发布不应要求重新构建后端，生产部署需要独立替换前端资源。
此前一个 JAR 内嵌前端与该目标冲突。

## 决定

前端独立执行 pnpm build，输出 frontend/apps/ontoaxis-web/dist，由独立 Nginx 进程/容器提供。
后端独立执行 Maven verify，输出 backend/app/target/ontoaxis-app.jar，仅包含后端代码和依赖。
移除 Maven web profile 与 ont-workshop 的静态资源打包绑定，不再提供旧的内嵌构建入口。

浏览器统一通过前端公开域名访问；Nginx 将 API、OAuth2 授权/回调、退出及 MCP 路径转发给后端。
后端仍为模块化单体，前端 Nginx 同时承担静态托管和反向代理，不新增单独的网关进程。
同源会话 Cookie 与 CSRF 继续有效，不增加跨域 Cookie 或任意 CORS。

生产 Keycloak client 的精确回调与退出地址使用前端公开 URL；后端通过标准 OAuth2 Client 处理转发后的回调。
生产成功地址采用默认 /。开发阶段保留 Vite 代理和显式本机返回地址，后端根路径只为开发退出回调提供固定跳转，不提供 UI。

## 代价与验证

新增 Nginx 运行单元，需独立版本、健康检查、资源限制、缓存策略、TLS 入口和回退。
后端更新后 Nginx 应动态重新解析服务名；前端更新只替换前端镜像，后端构建不得触发 pnpm。
验收检查独立产物、JAR 无前端资源、代理 API 不回落 SPA、深链回退、登录/退出及默认 / 跳转。
具体部署命令和环境边界见[独立部署说明](../design/separate-deployment.md)。
