# ADR-0017：授权增量命令、明确持久化职责与String ID

- 日期：2026-12-05
- 状态：已确认，细化ADR-0016的授权提交与接口ID规则。

访问管理仓储按角色、权限、主体角色关联、角色权限关联、外部身份引用和成功审计职责拆分；Service保留鉴权、事务及跨仓储编排，bootstrap复用同一持久化实现，事务锁作为单独设施。

手写公开ID统一String，数据库仍uuid，只在jOOQ实现内转换校验。

角色权限页面提交新增/撤销差量，一次事务完成。grant/revoke/change无需客户端版本且幂等；真实权限变化递增服务器角色版本，显式replace仍需CAS以避免覆盖增量。成员增量继续不推进角色版本。

详细解释和当前审计范围见[持久化说明](../design/access-persistence.md)。

审计归属后续由[ADR-0018](0018-unified-operation-audit.md)细化替代：access保留业务适配服务，统一审计设施与表归system所有。
