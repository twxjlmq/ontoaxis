package io.ontoaxis.object.service.impl;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.repository.UuidIdentifier;
import io.ontoaxis.object.dto.ActionRequestDTO;
import io.ontoaxis.object.dto.ActionResultDTO;
import io.ontoaxis.object.dto.LinkInstanceDTO;
import io.ontoaxis.object.dto.ObjectInstanceDTO;
import io.ontoaxis.object.dto.ObjectQueryDTO;
import io.ontoaxis.object.dto.ObjectSetStepDTO;

/**
 * 单次重放的步骤索引。只有显式步骤引用才会跟进场景内的最新版本，普通 UUID 始终保留调用方预期版本。 别名只在标识字段转换，属性值中的同名文本保持原样。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
final class OntologyScenario {

	private final List<ActionResultDTO> results = new ArrayList<>();

	private final Map<String, Long> versions = new HashMap<>();

	private final Map<String, String> objects = new HashMap<>();

	private final Map<String, String> links = new HashMap<>();

	/**
	 * @param request 输入步骤
	 * @param simulate 试算时独立分配临时命令标识，不能命中已有的正式执行记录
	 * @return 仅包含真实标识及版本的动作请求
	 */
	ActionRequestDTO resolve(ActionRequestDTO request, boolean simulate) {
		return resolve(request, simulate, 0);
	}

	/** 前置步骤由服务端确定，跨函数的输入必须明确给出当前场景版本。 */
	ActionRequestDTO resolve(ActionRequestDTO request, boolean simulate, int preparedSteps) {
		if (preparedSteps < 0 || preparedSteps > this.results.size() || !simulate && preparedSteps > 0)
			throw invalid();
		String source = objectId(request.objectId());
		String target = objectId(request.targetId());
		String link = resolveInstanceReference(request.linkId(), true);
		return new ActionRequestDTO(simulate ? UUID.randomUUID().toString() : request.requestId(), request.version(),
				source, version(request.objectId(), source, request.objectVersion(), preparedSteps), target,
				version(request.targetId(), target, request.targetVersion(), preparedSteps), link,
				version(request.linkId(), link, request.linkVersion(), preparedSteps), request.values());
	}

	/**
	 * 读取与动作使用相同的标识引用规则。
	 * @param reference 对象标识、步骤引用或空串
	 * @return 已解析的对象标识，无对象时为空串
	 */
	String objectId(String reference) {
		return resolveInstanceReference(reference, false);
	}

	/**
	 * 仅允许指定已执行的步骤，解除关联只能引用已建立的关联。
	 * @param reference 对象或关联的标识、步骤引用或空串
	 * @param link 是否读取关联标识
	 * @return 该步骤实际使用的标识
	 */
	private String resolveInstanceReference(String reference, boolean link) {
		if (reference.isEmpty())
			return "";
		if (!reference.startsWith("@")) {
			try {
				return UuidIdentifier.normalize(reference);
			}
			catch (BusinessException failure) {
				if (!"INVALID_ID".equals(failure.code()))
					throw failure;
				throw invalid();
			}
		}
		if (!reference.matches("@[1-9][0-9]?"))
			throw invalid();
		int index = Integer.parseInt(reference.substring(1)) - 1;
		if (index >= this.results.size())
			throw invalid();
		ActionResultDTO step = this.results.get(index);
		if (!link)
			return step.objectId();
		if (!this.links.containsKey(step.linkId()))
			throw invalid();
		return step.linkId();
	}

	/**
	 * 引用未执行的步骤或已解除的关联时拒绝执行。
	 * @param reference 调用方传入的标识或步骤引用
	 * @param id 解析后的真实标识
	 * @param expected 调用方预期的版本
	 * @param preparedSteps 预先执行的动作数
	 * @return 显式版本或步骤引用对应的场景版本
	 */
	private long version(String reference, String id, long expected, int preparedSteps) {
		if (!reference.startsWith("@"))
			return expected;
		Long current = this.versions.get(id);
		boolean prepared = Integer.parseInt(reference.substring(1)) <= preparedSteps;
		if (current == null || expected != (prepared ? current : 0L))
			throw invalid();
		return current;
	}

	/**
	 * @param effect 服务端动作效果
	 * @param request 已解析的命令
	 * @param result 真实事务结果
	 * @return 可跨事务比较的变更预览
	 */
	ActionResultDTO record(String effect, ActionRequestDTO request, ActionResultDTO result) {
		this.results.add(result);
		String reference = "@" + this.results.size();
		if ("CREATE".equals(effect))
			this.objects.put(result.objectId(), reference);
		if ("LINK".equals(effect)) {
			this.links.put(result.linkId(), reference);
			this.versions.put(result.linkId(), 1L);
		}
		if ("UNLINK".equals(effect))
			this.versions.remove(result.linkId());
		this.versions.put(result.objectId(), result.objectVersion());
		// 反向外键只更新目标对象，此时动作结果里的来源版本保持不变。
		if (!request.targetId().isEmpty() && result.objectVersion() == request.objectVersion()
				&& !result.before().equals(result.after()))
			this.versions.put(request.targetId(), request.targetVersion() + 1);
		return new ActionResultDTO(this.objects.getOrDefault(result.objectId(), result.objectId()),
				result.objectVersion(), this.links.getOrDefault(result.linkId(), result.linkId()), result.before(),
				result.after());
	}

	/**
	 * 场景中的新建对象只暴露可跨次重放的稳定标识。
	 * @param item 已核对可见性的场景对象
	 * @return 将新建标识替换为步骤引用的对象
	 */
	ObjectInstanceDTO preview(ObjectInstanceDTO item) {
		return new ObjectInstanceDTO(this.objects.getOrDefault(item.id(), item.id()), item.businessKey(), item.title(),
				item.properties(), item.version(), item.runId(), item.release(), item.deletionCandidate(),
				item.audit());
	}

	/** 将集合中的模拟引用转换为当前短事务分配的标识，搜索词和属性保持原值。 */
	ObjectQueryDTO resolveQuery(ObjectQueryDTO query) {
		if (query.expression().isEmpty())
			return query;
		List<ObjectSetStepDTO> steps = query.expression()
			.stream()
			.map(step -> step.ids() == null ? step
					: new ObjectSetStepDTO(step.operator(), step.search(), step.filters(),
							step.ids().stream().map(this::objectId).toList()))
			.toList();
		return new ObjectQueryDTO(query.search(), query.filters(), query.sort(), query.descending(), query.page(),
				query.pageSize(), steps, query.keyword());
	}

	/**
	 * @return 可供后续步骤复用的场景标识
	 */
	String alias(String id) {
		return this.objects.getOrDefault(id, id);
	}

	/** 关联和两端对象独立转换，外部永远看不到仅存在于回滚事务中的主键。 */
	LinkInstanceDTO preview(LinkInstanceDTO row) {
		return new LinkInstanceDTO(this.links.getOrDefault(row.id(), row.id()), row.typeId(), alias(row.sourceId()),
				alias(row.targetId()), row.sourceTypeId(), row.targetTypeId(), row.sourceTitle(), row.targetTitle(),
				row.forwardName(), row.reverseName(), row.version(), row.release(), row.runId(), row.properties(),
				row.validFrom(), row.validTo(), row.audit());
	}

	/**
	 * 正式执行才返回实际持久化的对象与关联标识。
	 * @return 包含真实标识的顺序执行结果
	 */
	List<ActionResultDTO> results() {
		return List.copyOf(this.results);
	}

	/**
	 * 不向调用方披露内部标识和动作参数。
	 * @return 无法解析的步骤引用错误
	 */
	private BusinessException invalid() {
		return new BusinessException(422, "ONTOLOGY_REFERENCE_INVALID", "请使用有效对象或关联标识，引用已执行步骤时版本设为零");
	}

}
