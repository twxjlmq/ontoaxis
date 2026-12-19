package io.ontoaxis.object.service.impl;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.util.SafeLogger;
import io.ontoaxis.dataset.dto.DatasetColumnDTO;
import io.ontoaxis.dataset.dto.DatasetQueryDTO;
import io.ontoaxis.dataset.service.DatasetService;
import io.ontoaxis.object.dto.ObjectMappingPreviewDTO;
import io.ontoaxis.object.dto.ObjectPropertyDTO;
import io.ontoaxis.object.dto.ObjectTypeDefinitionDTO;
import org.springframework.stereotype.Service;

/**
 * 固定一个已发布的数据集定义，先验证属性契约，再将有界样例转换为展示行。只返回属性和问题位置，不写入实例。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Service
public class ObjectMappingService {

	private static final SafeLogger LOG = SafeLogger.getLogger(ObjectMappingService.class);

	private final DatasetService datasets;

	public ObjectMappingService(DatasetService datasets) {
		this.datasets = datasets;
	}

	/**
	 * 预览和保存使用同一套映射校验。类型的主键用于识别业务对象，不预设内部存储标识。
	 * @param actor 当前入口已授权的负责人
	 * @param definition 已通过基本结构和引用校验的类型定义
	 * @return 固定列序的试跑结果及生成的属性模式
	 */
	public ObjectMappingPreviewDTO preview(AuthenticatedIdentity actor, ObjectTypeDefinitionDTO definition) {
		boolean bound = !definition.datasetId().isEmpty();
		if ((bound && definition.revision() < 1) || (!bound && definition.revision() != 0))
			throw invalid("请选择已发布的数据集版本");
		List<DatasetColumnDTO> columns = bound
				? this.datasets.columns(actor, definition.datasetId(), definition.revision()) : List.of();
		var fields = definition.properties().stream().map(ObjectPropertyDTO::code).toList();
		var keys = definition.identity();
		if (fields.isEmpty() || !fields.contains(definition.titleProperty()))
			throw invalid("请选择显示标题属性");
		if (keys.size() != 1 || !fields.contains(keys.getFirst()))
			throw invalid("请指定一个有效的主键属性");
		List<Integer> positions = positions(definition, columns);
		String schema = ObjectSchema.render(definition);
		if (!bound)
			return new ObjectMappingPreviewDTO(fields, List.of(), List.of(), false, Instant.now(), schema);
		LOG.debug("开始试跑对象映射 datasetId={} revision={} properties={}", definition.datasetId(), definition.revision(),
				fields.size());
		var sample = this.datasets.read(actor, definition.datasetId(),
				new DatasetQueryDTO(definition.revision(), "", "", 20, UUID.randomUUID().toString(), ""));
		List<String> issues = new ArrayList<>(sample.issues());
		List<List<String>> rows = new ArrayList<>();
		Set<String> identities = new HashSet<>();
		int keyColumn = fields.indexOf(keys.getFirst());
		for (var row : sample.rows()) {
			if (row.size() != columns.size())
				throw invalid("数据集实际列数与已发布定义不符");
			int line = rows.size() + 1;
			var output = new ArrayList<String>();
			for (int index = 0; index < fields.size(); index++) {
				int pos = positions.get(index);
				var p = definition.properties().get(index);
				try {
					output.add(mappedValue(p, row, pos));
				}
				catch (BusinessException failure) {
					issues.add("第 " + line + " 行 · " + failure.getMessage());
					output.add(null);
				}
			}
			String key = output.get(keyColumn);
			if (key != null && !identities.add(key))
				issues.add("第 " + line + " 行 · 主键 " + keys.getFirst() + " 重复");
			rows.add(Collections.unmodifiableList(output));
		}
		LOG.info("对象映射试跑完成 runId={} rows={} issues={} truncated={}", sample.id(), rows.size(), issues.size(),
				sample.truncated());
		return new ObjectMappingPreviewDTO(fields, List.copyOf(rows), List.copyOf(issues), sample.truncated(),
				sample.startedAt(), schema);
	}

	/**
	 * 试跑与全量同步按同一发布列序匹配字段。
	 * @param definition 类型定义
	 * @param columns 有序发布列
	 * @return 与属性一一对应的列位置，负数表示非来源属性
	 */
	List<Integer> positions(ObjectTypeDefinitionDTO definition, List<DatasetColumnDTO> columns) {
		return definition.properties().stream().map(property -> {
			boolean isIdentity = definition.identity().contains(property.code());
			boolean isTitle = definition.titleProperty().equals(property.code());
			boolean hasDataset = !definition.datasetId().isEmpty();
			return position(property, columns, isIdentity, isTitle, hasDataset);
		}).toList();
	}

	/**
	 * 预览与实际同步共用默认值、必填和规范化规则。
	 * @param property 待校验的属性
	 * @param row 按发布列序返回的一行
	 * @param position 来源列位置，非来源属性为负数
	 * @return 规范化后的文本或空值
	 * @throws BusinessException 必填来源值缺失或值不符合属性定义
	 */
	static String mappedValue(ObjectPropertyDTO property, List<String> row, int position) {
		String value = position < 0 ? null : row.get(position);
		if (value == null && !property.defaultValue().isEmpty())
			value = property.defaultValue();
		if (position >= 0 && property.required() && (value == null || value.isBlank()))
			throw PropertyValues.invalid(property, "必填值为空");
		return PropertyValues.normalize(property, value);
	}

	private int position(ObjectPropertyDTO p, List<DatasetColumnDTO> columns, boolean key, boolean title,
			boolean bound) {
		if ((key || title) && "HIDDEN".equals(p.display()))
			throw PropertyValues.invalid(p, "主键和标题键不能隐藏");
		if (key && ("DECIMAL".equals(p.type()) || "REFERENCE".equals(p.type())))
			throw PropertyValues.invalid(p, "小数或对象引用不能用作主键");
		if (key && (!p.required() || !p.defaultValue().isEmpty() || !(bound ? "DATASET" : "ACTION").equals(p.source())))
			throw PropertyValues.invalid(p, "主键须必填且无默认值，来源应与类型绑定一致");
		if ("ENUM".equals(p.type())) {
			if (p.options().isEmpty() || p.options().stream().anyMatch(String::isBlank)
					|| new HashSet<>(p.options()).size() != p.options().size())
				throw PropertyValues.invalid(p, "填写非空且不重复的枚举选项");
		}
		else if (!p.options().isEmpty())
			throw PropertyValues.invalid(p, "只有枚举可配置选项");
		boolean reference = "REFERENCE".equals(p.type());
		if (reference ? p.referenceTypeId().isBlank() || !p.defaultValue().isEmpty() : !p.referenceTypeId().isEmpty())
			throw PropertyValues.invalid(p, "引用属性需指定目标类型且不支持默认值");
		if ("DECIMAL".equals(p.type())) {
			if (p.precision() < 1 || p.precision() > 38 || p.scale() < 0 || p.scale() > p.precision())
				throw PropertyValues.invalid(p, "精度须在 1 至 38 之间，小数位不能大于精度");
		}
		else if (p.precision() != 0 || p.scale() != 0)
			throw PropertyValues.invalid(p, "只有小数可配置精度");
		boolean display = switch (p.display()) {
			case "NUMBER" -> Set.of("INTEGER", "DECIMAL").contains(p.type());
			case "DATE" -> Set.of("DATE", "DATETIME").contains(p.type());
			case "BADGE" -> Set.of("ENUM", "BOOLEAN", "STRING").contains(p.type());
			case "TEXT", "HIDDEN" -> true;
			default -> false;
		};
		if (!display)
			throw PropertyValues.invalid(p, "展示方式不适用于此属性");
		if (!"DATASET".equals(p.source())) {
			if (!p.field().isEmpty())
				throw PropertyValues.invalid(p, "动作或规则拥有的属性不能接收来源字段");
			return -1;
		}
		for (int index = 0; index < columns.size(); index++) {
			var column = columns.get(index);
			if (column.name().equals(p.field())) {
				PropertyValues.checkColumn(p, column);
				return index;
			}
		}
		throw PropertyValues.invalid(p, "请选择有效的数据集字段");
	}

	private BusinessException invalid(String message) {
		return new BusinessException(422, "INVALID_OBJECT_MAPPING", message);
	}

}
