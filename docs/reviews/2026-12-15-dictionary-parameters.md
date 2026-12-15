# 字典和系统参数交付复查

对照 [SYS-02、SYS-03](../requirements/system.md)、[E2E-20、E2E-27](../requirements/delivery.md) 中的相关步骤复查。范围与默认值见[使用说明](../design/dictionary-parameters.md)。

## 已核对

- 入口授权由控制器声明，服务只处理数据校验和版本约束。页面入口、按钮分别使用现有菜单和操作绑定，普通角色没有新增的默认授权。
- 复用 Spring Data JPA、现有基础实体和变更审计。字典使用有数量上限的选项集合，发布时在同一事务内更新发布版本并写入不可变快照。首次发布用例发现初始版本零被误认为已发布，修复后复验通过。强制快照插入失败后，字典版本及发布标记完整回滚。
- 在隔离 PostgreSQL 中验证字典编码重复、选项重复、启停、历史读取、已发布选项及类型删除保护、版本冲突和审计记录。审计测试只排除专用字典审计表，保留对共用审计记录的断言。
- 两个并发参数写入同时使用同一版本，只有一次成功。额外插入未声明记录后，查询不展示该记录，写入被拒绝。HTTP 输入校验拒绝小数。调整上限后验证新增字典项和操作类型的实际限制。
- 前端复用管理列表、表格、弹窗、图标和 Element Plus 表单。浏览器检查覆盖新增、校验失败、编辑、发布、查看旧版、只读权限、参数冲突与恢复默认。桌面与 390 像素窗口均复核，窄屏将恢复默认与参数输入放在一起。

## 验证结果

| 检查 | 结果 |
|---|---|
| `mvn -o -B -f backend/pom.xml verify` | 219 项通过，无跳过 |
| `python scripts/check-boundaries.py` 和 `python scripts/check-migrations.py` | 通过，22 个脚本版本唯一 |
| `pnpm --dir frontend check:contract` | OpenAPI 及生成类型一致 |
| `pnpm --dir frontend build`、改动文件 Prettier 检查 | 通过，保留 Element Plus Sass 弃用提示和包体积提示 |
| `pnpm --dir frontend test:web` | 7 项通过 |
| `pnpm --dir frontend test:login` | 55 项通过，2 项跳过 |

浏览器管理场景使用模拟接口，未关联登录回调使用临时无数据库后端。缺少专用账号和管理写入开关，未执行真实登录与真实管理写入两项用例。没有在开发库执行迁移。历史计算通过发布版本服务验证，尚无实际规则或函数运行接入。
