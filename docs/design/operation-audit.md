# 业务变更通知与可选操作审计

[设计索引](README.md) · [后端规范](../standards/backend.md) · [ADR-0032](../adr/0032-crud-change-notification.md) · [ADR-0033](../adr/0033-spring-transaction-events.md) · [ADR-0038](../adr/0038-jpa-native-repository-service.md)

## 职责与主次

业务正确性和可用性优先。操作审计是辅助能力，运行日志、数据库历史及其他用途是相互独立的消费者。业务只发布实际发生的变更，不选择消费者或审计存储；审计异常不得回滚业务或改变成功结果。

不要求业务与审计强一致，不默认引入可靠队列、outbox、补偿或重试，不承诺每次变更都有数据库审计。当前通知在提交后同步逐个执行，进程退出可能丢失通知，消费者处理时间仍可能影响请求返回时间；后续确有需求再单独评估异步投递。

## 公共能力与模块归属

core定义实体、Spring Data仓储及服务契约。core.repository.jpa.DefaultJpaRepository 直接继承 SimpleJpaRepository，在保存和删除时补充 ID 及事件。具体仓储负责业务快照。旧AbstractCrudService、RoleChangeService及单独通知父类已移除，当前接入见[通用仓储设计](repository-crud.md)和[ADR-0038](../adr/0038-jpa-native-repository-service.md)。

Spring 负责事件发布和提交后监听。SaveEntityEvent、UpdateEntityEvent、DeleteEntityEvent 携带实际实体供应用内监听器只读使用。具体仓储在业务写入完成后，通过 SystemAuditEvents 校验 Auditable、可信操作者和字段白名单，再发布现有的 ChangeAuditLogDTO。SystemChangeAuditLogListener 消费提交后的审计载荷并独立持久化。

## 普通与特殊写入

角色、菜单、操作类型使用通用仓储CRUD。仓储在写入后发布实体事件。提交后监听仅处理成功事务，批量操作在同一事务中完成。具体仓储在修改或删除业务对象前采集独立审计快照。

权限关联、成员分配、初始化与范围配置在所属仓储完成写入后复用同一通知入口。服务层继续负责业务校验及完整用例事务，不调用通知能力。一次完整业务变更只产生对应聚合通知，不为每条关联机械重复审计；幂等无变化不通知。权限替换保存实际前后权限集合，消费者不得重查后续版本。

## 通知时机与故障隔离

父类直接调用 ApplicationEventPublisher.publishEvent。监听入口使用 @TransactionalEventListener(phase = AFTER_COMMIT, fallbackExecution = true)：Spring 负责提交成功后投递、回滚不处理；无事务时直接处理。通知时机交给 Spring 的事务事件监听；业务服务、父类、发布侧及监听器不手工检查事务状态或注册同步回调。

具体模块按需声明 Spring 监听方法。辅助消费者负责自己的失败处理，错误日志仅记录必要的故障摘要。

审计持久化使用 REQUIRES_NEW，仅用于提交后回调里独立提交审计，避免复用已经提交但尚未清理的业务事务资源。失败只回滚该次审计事务，由通知组件记录并隔离。此边界不替代各业务用例自己的事务，也不向业务方法追加事务存在性检查。业务服务不直接调用底层审计持久化契约；直接调用者仍会收到其异常。

## 审计选择与白名单

Auditable 只控制审计消费者，不控制事件发布。业务仓储在构建审计记录时传入实体类型，SystemAuditEvents 检查实体标记。新增读取新快照，删除读取旧快照，更新读取前后快照。请求 VO、通用变更事件和审计 DTO 不实现该标识。

当前 MenuDTO、OperationTypeDTO、RoleDTO、RoleDataScopeSnapshotDTO 已实现标识。SystemChangeAuditLogListener 仅处理这些明确支持的类型；未知类型即使带标识，也不自动反射或序列化整个对象。其他模块可以注册自己的消费者，不需要修改通用父类或添加全局资源枚举。

角色白名单包含 roleId、code、name、enabled、builtin、version、permissionCodes；角色删除保留旧值。菜单记录 id、parentId、menuType、name、icon、sortOrder、enabled、routePath、accessPermissionCode 和操作绑定。数据范围仅记录 issuer、mode、version、userIds、departmentIds，不复制身份平台完整资料。

每份 JSON 快照按 UTF-8 限制为131072字节。审计载荷只允许白名单字段，排除密码、令牌、密钥、完整 claims 和完整请求。超限等消费失败不回滚业务，不静默截断后冒充完整记录。

## 存储与验证

普通管理审计共用 system 的 sys_change_audit_log，不为每张业务表建立专用审计表。保留 resource_type、resource_id、operation、actor/target 身份引用、摘要、前后 JSONB 快照、版本及 UTC occurred_at。不设置指向业务资源或身份表的外键，删除资源后仍能保留历史。数据库资源不存在或不可用不能阻止主业务；消费者会报告失败。

事件不是消息队列，未实现跨进程广播、可靠送达、自动重试、事件回放、幂等消费或历史恢复。对象动作权威日志及运行状态等业务事实不属于本次辅助审计，其原子性要求由对应业务单独定义。

交付验证须覆盖：父类新增/修改/删除、无事务立即通知、提交前不通知、回滚不通知、删除旧快照、未标记对象仍通知其他消费者、已标记对象的审计白名单、单消费者异常不影响其他消费者、审计数据库失败不影响业务，以及业务自身失败仍原子回滚。

## Spring 原生事件接入约定

