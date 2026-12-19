package io.ontoaxis.logic.service.impl;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.logic.dto.LogicArgumentDTO;
import io.ontoaxis.logic.enums.LogicArgumentKind;
import io.ontoaxis.logic.enums.LogicOperator;
import io.ontoaxis.logic.enums.LogicValueType;
import io.ontoaxis.object.dto.ObjectQueryDTO;
import io.ontoaxis.object.enums.ObjectAggregateOperator;
import io.ontoaxis.object.service.ObjectSetReader;

/**
 * 将对象集合计算块编译为受限查询。类型、属性和聚合方法只由函数定义指定， 调用方仅提供查询条件，明细始终留在对象模块。
 *
 * @param input 绑定的集合输入
 * @param typeId 已发布对象类型标识
 * @param dimensions 分组维度，无分组时仅统计对象数
 * @param operator 聚合方法
 * @param measure 数值属性，计数时为空
 * @author 乌草坡
 * @since 0.1.0
 */
record LogicSetOperation(String input, String typeId, List<String> dimensions, ObjectAggregateOperator operator,
		String measure) {

	/**
	 * @param op 受支持的集合运算
	 * @param args 集合引用及固定文本参数
	 * @param types 已声明的集合输入
	 * @param budget 单次执行预算
	 * @return 固定查询计划
	 */
	static LogicSetOperation compile(LogicOperator op, List<LogicArgumentDTO> args, Map<String, String> types,
			LogicBudget budget) {
		if (args.size() != op.arity() || args.getFirst() == null
				|| !LogicArgumentKind.REF.name().equals(args.getFirst().kind())
				|| !types.containsKey(args.getFirst().value()))
			throw invalid("请引用已声明的对象集合，并提供全部运算参数");
		String name = args.getFirst().value();
		if (op == LogicOperator.SET_COUNT)
			return new LogicSetOperation(name, types.get(name), List.of(), ObjectAggregateOperator.COUNT, "");
		for (LogicArgumentDTO arg : args.subList(1, args.size())) {
			if (arg == null || !"STRING".equals(arg.kind()) || arg.value() == null || arg.value().length() > 64)
				throw invalid("分组、聚合方式和度量须为固定文本");
			budget.consume(arg.value().length());
		}
		List<String> dimensions = args.subList(1, args.size() - 2).stream().map(LogicArgumentDTO::value).toList();
		try {
			ObjectAggregateOperator operator = ObjectAggregateOperator.valueOf(args.get(args.size() - 2).value());
			return new LogicSetOperation(name, types.get(name), dimensions, operator, args.getLast().value());
		}
		catch (IllegalArgumentException ex) {
			throw new BusinessException(422, "LOGIC_INVALID", "不支持的对象集合聚合方式", ex);
		}
	}

	/**
	 * @return 固定分组对应的结果类型
	 */
	LogicValueType type() {
		return switch (this.dimensions.size()) {
			case 0 -> LogicValueType.NUMBER;
			case 1 -> LogicValueType.AGGREGATION_2D;
			default -> LogicValueType.AGGREGATION_3D;
		};
	}

	/**
	 * 发布或绑定时只查类型及属性，执行时由对象模块在统计事务内重验。
	 * @param reader 对象服务
	 * @param actor 当前执行人
	 */
	void validate(ObjectSetReader reader, AuthenticatedIdentity actor) {
		if (this.dimensions.isEmpty())
			reader.validateFilters(actor, this.typeId, List.of());
		else
			reader.validateAggregation(actor, this.typeId, this.dimensions, this.operator, this.measure);
	}

	/**
	 * @param reader 对象服务
	 * @param actor 当前执行人
	 * @param query 已绑定的查询范围
	 * @param budget 当前调用的预算
	 * @return 分页前的计数或分组
	 */
	LogicValue execute(ObjectSetReader reader, AuthenticatedIdentity actor, ObjectQueryDTO query, LogicBudget budget) {
		if (this.dimensions.isEmpty())
			return LogicValue.number(BigDecimal.valueOf(reader.countQuery(actor, this.typeId, query)));
		return LogicValue.fromObjects(
				reader.aggregate(actor, this.typeId, query, this.dimensions, this.operator, this.measure), type(),
				budget);
	}

	/**
	 * @param reason 不含业务值的原因
	 * @return 无效定义
	 */
	private static BusinessException invalid(String reason) {
		return new BusinessException(422, "LOGIC_INVALID", reason);
	}
}
