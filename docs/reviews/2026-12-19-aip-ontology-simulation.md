# AIP Logic 本体编辑及评估复查

依据 [AIP 需求](../requirements/aip.md)、[功能对照](../design/aip-evals-checklist.md)、[事务及交付规则](../standards/verification.md) 和 [安全与性能要求](../standards/security-performance.md)。本次检查覆盖本体隔离、正式确认、实验分组、指标下钻及生成建议。

## 修复后通过

- 独立复审发现多个短事务之间可能读取不同版本。交付前在同一个可重复读事务按原始先后顺序重放，核对每次读取的版本及动作结果。模拟事务在任何写入前标记只回滚。正式提交单独重验权限和依赖，审批动作不生成提交凭据。确认凭据先于成功轨迹核定，容量超限不会再尝试覆盖已成功的轨迹。
- 将非法主键、属性及对象引用归为单例错误。错误断言、超长主键、有效样本相邻运行两轮，分别得到未通过、异常和通过。授权和固定版本失效仍中止。评估使用服务端模拟结果，伪造输出不能使本体场景通过。
- 已复核新旧实验记录。V132 仅保存模型引用与参数序号，旧行和常规运行默认空列表。按步骤分组仅汇总已加载的同次实验，旧记录不从名称推断参数。平均延迟按实际执行次数加权，用例通过率按每轮全部迭代判定。
- 试跑信息中完整变更 JSON 默认折叠。从本体编辑输出加入用例时不会预填对象快照。生成建议只接收指定字段和文字说明，严格核对返回结构，允许逐项编辑和选择，加入后仍需手动保存。

## 验证证据

- JDK 25、Maven 离线 package 定向执行对象动作、模拟、Logic、助手、评估、血缘、菜单和契约用例，共 147 项通过。AccessManagementTest 的 ontologySimulationLifecycle 使用 Spring 代理、MockMvc 和 Testcontainers PostgreSQL 18，经创建、修改、删除、建立和解除关联后检查对象、关联、动作、对象事件、图事件、游标及审批计数。覆盖读快照错误、末步不一致导致前序变更回滚、正式提交、幂等、重复确认及审批限制。
- pnpm --dir frontend generate:contract 和 check:contract 通过。build、format:frontend:check、test:web 通过，含应用和端到端类型检查及 9 项通用测试。构建仍有依赖 Sass 弃用告警。
- 以只读挂载生产构建的 Nginx 和 Chrome 运行 aip-evals、aip-logic、aip-logic-edits、agent-studio、lineage 共 47 项通过。折叠 JSON 后重建并复验前三组 27 项通过，两批有重叠。覆盖预览与取消、历史令牌失效、四轮对照、分组切换、零分展示、失败下钻、AI 草稿审核和原有窄屏切换。
- python scripts/check-boundaries.py、check-migrations.py、check-deployment-artifacts.py 和 git diff --check 通过。新增迁移只在临时数据库验证。

## 未验证与上线条件

浏览器采用模拟接口，模型测试使用受控响应，未连接外部模型或运行真实 Neo4j 集群。未执行全仓全量测试，也未在用户数据库执行迁移。部署先应用 V132。多实例需保证预览与提交命中同一实例，计划有效期五分钟。本次评审时尚未覆盖助手与嵌套查询，后续实现与复验见[共享场景评审](2026-12-19-aip-global-snapshot.md)。
