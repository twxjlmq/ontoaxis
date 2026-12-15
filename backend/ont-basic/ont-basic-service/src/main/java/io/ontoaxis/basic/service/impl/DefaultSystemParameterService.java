package io.ontoaxis.basic.service.impl;

import java.util.List;
import java.util.Map;

import io.ontoaxis.basic.dto.SystemParameterDTO;
import io.ontoaxis.basic.dto.WriteMetadataDTO;
import io.ontoaxis.basic.entity.SysParameter;
import io.ontoaxis.basic.repository.impl.ParameterStore;
import io.ontoaxis.basic.service.SystemParameterService;
import io.ontoaxis.core.exception.BusinessException;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 只接受预先声明的整数配置，读取时应用默认值，提交后直接生效。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Service
public class DefaultSystemParameterService implements SystemParameterService {

	private static final String DICTIONARY_LIMIT = "dictionary.item-limit";

	private static final String OPERATION_LIMIT = "operation-type.limit";

	private static final Map<String, IntegerParameter> DEFINITIONS = Map.of(DICTIONARY_LIMIT,
			new IntegerParameter("单个字典的选项上限", "新增字典或增加选项时生效。降低上限不会删除已有选项。", 1, 200, 100), OPERATION_LIMIT,
			new IntegerParameter("操作类型总数上限", "新增操作类型时生效，包含内置类型和停用类型。", 14, 500, 500));

	private final ParameterStore parameterStore;

	/**
	 * @param parameterStore 已登记参数存储
	 */
	public DefaultSystemParameterService(ParameterStore parameterStore) {
		this.parameterStore = parameterStore;
	}

	@Override
	public List<SystemParameterDTO> findParameters() {
		List<SysParameter> rows = this.parameterStore.findParameters(DEFINITIONS.keySet());
		if (rows.size() != DEFINITIONS.size()) {
			throw new BusinessException(503, "PARAMETER_MISSING", "系统参数缺失，请检查初始化状态");
		}
		return rows.stream().map(this::snapshot).toList();
	}

	@Override
	@Transactional
	public SystemParameterDTO update(String id, int value, int version, WriteMetadataDTO metadata) {
		SysParameter row = this.parameterStore.getParameter(id);
		SystemParameterDTO before = snapshot(row);
		if (version != before.version()) {
			throw new BusinessException(409, "PARAMETER_CONFLICT", "参数已被修改，请刷新后重试");
		}
		if (value < before.minimum() || value > before.maximum()) {
			throw new BusinessException(400, "INVALID_PARAMETER",
					"参数值应在 " + before.minimum() + " 至 " + before.maximum() + " 之间");
		}
		if (value != before.value()) {
			this.parameterStore.update(row, before.value(), value, metadata);
		}
		return snapshot(row);
	}

	@Override
	@Transactional
	public int getDictionaryItemLimit() {
		return snapshot(this.parameterStore.getLimit(DICTIONARY_LIMIT)).value();
	}

	@Override
	@Transactional
	public int getOperationTypeLimit() {
		return snapshot(this.parameterStore.getLimit(OPERATION_LIMIT)).value();
	}

	/**
	 * @param row 参数记录
	 * @return 合并声明与配置值后的受控视图
	 */
	private SystemParameterDTO snapshot(SysParameter row) {
		IntegerParameter definition = DEFINITIONS.get(row.getCode());
		if (definition == null) {
			throw new BusinessException(400, "UNDECLARED_PARAMETER", "系统参数未声明");
		}
		int value = row.getConfiguredValue() == null ? definition.defaultValue() : row.getConfiguredValue();
		if (value < definition.minimum() || value > definition.maximum()) {
			throw new BusinessException(503, "PARAMETER_INVALID", "系统参数超出允许范围，请检查配置");
		}
		return new SystemParameterDTO(row.getId(), row.getCode(), definition.name(), definition.description(),
				definition.minimum(), definition.maximum(), definition.defaultValue(), value, row.getVersion());
	}

	/**
	 * 非敏感、即时生效的整数声明，修改统一受系统参数修改权限控制。
	 *
	 * @param name 参数名
	 * @param description 生效行为
	 * @param minimum 允许的最小值
	 * @param maximum 允许的最大值
	 * @param defaultValue 默认值
	 * @author 乌草坡
	 * @since 0.1.0
	 */
	private record IntegerParameter(String name, String description, int minimum, int maximum, int defaultValue) {
	}

}
