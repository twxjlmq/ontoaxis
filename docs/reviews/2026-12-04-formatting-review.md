# 提交格式化接入复查

日期：2026-12-04。

## 范围与实现

接入根目录 Husky/lint-staged 配置，frontend 安装生命周期负责安装钩子；未初始化 Git 时明确跳过。
Java 使用 Spring Java Format 0.0.47，Maven validate 只检查格式，提交时按模块和暂存路径格式化；前端使用 Prettier 3.10.2。
已同步 EditorConfig/LF 约定、README、分篇规范和命令说明，开发工具用途、许可证与兼容性见[格式化规范](../standards/formatting.md)。
现有手写 Java 与前端源码按配置统一格式，生成契约和本地秘密排除。

## 实际验证

- pnpm --dir frontend install --frozen-lockfile 成功，prepare 在无 Git 的真实工程目录提示跳过；未初始化或提交真实工程。
- pnpm --dir frontend format 及 format:check 成功，边界检查通过。
- 在忽略目录内的独立测试仓库执行真实 git commit，Java/TypeScript 暂存内容自动格式化，前端类型检查通过。
- 同一文件的未暂存修改未进入提交且原样保留；故意暂存语法错误文件时提交失败，HEAD 未改变，暂存及未暂存内容恢复。
- 完整 Maven verify -Pweb 成功，12 项后端测试无失败、错误或跳过，前端类型检查及生产构建通过。
- 本地应用恢复到 8082，真实 Chrome 两项登录/退出与异常回调用例通过。

## 限制

格式工具不负责导入排序和语义审查；完整 Checkstyle/ESLint 尚未接入。
浏览器用例依赖运行中的应用与 Keycloak，不放入每次提交钩子；交付时单独执行。
CI 配置尚未创建，已提供 format:check 的可执行入口；钩子启用仍需真实工程初始化 Git 后安装。

## 前端四空格缩进调整复验

按用户要求，Prettier 对 frontend/** 增加 tabWidth=4，EditorConfig 同步配置，前端手写文件已统一格式化。Java Tab 及其他目录的原规则保持有效；生成契约和锁文件仍排除自动格式化。
前端规范、规范索引与格式化说明同步更新。format:frontend:check、应用与 E2E 类型检查、生产构建及声明边界检查均通过。
