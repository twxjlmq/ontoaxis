# system 服务职责与数据对象整理复查

日期：2026-12-08。

## 范围与结果

- 服务按 sysRole、menu、identity、operation、permission、initialization、audit 分包，默认实现进入各自 impl；service 根包不再存放类型。
- 授权事实提供者移入 integration.authorization；jOOQ 实现统一进入 repository.impl。
- 与角色、菜单、操作类型及身份映射存储关联的对象采用 Model；服务命令、聚合结果及写入审计元数据采用 DTO；独立 HTTP 请求及展示对象采用 VO。
- Controller 不再内嵌请求 record；菜单及操作类型 VO 显式转换 DTO。Service、Repository 不引用 VO。Controller 不直接返回 Model。
- 入口功能权限、显式目标策略、服务事务、业务版本与审计元数据传递均保留；未新增非 HTTP 授权框架。

设计与规则：[服务职责](../design/access-services.md#system-包结构与数据流)、[后端规范](../standards/backend.md#服务包与数据对象职责)。

## 验证证据

| 检查 | 结果 |
|---|---|
| 后端完整 clean verify | 通过，首次完整验证 150 项测试无失败；删除旧产物后所有调用方可重新构建 |
| 最终后端 verify | 通过，153 项测试，0 失败、0 错误、0 跳过；包含真实 PG 管理、初始化、权限及审计测试 |
| 新增 SystemDataContractTest | 3 项通过：展示 VO 保留 JSON 字段、嵌套 VO→DTO 保留字段且请求无审计/授权元数据、嵌套 Bean Validation 继续生效 |
| 菜单图标回归 | 通过，Lucide 图标及原 Menu 编码均可创建并回读，非法图标仍拒绝 |
| scripts/check-boundaries.py | 通过；新增服务包、DTO/VO/Model 后缀、HTTP 请求及持久层依赖检查 |
| scripts/check-migrations.py | 通过；18 个脚本版本唯一，本次未改 SQL |
| git diff --check | 通过 |
| 导入与格式 | 仅在本次明确文件清单内清理并排序导入；Spring Java Format 检查通过 |

复查发现类型更名误伤图标目录字符串，已恢复为 Menu，并补充行为回归后重新执行完整 verify。原有字符串比较仅剩请求校验注解移入 VO、新增测试样本的预期差异。

## 边界与限制

- 本次未改变 HTTP URL、JSON 字段、权限编码或数据库结构，既有前端契约继续适用；未修改前端，未重复运行浏览器 UI 测试。
- 公共平台契约和其他模块的既有命名不在本次批量更名范围；不手改 jOOQ 生成类型后缀。
- 已保留此前工作区改动，未提交代码。使用新构建产物或重启后端后生效；无需重建数据库。

## 后续包层级修订

按用户最新要求，model、dto、vo 已统一取消业务分类子包，直接使用所属模块的数据对象包；服务职责分包保持。本次规则适用于全部后端模块，验收见[扁平数据对象包复查](2026-12-08-flat-data-packages.md)。
