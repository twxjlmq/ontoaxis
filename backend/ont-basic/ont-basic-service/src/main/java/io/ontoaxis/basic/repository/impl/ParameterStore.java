package io.ontoaxis.basic.repository.impl;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import io.ontoaxis.basic.dto.DataChangeMetadataDTO;
import io.ontoaxis.basic.dto.WriteMetadataDTO;
import io.ontoaxis.basic.entity.SysParameter;
import io.ontoaxis.basic.event.SystemAuditEvents;
import io.ontoaxis.basic.repository.ParameterRepository;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.repository.UuidIdentifier;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Repository;

/**
 * 读取系统参数并在乐观更新后发布非敏感整数值的变更记录。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Repository
public class ParameterStore {

	private final Optional<ParameterRepository> parameterRepository;

	private final ApplicationEventPublisher applicationEventPublisher;

	/**
	 * @param parameterRepository 无数据源时不可用
	 * @param applicationEventPublisher 提交后审计事件
	 */
	public ParameterStore(Optional<ParameterRepository> parameterRepository,
			ApplicationEventPublisher applicationEventPublisher) {
		this.parameterRepository = parameterRepository;
		this.applicationEventPublisher = applicationEventPublisher;
	}

	/**
	 * @return 当前业务数据源对应的仓储
	 */
	private ParameterRepository repository() {
		return this.parameterRepository
			.orElseThrow(() -> new BusinessException(503, "PARAMETER_UNAVAILABLE", "请配置业务数据库"));
	}

	/**
	 * @param codes 已声明的参数编码
	 * @return 有界配置列表
	 */
	public List<SysParameter> findParameters(Collection<String> codes) {
		return repository().findByCodeInOrderByCode(codes);
	}

	/**
	 * @param id 参数标识
	 * @return 待更新配置，不存在时拒绝写入
	 */
	public SysParameter getParameter(String id) {
		return repository().findById(UuidIdentifier.normalize(id))
			.orElseThrow(() -> new BusinessException(404, "PARAMETER_NOT_FOUND", "系统参数不存在"));
	}

	/**
	 * @param code 操作所依赖的参数编码
	 * @return 当前写入事务内的有效配置
	 */
	public SysParameter getLimit(String code) {
		return repository().findByCode(code)
			.orElseThrow(() -> new BusinessException(503, "PARAMETER_MISSING", "系统参数缺失，请检查初始化状态"));
	}

	/**
	 * @param row 当前托管的参数
	 * @param before 修改前的有效值
	 * @param value 修改后的有效值
	 * @param metadata 操作人
	 */
	public void update(SysParameter row, int before, int value, WriteMetadataDTO metadata) {
		row.setConfiguredValue(value);
		metadata.applyRecordActor(row, false);
		repository().saveAndFlush(row);
		SystemAuditEvents.publish(this.applicationEventPublisher, SysParameter.class, before, value,
				new DataChangeMetadataDTO("PARAMETER", row.getId(), "UPDATE", metadata.actor(), null,
						row.getVersion().longValue(), Map.of("parameterCode", row.getCode())));
	}

}
