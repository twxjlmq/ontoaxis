package io.ontoaxis.access.task;

import java.util.List;
import io.ontoaxis.core.security.authorization.AuthorizationDataProvider;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.security.identity.IdentityPlatformDirectory;
import io.ontoaxis.core.security.identity.RoleAdmissionLookup;
import io.ontoaxis.web.task.ReadOnlyTaskHandler;
import org.springframework.stereotype.Component;

/** 检查本人目录及群组查询链路，不保留目录数据。 */
@Component
public class DirectoryCheckHandler implements ReadOnlyTaskHandler {

	private final IdentityPlatformDirectory directory;

	private final RoleAdmissionLookup admission;

	private final AuthorizationDataProvider authorization;

	public DirectoryCheckHandler(IdentityPlatformDirectory directory, RoleAdmissionLookup admission,
			AuthorizationDataProvider authorization) {
		this.directory = directory;
		this.admission = admission;
		this.authorization = authorization;
	}

	@Override
	public String type() {
		return "access.directory-check";
	}

	@Override
	public String name() {
		return "目录连接检查";
	}

	@Override
	public String inputRef() {
		return "current-user:v1";
	}

	@Override
	public List<String> stages() {
		return List.of("检查用户目录", "检查部门查询");
	}

	@Override
	public String execute(AuthenticatedIdentity owner, int step) {
		if (!owner.issuer().equals(this.directory.issuer())
				|| this.admission.isSuspended(owner.issuer(), owner.subject()))
			throw new SecurityException();
		var user = this.directory.getUser(owner.subject());
		if (!user.enabled() || !owner.subject().equals(user.id()))
			throw new SecurityException();
		var current = new AuthenticatedIdentity(owner.issuer(), user.id(), user.username(), user.displayName());
		if (!this.authorization.loadAuthorization(current)
			.permissions()
			.containsAll(List.of("system:task:read", "system:task:create")))
			throw new SecurityException();
		if (step == 0)
			return "用户目录可用";
		this.directory.findUserDepartmentIds(owner.subject());
		return "用户目录和部门查询均可用";
	}

}
