# 仓储拆分、String ID与差量授权复查

- 日期：2026-12-05
- 范围：六组职责仓储、独立授权事务锁、bootstrap共享、公开String ID、grant/revoke/change/显式replace、前端差量提交及术语说明。
- 保留前序未提交的系统表ont_、UUID主外键及按ID删除改动，不涉及用户实际数据库。

## 实现与检查

- 移除AccessManagementRepository和JooqAccessManagementRepository，角色、权限、主体角色、角色权限、身份引用和成功审计各有明确仓储；事务锁单独装配。
- DefaultRoleService与管理用例复用同一组仓储，无重复角色关联SQL；基础AccessConfiguration不依赖管理目录，无数据库准入查询返回空，写入失败关闭。
- 公开ID参数/结果使用String，只有jOOQ实现内校验转换UUID。模块边界及纯Java core保持。
- grant/revoke/change在统一短事务锁后重新鉴权，验证重叠、未知新增权限、委派范围与内置角色；只对真实差量定向插入/删除。无变化不推进版本、不重复审计；实际变化推进服务器版本。
- 显式replace独立CAS，旧POST /permissions已移除；增量变化可使旧replace失效。角色属性编辑仍版本校验，成员增量不推进角色版本。
- 页面记录初始快照，保存时仅提交新增/撤销差量，一次事务完成，无变化不写入；保持Cookie/CSRF、401/403和身份组合key。
- 身份引用和审计说明见design/access-persistence.md；审计范围包含成功授权和角色管理历史，未宣称已有逐字段完整版本或审计查询页面。

## 实际证据

- JDK25、`mvn -f backend/pom.xml clean verify`：63项后端测试全部通过，失败/错误/跳过均0。删除旧编译产物后重新生成jOOQ并构建，旧万能仓储类无残留引用。
- AuthorizationDeltaTest五组真实PostgreSQL18.7场景通过：两管理员并发grant保留；并发撤销A/新增B不覆盖；增量幂等；旧replace冲突；差量与审计故障原子回滚；非法输入与越权拒绝。
- 现有初始化、角色/成员、最后管理员并发、菜单及登录安全测试通过。
- 前端OpenAPI生成、类型检查与build通过；5项模拟交互测试通过，包含无变化不请求、取消重开、精确差量及并发他人新增保留。
- 真实Keycloak、隔离PG和独立Nginx的仓库管理E2E通过，验证grant后change保留两项权限、成员/菜单/退出。后端重启后登录与授权保留。
- 最后注释/导入整理后format:check通过；生成契约重新执行SHA一致；模块边界、独立部署产物和git diff --check通过。
- 独立静态复查通过，未发现具体阻断。全过程未修改真实client或清空用户开发库，临时容器/网络/凭据文件已清理；未提交Git。

## 身份引用用途说明补充复查

- 纯文档补充：明确issuer+subject到最近用户名的关联用途，增加角色成员LEFT JOIN及审计操作者/目标字段映射，区分身份引用、登录日志、角色授权审计和菜单审计。
- 与当前DDL及实现核对：ont_identity只有三个字段；成员查询使用issuer+subject左连接；菜单审计独立归system；审计检索及跨模块身份批量解析不冒充已交付功能。
- 补充用户名变化、同名账号重建、缺失显示信息及历史名称准确性边界；外部模块通过公开服务解析，不跨模块读表。
- 文档链接、代码块闭合与git diff --check通过；未修改代码，不重复运行构建或行为测试。
