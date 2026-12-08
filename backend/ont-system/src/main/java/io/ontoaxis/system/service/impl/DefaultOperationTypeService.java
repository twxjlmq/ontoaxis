package io.ontoaxis.system.service.impl;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import io.ontoaxis.platform.audit.OperationAuditEvent;
import io.ontoaxis.platform.audit.OperationAuditService;
import io.ontoaxis.platform.web.AccessPage;
import io.ontoaxis.platform.web.BusinessException;
import io.ontoaxis.system.dto.OperationTypeCommandDTO;
import io.ontoaxis.system.dto.WriteMetadataDTO;
import io.ontoaxis.system.model.OperationTypeModel;
import io.ontoaxis.system.repository.MenuRepository;
import io.ontoaxis.system.repository.OperationTypeRepository;
import io.ontoaxis.system.service.OperationTypeService;

import org.springframework.transaction.annotation.Transactional;

/**
 * 维护操作语义目录，所有写入与菜单引用在统一树锁及同事务审计下串行化。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public class DefaultOperationTypeService implements OperationTypeService {

	private final OperationTypeRepository operationTypeRepository;

	private final MenuRepository menuRepository;

	private final OperationAuditService operationAuditService;

	/**
	 * 创建操作类型用例。
	 * @param operationTypeRepository 类型仓储
	 * @param menuRepository 引用配置事务锁
	 * @param operationAuditService 同事务审计
	 */
	public DefaultOperationTypeService(OperationTypeRepository operationTypeRepository, MenuRepository menuRepository,
			OperationAuditService operationAuditService) {
		this.operationTypeRepository = operationTypeRepository;
		this.menuRepository = menuRepository;
		this.operationAuditService = operationAuditService;
	}

	@Override
	public AccessPage<OperationTypeModel> findTypes(String query, int page, int pageSize) {
		if (query == null || query.length() > 128 || page < 1 || page > 10000 || pageSize < 1 || pageSize > 100) {
			throw invalid("目录分页参数不正确");
		}
		return this.operationTypeRepository.findTypes(query.strip(), page, pageSize);
	}

	@Override
	public List<OperationTypeModel> options() {
		return this.operationTypeRepository.findAll();
	}

	@Override
	@Transactional
	public OperationTypeModel create(OperationTypeCommandDTO command, WriteMetadataDTO metadata) {
		this.menuRepository.lockTree();
		validate(command);
		if (this.operationTypeRepository.findAll().size() >= 500) {
			throw invalid("操作类型最多500项");
		}
		if (this.operationTypeRepository.existsCode(command.code())) {
			throw conflict("操作类型编码已存在");
		}
		OperationTypeModel type = new OperationTypeModel(UUID.randomUUID().toString(), command.code(),
				command.name().strip(), command.description(), false, command.enabled(), command.sortOrder(), 0);
		this.operationTypeRepository.insert(type);
		recordAudit("CREATE", null, type, metadata);
		return type;
	}

	@Override
	@Transactional
	public OperationTypeModel update(String id, OperationTypeCommandDTO command, WriteMetadataDTO metadata) {
		this.menuRepository.lockTree();
		validate(command);
		OperationTypeModel before = getType(id);
		if (!before.code().equals(command.code())) {
			throw invalid("操作类型编码不可修改");
		}
		if (command.version() == null || command.version() != before.version()) {
			throw conflict("操作类型已被其他操作修改，请刷新");
		}
		OperationTypeModel after = new OperationTypeModel(before.id(), before.code(), command.name().strip(),
				command.description(), before.builtin(), command.enabled(), command.sortOrder(),
				Math.addExact(before.version(), 1));
		if (!this.operationTypeRepository.update(after, before.version())) {
			throw conflict("操作类型已被其他操作修改，请刷新");
		}
		recordAudit("UPDATE", before, after, metadata);
		return after;
	}

	@Override
	@Transactional
	public void delete(String id, WriteMetadataDTO metadata) {
		this.menuRepository.lockTree();
		OperationTypeModel type = getType(id);
		if (type.builtin()) {
			throw new BusinessException(403, "BUILTIN_OPERATION_TYPE", "内置操作类型不能删除");
		}
		if (this.operationTypeRepository.isReferenced(id)) {
			throw conflict("操作类型仍被菜单引用，不能删除");
		}
		if (!this.operationTypeRepository.delete(id)) {
			throw conflict("操作类型已被其他操作修改");
		}
		recordAudit("DELETE", type, null, metadata);
	}

	/**
	 * 读取必须存在的类型。
	 * @param id UUID格式类型ID
	 * @return 存在的目录项
	 */
	private OperationTypeModel getType(String id) {
		try {
			UUID.fromString(id);
		}
		catch (RuntimeException exception) {
			throw invalid("操作类型标识不正确");
		}
		return this.operationTypeRepository.findById(id)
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
	 * 写入同事务审计。
	 * @param operation 审计动作
	 * @param before 旧值，新增为空
	 * @param after 新值，删除为空
	 * @param metadata 服务端审计身份及目标版本前置条件
	 */
	private void recordAudit(String operation, OperationTypeModel before, OperationTypeModel after,
			WriteMetadataDTO metadata) {
		OperationTypeModel resource = after == null ? before : after;
		this.operationAuditService.recordOperation(new OperationAuditEvent("OPERATION_TYPE", resource.id(), operation,
				metadata.actor(), "操作类型" + operation + "：" + resource.name(), snapshot(before), snapshot(after), null,
				(long) resource.version()));
	}

	/**
	 * 提取白名单快照。
	 * @param type 可空目录项
	 * @return 可空白名单快照
	 */
	private Map<String, Object> snapshot(OperationTypeModel type) {
		return type == null ? null
				: Map.of("id", type.id(), "code", type.code(), "name", type.name(), "description", type.description(),
						"builtin", type.builtin(), "enabled", type.enabled(), "sortOrder", type.sortOrder(), "version",
						type.version());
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
