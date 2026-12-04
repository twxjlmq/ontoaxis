# 前后端源码目录调整复查

- 日期：2026-12-04
- 决策：[ADR-0011](../adr/0011-source-layout.md)
- 范围：backend/frontend 源码迁移、Maven/Vite 构建路径、锁文件、检查脚本与 README/技术文档。

## 结果

- 已将父 pom、ont-* 模块及 app 移入 backend，web 重命名为 frontend；模块与包名未变。
- pnpm frozen-lockfile 安装通过；目录移动触发旧 node_modules 重建，使用非交互安装修复后再次完整构建成功。
- 从仓库根目录执行 mvn -f backend/pom.xml clean verify -Pweb 成功（使用 JDK25）。
- 完整构建包含 vue-tsc、Vite 与全部 Maven 模块；检查 backend/app/target/ontoaxis-app.jar 中包含正确入口及 Workshop jar 的 static/index.html。
- scripts/check-boundaries.py 从根目录执行通过，后端14模块、前端15包的声明边界不变。
- README、技术选型及需求索引已同步；旧复查中的旧路径保留为历史记录。web profile 名不变，不表示保留旧目录。

未启动数据库/身份服务或业务功能；目录迁移不改变单 jar 部署，也不代表登录或 M0 功能验收已完成。
