# README 架构与模块说明复查

范围：根 README 的运行架构、前端模块表、前后端依赖图。仅文档变更。
依据：workspace package.json、后端各模块 pom.xml、应用模块注册与登录入口、Nginx 配置和 ADR-0012。

- 通过：平台包与业务包逐项核对实际目录和清单；区分当前登录实现、空导出骨架及未来职责。
- 通过：一次性脚本解析后端图的节点/箭头，与 POM 直接依赖集合比较；省略的共同依赖已在正文明确说明。
- 通过：前端依赖集合与各 package.json 比较，11 个业务包均依赖四个平台包，kernel 依赖 contract，其余平台包无内部依赖。
- 通过：运行图说明前后端独立部署、同源代理、Keycloak 身份库和业务库分离；未完成的数据链路用虚线表示。
- 通过：README 本地链接目标均存在；git diff --check 无空白错误。
- 通过：python scripts/check-boundaries.py，模块声明边界和前后端构建分离检查通过。
- 未验证：未在 GitHub 页面实际渲染 Mermaid，图采用 Markdown Mermaid flowchart 语法。
- 不适用：应用编译、业务测试和 UI 验收，未修改运行代码。
