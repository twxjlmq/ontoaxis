# 0049 共享模型服务与 MCP 工具注册

## 背景和决定

Pipeline、Wiki 和 AIP 都需要模型。第三方智能体可以只查询本体，并不需要在本系统内调用模型。保持单进程部署。模型服务与 MCP 协议各自独立，面向智能体的具体工具统一归属 AIP。延续 [ADR-0048](0048-stateless-mcp.md) 的无状态 HTTP 入口。

| 模块 | 主要职责 | 使用者 |
| --- | --- | --- |
| `ont-llm` | 模型注册、供应商配置、密钥保护、端点校验、请求预算、文本、流式对话、向量和用量回执 | Pipeline、Wiki、AIP |
| `ont-mcp` | 协议入口、工具目录、输入声明、凭据与资源检查、结果限制、调用审计 | 工具提供者和 app 安全链 |
| `ont-aip` | 对象、关联、Logic 函数、知识库和动作工具，本体资源范围与本人确认 | app 装配 |
| `ont-access` | 外部令牌验证、签发与撤销、角色和委派范围、凭据使用与调用记录持久化 | app、通用 MCP 和本人确认适配器 |

AIP 已依赖对象、Logic 和 Wiki 的公开服务。将工具放在 AIP 可以复用这些依赖，业务模块无需引入 MCP 协议。AIP 依赖通用 MCP，MCP 依赖访问管理，访问管理通过 `McpToolPermissions` 查询工具授权目录。新增工具不改公共协议配置。模型模块和通用 MCP 模块均不依赖 AIP、对象、Wiki 或对方。

## 调用模型

使用方依赖 `ont-llm` 并注入对应服务。以下是文本处理的调用方式，`row` 只包含当前用户授权发送的字段。

```java
var generate = textModelGateway.open(providerId, version, model, prompt);
String answer = generate.apply(row);
```

一次任务复用返回的函数，共享本次预算。如需追踪实际 Token，用 `ModelUsage.withUsage(trace::usage, () -> generate.apply(row))` 订阅回执。模型没有返回用量时不估算。对话通过 `ChatModelGateway` 传入 `ChatModelDTO` 及增量接收器。助手负责挑选工具和确认执行，模型只返回调用意图。Wiki 通过 `EmbeddingGateway.embed` 接收向量，自己校验和写入索引。

保留 `ontoaxis.aip.presets` 和现有模型管理接口。模型加密密钥优先读取 `ontoaxis.llm.credential-key`，未配置时沿用 `ontoaxis.aip.credential-key` 和原有部署回退顺序。已有环境切换配置名须沿用同一密钥。切换配置名不会重加密旧数据。

## 提供 MCP 工具

在 `ont-aip` 的 `integration/mcp` 包中注册实现 `McpToolProvider` 的 Spring 组件。业务权限与工具声明一起维护，处理方法调用对应的领域服务。本人确认时，AIP 提交该工具所需权限，由通用 MCP 服务复核原令牌和当前会话。参考 [KnowledgeTools](../../backend/ont-aip/src/main/java/io/ontoaxis/aip/integration/mcp/KnowledgeTools.java)。其中读取知识的声明如下。

```java
new McpTool("read_knowledge", "读取当前有效的指定知识发布版本",
        Map.of("id", ID, "release", VERSION), List.of("id", "release"),
        Set.of("wiki:article:read"), List.of(new McpResource("KNOWLEDGE", "id", "release")),
        (actor, args, resources) -> operations.knowledge(actor, args))
```

- `ID` 和 `VERSION` 是参数的 JSON Schema。启动时校验名称、权限、必填字段和资源绑定。重名或同类资源版本规则冲突时启动失败。
- 工具声明空资源列表时仅支持个人调用。机器需要获准的权限、工具名及相应资源。资源键为 `类别:UUID` 或 `类别:UUID:发布版本`，由具体工具声明决定。新增委派权限仍需显式加入访问管理的范围清单。
- 只检索目录时用空标识字段绑定类别。对应的精确查询工具定义该类别的版本格式。业务查询必须在分页、计数和聚合前限制资源。关联两端、属性脱敏、知识来源和动作确认由领域服务继续校验。
- app 负责最终 HTTP 安全链。外部客户端通过 Bearer 传入个人访问令牌或机器访问令牌。模型供应商 API Key 仅用于访问模型。工具处理器不能从参数提取调用者身份。
- `tools/list` 按当前请求过滤。进入已注册工具的调用入口后再次鉴权，核验凭据状态并登记实际使用。机器调用在应用范围内执行并编码。单次结果限制 64 KiB。
- `ont_mcp_call` 记录个人及应用的成功、拒绝和失败摘要，不保存令牌、参数或结果。握手、列表、未通过外部身份验证或被 SDK 提前拒绝的协议请求未进入工具处理器，不产生工具记录。应用管理仅查询对应应用的记录。

## 兼容和验证

保留原工具名、`/mcp`、本人确认接口、模型管理接口及配置开关。模型注册迁移归属 ont-llm，动作确认迁移归属 ont-aip，脚本名称、版本和内容保持不变。验证时执行模块边界检查、MCP 目录和协议测试、模型注册与流式测试、OpenAPI 契约测试及 PostgreSQL 权限回归。生产禁用 MCP 可关闭 `ONTOAXIS_MCP_ENABLED` 并重启，不影响内部模型服务。
