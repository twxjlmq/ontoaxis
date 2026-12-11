# 前端模块命名与后端边界对齐复查

日期：2026-12-11。结论：通过；未提交。

## 变更

packages/platform及@ontoaxis/platform改为packages/web及@ontoaxis/web，packages/system及@ontoaxis/system改为packages/basic及@ontoaxis/basic。应用包改为@ontoaxis/app以避免与公共web包重名；应用目录仍为apps/ontoaxis-web。

同步全部源码导入、package.json依赖、工作区锁文件、启动/构建/测试命令、模块登记标识、边界检查、图标生成路径及当前规范/设计文档。保留/system页面、/api/system接口、权限编码及管理标签。历史ADR/评审文件不重写。

web对应后端ont-web的Web设施；basic对应ont-basic-web管理界面。后端basic-service、JPA/jOOQ不机械复制到前端，前端仍为一个应用和15个职责包。没有改动当前用户的后端OntoEntity整理及前一任务审计日志更名。

## 验证

- 前端build通过，包含应用及E2E TypeScript检查和Vite生产打包；日志.local/frontend-module-build.log。
- test:web通过，7项请求/会话测试；日志.local/frontend-module-unit.log。
- Playwright管理、操作类型/菜单、角色授权三个文件全部16项通过，使用独立5186端口和浏览器模拟HTTP，不代表真实后端/Keycloak验收；日志.local/frontend-module-e2e.log。测试服务器已停止。
- format:frontend:check、check-boundaries.py及git diff --check通过。
- 当前源码、配置、现行设计与规范无旧包名/路径引用。锁文件只更新工作区依赖与路径，未升级依赖版本。

## 本地依赖链接

pnpm在本机保留了移动前的工作区junction，造成web解析失败；在验证目标均为本工作区依赖链接后修复了指向。重建依赖时离线缓存有缺失，随后恢复安装；没有变更第三方版本。全新检出按锁文件安装即可，旧环境若仍有旧目录链接需清理生成的依赖链接后重新安装。

本次无后端逻辑或HTTP契约变更，未运行后端全量测试或真实身份平台登录。
