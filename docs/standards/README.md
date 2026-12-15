# 本枢（OntoAxis）编码规范索引

- 版本：1.2
- 日期：2026-12-04
- 状态：编码规范基线；自动化检查待工程搭建时接入

## 适用依据与优先级

本项目不适用 coding-implementation 技能；不得从中引入命名、分层、注释、测试或框架专属约定。
后端采用 Spring Framework 源码风格，前端采用 Element Plus 的格式与组件组织习惯，
结合本项目模块化单体、jOOQ、动态本体及权限约束制定本规范。
不引入 MixSmart 的实体前缀、基类、返回包装、枚举接口或目录约定。

执行顺序：用户明确要求 → 技术选型中的架构边界 → 本规范的项目落地规则。
官方资料作为参考来源；本项目的业务约束、适配差异在各篇中明确说明，不将全部条款称为上游要求。
规则冲突时检查实际作用范围：格式采用本规范，架构与存储采用技术选型，变更已定选型按 ADR。

开发流程与阶段产出见[开发 SOP](../OntoAxis_开发SOP.md)，具体规则仍以本索引分篇为准。

## 按需加载

| 任务 | 必读文档 |
|---|---|
| 所有代码变更 | [优先复用与简洁实现](design.md#优先复用与简洁实现) |
| 新增能力、拆分模块、扩展实现、重构 | [设计与职责](design.md) |
| Java、控制器、服务、持久层、迁移 | [后端规范](backend.md) |
| Vue、TypeScript、组件、样式、前端交互 | [前端规范](frontend.md) |
| 外部输入、身份、授权、数据、查询、异步与缓存 | [安全与性能](security-performance.md) |
| 功能交付、评审、CI 与工具接入 | [验证与交付](verification.md) |

编码同时读取相关[模块需求](../OntoAxis_需求文档.md)，不默认加载所有规范或全部需求。
具体业务验收与性能目标分别位于需求文件及[非功能需求](../requirements/nonfunctional.md)。

## 规则强度

- “必须 / 禁止”：可检查的交付约束，不能用局部便利绕过。
- “默认 / 优先”：默认选择，例外须说明场景、调用方与影响。
- “建议 / 评估”：评审判断项，不以形式指标机械否决。
- 工程还未建立时，文中工具与门禁表示接入要求，不表示已经安装或运行通过。

## 来源与本项目适配

核对日期为 2026-12-03；下列 main/dev 链接会变化，工程接入时记录采用的版本或提交。

| 来源 | 采用的重点 | 本项目适配 |
|---|---|---|
| [Spring 源码规范][spring] | Java 格式、显式类型、自然的成员组织 | 中文契约说明，core基础框架与web协议适配分离 |
| [Element Plus 格式][prettier] | 单引号、无分号、尾逗号策略 | 前端采用 4 个空格与统一格式化 |
| [Element Plus ESLint][eslint] | Vue/TS 检查与导入约束 | 明确业务包边界，不照搬全部内部插件 |
| [Element Plus 组件][component] | 单文件组件、props/emits、逻辑组合 | 使用公开组件 API，不依赖其内部包 |

源码版权与许可证由项目 LICENSE/NOTICE 和来源决定，不复制 Spring 的组织版权标识。
本规范不改变 `ont-*` 模块、`@ontoaxis/*` 包或现有依赖方向，也不增加运行组件。

[spring]: https://raw.githubusercontent.com/spring-projects/spring-framework/main/CONTRIBUTING.md
[prettier]: https://raw.githubusercontent.com/element-plus/element-plus/dev/.prettierrc
[eslint]: https://raw.githubusercontent.com/element-plus/element-plus/dev/internal/eslint-config/index.js
[component]: https://raw.githubusercontent.com/element-plus/element-plus/dev/packages/components/button/src/button.vue

提交与 CI 的格式化入口见[自动格式化与提交检查](formatting.md)。
