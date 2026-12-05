# 开发阶段角色表定义整理复查

- 范围：将 access_role.version 及中文注释归回 V001，移除 V003 的 ALTER TABLE；更新后端规范和实现说明。
- 规则：首次正式发布前直接维护已有表的初始定义，不承担历史库兼容；正式发布基线后再采用不可变增量迁移。
- 验证：jOOQ 按调整后的 DDL 重新生成并编译通过；AccessManagementTest、SystemInitializationTest、MenuManagementTest 共22项真实 PostgreSQL 18.7 测试通过，失败/错误/跳过均为0；git diff --check 通过。
- 数据安全：仅重建隔离测试容器数据库，未清空或修改用户实际开发数据库。已执行旧脚本的开发库需另行重建，不能仅 repair 校验和代替结构验证。
