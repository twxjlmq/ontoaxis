package io.ontoaxis.automation.service.impl;

import java.util.List;
import io.ontoaxis.basic.dto.IdentityDTO;
import io.ontoaxis.basic.service.IdentityDirectoryService;
import io.ontoaxis.core.security.authorization.AuthorizationDataProvider;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.security.identity.RoleAdmissionLookup;
import org.springframework.stereotype.Service;

/**
 * 在实时身份目录中查找具备审核权限的人员。外部目录调用不持有待办行锁。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Service
public class ActionReviewerService {

	private final IdentityDirectoryService identityDirectoryService;

	private final AuthorizationDataProvider authorizationDataProvider;

	private final RoleAdmissionLookup roleAdmissionLookup;

	/**
	 * @param identityDirectoryService 用户搜索
	 * @param authorizationDataProvider 实时权限
	 * @param roleAdmissionLookup 停用状态
	 */
	public ActionReviewerService(IdentityDirectoryService identityDirectoryService,
			AuthorizationDataProvider authorizationDataProvider, RoleAdmissionLookup roleAdmissionLookup) {
		this.identityDirectoryService = identityDirectoryService;
		this.authorizationDataProvider = authorizationDataProvider;
		this.roleAdmissionLookup = roleAdmissionLookup;
	}

	/**
	 * @param actor 原申请人
	 * @param reviewer 指定处理人
	 * @return 是否可处理本人的申请以外的待办
	 */
	public boolean eligible(AuthenticatedIdentity actor, String reviewer) {
		if (actor.subject().equals(reviewer) || roleAdmissionLookup.isSuspended(actor.issuer(), reviewer))
			return false;
		return authorizationDataProvider.loadAuthorization(new AuthenticatedIdentity(actor.issuer(), reviewer, ""))
			.permissions()
			.contains("object:action:review");
	}

	/**
	 * @param actor 登录用户
	 * @param q 姓名或用户名片段
	 * @return 首批目录匹配项中的合格人员，不返回其他签发者或未授权用户
	 */
	public List<IdentityDTO> candidates(AuthenticatedIdentity actor, String q) {
		if (q.isBlank())
			return List.of();
		return identityDirectoryService.findIdentities(q.strip(), 1, 20)
			.items()
			.stream()
			.filter(user -> actor.issuer().equals(user.issuer()) && eligible(actor, user.subject()))
			.toList();
	}

}
