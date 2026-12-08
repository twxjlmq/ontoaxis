package io.ontoaxis.access.integration.keycloak;

import java.net.URI;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import io.ontoaxis.access.config.IdentityPlatformProperties;
import io.ontoaxis.platform.web.AccessPage;
import io.ontoaxis.platform.security.identity.DirectoryDepartment;
import io.ontoaxis.platform.security.identity.DirectoryUser;
import io.ontoaxis.platform.security.identity.IdentityPlatformDirectory;
import io.ontoaxis.platform.web.BusinessException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.security.oauth2.client.AuthorizedClientServiceOAuth2AuthorizedClientManager;
import org.springframework.security.oauth2.client.InMemoryOAuth2AuthorizedClientService;
import org.springframework.security.oauth2.client.OAuth2AuthorizeRequest;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClientManager;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClientProviderBuilder;
import org.springframework.security.oauth2.client.endpoint.RestClientClientCredentialsTokenResponseClient;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

/**
 * 通过固定可信Keycloak provider读取真实用户和根内Realm Groups；禁止重定向，所有遍历有界。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public class KeycloakIdentityPlatformDirectory implements IdentityPlatformDirectory {

	private static final Logger logger = LoggerFactory.getLogger(KeycloakIdentityPlatformDirectory.class);

	private final IdentityPlatformProperties identityPlatformProperties;

	private final Optional<ClientRegistrationRepository> clientRegistrationRepository;

	private final RestClient restClient;

	private volatile OAuth2AuthorizedClientManager authorizedClientManager;

	private final ThreadLocal<Long> operationDeadline = new ThreadLocal<>();

	/**
	 * 创建仅在使用时检查配置的出站目录。
	 * @param identityPlatformProperties 根群组配置
	 * @param clientRegistrationRepository 可缺省客户端仓储
	 */
	public KeycloakIdentityPlatformDirectory(IdentityPlatformProperties identityPlatformProperties,
			Optional<ClientRegistrationRepository> clientRegistrationRepository) {
		this.identityPlatformProperties = identityPlatformProperties;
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
		return budget(() -> {
			return registration().getProviderDetails().getIssuerUri();

		});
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
	private synchronized String token() {
		checkDeadline();
		registration();
		if (this.authorizedClientManager == null) {
			ClientRegistrationRepository repository = this.clientRegistrationRepository.orElseThrow(this::unavailable);
			AuthorizedClientServiceOAuth2AuthorizedClientManager manager = new AuthorizedClientServiceOAuth2AuthorizedClientManager(
					repository, new InMemoryOAuth2AuthorizedClientService(repository));
			RestClientClientCredentialsTokenResponseClient tokenClient = new RestClientClientCredentialsTokenResponseClient();
			tokenClient.setRestClient(this.restClient.mutate()
				.messageConverters(converters -> converters.add(0,
						new org.springframework.security.oauth2.core.http.converter.OAuth2AccessTokenResponseHttpMessageConverter()))
				.defaultStatusHandler(
						new org.springframework.security.oauth2.client.http.OAuth2ErrorResponseErrorHandler())
				.build());
			manager.setAuthorizedClientProvider(OAuth2AuthorizedClientProviderBuilder.builder()
				.clientCredentials(configurer -> configurer.accessTokenResponseClient(tokenClient))
				.build());
			this.authorizedClientManager = manager;
		}
		org.springframework.security.oauth2.client.OAuth2AuthorizedClient client = this.authorizedClientManager
			.authorize(OAuth2AuthorizeRequest.withClientRegistrationId("keycloak-directory")
				.principal("ontoaxis-identity-directory")
				.build());
		if (client == null) {
			throw unavailable();
		}
		return client.getAccessToken().getTokenValue();
	}

	/** 仅向由可信issuer推导的Admin REST发送GET。 */
	private <T> T read(String path, Class<T> type, Object... parameters) {
		checkDeadline();
		try {
			String issuer = issuer();
			int realm = issuer.lastIndexOf("/realms/");
			String base = issuer.substring(0, realm) + "/admin" + issuer.substring(realm);
			T result = this.restClient.get()
				.uri(base + path, parameters)
				.headers(headers -> headers.setBearerAuth(token()))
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
			logger.warn("身份目录读取失败，分类={}", exception.getClass().getSimpleName());
			throw unavailable();
		}
	}

	@Override
	public AccessPage<DirectoryUser> findUsers(String q, int page, int pageSize) {
		return budget(() -> {
			if (q == null || q.length() > 128 || page < 1 || page > 10000 || pageSize < 1 || pageSize > 100) {
				throw new IllegalArgumentException("用户分页参数不正确");
			}
			User[] users = read("/users?search={q}&first={first}&max={max}&briefRepresentation=true", User[].class, q,
					(page - 1) * pageSize, pageSize);
			Long count = read("/users/count?search={q}", Long.class, q);
			if (users.length > pageSize || count < 0) {
				throw unavailable();
			}
			return new AccessPage<>(java.util.Arrays.stream(users).map(this::user).toList(), count);

		});
	}

	@Override
	public DirectoryUser getUser(String userId) {
		return budget(() -> {
			id(userId);
			return user(read("/users/{id}", User.class, userId));

		});
	}

	/** 将必要用户字段投影为公开快照。 */
	private DirectoryUser user(User user) {
		id(user.id());
		String name = ((user.firstName() == null ? "" : user.firstName()) + " "
				+ (user.lastName() == null ? "" : user.lastName()))
			.trim();
		return new DirectoryUser(user.id(), user.username(), name.isEmpty() ? user.username() : name,
				Boolean.TRUE.equals(user.enabled()));
	}

	/** 获取配置根，未配置不允许任何部门查询。 */
	private Group root() {
		String root = this.identityPlatformProperties.getRootGroupId();
		if (root == null || root.isBlank()) {
			throw unavailable();
		}
		id(root);
		return read("/groups/{id}", Group.class, root);
	}

	/** 根据真实parentId逐级验证根归属，不信任同名前缀路径。 */
	private boolean withinRoot(Group group, Group root) {
		Set<String> visited = new HashSet<>();
		for (int depth = 0; depth < 64; depth++) {
			if (!visited.add(group.id())) {
				throw unavailable();
			}
			if (root.id().equals(group.id())) {
				return true;
			}
			if (group.parentId() == null) {
				return false;
			}
			id(group.parentId());
			group = read("/groups/{id}", Group.class, group.parentId());
		}
		throw unavailable();
	}

	@Override
	public DirectoryDepartment getDepartment(String departmentId) {
		return budget(() -> {
			id(departmentId);
			Group root = root();
			Group group = read("/groups/{id}", Group.class, departmentId);
			if (!withinRoot(group, root)) {
				throw missing();
			}
			return department(group, root.id());

		});
	}

	/** 读取最多501个直接子群组，避免服务端默认分页截断。 */
	private Group[] children(String groupId) {
		Group[] groups = read("/groups/{id}/children?first=0&max=501&briefRepresentation=false", Group[].class,
				groupId);
		if (groups.length > 500) {
			throw limit();
		}
		return groups;
	}

	/** 精确查询是否存在直接子节点，不依赖可缺省的subGroupCount。 */
	private DirectoryDepartment department(Group group, String rootId) {
		Group[] child = read("/groups/{id}/children?first=0&max=1&briefRepresentation=true", Group[].class, group.id());
		return new DirectoryDepartment(group.id(), group.id().equals(rootId) ? null : group.parentId(), group.name(),
				group.path(), child.length > 0);
	}

	@Override
	public List<DirectoryDepartment> findDepartments(String parentId) {
		return budget(() -> {
			Group root = root();
			if (parentId == null || parentId.isBlank()) {
				return List.of(department(root, root.id()));
			}
			getDepartment(parentId);
			return java.util.Arrays.stream(children(parentId)).map(group -> department(group, root.id())).toList();

		});
	}

	@Override
	public Set<String> findUserDepartmentIds(String userId) {
		return budget(() -> {
			getUser(userId);
			Group root = root();
			Set<String> ids = new LinkedHashSet<>();
			for (int page = 0; page < 20; page++) {
				Group[] groups = read("/users/{id}/groups?first={first}&max=100&briefRepresentation=false",
						Group[].class, userId, page * 100);
				if (groups.length > 100) {
					throw limit();
				}
				for (Group candidate : groups) {
					id(candidate.id());
					Group group = read("/groups/{id}", Group.class, candidate.id());
					if (withinRoot(group, root)) {
						ids.add(group.id());
					}
				}
				if (groups.length < 100) {
					return Set.copyOf(ids);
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
				getDepartment(departmentId);
				Set<String> visited = new HashSet<>();
				ArrayDeque<String> queue = new ArrayDeque<>();
				queue.add(departmentId);
				while (!queue.isEmpty()) {
					checkDeadline();
					String next = queue.remove();
					if (!visited.add(next)) {
						throw unavailable();
					}
					result.add(next);
					if (result.size() > 1000 || visited.size() > 1000) {
						throw limit();
					}
					for (Group child : children(next)) {
						id(child.id());
						if (!next.equals(child.parentId())) {
							throw unavailable();
						}
						queue.add(child.id());
					}
				}
			}
			return Set.copyOf(result);

		});
	}

	/** 拒绝路径控制字符和任意URL。 */
	private void id(String id) {
		if (id == null || !id.matches("[A-Za-z0-9_-]{1,128}")) {
			throw new IllegalArgumentException("身份目录标识不正确");
		}
	}

	/**
	 * 创建身份目录不可用错误。
	 * @return 不泄漏第三方协议内容的目录不可用错误
	 */
	private BusinessException unavailable() {
		return new BusinessException(503, "IDENTITY_DIRECTORY_UNAVAILABLE", "身份目录暂不可用，请联系管理员检查只读目录配置。");
	}

	/**
	 * 创建不存在或根外部门错误。
	 * @return 不存在或超出根范围的统一错误
	 */
	private BusinessException missing() {
		return new BusinessException(404, "IDENTITY_DIRECTORY_NOT_FOUND", "用户或部门不存在，或不属于配置的部门根。");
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
	 * @author 乌草坡
	 * @since 0.1.0
	 */
	public record User(String id, String username, String firstName, String lastName, Boolean enabled) {
	}

	/**
	 * Keycloak群组响应中使用的最小字段。
	 *
	 * @param id 群组ID
	 * @param parentId 可空直接父群组ID
	 * @param name 群组名称
	 * @param path 展示路径，不参与根归属判定
	 * @author 乌草坡
	 * @since 0.1.0
	 */
	public record Group(String id, String parentId, String name, String path) {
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
