package io.ontoaxis.app.integration;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import io.ontoaxis.app.vo.LineageActionAccessVO;
import io.ontoaxis.app.vo.LineageActionCheckVO;
import io.ontoaxis.app.vo.LineageNodeAccessVO;
import io.ontoaxis.app.vo.LineageNodeVO;
import io.ontoaxis.app.vo.LineagePermissionsVO;
import io.ontoaxis.core.dto.EffectiveAuthorizationDTO;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.repository.UuidIdentifier;
import io.ontoaxis.core.security.authorization.AuthorizationDataProvider;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.security.identity.DirectoryUser;
import io.ontoaxis.core.security.identity.IdentityPlatformDirectory;
import io.ontoaxis.core.security.identity.RoleAdmissionLookup;
import io.ontoaxis.core.util.SafeLogger;
import io.ontoaxis.object.dto.ActionDefinitionDTO;
import io.ontoaxis.object.dto.ActionTypeDTO;
import io.ontoaxis.object.service.ActionApprovalGate;
import io.ontoaxis.object.service.ActionSubmissionReader;
import io.ontoaxis.object.service.ActionTypeReader;

import org.springframework.stereotype.Component;

/**
 * 只在请求人可见图中分析访问资格，不读取目标用户的私有图、业务记录或参数。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Component
public class LineagePermissionAnalysis {

	private static final SafeLogger LOG = SafeLogger.getLogger(LineagePermissionAnalysis.class);

	private static final Set<String> ADMIN = Set.of("system:directory:read", "system:role:authorize");

	private final WorkflowLineage workflowLineage;

	private final IdentityPlatformDirectory identityPlatformDirectory;

	private final RoleAdmissionLookup roleAdmissionLookup;

	private final AuthorizationDataProvider authorizationDataProvider;

	private final ActionTypeReader actionTypeReader;

	private final ActionSubmissionReader actionSubmissionReader;

	private final ActionApprovalGate actionApprovalGate;

	/**
	 * @param workflowLineage 请求人的可见资源
	 * @param identityPlatformDirectory 当前身份源目录
	 * @param roleAdmissionLookup 本地暂停状态
	 * @param authorizationDataProvider 直接和群组授予的权限
	 * @param actionTypeReader 动作定义查询
	 * @param actionSubmissionReader 实例条件核对
	 * @param actionApprovalGate 审核人实时资格
	 */
	public LineagePermissionAnalysis(WorkflowLineage workflowLineage,
			IdentityPlatformDirectory identityPlatformDirectory, RoleAdmissionLookup roleAdmissionLookup,
			AuthorizationDataProvider authorizationDataProvider, ActionTypeReader actionTypeReader,
			ActionSubmissionReader actionSubmissionReader, ActionApprovalGate actionApprovalGate) {
		this.workflowLineage = workflowLineage;
		this.identityPlatformDirectory = identityPlatformDirectory;
		this.roleAdmissionLookup = roleAdmissionLookup;
		this.authorizationDataProvider = authorizationDataProvider;
		this.actionTypeReader = actionTypeReader;
		this.actionSubmissionReader = actionSubmissionReader;
		this.actionApprovalGate = actionApprovalGate;
	}

	/**
	 * @param grant 请求人的实时授权
	 * @param subject 待分析用户，留空为本人
	 * @param actionId 待检查的动作，可为空
	 * @param objectId 可选的本人对象
	 * @return 当前图中可确认的可见性和提交条件
	 */
	public LineagePermissionsVO inspect(EffectiveAuthorizationDTO grant, String subject, String actionId,
			String objectId) {
		boolean self = subject.isEmpty() || subject.equals(grant.identity().subject());
		if (!grant.permissions().contains("lineage:graph:read") || !self && !grant.permissions().containsAll(ADMIN)) {
			LOG.warn("工作流权限检查被拒绝 self={}", self);
			throw new BusinessException(403, "LINEAGE_INSPECTION_DENIED", "查看其他用户的权限需要用户目录与角色授权管理权限");
		}
		if (!objectId.isEmpty() && (actionId.isEmpty() || !self))
			throw new BusinessException(422, "LINEAGE_OBJECT_SCOPE", "只能为本人的动作检查对象状态");
		Viewer viewer = self ? new Viewer(true, true, grant.permissions()) : lookup(grant.identity(), subject);
		List<LineageNodeVO> graph = this.workflowLineage.graph(grant).nodes();
		List<LineageNodeAccessVO> nodes = graph.stream().map(node -> access(viewer, node)).toList();
		LineageActionAccessVO action = null;
		if (!actionId.isEmpty()) {
			String id = UuidIdentifier.normalize(actionId);
			LineageNodeVO node = graph.stream()
				.filter(n -> "ACTION".equals(n.kind()) && id.equals(n.id()))
				.findFirst()
				.orElseThrow(() -> new BusinessException(404, "LINEAGE_ACTION_MISSING", "当前图中找不到该动作"));
			action = inspectAction(grant.identity(), viewer, node, objectId);
		}
		LOG.debug("已检查工作流访问 self={} enabled={} nodes={} action={}", self, viewer.enabled(), nodes.size(),
				action != null);
		return new LineagePermissionsVO(self, viewer.enabled(), nodes, action);
	}

	/** 不接受调用者指定身份源，目录故障直接中止。 */
	private Viewer lookup(AuthenticatedIdentity caller, String subject) {
		if (!caller.issuer().equals(this.identityPlatformDirectory.issuer()))
			throw new BusinessException(403, "LINEAGE_DIRECTORY_SCOPE", "只能检查当前身份源内的用户");
		if (subject.isBlank() || subject.length() > 255 || subject.codePoints().anyMatch(Character::isISOControl))
			throw new BusinessException(422, "LINEAGE_SUBJECT_INVALID", "请选择有效的目录用户");
		DirectoryUser user = this.identityPlatformDirectory.getUser(subject);
		if (!subject.equals(user.id()))
			throw new BusinessException(404, "LINEAGE_USER_MISSING", "未找到目录用户");
		if (!user.enabled() || this.roleAdmissionLookup.isSuspended(caller.issuer(), subject))
			return new Viewer(false, false, Set.of());
		AuthenticatedIdentity target = new AuthenticatedIdentity(caller.issuer(), subject, user.username());
		return new Viewer(false, true, this.authorizationDataProvider.loadAuthorization(target).permissions());
	}

	/** 业务定义均按签发者和负责人隔离。共享模型依据目录授权和启用状态判断。 */
	private LineageNodeAccessVO access(Viewer viewer, LineageNodeVO node) {
		if (viewer.self())
			return new LineageNodeAccessVO(node.kind(), node.id(), "VISIBLE", "当前授权可查看该资源");
		if (!viewer.enabled())
			return new LineageNodeAccessVO(node.kind(), node.id(), "BLOCKED", "用户已停用或暂停访问");
		if ("MODEL".equals(node.kind())) {
			boolean visible = viewer.permissions().contains("system:llm-provider:read")
					|| "ENABLED".equals(node.status()) && viewer.permissions().contains("system:llm-provider:execute");
			return new LineageNodeAccessVO(node.kind(), node.id(), visible ? "VISIBLE" : "BLOCKED",
					visible ? "可查看共享模型目录条目" : "缺少模型目录权限或模型未启用");
		}
		return new LineageNodeAccessVO(node.kind(), node.id(), "BLOCKED", "个人资源仅限所属用户查看");
	}

	/** 定义和条件均通过请求人自己的查询入口获取。 */
	private LineageActionAccessVO inspectAction(AuthenticatedIdentity caller, Viewer viewer, LineageNodeVO node,
			String objectId) {
		ActionTypeDTO type = this.actionTypeReader.detail(caller, node.id(), 0);
		if (type.version() != node.version())
			throw new BusinessException(409, "LINEAGE_ACTION_CHANGED", "动作版本已变化，请刷新血缘");
		ActionDefinitionDTO action = type.definition();
		boolean review = !action.reviewer().isEmpty();
		String field = node.inputs()
			.stream()
			.anyMatch(input -> "OBJECT".equals(input.kind()) && input.id().equals(action.typeId())
					&& input.properties().contains(action.conditionField())) ? action.conditionField() : "";
		List<LineageActionCheckVO> checks = new ArrayList<>();
		checks.add(buildPermissionCheck("账号状态", viewer.enabled(), "用户已启用", "用户已停用或暂停访问"));
		checks.add(buildPermissionCheck("资源范围", viewer.self(), "本人可见动作", "其他用户无法访问此个人动作"));
		boolean executable = viewer.permissions()
			.containsAll(Set.of("object:action:execute", "object:action:read", "object:type:read",
					"object:instance:read", "object:link:read"));
		checks.add(buildPermissionCheck("执行权限", executable, "具备动作执行权限", "缺少动作执行权限或依赖权限"));
		boolean active = !"DEPRECATED".equals(action.status());
		checks.add(buildPermissionCheck("动作状态", active, "动作未弃用", "此动作已弃用"));
		if (viewer.self() && executable && active) {
			checks.add(condition(caller, type, objectId));
			if (review)
				checks.add(reviewer(caller, action.reviewer()));
		}
		String status = checks.stream().anyMatch(row -> "BLOCKED".equals(row.state())) ? "BLOCKED"
				: checks.stream().anyMatch(row -> "UNKNOWN".equals(row.state())) ? "UNKNOWN" : "PASSED";
		return new LineageActionAccessVO(type.id(), type.version(), action.typeId(), action.effect(), field, review,
				status, List.copyOf(checks));
	}

	/** 只检查当前可见对象及条件，不伪造输入，也不尝试提交。 */
	private LineageActionCheckVO condition(AuthenticatedIdentity caller, ActionTypeDTO type, String objectId) {
		String id = objectId.isEmpty() ? "" : UuidIdentifier.normalize(objectId);
		try {
			this.actionSubmissionReader.check(caller, type.id(), type.version(), id);
			if (!type.definition().conditionField().isEmpty() && id.isEmpty())
				return new LineageActionCheckVO("提交条件", "UNKNOWN", "请选择对象核对当前状态");
			return new LineageActionCheckVO("提交条件", "PASSED",
					type.definition().conditionField().isEmpty() ? "未设置对象状态条件" : "当前对象满足提交条件");
		}
		catch (BusinessException failure) {
			if (failure.status() >= 500 || failure.status() == 429)
				throw failure;
			LOG.debug("动作提交条件检查未通过 actionId={} code={}", type.id(), failure.code());
			return new LineageActionCheckVO("提交条件", "BLOCKED",
					"ACTION_CONDITION".equals(failure.code()) ? "当前对象不满足状态条件" : "对象或动作依赖不可用，请核对当前模型与实例");
		}
	}

	/** 仅返回审批人资格，不返回其身份。 */
	private LineageActionCheckVO reviewer(AuthenticatedIdentity caller, String reviewer) {
		try {
			this.actionApprovalGate.requireReviewer(caller, reviewer);
			return new LineageActionCheckVO("审批要求", "PASSED", "审批人具备资格，提交后仍需审批");
		}
		catch (BusinessException failure) {
			if (failure.status() >= 500 || failure.status() == 429)
				throw failure;
			LOG.debug("动作审批资格检查未通过 code={}", failure.code());
			return new LineageActionCheckVO("审批要求", "BLOCKED", "当前审批人不可用");
		}
	}

	private LineageActionCheckVO buildPermissionCheck(String label, boolean passed, String success, String failure) {
		return new LineageActionCheckVO(label, passed ? "PASSED" : "BLOCKED", passed ? success : failure);
	}

	private record Viewer(boolean self, boolean enabled, Set<String> permissions) {
	}

}