通用仓储及需要特殊写入的具体仓储直接注入 ApplicationEventPublisher，调用 publishEvent(change)。不保留 DataChangePublisher 接口、DefaultDataChangePublisher、自定义消费者列表或事务同步注册。

系统审计直接声明提交后监听方法。Spring 负责注册、筛选事件和事务阶段。应用内实体变更与审计分别订阅各自的载荷。

应用沿用 Spring 的事务配置，监听方法由标准组件机制注册。数据库审计的 REQUIRES_NEW 保留在实际持久化用例中，与事件发布侧无关。监听仍为进程内同步处理，未引入 @Async 或可靠消息。

数据库实体为SysChangeAuditLog，对应sys_change_audit_log。它是各类系统资源共用的变更审计日志，不是SysOperationType的专用审计；通过resource_type区分资源，operation区分具体动作。

整条变更审计链路统一使用ChangeAuditLog命名：ChangeAuditLogDTO、ChangeAuditLogService、ChangeAuditLogRepository及对应实现、SystemChangeAuditLogListener；组件由BasicConfiguration统一扫描。Service使用recordChange，仓储使用insertChangeLog，类、方法和Bean命名同步更新；不保留旧名兼容别名。

事务仅声明在Service公开方法中。仓储负责实际写入与事件发布，使用业务Service事务；审计监听器自身不声明事务，委托DefaultChangeAuditLogService.recordChange以REQUIRES_NEW保存辅助日志。

## 日志检索

按[角色数据范围](role-data-scope.md)限定操作人所属身份域和主体，查询关键词匹配到目标用户也不能扩大可见范围。匿名登录失败只对相应日志具有全部数据范围的读者可见。

三个页面复用 `sys_change_audit_log`。服务端按固定入口校验权限并限定数据，各入口独立授权。对相同事件的多个视图只读取同一条记录。

| 页面 | 读取权限 | 记录范围 |
|---|---|---|
| 操作日志 | `system:operation-log:read` | 菜单、操作类型、字典、系统参数、文件和目录、数据源和接入配置、原始表、Pipeline、数据集及对象类型变更 |
| 登录日志 | `system:login-log:read` | 本应用登录成功或失败、登录授权读取失败、退出、会话过期和准入拒绝 |
| 安全审计 | `system:security-log:read` | 角色、成员、群组映射、权限、数据范围、本地访问状态变更及认证异常、受保护请求的访问拒绝 |

- 时间区间含起点、不含终点。筛选使用设备时间并提交带偏移的时间点，列表与详情按个人偏好显示。结果按事件时间、记录标识倒序分页。
- 可搜索操作人、目标用户、操作编码、资源类型、标识、名称和群组路径。展示名取最近验证值，详情保留稳定身份。接口只返回白名单摘要，不返回原始 JSON 快照。
- 登录失败无法确认身份时，允许 `SESSION` 的 `LOGIN_FAILURE` 同时缺少签发者及主体。其他事件仍要求完整可信身份。会话事件不记录认证码、令牌、回调参数或异常原文。
- 新增事件从迁移和应用升级后开始采集，既有管理变更保留。数据库审计继续使用独立事务，写入失败不改变原业务结果。

## 业务表审计

资源详情展示当前记录的创建与最近变更信息。查找此前各次操作时，在操作日志使用资源标识、类型或人员检索。角色、成员、授权及凭据生命周期在安全审计中查询。记录字段随业务事务提交，辅助操作日志在提交后独立写入。历史缺失的人员不能从日志缺失或当前归属反推。

按 V050 的数据库结构盘点，43 张有效表的可追溯路径如下。精确表名和字段由 [迁移检查](../../scripts/check-migrations.py) 维护。

| 归属 | 可维护资源 | 版本、执行与附属记录 |
|---|---|---|
| 基础管理与访问 | 角色、权限、身份、菜单、操作类型、字典、参数、角色数据范围及目标、访问凭据 | 菜单路由和操作按菜单追溯，角色权限按角色追溯。成员按授予记录、群组按绑定记录追溯 |
| 系统设施 | 初始化和资源锁只记录系统事实 | 通知保留来源、发送及阅读时间，审计日志使用事件操作者与发生时间，任务记录首次提交人 |
| 数据接入 | 文件夹、文件、数据源、接口、在线文档、同步计划、原始表 | 来源活动、内容版本、在线文档同步历史和原始表引用保留发生或创建事实 |
| Pipeline | 管道草稿及部署指针 | 部署版本按发布时间与发布人读取，质量问题按所属运行追溯执行人 |
| 数据集 | 目录和对象映射 | 定义版本记录发布人，读取记录保留发起人和执行状态 |
| 对象类型 | 类型定义 | 类型版本及引用记录保存当次创建信息 |
| AIP | LLM 提供商 | 模型调用不保存业务行或密钥明文 |

数据接入、管道、数据集和对象类型的审计字段随业务表创建，列表与详情统一从 `audit` 读取创建和修改信息。身份目录记录本地信息的修改人，角色成员记录授权人。任务通过 `audit` 展示首次提交人，`updatedAt` 表示任务状态变化时间。版本和运行表以实际发布时间、开始时间生成创建时间。

变更数据接入配置时按受控资源和操作编码写入日志，手动同步与恢复区别于配置修改。定时同步使用运行记录，不能将执行任务所借用的权限主体写成人工操作人。原始表、数据集及对象类型的关联仍按模块服务契约维护，禁止为了查姓名跨模块关联身份表。
