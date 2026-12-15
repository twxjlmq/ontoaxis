package io.ontoaxis.basic.service.impl;

import java.util.List;
import java.util.UUID;

import io.ontoaxis.basic.dto.OperationTypeCommandDTO;
import io.ontoaxis.basic.dto.OperationTypeDTO;
import io.ontoaxis.basic.dto.WriteMetadataDTO;
import io.ontoaxis.basic.repository.MenuRepositoryOperations;
import io.ontoaxis.basic.repository.OperationTypeRepositoryOperations;
import io.ontoaxis.basic.service.OperationTypeService;
import io.ontoaxis.basic.service.SystemParameterService;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.pagination.AccessPage;
import io.ontoaxis.core.pagination.PageRequest;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 维护操作语义目录，所有写入与菜单引用在统一树锁保护下执行，提交后通知消费者。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Service
public class DefaultOperationTypeService implements OperationTypeService {

	private final OperationTypeRepositoryOperations operationTypeRepositoryOperations;

	private final MenuRepositoryOperations menuRepositoryOperations;

	private final SystemParameterService systemParameterService;

	/**
	 * 创建操作类型用例。
	 * @param operationTypeRepositoryOperations 类型仓储
	 * @param menuRepositoryOperations 引用配置事务锁
	 * @param systemParameterService 操作类型总数上限
	 */
	public DefaultOperationTypeService(OperationTypeRepositoryOperations operationTypeRepositoryOperations,
			MenuRepositoryOperations menuRepositoryOperations, SystemParameterService systemParameterService) {
		this.systemParameterService = systemParameterService;
		this.operationTypeRepositoryOperations = operationTypeRepositoryOperations;
		this.menuRepositoryOperations = menuRepositoryOperations;
	}

	@Override
	public AccessPage<OperationTypeDTO> findTypes(String query, int page, int pageSize) {
		PageRequest.validateSearch(query, page, pageSize);
		if (page > 10000) {
			throw invalid("目录分页参数不正确");
		}
		return this.operationTypeRepositoryOperations.findTypes(query.strip(), page, pageSize);
	}

	@Override
	public List<OperationTypeDTO> findOperationTypeOptions() {
		return this.operationTypeRepositoryOperations.findOperationTypes();
	}

	@Override
	@Transactional
	public OperationTypeDTO create(OperationTypeCommandDTO command, WriteMetadataDTO metadata) {
		this.menuRepositoryOperations.lockTree();
		validate(command);
		int limit = this.systemParameterService.getOperationTypeLimit();
		if (this.operationTypeRepositoryOperations.countOperationTypes() >= limit) {
			throw invalid("操作类型最多" + limit + "项");
		}
		if (this.operationTypeRepositoryOperations.existsCode(command.code())) {
			throw conflict("操作类型编码已存在");
		}
		OperationTypeDTO type = new OperationTypeDTO(UUID.randomUUID().toString(), command.code(),
				command.name().strip(), command.description(), false, command.enabled(), command.sortOrder(), 0);
		this.operationTypeRepositoryOperations.insert(type, metadata);
		return type;
	}

	@Override
	@Transactional
	public OperationTypeDTO update(String id, OperationTypeCommandDTO command, WriteMetadataDTO metadata) {
		this.menuRepositoryOperations.lockTree();
		validate(command);
		OperationTypeDTO before = getType(id);
		if (!before.code().equals(command.code())) {
			throw invalid("操作类型编码不可修改");
		}
		if (command.version() == null || command.version() != before.version()) {
			throw conflict("操作类型已被其他操作修改，请刷新");
		}
		OperationTypeDTO after = new OperationTypeDTO(before.id(), before.code(), command.name().strip(),
				command.description(), before.builtin(), command.enabled(), command.sortOrder(),
				Math.addExact(before.version(), 1));
		if (!this.operationTypeRepositoryOperations.update(after, before.version(), metadata)) {
			throw conflict("操作类型已被其他操作修改，请刷新");
		}
		return after;
	}

	@Override
	@Transactional
	public void delete(String id, WriteMetadataDTO metadata) {
		this.menuRepositoryOperations.lockTree();
		OperationTypeDTO type = getType(id);
		if (type.builtin()) {
			throw new BusinessException(403, "BUILTIN_OPERATION_TYPE", "内置操作类型不能删除");
		}
		if (this.operationTypeRepositoryOperations.isReferenced(id)) {
			throw conflict("操作类型仍被菜单引用，不能删除");
		}
		if (!this.operationTypeRepositoryOperations.deleteType(id, metadata)) {
			throw conflict("操作类型已被其他操作修改");
		}
	}

	/**
	 * 读取必须存在的类型。
	 * @param id UUID格式类型ID
	 * @return 存在的目录项
	 */
	private OperationTypeDTO getType(String id) {
		return this.operationTypeRepositoryOperations.findOperationTypeById(id)
			.orElseThrow(() -> new BusinessException(404, "OPERATION_TYPE_NOT_FOUND", "操作类型不存在"));
	}

	/**
	 * 验证完整目录定义。
	 * @param command 待验证完整目录定义
	 */
	private void validate(OperationTypeCommandDTO command) {
		if (command == null || command.code() == null || !command.code().matches("[a-z][a-z0-9_-]{0,63}")
				|| command.name() == null || command.name().isBlank() || command.name().length() > 80
				|| command.description() == null || command.description().length() > 500 || command.enabled() == null
				|| command.sortOrder() == null || command.sortOrder() < 0 || command.sortOrder() > 100000) {
			throw invalid("操作类型编码、名称或状态不正确");
		}
	}

	/**
	 * 构造安全输入错误。
	 * @param message 安全提示
	 * @return 输入错误
	 */
	private BusinessException invalid(String message) {
		return new BusinessException(400, "INVALID_OPERATION_TYPE", message);
	}

	/**
	 * 构造状态冲突。
	 * @param message 安全提示
	 * @return 状态冲突
	 */
	private BusinessException conflict(String message) {
		return new BusinessException(409, "OPERATION_TYPE_CONFLICT", message);
	}

}
