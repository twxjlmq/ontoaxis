# 初始数据库脚本组织

[设计索引](README.md) · [后端规范](../standards/backend.md)

## 一表一文件

当前首次正式发布前，初始建表脚本按V版本__create_完整表名.sql命名。一张表的字段、主键、外键、唯一约束、CHECK、索引及中文COMMENT必须放在同一文件，表仍由其所属模块拥有，不集中到app。

内置角色、权限、导航和固定状态行的数据单独放initialize数据脚本；运行时汇总所有模块的db/migration目录，Flyway按全局唯一版本执行。不得让每个模块都从V001开始，也不能以模块目录顺序代替版本与外键依赖顺序。

| 版本 | 所属模块 | 文件 |
|---|---|---|
| V001 | system | create_ont_role.sql |
| V002 | system | create_ont_permission.sql |
| V003 | system | create_ont_subject_role.sql |
| V004 | system | create_ont_role_permission.sql |
| V005 | system | create_ont_identity.sql |
| V006 | system | create_ont_initialization_state.sql |
| V007 | system | create_ont_menu.sql |
| V008 | system | create_ont_menu_write_lock.sql |
| V009 | system | create_ont_operation_audit.sql |
| V010 | system | initialize_access_data.sql |
| V011 | system | initialize_system_data.sql |
| V012—V013 | system | 已有角色范围及细粒度操作权限迁移，原字节保留 |
| V014 | system | rename_system_role_permissions.sql，保留权限ID及关联 |
| V015—V017 | system | 操作类型、菜单路由、菜单操作，各表独立建表 |
| V018 | system | 操作类型及菜单绑定初始化数据 |
| V019—V021 | basic | 字典、字典发布快照、系统参数，各表独立建表 |
| V022 | basic | 初始化参数、功能权限、菜单路由与操作绑定 |

表格文件名省略V版本及双下划线，实际文件保留完整前缀。例如V001__create_ont_role.sql。先建全部表，再写关联及状态种子；菜单初始化先父后子。新文件使用未占用版本并核对依赖，不需要为了目录视觉连续而让两个模块使用同一版本。

## jOOQ与运行时

system基础数据由JPA映射，Hibernate只validate，不再执行jOOQ代码生成。实际使用jOOQ生成表的SQL模块从本模块db/migration/*.sql读取并按Flyway版本排序，仅生成自身表；运行时Flyway统一执行所有模块脚本。两类模块均通过clean verify验证，不手工修改target生成源码。

## 修改与发布边界

早期未使用的建表基线可按明确约定调整；当前已有可运行数据库，本次职责迁移保持V001—V013字节一致，仅移动源码归属。后续以新增迁移表达结构/数据调整，不自动清空原库，也不用Flyway repair掩盖差异。

首次正式发布确定基线后，已发布脚本冻结；后续按完整变更新增迁移，可因一次原子变更涉及多表而放在同一变更脚本。“一表一文件”针对初始建表，不意味着永久修改已经执行的建表脚本。

## 检查入口

python scripts/check-migrations.py检查全局版本与初始建表命名/职责；backend clean verify在隔离PG18验证真实语法、依赖顺序、种子数据、JPA映射及适用模块的jOOQ类型生成。静态检查不能代替实际数据库执行。

当前数据与脚本归属以[access/system边界](access-system-boundary.md)为准：角色及授权持久化统一迁入system，历史SQL保持字节一致。
