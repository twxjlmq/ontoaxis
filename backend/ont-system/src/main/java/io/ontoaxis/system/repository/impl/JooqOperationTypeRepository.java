package io.ontoaxis.system.repository.impl;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import io.ontoaxis.platform.repository.jooq.AbstractJooqRepository;
import io.ontoaxis.platform.web.AccessPage;
import io.ontoaxis.platform.web.BusinessException;
import io.ontoaxis.system.model.OperationTypeModel;
import io.ontoaxis.system.repository.OperationTypeRepository;
import org.jooq.Condition;
import org.jooq.DSLContext;
import org.jooq.Record;

import static io.ontoaxis.system.jooq.Tables.ONT_MENU_OPERATION;
import static io.ontoaxis.system.jooq.Tables.ONT_OPERATION_TYPE;

/**
 * 使用生成表对象保存统一操作类型，查询和候选总量有界。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public class JooqOperationTypeRepository extends AbstractJooqRepository implements OperationTypeRepository {

	/**
	 * 分页查询操作类型目录。
	 * @param dslContext 可缺省数据库上下文
	 */
	public JooqOperationTypeRepository(Optional<DSLContext> dslContext) {
		super(dslContext, () -> new BusinessException(503, "OPERATION_TYPE_UNAVAILABLE", "操作类型服务暂不可用，请配置业务数据库"));
	}

	@Override
	public AccessPage<OperationTypeModel> findTypes(String query, int page, int pageSize) {
		Condition condition = ONT_OPERATION_TYPE.CODE.containsIgnoreCase(query)
			.or(ONT_OPERATION_TYPE.NAME.containsIgnoreCase(query));
		long total = requireDslContext().selectCount()
			.from(ONT_OPERATION_TYPE)
			.where(condition)
			.fetchOne(0, Long.class);
		List<OperationTypeModel> items = requireDslContext().selectFrom(ONT_OPERATION_TYPE)
			.where(condition)
			.orderBy(ONT_OPERATION_TYPE.SORT_ORDER, ONT_OPERATION_TYPE.CODE)
			.limit(pageSize)
			.offset((page - 1) * pageSize)
			.fetch(this::mapType);
		return new AccessPage<>(items, total);
	}

	@Override
	public List<OperationTypeModel> findAll() {
		List<OperationTypeModel> result = requireDslContext().selectFrom(ONT_OPERATION_TYPE)
			.orderBy(ONT_OPERATION_TYPE.SORT_ORDER, ONT_OPERATION_TYPE.CODE)
			.limit(501)
			.fetch(this::mapType);
		if (result.size() > 500) {
			throw new BusinessException(503, "OPERATION_TYPE_LIMIT", "操作类型目录超出上限");
		}
		return result;
	}

	@Override
	public Optional<OperationTypeModel> findById(String id) {
		return requireDslContext().selectFrom(ONT_OPERATION_TYPE)
			.where(ONT_OPERATION_TYPE.ID.eq(UUID.fromString(id)))
			.fetchOptional(this::mapType);
	}

	@Override
	public java.util.Map<String, OperationTypeModel> findByIds(java.util.Set<String> ids) {
		if (ids.size() > 50) {
			throw new IllegalArgumentException("操作类型数量超出上限");
		}
		return requireDslContext().selectFrom(ONT_OPERATION_TYPE)
			.where(ONT_OPERATION_TYPE.ID.in(ids.stream().map(UUID::fromString).toList()))
			.fetch(this::mapType)
			.stream()
			.collect(java.util.stream.Collectors.toUnmodifiableMap(OperationTypeModel::id,
					java.util.function.Function.identity()));
	}

	@Override
	public boolean existsCode(String code) {
		return requireDslContext().fetchExists(ONT_OPERATION_TYPE, ONT_OPERATION_TYPE.CODE.eq(code));
	}

	@Override
	public void insert(OperationTypeModel type) {
		requireDslContext().insertInto(ONT_OPERATION_TYPE)
			.set(ONT_OPERATION_TYPE.ID, UUID.fromString(type.id()))
			.set(ONT_OPERATION_TYPE.CODE, type.code())
			.set(ONT_OPERATION_TYPE.NAME, type.name())
			.set(ONT_OPERATION_TYPE.DESCRIPTION, type.description())
			.set(ONT_OPERATION_TYPE.BUILTIN, type.builtin())
			.set(ONT_OPERATION_TYPE.ENABLED, type.enabled())
			.set(ONT_OPERATION_TYPE.SORT_ORDER, type.sortOrder())
			.set(ONT_OPERATION_TYPE.VERSION, type.version())
			.execute();
	}

	@Override
	public boolean update(OperationTypeModel type, int expectedVersion) {
		return requireDslContext().update(ONT_OPERATION_TYPE)
			.set(ONT_OPERATION_TYPE.NAME, type.name())
			.set(ONT_OPERATION_TYPE.DESCRIPTION, type.description())
			.set(ONT_OPERATION_TYPE.ENABLED, type.enabled())
			.set(ONT_OPERATION_TYPE.SORT_ORDER, type.sortOrder())
			.set(ONT_OPERATION_TYPE.VERSION, type.version())
			.where(ONT_OPERATION_TYPE.ID.eq(UUID.fromString(type.id()))
				.and(ONT_OPERATION_TYPE.VERSION.eq(expectedVersion)))
			.execute() == 1;
	}

	@Override
	public boolean isReferenced(String id) {
		return requireDslContext().fetchExists(ONT_MENU_OPERATION,
				ONT_MENU_OPERATION.OPERATION_TYPE_ID.eq(UUID.fromString(id)));
	}

	@Override
	public boolean delete(String id) {
		return requireDslContext().deleteFrom(ONT_OPERATION_TYPE)
			.where(ONT_OPERATION_TYPE.ID.eq(UUID.fromString(id)))
			.execute() == 1;
	}

	/**
	 * 转换目录记录。
	 * @param row 类型记录
	 * @return 不可变业务投影
	 */
	private OperationTypeModel mapType(Record row) {
		return new OperationTypeModel(row.get(ONT_OPERATION_TYPE.ID).toString(), row.get(ONT_OPERATION_TYPE.CODE),
				row.get(ONT_OPERATION_TYPE.NAME), row.get(ONT_OPERATION_TYPE.DESCRIPTION),
				row.get(ONT_OPERATION_TYPE.BUILTIN), row.get(ONT_OPERATION_TYPE.ENABLED),
				row.get(ONT_OPERATION_TYPE.SORT_ORDER), row.get(ONT_OPERATION_TYPE.VERSION));
	}

}
