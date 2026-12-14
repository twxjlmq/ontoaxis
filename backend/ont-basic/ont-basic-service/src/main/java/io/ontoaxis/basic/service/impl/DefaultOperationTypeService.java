package io.ontoaxis.basic.service.impl;

import java.util.List;
import java.util.UUID;

import io.ontoaxis.basic.dto.OperationTypeCommandDTO;
import io.ontoaxis.basic.dto.OperationTypeDTO;
import io.ontoaxis.basic.dto.WriteMetadataDTO;
import io.ontoaxis.basic.repository.MenuRepositoryOperations;
import io.ontoaxis.basic.repository.OperationTypeRepositoryOperations;
import io.ontoaxis.basic.service.OperationTypeService;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.pagination.AccessPage;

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

	private final OperationTypeRepositoryOperations operationTypeRepository;

	private final MenuRepositoryOperations menuRepository;

	/**
	 * 创建操作类型用例。
	 * @param operationTypeRepository 类型仓储
	 * @param menuRepository 引用配置事务锁
	 */
	public DefaultOperationTypeService(OperationTypeRepositoryOperations operationTypeRepository,
			MenuRepositoryOperations menuRepository) {
		this.operationTypeRepository = operationTypeRepository;
		this.menuRepository = menuRepository;
	}

	@Override
	public AccessPage<OperationTypeDTO> findTypes(String query, int page, int pageSize) {
		if (query == null || query.length() > 128 || page < 1 || page > 10000 || pageSize < 1 || pageSize > 100) {
			throw invalid("目录分页参数不正确");
		}
		return this.operationTypeRepository.findTypes(query.strip(), page, pageSize);
	}

	@Override
	public List<OperationTypeDTO> findOperationTypeOptions() {
		return this.operationTypeRepository.findOperationTypes();
	}

	@Override
	@Transactional
	public OperationTypeDTO create(OperationTypeCommandDTO command, WriteMetadataDTO metadata) {
		this.menuRepository.lockTree();
		validate(command);
		if (this.operationTypeRepository.findOperationTypes().size() >= 500) {
			throw invalid("操作类型最多500项");
		}
		if (this.operationTypeRepository.existsCode(command.code())) {
			throw conflict("操作类型编码已存在");
		}
		OperationTypeDTO type = new OperationTypeDTO(UUID.randomUUID().toString(), command.code(),
				command.name().strip(), command.description(), false, command.enabled(), command.sortOrder(), 0);
		this.operationTypeRepository.insert(type, metadata);
		return type;
	}

	@Override
	@Transactional
	public OperationTypeDTO update(String id, OperationTypeCommandDTO command, WriteMetadataDTO metadata) {
		this.menuRepository.lockTree();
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
		if (!this.operationTypeRepository.update(after, before.version(), metadata)) {
			throw conflict("操作类型已被其他操作修改，请刷新");
		}
		return after;
	}

	@Override
	@Transactional
	public void delete(String id, WriteMetadataDTO metadata) {
		this.menuRepository.lockTree();
		OperationTypeDTO type = getType(id);
		if (type.builtin()) {
			throw new BusinessException(403, "BUILTIN_OPERATION_TYPE", "内置操作类型不能删除");
		}
		if (this.operationTypeRepository.isReferenced(id)) {
			throw conflict("操作类型仍被菜单引用，不能删除");
		}
		if (!this.operationTypeRepository.deleteType(id, metadata)) {
			throw conflict("操作类型已被其他操作修改");
		}
	}

	/**
	 * 读取必须存在的类型。
	 * @param id UUID格式类型ID
	 * @return 存在的目录项
	 */
	private OperationTypeDTO getType(String id) {
		if (id == null) {
			throw invalid("操作类型标识不正确");
		}
		try {
			UUID.fromString(id);
		}
		catch (IllegalArgumentException exception) {
			throw invalid("操作类型标识不正确");
		}
		return this.operationTypeRepository.findOperationTypeById(id)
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
