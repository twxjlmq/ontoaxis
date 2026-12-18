package io.ontoaxis.core.repository.jooq;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

import io.ontoaxis.core.dto.RecordAuditDTO;
import io.ontoaxis.core.exception.BusinessException;
import org.jooq.DSLContext;
import org.jooq.Record;

/**
 * 统一jOOQ持久化设施的上下文取得、可用性检查与规范UUID转换。
 * <p>
 * 上下文由模块配置注入并参加Spring事务；本类不创建连接、不关闭上下文、不启动事务，
 * 不持有业务表或实现CRUD。子类提供缺少数据库时的异常策略，并显式决定哪些查询可返回空结果。
 * </p>
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public abstract class AbstractJooqRepository {

	private final Optional<DSLContext> dslContext;

	private final Supplier<? extends RuntimeException> databaseUnavailableExceptionSupplier;

	/**
	 * 保存可缺省数据库及模块自身的失败策略，不提前创建异常。
	 * @param dslContext 由Spring配置注入的可缺省事务上下文
	 * @param databaseUnavailableExceptionSupplier 实际要求数据库但缺少时的非空异常工厂
	 * @throws NullPointerException 上下文容器或异常工厂为空
	 */
	protected AbstractJooqRepository(Optional<DSLContext> dslContext,
			Supplier<? extends RuntimeException> databaseUnavailableExceptionSupplier) {
		this.dslContext = Objects.requireNonNull(dslContext, "数据库上下文容器不能为空");
		this.databaseUnavailableExceptionSupplier = Objects.requireNonNull(databaseUnavailableExceptionSupplier,
				"数据库不可用异常工厂不能为空");
	}

	/**
	 * 保存必须存在的数据库上下文，适用于仅在数据库装配后创建的仓储。
	 * @param dslContext 非空且由Spring管理的事务上下文
	 * @throws NullPointerException 必需上下文为空
	 */
	protected AbstractJooqRepository(DSLContext dslContext) {
		this(Optional.of(Objects.requireNonNull(dslContext, "必需数据库上下文不能为空")),
				() -> new IllegalStateException("必需数据库上下文不可用"));
	}

	/**
	 * 获取注入的上下文，缺少时按子类构造策略拒绝，不隐式回落到其他数据库。
	 * @return 注入的同一上下文实例
	 * @throws RuntimeException 缺少上下文时由模块策略产生的异常
	 */
	protected final DSLContext requireDslContext() {
		return this.dslContext.orElseThrow(this.databaseUnavailableExceptionSupplier);
	}

	/**
	 * 判断是否装配上下文，不执行数据库连接或健康检查。
	 * @return 已装配上下文时为true，不代表数据库网络健康
	 */
	protected final boolean hasDslContext() {
		return this.dslContext.isPresent();
	}

	/**
	 * 仅在数据库边界将规范字符串转换为UUID，拒绝JDK允许的宽松短格式。
	 * @param id 公开字符串标识，允许规范大小写
	 * @return 与输入规范表示对应的UUID
	 * @throws BusinessException 标识为空、格式无效或不是规范UUID表示时返回400/INVALID_ID
	 */
	protected final UUID parseUuid(String id) {
		try {
			if (id == null || id.isBlank()) {
				throw new IllegalArgumentException();
			}
			UUID identifier = UUID.fromString(id);
			if (!identifier.toString().equalsIgnoreCase(id)) {
				throw new IllegalArgumentException();
			}
			return identifier;
		}
		catch (IllegalArgumentException exception) {
			throw new BusinessException(400, "INVALID_ID", "标识必须为UUID");
		}
	}

	/**
	 * @param row 投影了创建与修改字段的业务记录
	 * @return 保留历史空值的审计信息
	 */
	protected static RecordAuditDTO recordAudit(Record row) {
		return new RecordAuditDTO(row.get("creator_id", String.class), row.get("creator", String.class),
				auditTime(row, "create_time"), row.get("updater_id", String.class), row.get("updater", String.class),
				auditTime(row, "update_time"));
	}

	/**
	 * @param row 不可变版本或运行记录
	 * @return 创建者及实际时间
	 */
	protected static RecordAuditDTO creationAudit(Record row) {
		return new RecordAuditDTO(row.get("creator_id", String.class), row.get("creator", String.class),
				auditTime(row, "create_time"), null, null, null);
	}

	private static Instant auditTime(Record row, String name) {
		OffsetDateTime value = row.get(name, OffsetDateTime.class);
		return value == null ? null : value.toInstant();
	}

}
