package io.ontoaxis.object.service.impl;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;

import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.object.dto.OntologyEditDTO;

/**
 * 一轮同步调用的乐观快照。负责人范围的事件序号与对象及关联变更同事务更新。 每次短事务先比较正式版本，再重放前序动作，模型请求期间不保留事务或锁。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
final class OntologySnapshot {

	private static final ScopedValue<OntologySnapshot> ACTIVE = ScopedValue.newInstance();

	private static final ScopedValue<UUID> REPLAY_ID = ScopedValue.newInstance();

	private final List<UUID> entityIds = new ArrayList<>();

	private final AuthenticatedIdentity owner;

	private final Thread thread = Thread.currentThread();

	private List<OntologyEditDTO> edits = List.of();

	private Long version;

	private int queries;

	/** 同一动作在各次回滚事务中使用同一内部主键，保证排序相同的分页记录位置不变。 */
	<T> T replay(int step, Supplier<T> mutation) {
		if (this.entityIds.size() == step)
			this.entityIds.add(UUID.randomUUID());
		return ScopedValue.where(REPLAY_ID, this.entityIds.get(step)).call(mutation::get);
	}

	/** 仅重放使用场景内的随机标识。正式提交独立分配新标识。 */
	static UUID newEntityId() {
		return REPLAY_ID.isBound() ? REPLAY_ID.get() : UUID.randomUUID();
	}

	private OntologySnapshot(AuthenticatedIdentity owner) {
		this.owner = owner;
	}

	/** 嵌套函数共享外层测试状态，禁止换人或并发使用可变的步骤序列。 */
	static OntologySnapshot current(AuthenticatedIdentity actor) {
		if (!ACTIVE.isBound())
			return null;
		OntologySnapshot snapshot = ACTIVE.get();
		if (snapshot.thread != Thread.currentThread() || !snapshot.owner.issuer().equals(actor.issuer())
				|| !snapshot.owner.subject().equals(actor.subject()))
			throw new BusinessException(403, "ONTOLOGY_SCOPE", "无法跨主体或线程使用本体场景");
		return snapshot;
	}

	/** 作用域随同步调用结束释放，异常退出也不会污染下一条用例。 */
	static <T> T isolated(AuthenticatedIdentity actor, Supplier<T> work) {
		if (current(actor) != null)
			return work.get();
		return ScopedValue.where(ACTIVE, new OntologySnapshot(actor)).call(work::get);
	}

	/** 只接受在前序动作上继续追加的已验证试算。 */
	void stage(List<OntologyEditDTO> next) {
		if (next.size() < this.edits.size() || !next.subList(0, this.edits.size()).equals(this.edits))
			throw new BusinessException(409, "ONTOLOGY_SCOPE", "当前场景的前序动作已变化");
		this.edits = List.copyOf(next);
	}

	/** 限制模型和集合查询触发的重放总量。 */
	List<OntologyEditDTO> forQuery() {
		if (++this.queries > 256)
			throw new BusinessException(422, "ONTOLOGY_QUERY_LIMIT", "单次场景查询次数过多，请减少步骤或集合");
		return this.edits;
	}

	/** 仅在正式数据上比较，临时动作增加的事件号随事务回滚。 */
	void observe(long current) {
		if (this.version != null && this.version != current)
			throw changed();
		this.version = current;
	}

	/**
	 * @return 首次读取时的版本
	 */
	Long version() {
		return this.version;
	}

	/**
	 * @return 并发变更不能和原快照合并
	 */
	static BusinessException changed() {
		return new BusinessException(409, "ONTOLOGY_SNAPSHOT_CHANGED", "模拟期间本体数据已变化，请重新运行");
	}

}
