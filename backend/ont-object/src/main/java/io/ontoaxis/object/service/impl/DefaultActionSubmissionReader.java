package io.ontoaxis.object.service.impl;

import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.object.dto.ActionDefinitionDTO;
import io.ontoaxis.object.dto.ObjectInstanceDTO;
import io.ontoaxis.object.repository.impl.JooqObjectTypeRepository;
import io.ontoaxis.object.service.ActionSubmissionReader;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 与实际动作复用生效模型、字段可见性和条件规范化，不创建动作、审批或变更事件。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Service
public class DefaultActionSubmissionReader implements ActionSubmissionReader {

	private final ActionTransactionService actionTransactionService;

	private final ActionMutationService actionMutationService;

	private final JooqObjectTypeRepository jooqObjectTypeRepository;

	/**
	 * @param actionTransactionService 当前动作版本
	 * @param actionMutationService 引用检查与可见对象读取
	 * @param jooqObjectTypeRepository 条件属性所属类型
	 */
	public DefaultActionSubmissionReader(ActionTransactionService actionTransactionService,
			ActionMutationService actionMutationService, JooqObjectTypeRepository jooqObjectTypeRepository) {
		this.actionTransactionService = actionTransactionService;
		this.actionMutationService = actionMutationService;
		this.jooqObjectTypeRepository = jooqObjectTypeRepository;
	}

	@Override
	@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
	public void check(AuthenticatedIdentity actor, String actionId, long version, String objectId) {
		ActionDefinitionDTO action = this.actionTransactionService.definition(actor, actionId, version, false);
		if (objectId.isEmpty() || "CREATE".equals(action.effect()))
			return;
		ObjectInstanceDTO object = this.actionMutationService.read(actor, action.typeId(), objectId, 0, false);
		if (!action.conditionField().isEmpty()) {
			var type = this.jooqObjectTypeRepository.authorizedType(actor, action.typeId());
			new ActionFields(this.jooqObjectTypeRepository.definition(type, 0)).checkCondition(action,
					object.properties());
		}
	}

}
