package io.ontoaxis.object.service.impl;

import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.util.SafeLogger;
import io.ontoaxis.dataset.dto.DatasetColumnDTO;
import io.ontoaxis.dataset.service.DatasetService;
import io.ontoaxis.object.dto.LinkDefinitionDTO;
import io.ontoaxis.object.dto.LinkMappingDTO;
import io.ontoaxis.object.dto.ObjectPropertyDTO;
import io.ontoaxis.object.dto.ObjectTypeDefinitionDTO;
import io.ontoaxis.object.repository.impl.JooqObjectTypeRepository;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;
import org.springframework.stereotype.Service;

/**
 * 校验端点主键和外键类型并解析关系数据集的列映射。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Service
public class LinkMappingService {

	private static final SafeLogger LOG = SafeLogger.getLogger(LinkMappingService.class);

	private static final Pattern CODE = Pattern.compile("[A-Za-z][A-Za-z0-9_]{0,63}");

	private final JooqObjectTypeRepository jooqObjectTypeRepository;

	private final DatasetService datasetService;

	/**
	 * 使用已发布的对象和数据集模型。
	 * @param jooqObjectTypeRepository 对象类型模型仓储
	 * @param datasetService 数据集读取和版本保留契约
	 */
	public LinkMappingService(JooqObjectTypeRepository jooqObjectTypeRepository, DatasetService datasetService) {
		this.jooqObjectTypeRepository = jooqObjectTypeRepository;
		this.datasetService = datasetService;
	}

	/**
	 * 在发布和实际匹配时重新解析属性，禁止依赖已隐藏或不存在的列。
	 * @param actor 可信入口解析的负责人
	 * @param definition 实际生效的双向定义及映射
	 * @return 可执行的关系映射
	 */
	public LinkMappingDTO resolve(AuthenticatedIdentity actor, LinkDefinitionDTO definition) {
		var source = endpoint(actor, definition.sourceTypeId());
		var target = endpoint(actor, definition.targetTypeId());
		return resolve(actor, definition, source, target);
	}

	/** 对动作已经核验过权限的两个端点复用模型校验。 */
	LinkMappingDTO resolve(AuthenticatedIdentity actor, LinkDefinitionDTO definition, ObjectTypeDefinitionDTO source,
			ObjectTypeDefinitionDTO target) {
		var sourceKey = property(source, source.identity().getFirst());
		var targetKey = property(target, target.identity().getFirst());
		Set<String> names = new HashSet<>();
		definition.attributes().forEach((key, column) -> {
			if (!CODE.matcher(key).matches() || !names.add(key.toLowerCase(Locale.ROOT)) || column == null
					|| column.isBlank() || column.length() > 255)
				throw invalid("请检查关联属性名称及其来源");
		});
		if ("DATASET".equals(definition.mode())) {
			if (!"MANY_TO_MANY".equals(definition.cardinality()) || definition.datasetId().isBlank()
					|| definition.revision() < 1 || definition.sourceField().equals(definition.targetField()))
				throw invalid("多对多关系需要已发布的关联数据集及两个不同的端点列");
			var columns = datasetService.columns(actor, definition.datasetId(), definition.revision());
			PropertyValues.checkColumn(sourceKey, column(columns, definition.sourceField()));
			PropertyValues.checkColumn(targetKey, column(columns, definition.targetField()));
			for (var name : definition.attributes().values())
				column(columns, name);
			return new LinkMappingDTO(sourceKey, targetKey, List.copyOf(columns));
		}
		if (!"FOREIGN_KEY".equals(definition.mode())
				|| !Set.of("ONE_TO_ONE", "ONE_TO_MANY", "MANY_TO_ONE").contains(definition.cardinality())
				|| !definition.datasetId().isEmpty() || definition.revision() != 0)
			throw invalid("请检查外键关联的基数及来源");
		boolean reverse = "ONE_TO_MANY".equals(definition.cardinality());
		var foreignType = reverse ? target : source;
		var primary = reverse ? sourceKey : targetKey;
		var foreign = property(foreignType, reverse ? definition.targetField() : definition.sourceField());
		boolean reference = "REFERENCE".equals(foreign.type())
				&& foreign.referenceTypeId().equals(reverse ? definition.sourceTypeId() : definition.targetTypeId());
		if (!primary.code().equals(reverse ? definition.sourceField() : definition.targetField())
				|| !(primary.type().equals(foreign.type()) || reference))
			throw invalid("主键与外键的属性类型或引用目标不匹配");
		for (var name : definition.attributes().values())
			property(foreignType, name);
		return new LinkMappingDTO(sourceKey, targetKey, List.of());
	}

	/**
	 * 核对负责人及端点当前可见性。
	 * @param actor 可信入口解析的负责人
	 * @param id 类型标识
	 * @return 有效端点模型
	 */
	private ObjectTypeDefinitionDTO endpoint(AuthenticatedIdentity actor, String id) {
		var summary = jooqObjectTypeRepository.loadTypeSummary(actor, id);
		if ("HIDDEN".equals(summary.visibility()))
			throw invalid("关联端点已隐藏");
		return jooqObjectTypeRepository.definition(summary, 0);
	}

	/**
	 * 仅解析当前模型允许展示的属性。
	 * @param type 当前对象模型
	 * @param name 要求存在的属性或列名
	 * @return 可用属性
	 */
	private ObjectPropertyDTO property(ObjectTypeDefinitionDTO type, String name) {
		return type.properties()
			.stream()
			.filter(p -> p.code().equals(name) && !"HIDDEN".equals(p.display()))
			.findFirst()
			.orElseThrow(() -> invalid("请检查关联属性是否可用"));
	}

	/**
	 * 使用固定版本的精确列名查找来源。
	 * @param columns 已发布的数据集列
	 * @param name 要求存在的属性或列名
	 * @return 已验证的来源列
	 */
	private DatasetColumnDTO column(List<DatasetColumnDTO> columns, String name) {
		return columns.stream()
			.filter(c -> c.name().equals(name))
			.findFirst()
			.orElseThrow(() -> invalid("请检查关系数据集的输出列"));
	}

	/**
	 * 拒绝非法映射，仅记录可公开的原因。
	 * @param reason 可公开的拒绝原因
	 * @return 供调用方处理的校验异常
	 */
	private BusinessException invalid(String reason) {
		LOG.warn("拒绝关联映射 reason={}", reason);
		return new BusinessException(422, "INVALID_LINK_MAPPING", reason);
	}

}
