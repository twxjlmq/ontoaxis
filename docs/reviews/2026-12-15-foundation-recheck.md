# 基础管理复查记录

2026-12-15。复查当前工作区内已修改和新增的基础管理代码及调用方，重点是字典、系统参数、角色成员与身份目录、菜单与操作类型、管理弹窗和构建工具。依据[技术选型](../OntoAxis_技术选型.md) §5.7、§5.10、§11 及[项目复查规范](../standards/verification.md)。本次未扩展新业务模块。

## 修复后通过

| 问题与影响 | 处理和复验证据 |
|---|---|
| 删除字典只传标识，确认框打开后其他人保存的新内容也可能被删除 | 发布和删除共用版本请求。对未发布字典模拟先编辑再用旧版本删除，返回 409 且内容仍在。缺失版本返回 400。刷新后重新确认当前版本才会删除。浏览器验证重试按钮只刷新列表。 |
| 请求中小数版本被截断，参数更新错误地返回 200 | 应用统一关闭 Jackson 浮点数转整数和宽松标量转换，参数值复用整数绑定。使用实际应用配置、Spring 方法授权代理及 MockMvc 验证小数版本、参数、排序和字符串形式的数字、布尔值均返回 400，规范整数仍能写入。对已有外部调用方的影响见[请求类型](../design/api-response.md#json-请求类型)。 |
| 工作区将 Hibernate 设为自动更新表结构，违反 Flyway 独占迁移要求 | 恢复 `ddl-auto=validate`。在 PostgreSQL 18 测试容器中核对配置并实际执行 Flyway 迁移、JPA 结构校验。未操作开发库。 |
| 编辑弹窗重复维护操作按钮，新增字典项按下标复用控件 | 五个编辑页复用 [OntManagementDialog](../design/management-dialogs.md) 的保存、取消和提交状态。选项使用独立稳定键，不随表单发往后端。回归覆盖删除第一行后继续编辑、保存、重开、窄屏与深色主题。 |
| 协作者缩写、部分 Vue 短文件名缺少明确组件名，操作类型新增为计数读取整表 | 修正依赖命名、局部变量类型、导入顺序和过时注释，补齐编辑和查看组件名及样式前缀。复用通用分页校验、仓储 UUID 校验和 Spring Data 计数，保留菜单树锁及操作类型原分页上限。 |
| Windows 生成的 OpenAPI 文件混用 CRLF 与 LF | 生成端统一输出 LF，契约用例加入换行断言。重新生成并校验两组契约。 |

## 依赖和安全

- `pnpm --dir frontend audit --json --registry=https://registry.npmjs.org` 初查命中开发依赖 `cross-spawn 7.0.6` 的 3 条 Windows 安全公告，包括[批处理调用问题（严重）](https://github.com/advisories/GHSA-ghv9-86vm-4v8m)、[参数处理问题（高危）](https://github.com/advisories/GHSA-m6qr-m48x-3xhh)和[命令解析问题（高危）](https://github.com/advisories/GHSA-w3gc-668g-rf8f)。使用点为格式化与生成契约时启动 Maven。只更新已有工具及锁文件，保留参数数组调用。7.1.1 在本机按 PATH 启动 Maven 失败，最终锁定 7.1.2，MIT，兼容现用 Node。格式化和契约入口均运行通过。复查 240 项依赖，命中数为 0。
- 从打包的 `BOOT-INF/lib` 与 Maven 测试类路径提取第三方坐标，排除项目模块，按名称及版本查询 [OSV](https://osv.dev/) 的 Maven 公告。131 个运行依赖未匹配已知公告。没有向外部服务发送源码或凭据。
- 以控制器真实方法代理、可撤权的授权服务替身及隔离数据库验证读写拒绝。撤权后的下一次读取或写入返回 403，未产生业务变更或成功审计。审计主体来自可信上下文，忽略请求中额外的操作者字段，核对参数新旧值。保留角色管理权限和目录降级测试，目录错误不会以缓存分配新成员。
- 对工作区变更的源码、配置和迁移做常见凭据格式、直接 HTML 注入和安全开关模式检查，未发现新增匹配。按连续九行相同非空代码初筛并人工比对，已合并通用编辑操作。保留组件契约解构、表单控件属性及不同业务权限下的按钮组合。变更的生产代码和新增测试行按 120 字符上限检查。既有测试中的部分长 SQL 和泛型声明仍超出该上限，本次未统一重排。

## 验证与边界

| 检查 | 结果 |
|---|---|
| `mvn -o -B -f backend/pom.xml verify` | 220 项通过，含配置写入、并发冲突、撤权、事务回滚、审计和目录适配测试 |
| `pnpm --dir frontend generate:contract`、`pnpm --dir frontend check:contract` | 重新生成 OpenAPI 和 TypeScript 后一致，生成器换行调整后单独复验 |
| `python scripts/check-boundaries.py`、`python scripts/check-migrations.py`、`python scripts/sync-menu-icons.py --check` | 通过，22 个迁移版本唯一，2264 个图标与后端白名单一致 |
| `pnpm --dir frontend format:frontend:check`、`pnpm --dir frontend build`、`git diff --check` | 通过。构建仍有 Element Plus 内部 Sass 弃用及部分产物超过 500 kB 的提示 |
| `pnpm --dir frontend test:web`、`pnpm --dir frontend test:login` | HTTP 单测 7 项通过，浏览器 56 项通过、2 项跳过。复看桌面与 390 像素弹窗 |

真实 Keycloak 登录和管理员写入需要专用测试账号及管理写入开关，当前未验证。浏览器管理请求使用模拟接口，登录回调使用临时无数据库后端。未检查部署环境、镜像、操作系统及未纳入运行包的 Maven 插件。公告匹配和静态模式检查只覆盖所述范围，无法排除未知漏洞。
