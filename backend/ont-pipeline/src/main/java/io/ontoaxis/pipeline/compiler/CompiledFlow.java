package io.ontoaxis.pipeline.compiler;

import java.util.ArrayList;
import java.util.List;

import io.ontoaxis.dataconnection.dto.RawInputDTO;
import io.ontoaxis.pipeline.dto.FlowFieldDTO;
import io.ontoaxis.pipeline.dto.FlowInputDTO;
import io.ontoaxis.pipeline.dto.PipelinePlanDTO;
import io.ontoaxis.pipeline.dto.PipelineQueryDTO;

/**
 * 绑定一个执行主体及当前来源的短期计划。只持久化稳定输入标识。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public record CompiledFlow(List<FlowFieldDTO> fields, String sql, String readSql, List<String> parameters,
		List<RawInputDTO> sources, List<FlowFieldDTO> before, List<Gate> gates, boolean filter,
		ModelProjection inference) {

	/** 每项检查对应查询中的一个违规标记和一个全窗口命中数。 */
	public record Gate(String nodeId, String action) {
	}

	/** 校验下游筛选字段并绑定值，保持部署快照及原始参数不变。 */
	public CompiledFlow filtered(String field, String value) {
		return select(new PipelineQueryDTO(field, value, false, "", "", 0));
	}

	/**
	 * 以整数列限定增量窗口。空值行保留给同步端拒绝，禁止无声漏数。
	 * @param field 已发布的列名
	 * @param lowerBound 已提交游标，空串表示初次读取
	 * @return 参数绑定后的固定计划
	 */
	public CompiledFlow window(String field, String lowerBound) {
		if (this.inference != null && this.inference.targets().contains(field))
			throw RuleSql.invalid("模型输出不能作为游标");
		List<String> bindings = new ArrayList<>(this.parameters);
		RuleSql rules = new RuleSql(null, this.fields, bindings);
		var column = rules.find(field);
		RuleSql.choice(column.type().toUpperCase(java.util.Locale.ROOT), "BIGINT", "INTEGER", "TINYINT", "SMALLINT");
		if (lowerBound.isEmpty())
			return this;
		String condition = rules.filter("GE", column, lowerBound);
		String window = this.readSql + " WHERE (" + condition + " OR " + RuleSql.quote(column.name()) + " IS NULL)";
		return new CompiledFlow(this.fields, this.sql, window, List.copyOf(bindings), this.sources, this.before,
				this.gates, this.filter, this.inference);
	}

	/** 只对当前输出列执行操作，排除指定非空值时保留空值。排序先于查询行数限制。 */
	public CompiledFlow select(PipelineQueryDTO query) {
		if (this.inference != null && (this.inference.targets().contains(query.sortField())
				|| query.field() != null && this.inference.targets().contains(query.field())))
			throw RuleSql.invalid("模型结果在取数后生成，不能作为查询筛选或排序字段");
		List<String> bindings = new ArrayList<>(this.parameters);
		String sql = this.readSql;
		if (query.field() != null && !query.field().isEmpty()) {
			String condition = RuleSql.equality(this.fields, bindings, query.field(), query.value());
			sql += " WHERE " + (query.exclude() ? "(" + condition + ") IS NOT TRUE" : condition);
		}
		if (!query.sortField().isEmpty()) {
			String column = new RuleSql(null, this.fields, bindings).find(query.sortField()).name();
			String direction = RuleSql.choice(query.sortDirection(), "ASC", "DESC");
			sql += " ORDER BY " + RuleSql.quote(column) + " " + direction;
		}
		return new CompiledFlow(this.fields, this.sql, sql, List.copyOf(bindings), this.sources, this.before,
				this.gates, this.filter, this.inference);
	}

	/**
	 * @return 固定部署依赖，不含连接凭据。
	 */
	public List<FlowInputDTO> dependencies() {
		return this.sources.stream()
			.map(s -> new FlowInputDTO(s.sourceId(), s.tableId(), s.sourceVersion(), s.fingerprint()))
			.toList();
	}

	/** 将固定版本的计划绑定到稳定的输出节点。 */
	public PipelinePlanDTO plan(String id, long release, String name, String outputId) {
		return new PipelinePlanDTO(id, release, name, this.fields, this.sql, this.parameters, dependencies(), outputId);
	}
}
