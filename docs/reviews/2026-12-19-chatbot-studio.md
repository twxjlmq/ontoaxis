# Chatbot Studio 复查

[清单与范围](../design/chatbot-studio.md) · [需求 AIP-07](../requirements/aip.md)

## 定义、运行和嵌入

- 代码复查覆盖个人空间、动作转入、固定修订、模型与知识授权、日志、事务及应用依赖。独立审查指出装配类位置、受限回答流式交付、恢复会话的知识权限、转入动作后原始依据和关联标题外发等问题。装配移到 app/config。凡带外部上下文的答复均在交付前复验，动作预检和确认同时核对原助手与知识版本。关联工具仅传可见数量。
- 使用临时 PostgreSQL、Flyway V109 和真实 MVC，验证 AccessManagementTest 的 agentLifecycle、agentRunLifecycle、aipChatLifecycle、workshopLifecycle，包含两个身份、旧版、停用、只读函数、反馈、助手删改与宿主引用保护。测试模型采用替身。模型网关另用本机 HTTP 端点测试协议。
- AgentRunServiceTest、AgentServiceTest、AgentFunctionServiceTest 覆盖未授权字段、检索样本变化、超范围参数、重复调用、助手停用和重启代次。目录和业务日志不保留原始模型报文。
- Chrome 的 agent-studio.spec.ts 使用模拟业务接口通过 10 项，覆盖创建、修改、试聊、发布、窄屏、流式问答、受限恢复、动作转入、对象引用、函数开关和试调。调整对象引用数量显示和当前版本提示后又复跑引用与函数场景。Workshop 测试验证页面变量传入及答复写回。

## 未验证环境

未连接付费模型、真实 Palantir 租户、Foundry 文件夹、Marketplace、Commands 或 SDK。没有用模拟接口结果替代真实模型效果、并发和成本验证。界面根据官方公开说明及截图实现。
