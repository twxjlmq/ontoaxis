package io.ontoaxis.access.integration.keycloak;

import java.net.URI;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.pagination.AccessPage;
import io.ontoaxis.core.security.identity.DirectoryDepartment;
import io.ontoaxis.core.security.identity.DirectoryUser;
import io.ontoaxis.core.security.identity.IdentityPlatformDirectory;
import io.ontoaxis.core.util.SafeLogger;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Slice;
import org.springframework.data.domain.SliceImpl;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.security.oauth2.client.AuthorizedClientServiceOAuth2AuthorizedClientManager;
import org.springframework.security.oauth2.client.InMemoryOAuth2AuthorizedClientService;
import org.springframework.security.oauth2.client.OAuth2AuthorizeRequest;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClient;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClientManager;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClientProviderBuilder;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClientService;
import org.springframework.security.oauth2.client.endpoint.RestClientClientCredentialsTokenResponseClient;
import org.springframework.security.oauth2.client.http.OAuth2ErrorResponseErrorHandler;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.core.http.converter.OAuth2AccessTokenResponseHttpMessageConverter;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

/**
 * 通过固定可信Keycloak provider读取真实用户和当前Realm的所有群组；禁止重定向，所有遍历有界。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public class KeycloakIdentityPlatformDirectory implements IdentityPlatformDirectory {

	private static final SafeLogger logger = SafeLogger.getLogger(KeycloakIdentityPlatformDirectory.class);

	private static final int MEMBER_BATCH_SIZE = 100;

	private static final int MAX_SCOPE_MEMBERS = 1000;

	private final Optional<ClientRegistrationRepository> clientRegistrationRepository;

	private final RestClient restClient;

	private volatile OAuth2AuthorizedClientManager authorizedClientManager;

	private final ThreadLocal<Long> operationDeadline = new ThreadLocal<>();

	/**
	 * 创建仅在使用时检查配置的出站目录。
	 * @param clientRegistrationRepository 可缺省客户端仓储
	 */
	public KeycloakIdentityPlatformDirectory(Optional<ClientRegistrationRepository> clientRegistrationRepository) {
		this.clientRegistrationRepository = clientRegistrationRepository;
		HttpClient httpClient = HttpClient.newBuilder()
			.connectTimeout(Duration.ofSeconds(3))
			.followRedirects(HttpClient.Redirect.NEVER)
			.build();
		JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(httpClient);
		factory.setReadTimeout(Duration.ofSeconds(5));
		this.restClient = RestClient.builder().requestFactory(factory).build();
	}

	@Override
	public String issuer() {
		return budget(() -> registration().getProviderDetails().getIssuerUri());
	}

	/** 核实独立注册与网页登录共享可信签发者，禁止任意管理地址和令牌地址。 */
	private ClientRegistration registration() {
		ClientRegistrationRepository repository = this.clientRegistrationRepository.orElseThrow(this::unavailable);
		ClientRegistration registration = repository.findByRegistrationId("keycloak-directory");
		ClientRegistration login = repository.findByRegistrationId("keycloak");
		if (registration == null || login == null
				|| !AuthorizationGrantType.CLIENT_CREDENTIALS.equals(registration.getAuthorizationGrantType())
				|| registration.getClientSecret() == null || registration.getClientSecret().isBlank()
				|| registration.getClientId().equals(login.getClientId())
				|| registration.getClientSecret().equals(login.getClientSecret())) {
			throw unavailable();
		}
		String issuer = login.getProviderDetails().getIssuerUri();
		if (issuer == null || !issuer.equals(registration.getProviderDetails().getIssuerUri())
				|| !registration.getProviderDetails().getTokenUri().equals(issuer + "/protocol/openid-connect/token")) {
			throw unavailable();
		}
		URI uri = URI.create(issuer);
		if (uri.getHost() == null || uri.getUserInfo() != null || uri.getQuery() != null || uri.getFragment() != null
				|| !("https".equals(uri.getScheme()) || "http".equals(uri.getScheme()))
				|| !uri.getPath().matches(".*/realms/[A-Za-z0-9._-]+")) {
			throw unavailable();
		}
		return registration;
	}

	/** 获取受控的服务账户令牌，不记录第三方异常原文。 */
	private synchronized String getDirectoryToken() {
		checkDeadline();
		registration();
		if (this.authorizedClientManager == null) {
			this.authorizedClientManager = createAuthorizedClientManager();
		}
		OAuth2AuthorizedClient client = this.authorizedClientManager
			.authorize(OAuth2AuthorizeRequest.withClientRegistrationId("keycloak-directory")
				.principal("ontoaxis-identity-directory")
				.build());
		if (client == null) {
			throw unavailable();
		}
		return client.getAccessToken().getTokenValue();
	}

	/**
	 * @return 使用当前只读目录客户端和受限 HTTP 配置的令牌管理器
	 */
	private OAuth2AuthorizedClientManager createAuthorizedClientManager() {
		ClientRegistrationRepository repository = this.clientRegistrationRepository.orElseThrow(this::unavailable);
		OAuth2AuthorizedClientService clients = new InMemoryOAuth2AuthorizedClientService(repository);
		AuthorizedClientServiceOAuth2AuthorizedClientManager oauth = new AuthorizedClientServiceOAuth2AuthorizedClientManager(
				repository, clients);
		RestClientClientCredentialsTokenResponseClient tokenClient = new RestClientClientCredentialsTokenResponseClient();
		tokenClient.setRestClient(this.restClient.mutate()
			.messageConverters(converters -> converters.add(0, new OAuth2AccessTokenResponseHttpMessageConverter()))
			.defaultStatusHandler(new OAuth2ErrorResponseErrorHandler())
			.build());
		oauth.setAuthorizedClientProvider(OAuth2AuthorizedClientProviderBuilder.builder()
			.clientCredentials(configurer -> configurer.accessTokenResponseClient(tokenClient))
			.build());
		return oauth;
	}

	/** 仅向由可信issuer推导的Admin REST发送GET。 */
	private <T> T requestDirectoryData(String path, Class<T> type, Object... parameters) {
		checkDeadline();
		try {
			String issuer = issuer();
			int realm = issuer.lastIndexOf("/realms/");
			String base = issuer.substring(0, realm) + "/admin" + issuer.substring(realm);
			T result = this.restClient.get()
				.uri(base + path, parameters)
				.headers(headers -> headers.setBearerAuth(getDirectoryToken()))
				.retrieve()
				.body(type);
			if (result == null) {
				throw unavailable();
			}
			return result;
		}
		catch (BusinessException exception) {
			throw exception;
		}
		catch (RestClientResponseException exception) {
			logger.warn("身份目录读取失败，HTTP状态={}", exception.getStatusCode().value());
			if (exception.getStatusCode().value() == 404) {
				throw missing();
			}
			throw unavailable();
		}
		catch (RuntimeException exception) {
			logger.warn("身份目录读取失败，分类={}", exception);
			throw unavailable();
		}
	}

	@Override
	public AccessPage<DirectoryUser> findUsers(String q, int page, int pageSize) {
		return budget(() -> {
			validatePage(q, page, pageSize);
			User[] users = searchUserPage(q, (page - 1) * pageSize, pageSize);
			Long count = requestDirectoryData("/users/count?search={q}", Long.class, q);
			if (users.length > pageSize || count < 0) {
				throw unavailable();
			}
			return new AccessPage<>(Arrays.stream(users).map(this::user).toList(), count);
		});
	}

	/**
	 * 校验出站目录查询上限。
	 * @param q 搜索词
	 * @param page 页码
	 * @param pageSize 每页数量
	 */
	private void validatePage(String q, int page, int pageSize) {
		if (q == null || q.length() > 128 || page < 1 || page > 10000 || pageSize < 1 || pageSize > 100) {
			throw new IllegalArgumentException("用户分页参数不正确");
		}
	}

	/**
	 * 实时搜索当前身份域用户。
	 * @param q 搜索词
	 * @param first 起始偏移
	 * @param max 最大返回数量
	 * @return 用户简要信息
	 */
	private User[] searchUserPage(String q, int first, int max) {
		return requestDirectoryData("/users?search={q}&first={first}&max={max}&briefRepresentation=true", User[].class,
				q, first, max);
	}

	@Override
	public Slice<DirectoryUser> findMemberCandidates(String q, String departmentId, int page, int pageSize) {
		return budget(() -> {
			validatePage(q, page, pageSize);
			int first = (page - 1) * pageSize;
			// 群组成员接口没有总数，多取一条判断是否还有下一页。
			User[] candidates;
			if (departmentId == null || departmentId.isBlank()) {
				candidates = searchUserPage(q, first, pageSize + 1);
			}
			else {
				if (!q.isBlank()) {
					throw new IllegalArgumentException("按部门浏览与全局搜索不能同时使用");
				}
				candidates = departmentMembers(departmentId, first, pageSize + 1);
			}
			if (candidates.length > pageSize + 1) {
				throw unavailable();
			}
			return new SliceImpl<>(Arrays.stream(candidates).limit(pageSize).map(this::user).toList(),
					PageRequest.of(page - 1, pageSize), candidates.length > pageSize);
		});
	}

	/**
	 * 按部门层级顺序合并成员。同一用户可属于多个群组，去重后才计算分页偏移。
	 * @param departmentId 起始部门
	 * @param first 跳过的用户数
	 * @param max 最多读取的用户数，含判断下一页所需的一条
	 * @return 当前页候选
	 */
	private User[] departmentMembers(String departmentId, int first, int max) {
		Set<String> departments = findDepartmentAndDescendantIds(Set.of(departmentId));
		if (departments.size() == 1) {
			return directMembers(departmentId, first, max);
		}
		Set<String> seen = new HashSet<>();
		List<User> page = new ArrayList<>(max);
		int batches = 0;
		for (String groupId : departments) {
			for (int offset = 0;; offset += MEMBER_BATCH_SIZE) {
				if (++batches > 10000) {
					throw limit();
				}
				User[] members = directMembers(groupId, offset, MEMBER_BATCH_SIZE);
				for (User member : members) {
					validateDirectoryId(member.id());
					if (!seen.add(member.id()) || seen.size() <= first) {
						continue;
					}
					page.add(member);
					if (page.size() == max) {
						return page.toArray(User[]::new);
					}
				}
				if (members.length < MEMBER_BATCH_SIZE) {
					break;
				}
			}
		}
		return page.toArray(User[]::new);
	}

	/**
	 * 分页读取单个群组的直接成员。
	 * @param departmentId 群组标识
	 * @param first 起始偏移
	 * @param max 读取上限
	 * @return 当前批次的群组成员
	 */
	private User[] directMembers(String departmentId, int first, int max) {
		User[] members = requestDirectoryData("/groups/{id}/members?first={first}&max={max}&briefRepresentation=true",
				User[].class, departmentId, first, max);
		if (members.length > max) {
			throw unavailable();
		}
		return members;
	}

	@Override
	public Set<String> findDepartmentMemberIds(String departmentId) {
		validateDirectoryId(departmentId);
		return budget(() -> {
			Set<String> ids = new HashSet<>();
			// 最后一批须能证明已读完。满页时继续探测，不能把被截断的成员用作授权依据。
			for (int offset = 0; offset <= MAX_SCOPE_MEMBERS; offset += MEMBER_BATCH_SIZE) {
				User[] members = directMembers(departmentId, offset, MEMBER_BATCH_SIZE);
				if (offset + members.length > MAX_SCOPE_MEMBERS) {
					throw limit();
				}
				for (User member : members) {
					if (member == null || member.enabled() == null || !validId(member.id())) {
						throw unavailable();
					}
					if (isDepartmentUser(member)) {
						ids.add(member.id());
					}
				}
				if (members.length < MEMBER_BATCH_SIZE) {
					return Set.copyOf(ids);
				}
			}
			throw limit();
		});
	}

	@Override
	public Slice<String> findMachineClients(String query, int page, int pageSize) {
		return budget(() -> {
			validatePage(query, page, pageSize);
			Set<String> reserved = reservedClients();
			MachineClient[] clients = requestDirectoryData(
					"/clients?clientId={query}&search=true&first={first}&max={max}", MachineClient[].class,
					query.strip(), (page - 1) * pageSize, pageSize + 1);
			if (clients.length > pageSize + 1)
				throw unavailable();
			List<String> ids = Arrays.stream(clients)
				.limit(pageSize)
				.filter(client -> independent(client.clientId(), reserved) && eligible(client))
				.map(MachineClient::clientId)
				.distinct()
				.toList();
			return new SliceImpl<>(ids, PageRequest.of(page - 1, pageSize), clients.length > pageSize);
		});
	}

	/**
	 * @return 系统登录和只读目录使用的客户端标识
	 */
	private Set<String> reservedClients() {
		ClientRegistration directory = registration();
		ClientRegistration web = this.clientRegistrationRepository.orElseThrow(this::unavailable)
			.findByRegistrationId("keycloak");
		return Set.of(directory.getClientId(), web.getClientId());
	}

	/** 判断公开标识是否合法且独立于本系统客户端。 */
	private boolean independent(String clientId, Set<String> reserved) {
		return clientId != null && clientId.matches("[a-zA-Z0-9_.-]{1,128}") && !reserved.contains(clientId);
	}

	/** 搜索与保存使用同一组机密客户端条件，服务主体在保存时实时核实。 */
	private boolean eligible(MachineClient client) {
		return Boolean.TRUE.equals(client.enabled()) && Boolean.TRUE.equals(client.serviceAccountsEnabled())
				&& Boolean.FALSE.equals(client.publicClient()) && Boolean.FALSE.equals(client.standardFlowEnabled())
				&& Boolean.FALSE.equals(client.directAccessGrantsEnabled())
				&& Boolean.FALSE.equals(client.implicitFlowEnabled()) && !Boolean.TRUE.equals(client.bearerOnly())
				&& "openid-connect".equals(client.protocol());
	}

	@Override
	public String getServiceAccountSubject(String clientId) {
		return budget(() -> {
			if (!independent(clientId, reservedClients())) {
				throw new BusinessException(400, "INVALID_MACHINE_CLIENT", "请选择独立的服务客户端");
			}
			MachineClient[] clients = requestDirectoryData("/clients?clientId={clientId}&max=2", MachineClient[].class,
					clientId);
			if (clients.length != 1 || !clientId.equals(clients[0].clientId()))
				throw missing();
			MachineClient client = clients[0];
			validateDirectoryId(client.id());
			if (!eligible(client)) {
				throw new BusinessException(400, "INVALID_MACHINE_CLIENT", "需使用启用服务账号且关闭用户登录流程的独立机密客户端");
			}
			User service = requestDirectoryData("/clients/{id}/service-account-user", User.class, client.id());
			validateDirectoryId(service.id());
			// 26.8.2 的专用端点通过客户端 UUID 关联用户，响应可能省略 serviceAccountClientId。
			if (!Boolean.TRUE.equals(service.enabled())
					|| (service.serviceAccountClientId() != null && !clientId.equals(service.serviceAccountClientId())))
				throw missing();
			return service.id();
		});
	}

	/**
	 * 只反序列化核验服务账号所需的非敏感配置。
	 *
	 * @param id 客户端内部标识
	 * @param clientId 客户端公开标识
	 * @param enabled 是否启用
	 * @param serviceAccountsEnabled 是否启用服务账号
	 * @param publicClient 是否公开客户端
	 * @param standardFlowEnabled 是否允许授权码
	 * @param directAccessGrantsEnabled 是否允许密码登录
	 * @param implicitFlowEnabled 是否允许隐式登录
	 * @param bearerOnly 是否仅接收令牌
	 * @param protocol 客户端协议
	 * @author 乌草坡
	 * @since 0.1.0
	 */
	@com.fasterxml.jackson.annotation.JsonIgnoreProperties(ignoreUnknown = true)
	public record MachineClient(String id, String clientId, Boolean enabled, Boolean serviceAccountsEnabled,
			Boolean publicClient, Boolean standardFlowEnabled, Boolean directAccessGrantsEnabled,
			Boolean implicitFlowEnabled, Boolean bearerOnly, String protocol) {
	}

	@Override
	public DirectoryUser getUser(String userId) {
		return budget(() -> {
			validateDirectoryId(userId);
			User found = requestDirectoryData("/users/{id}", User.class, userId);
			if (!userId.equals(found.id())) {
				throw unavailable();
			}
			if (found.serviceAccountClientId() != null) {
				throw missing();
			}
			return user(found);
		});
	}

	/**
	 * Keycloak 26.8.2 的成员及用户详情可能省略服务账号关联。 仅在部门自动展开时保守排除默认服务账号前缀，不能以用户名授予数据权限。
	 * @param user 已读取的目录成员
	 * @return 是否可自动纳入部门的用户范围
	 */
	private boolean isDepartmentUser(User user) {
		if (!user.enabled() || user.serviceAccountClientId() != null) {
			return false;
		}
		if (user.username() == null || user.username().isBlank()) {
			throw unavailable();
		}
		return !user.username().startsWith("service-account-");
	}

	/** 将必要用户字段投影为公开快照。 */
	private DirectoryUser user(User user) {
		validateDirectoryId(user.id());
		String name = ((user.firstName() == null ? "" : user.firstName()) + " "
				+ (user.lastName() == null ? "" : user.lastName()))
			.trim();
		return new DirectoryUser(user.id(), user.username(), name.isEmpty() ? user.username() : name,
				Boolean.TRUE.equals(user.enabled()));
	}

	@Override
	public DirectoryDepartment getDepartment(String departmentId) {
		return budget(() -> department(group(departmentId)));
	}

	/**
	 * 校验请求与响应中的群组标识一致。
	 * @param departmentId 查询的群组标识
	 * @return 身份平台群组
	 */
	private Group group(String departmentId) {
		validateDirectoryId(departmentId);
		Group group = requestDirectoryData("/groups/{id}", Group.class, departmentId);
		if (!departmentId.equals(group.id())) {
			throw unavailable();
		}
		return group;
	}

	/**
	 * 只读取一层，多取一个节点检测超限，避免默认分页截断。
	 * @param parentId 父群组ID，空时查询身份域的所有顶级群组
	 * @return 当前层级的群组
	 */
	private Group[] children(String parentId) {
		Group[] groups;
		if (parentId == null) {
			groups = requestDirectoryData("/groups?first=0&max=501&briefRepresentation=false&populateHierarchy=false",
					Group[].class);
		}
		else {
			validateDirectoryId(parentId);
			groups = requestDirectoryData("/groups/{id}/children?first=0&max=501&briefRepresentation=false",
					Group[].class, parentId);
		}
		if (groups.length > 500) {
			throw limit();
		}
		for (Group group : groups) {
			validateDirectoryId(group.id());
			if (!Objects.equals(parentId, group.parentId())) {
				throw unavailable();
			}
		}
		return groups;
	}

	/**
	 * 优先使用当前层响应中的子群组计数，缺失时才探测子节点。
	 * @param group 目录群组
	 * @return 部门树节点
	 */
	private DirectoryDepartment department(Group group) {
		boolean hasChildren = group.subGroupCount() != null ? group.subGroupCount() > 0
				: requestDirectoryData("/groups/{id}/children?first=0&max=1&briefRepresentation=true", Group[].class,
						group.id()).length > 0;
		return new DirectoryDepartment(group.id(), group.parentId(), group.name(), group.path(), hasChildren);
	}

	@Override
	public List<DirectoryDepartment> findDepartments(String parentId) {
		return budget(() -> {
			String parent = parentId == null || parentId.isBlank() ? null : parentId;
			Group[] groups = children(parent);
			return Arrays.stream(groups).map(this::department).toList();
		});
	}

	@Override
	public Set<String> findUserDepartmentIds(String userId) {
		return budget(() -> getUser(userId).enabled() ? findUserDepartments(userId).stream()
			.map(DirectoryDepartment::id)
			.collect(Collectors.toUnmodifiableSet()) : Set.of());
	}

	@Override
	public List<DirectoryDepartment> findUserDepartments(String userId) {
		validateDirectoryId(userId);
		return budget(() -> {
			Map<String, DirectoryDepartment> ids = new LinkedHashMap<>();
			for (int page = 0; page < 20; page++) {
				Group[] groups = requestDirectoryData(
						"/users/{id}/groups?first={first}&max=100&briefRepresentation=false", Group[].class, userId,
						page * 100);
				if (groups.length > 100) {
					throw limit();
				}
				for (Group candidate : groups) {
					validateDirectoryId(candidate.id());
					ids.put(candidate.id(), new DirectoryDepartment(candidate.id(), candidate.parentId(),
							candidate.name(), candidate.path(), false));
				}
				if (groups.length < 100) {
					return List.copyOf(ids.values());
				}
			}
			throw limit();

		});
	}

	@Override
	public Set<String> findDepartmentAndDescendantIds(Set<String> departmentIds) {
		return budget(() -> {
			if (departmentIds == null || departmentIds.size() > 100) {
				throw new IllegalArgumentException("部门选择数量不正确");
			}
			Set<String> result = new LinkedHashSet<>();
			for (String departmentId : departmentIds) {
				Set<String> visited = new HashSet<>();
				ArrayDeque<Group> queue = new ArrayDeque<>();
				queue.add(group(departmentId));
				while (!queue.isEmpty()) {
					checkDeadline();
					Group next = queue.remove();
					if (!visited.add(next.id())) {
						throw unavailable();
					}
					result.add(next.id());
					if (result.size() > 1000 || visited.size() > 1000) {
						throw limit();
					}
					if (next.subGroupCount() == null || next.subGroupCount() > 0) {
						Collections.addAll(queue, children(next.id()));
					}
				}
			}
			return Collections.unmodifiableSet(result);
		});
	}

	/** 拒绝路径控制字符和任意URL。 */
	private void validateDirectoryId(String id) {
		if (!validId(id)) {
			throw new IllegalArgumentException("身份目录标识不正确");
		}
	}

	/**
	 * @param id 请求或目录返回的稳定标识
	 * @return 是否符合当前目录标识约束
	 */
	private boolean validId(String id) {
		return id != null && id.matches("[A-Za-z0-9_-]{1,128}");
	}

	/**
	 * 创建身份目录不可用错误。
	 * @return 不泄漏第三方协议内容的目录不可用错误
	 */
	private BusinessException unavailable() {
		return new BusinessException(503, "IDENTITY_DIRECTORY_UNAVAILABLE", "身份目录暂不可用，请联系管理员检查只读目录配置。");
	}

	/**
	 * 创建目录记录不存在错误。
	 * @return 用户或群组不存在的统一错误
	 */
	private BusinessException missing() {
		return new BusinessException(404, "IDENTITY_DIRECTORY_NOT_FOUND", "用户或部门不存在。");
	}

	/**
	 * 创建目录超限错误。
	 * @return 有界读取的明确拒绝
	 */
	private BusinessException limit() {
		return new BusinessException(422, "IDENTITY_DIRECTORY_LIMIT", "目录超出读取上限，请缩小部门范围。");
	}

	/**
	 * Keycloak用户响应中使用的最小字段。
	 *
	 * @param id 稳定ID
	 * @param username 登录名
	 * @param firstName 可空名字
	 * @param lastName 可空姓氏
	 * @param enabled 是否启用，可空时拒绝视为启用
	 * @param serviceAccountClientId 服务账号对应的客户端标识，普通用户为空
	 * @author 乌草坡
	 * @since 0.1.0
	 */
	public record User(String id, String username, String firstName, String lastName, Boolean enabled,
			String serviceAccountClientId) {
	}

	/**
	 * Keycloak群组响应中使用的最小字段。
	 *
	 * @param id 群组ID
	 * @param parentId 可空直接父群组ID
	 * @param name 群组名称
	 * @param path 展示路径
	 * @param subGroupCount 直属子群组数量，旧版可能缺省
	 * @author 乌草坡
	 * @since 0.1.0
	 */
	public record Group(String id, String parentId, String name, String path, Long subGroupCount) {
	}

	/** 在嵌套目录操作中继承十秒总预算，结束时清理线程状态。 */
	private <T> T budget(java.util.function.Supplier<T> operation) {
		boolean outer = this.operationDeadline.get() == null;
		if (outer) {
			this.operationDeadline.set(System.nanoTime() + Duration.ofSeconds(10).toNanos());
		}
		try {
			checkDeadline();
			return operation.get();
		}
		finally {
			if (outer) {
				this.operationDeadline.remove();
			}
		}
	}

	/** 在下一次出站请求前拒绝超时操作，最迟额外等待一个有界请求窗口。 */
	private void checkDeadline() {
		Long deadline = this.operationDeadline.get();
		if (deadline != null && System.nanoTime() - deadline >= 0) {
			throw unavailable();
		}
	}

}
