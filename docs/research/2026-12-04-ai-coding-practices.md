# AI Coding 官方实践核对记录

- 核对日期：2026-12-04
- 用途：为本枢开发 SOP 提供来源；不是工具流行度排名，也不证明某种流程适用于所有任务。
- 范围：Claude Code、Cursor、GitHub Copilot、OpenAI Codex 的第一方资料。
- 原则：下表“官方建议”是来源概括，“本枢适配”是项目判断，不覆盖用户要求、技术选型或分篇规范。

## 可采用的做法

| 主题 | 官方建议及来源 | 本枢适配 |
|---|---|---|
| 任务有明确目标 | 为任务提供范围、已有问题和预期结果，避免笼统要求；较大工作先形成计划。[OpenAI 工程实践](https://openai.com/business/learn/how-openai-uses-codex/) | 以需求编号、模块归属、输入输出和验收样本定义任务；不把“完成整个系统”作为单个编码步骤 |
| 先理解再修改 | Cursor 推荐先研究相关代码、形成计划，并明确小改动可以直接执行。[Cursor 官方实践](https://cursor.com/blog/agent-best-practices) | 先检查现有实现、依赖和已批准设计；按复杂度决定计划篇幅，已授权的清晰任务不重复等待批准 |
| 上下文按需加载 | Claude Code 建议保持入口指令简短，并将局部规则和专门流程放在相应作用域。[Claude Code 官方实践](https://code.claude.com/docs/en/best-practices) | 保留轻量 AGENTS；从索引加载当前模块需求及相关规范，不同时塞入全部需求和历史讨论 |
| 规则与流程分开 | Copilot 区分通用指令、任务技能、工具与 hooks；说明指令不能保证模型每次都遵守。[GitHub 官方说明](https://docs.github.com/en/copilot/concepts/customizations/comparing-customizations) | 规范维护唯一来源；可确定检查的边界逐步用脚本/CI 校验，不用“已阅读规范”代替实际验证 |
| 给出可执行的验证 | Claude Code 推荐提供模型能运行的检查，如测试、构建、静态检查或视觉比对。[Claude Code 官方实践](https://code.claude.com/docs/en/best-practices) | 使用当前工程存在的命令和业务验收；没有测试时如实记录，不能把构建成功当业务已实现 |
| 小范围迭代和复查 | Cursor 展示通过明确测试目标迭代，并要求审阅 AI 生成变更。[Cursor 官方实践](https://cursor.com/blog/agent-best-practices) | 每个独立功能实现后检查 diff、异常/权限/并发路径，修正后复验；不机械要求所有文档或低影响改动都执行完整 TDD |
| 环境也是交付的一部分 | OpenAI 建议逐步完善构建环境、启动配置和工具可用性，减少环境问题。[OpenAI 工程实践](https://openai.com/business/learn/how-openai-uses-codex/) | 先核对 JDK25、Node24、pnpm、revision、工作目录和真实命令；依赖问题定位原因，不擅自改业务模型迁就环境 |

## 不直接引入的默认要求

- 不把单个产品的 Plan Mode、自动提交、多代理、特定模型或专属命令当作本枢的强制流程；不同工具的能力和权限不同。
- 不要求每次改动都重新访谈、写长计划、创建新工作树或等待审批；按已授权范围和实际风险推进。
- 不通过隐藏失败、删测试、禁用 strict/安全检查、手改生成文件来获得“全绿”。
- 不把自然语言指令当成安全隔离；秘密访问、破坏性操作和发布权限仍依赖工具权限、执行边界和实际授权。
- 本项目明确排除的 coding-implementation 技能不因其他工具的通用建议重新生效。

## 来源使用说明

资料页面会更新，实施特定功能时应再次核对其适用版本和工具表面。
本记录只归纳与本枢相关的工作方法；具体项目架构、命名、注释、日志、安全及性能规则以项目文档为准。
