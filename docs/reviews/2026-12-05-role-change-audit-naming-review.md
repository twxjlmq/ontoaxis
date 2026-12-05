# 角色变更审计命名复查

- ont_management_audit更名为ont_role_change_audit，初始DDL、中文描述、jOOQ生成规则/常量、写入方法insertRoleChangeAuditEvent及PG测试SQL同步。
- 角色审计包含角色属性、权限及成员关联变更；菜单操作由ont_menu_audit_event独立记录，不双写同一操作。设计说明与规范已更新，历史复查记录保留当时名称。
- 清理旧生成物后clean verify通过，63项后端测试失败/错误/跳过均0，包含实际PG审计落库、故障回滚及中文元数据验证；当前源码/设计无旧名称残留，git diff --check通过。
- 首次格式化受暂时Windows文件映射占用阻断，重试后完成；未停止用户进程。未修改用户实际数据库，未提交Git。
