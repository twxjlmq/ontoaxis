package io.ontoaxis.core.audit;

import io.ontoaxis.core.entity.AbstractRecordCreatorEntity;
import io.ontoaxis.core.entity.AbstractRecordEntity;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;

/**
 * 将用例传入的可信身份写入实体。时间由 Hibernate 生成，内部无身份操作不借用负责人。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public abstract class RecordAuditUtils {

	private RecordAuditUtils() {
	}

	/**
	 * @param actor 可信身份
	 * @return 兼容现有 JPA 记录列的主体标识，过长时不截断以免混淆不同主体
	 */
	public static String actorId(AuthenticatedIdentity actor) {
		String id = actor == null ? null : actor.subject();
		return id == null || id.isBlank() || id.codePointCount(0, id.length()) > 50 ? null : id;
	}

	/**
	 * @param row 新增记录
	 * @param actor 可信操作者，系统操作可为空
	 */
	public static void created(AbstractRecordCreatorEntity row, AuthenticatedIdentity actor) {
		row.setCreatorId(actorId(actor));
		row.setCreator(actor == null ? null : actor.recordName());
		if (row instanceof AbstractRecordEntity mutable) {
			updated(mutable, actor);
		}
	}

	/**
	 * @param row 已存在的可编辑记录
	 * @param actor 本次变更人，无身份时清除旧修改人，保留创建人
	 */
	public static void updated(AbstractRecordEntity row, AuthenticatedIdentity actor) {
		row.setUpdaterId(actorId(actor));
		row.setUpdater(actor == null ? null : actor.recordName());
	}

}
