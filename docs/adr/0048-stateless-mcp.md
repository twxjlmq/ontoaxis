# 0048 通过无状态 HTTP 发布受限 MCP 工具

## 背景

[技术选型 §5.5](../OntoAxis_技术选型.md) 要求 MCP 与现有服务共用业务授权。普通页面依赖浏览器会话，外部访问采用 Bearer。自动把全部管理操作生成工具会扩大可访问范围，stdio 缺少已配置的凭据入口，均不在本次开放。

## 决定

应用装配 [Spring AI WebMVC MCP Server](https://docs.spring.io/spring-ai/reference/mcp/server/index.html) 2.1.0，配套 Java MCP SDK 2.2.0。两者为 Apache 2.0 许可，采用本地 Maven 仓库中与 Boot 4.2.0 对应的稳定版本。starter 约 2 KiB、协议核心约 1.14 MiB，另有 Spring AI 自动装配和传输依赖，不新增常驻服务。使用同步无状态传输，在当前已鉴权 HTTP 请求线程内执行，不将令牌和权限放进全局缓存。按 [MCP 传输规范](https://modelcontextprotocol.io/specification/2025-11-25/basic/transports) 限制入口。

默认关闭。显式启用后仅供预配置的非浏览器客户端。工具定义独立列举，列目录和调用都检查有效范围。承载对象检索、关联查询、只读标量函数、知识引用和动作预检。动作实际写入须交由已有确认与审批入口。无法确认身份或权限时拒绝执行。

## 应用授权及本人确认补充

按[对象数据权限设计](../design/object-data-security.md)叠加应用资源和工具授权。沿用 [ADR-0040](0040-access-credentials.md) 的凭据边界，`ont-access` 在原凭据中维护机器工具和资源，追加 `ont_mcp_call` 记录该凭据的调用结果摘要。角色和通用权限仍归基础模块。应用开关和工具目录均不赋予资源所有权。

个人令牌新增独立的动作申请权限。MCP 只能投递待确认请求，确认接口在本人登录会话中执行。具体操作与范围见[工具目录](../design/openapi-agent-integration.md#mcp-工具)。

## 验证与回退

验证未启用、无令牌、会话 Cookie、非法来源、缺少范围、工具清单和调用。仅启用前述工具，无通用路径代理。保留现有个人与机器凭据撤销、轮换和使用记录。关闭服务开关并重启可以撤下协议入口。初期没有开放浏览器客户端注册、授权发现、跨请求订阅或转发身份的 stdio 桥。
