# 访问管理仓储命名复查

- 范围：AccessManagementRepository、jOOQ实现、Service调用及后端命名规范；保留既有未提交的建表定义调整。
- 修正：查询使用find/get并明确缺失语义；布尔判断使用has/is/exists；写入使用insert/update/delete/replace/save并说明新增或更新。角色成员新增与撤销拆为独立仓储方法，不通过布尔参数隐藏SQL写入类型。
- 审计：insertRoleManagementAuditEvent明确插入成功审计事件，记录操作人、目标、角色版本与权限快照；由Service在业务事务中调用，失败回滚。saveIdentityMapping明确按稳定身份新增或更新显示信息，不负责授权。
- 核对：接口、实现和全部仓储调用同步；私有映射器、数据库获取及写入行数检查使用语义化名称；整理导入和Spring Java Format，更新规范区分项目语义命名与Spring Data派生查询规则。
- 验证：完整Maven verify通过，57项后端测试无失败/错误/跳过；包含真实PG的授权、版本、成员并发与审计回滚。边界检查及git diff --check通过。HTTP契约和数据库业务行为未变，未提交Git。
