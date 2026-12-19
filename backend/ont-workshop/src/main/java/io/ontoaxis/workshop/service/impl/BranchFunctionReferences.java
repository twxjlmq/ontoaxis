package io.ontoaxis.workshop.service.impl;

import java.util.function.ToLongBiFunction;
import io.ontoaxis.automation.dto.AutomationDefinitionDTO;
import io.ontoaxis.automation.dto.AutomationStepDTO;
import io.ontoaxis.workshop.dto.WorkshopDefinitionDTO;
import io.ontoaxis.workshop.dto.WorkshopPageDTO;
import io.ontoaxis.workshop.dto.WorkshopSectionDTO;
import io.ontoaxis.workshop.dto.WorkshopWidgetDTO;
import io.ontoaxis.workshop.dto.WorkshopAnalysisDTO;
import io.ontoaxis.workshop.dto.WorkshopLayerDTO;
import io.ontoaxis.workshop.dto.WorkshopLayerFunctionDTO;

/**
 * 只遍历函数引用，候选发现和实际工作稿改写使用同一路径，保持其他绑定不变。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
final class BranchFunctionReferences {

	private final ToLongBiFunction<String, Long> release;

	/**
	 * @param release 由实际绑定的函数标识和原发布号计算目标发布号
	 */
	BranchFunctionReferences(ToLongBiFunction<String, Long> release) {
		this.release = release;
	}

	/**
	 * @param draft 应用工作稿
	 * @return 仅替换普通函数组件、主图层及附加图层的版本
	 */
	WorkshopDefinitionDTO workshop(WorkshopDefinitionDTO draft) {
		var pages = draft.pages()
			.stream()
			.map(page -> new WorkshopPageDTO(page.id(), page.name(),
					page.sections()
						.stream()
						.map(section -> new WorkshopSectionDTO(section.id(), section.name(), section.columns(),
								section.widgets().stream().map(this::widget).toList(), section.layout()))
						.toList()))
			.toList();
		return new WorkshopDefinitionDTO(draft.name(), draft.description(), draft.variables(), pages);
	}

	private WorkshopWidgetDTO widget(WorkshopWidgetDTO widget) {
		long version = "FUNCTION".equals(widget.kind()) ? release.applyAsLong(widget.refId(), widget.version())
				: widget.version();
		return new WorkshopWidgetDTO(widget.id(), widget.name(), widget.kind(), widget.source(), widget.fields(),
				widget.text(), widget.refId(), version, widget.bindings(), widget.events(), widget.control(),
				widget.buttons(), analysis(widget.analysis()), widget.selection(), widget.resultVariable());
	}

	private WorkshopAnalysisDTO analysis(WorkshopAnalysisDTO value) {
		if (value == null)
			return null;
		var layers = value.layers()
			.stream()
			.map(layer -> new WorkshopLayerDTO(layer.name(), layer.source(), layer.fields(), layer.operator(),
					layer.measure(), layer.display(), layer.axis(), layer.filterSource(), function(layer.function())))
			.toList();
		return new WorkshopAnalysisDTO(value.operator(), value.measure(), value.display(), value.filterSource(),
				value.series(), value.layerName(), value.axis(), value.leftTitle(), value.rightTitle(), layers,
				value.leftScale(), value.rightScale(), function(value.function()));
	}

	private WorkshopLayerFunctionDTO function(WorkshopLayerFunctionDTO value) {
		return value == null ? null : new WorkshopLayerFunctionDTO(value.refId(),
				release.applyAsLong(value.refId(), value.version()), value.bindings());
	}

	/**
	 * @param rule 自动化工作稿
	 * @return 更新兼容单函数或步骤编排中的普通函数，排除助手及动作
	 */
	AutomationDefinitionDTO automation(AutomationDefinitionDTO rule) {
		long version = rule.steps().isEmpty() ? release.applyAsLong(rule.functionId(), rule.functionRelease())
				: rule.functionRelease();
		var steps = rule.steps()
			.stream()
			.map(step -> !"FUNCTION".equals(step.kind()) ? step
					: new AutomationStepDTO(step.key(), step.name(), step.kind(), step.refId(),
							release.applyAsLong(step.refId(), step.version()), step.bindings(), step.requireTrue(),
							step.text(), step.reviewers(), step.condition(), step.expected(), step.agentConfirmed()))
			.toList();
		return new AutomationDefinitionDTO(rule.name(), rule.description(), rule.triggerType(), rule.sourceId(),
				rule.eventKind(), rule.matchMode(), rule.field(), rule.operator(), rule.expected(), rule.functionId(),
				version, rule.inputs(), rule.requireTrue(), rule.actionId(), rule.actionVersion(), rule.parameters(),
				rule.notification(), rule.schedule(), rule.cooldownSeconds(), steps);
	}

}
