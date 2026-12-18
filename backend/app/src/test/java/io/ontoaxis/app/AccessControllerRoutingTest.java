package io.ontoaxis.app;

import java.util.List;
import java.util.Map;
import java.util.Set;

import io.ontoaxis.access.controller.CurrentPermissionController;
import io.ontoaxis.basic.controller.IdentityDirectoryController;
import io.ontoaxis.basic.controller.PermissionController;
import io.ontoaxis.basic.controller.RoleController;
import io.ontoaxis.basic.controller.RoleMemberController;
import io.ontoaxis.basic.controller.RolePermissionController;
import io.ontoaxis.basic.dto.RoleDTO;
import io.ontoaxis.basic.service.IdentityDirectoryService;
import io.ontoaxis.basic.service.PermissionCatalogService;
import io.ontoaxis.basic.service.RoleManagementService;
import io.ontoaxis.basic.service.RoleMemberService;
import io.ontoaxis.basic.service.RolePermissionService;
import io.ontoaxis.core.pagination.AccessPage;
import io.ontoaxis.core.security.authorization.AuthorizationService;
import io.ontoaxis.web.controller.ApiExceptionHandler;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 验证控制器拆分后原有路由、请求绑定、校验及禁止缓存契约。
 * <p>
 * 这里只模拟服务结果验证HTTP适配；服务鉴权、事务和并发由PG集成测试负责。
 * </p>
 *
 * @author 乌草坡
 * @since 0.1.0
 */
class AccessControllerRoutingTest {

	private static final String ROLE_ID = "123e4567-e89b-12d3-a456-426614174000";

	private final RoleManagementService roleManagementService = mock(RoleManagementService.class);

	private final PermissionCatalogService permissionCatalogService = mock(PermissionCatalogService.class);

	private final RolePermissionService rolePermissionService = mock(RolePermissionService.class);

	private final RoleMemberService roleMemberService = mock(RoleMemberService.class);

	private final IdentityDirectoryService identityDirectoryService = mock(IdentityDirectoryService.class);

	private final AuthorizationService authorizationService = mock(AuthorizationService.class);

	private MockMvc mockMvc;

	/** 注册全部独立控制器，同时检查重复映射和装配依赖。 */
	@BeforeEach
	void configureControllers() {
		var noStoreInterceptor = new org.springframework.web.servlet.mvc.WebContentInterceptor();
		noStoreInterceptor.setCacheControl(org.springframework.http.CacheControl.noStore());
		this.mockMvc = MockMvcBuilders
			.standaloneSetup(new RoleController(this.roleManagementService, BusinessWriteFixtures.bindingContext()),
					new PermissionController(this.permissionCatalogService),
					new RolePermissionController(this.rolePermissionService, BusinessWriteFixtures.bindingContext()),
					new RoleMemberController(this.roleMemberService, BusinessWriteFixtures.bindingContext()),
					new IdentityDirectoryController(this.identityDirectoryService),
					new CurrentPermissionController(this.authorizationService))
			.setControllerAdvice(new ApiExceptionHandler())
			.addInterceptors(noStoreInterceptor)
			.build();
	}

	/** 六类读取路径仍可绑定，保留结果及no-store响应。 */
	@Test
	void preservesReadRoutesAndUncachedResponses() throws Exception {
		when(this.roleManagementService.findRoles("", 1, 20)).thenReturn(new AccessPage<>(List.of(), 0));
		when(this.permissionCatalogService.findDefinitions()).thenReturn(List.of());
		when(this.rolePermissionService.findRolePermissions(ROLE_ID)).thenReturn(List.of());
		when(this.roleMemberService.findRoleMembers(ROLE_ID)).thenReturn(List.of());
		when(this.identityDirectoryService.findIdentities("", 1, 20)).thenReturn(new AccessPage<>(List.of(), 0));
		when(this.authorizationService.currentPermissions()).thenReturn(Set.of("system:role:authorize"));
		for (String path : List.of("/role/list", "/permission/list", "/role/" + ROLE_ID + "/permission/list",
				"/role/" + ROLE_ID + "/member/list", "/identity/list", "/current-permission/list")) {
			String body = this.mockMvc
				.perform(get((path.startsWith("/current-permission/") ? "/api/access" : "/api/system") + path))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.code").value(200))
				.andExpect(jsonPath("$.msg").isString())
				.andExpect(header().string("Cache-Control", "no-store"))
				.andReturn()
				.getResponse()
				.getContentAsString();
			assertThat(body).isNotBlank();
		}
		verify(this.roleManagementService).findRoles("", 1, 20);
		verify(this.identityDirectoryService).findIdentities("", 1, 20);
	}

	/** 九个命令路径保持请求形状、目标ID及结果，成员分配/撤销调用独立用例。 */
	@Test
	void preservesCommandBindingsAndResults() throws Exception {
		RoleDTO role = new RoleDTO(ROLE_ID, "reader", "读取者", true, false, 0, null);
		when(this.roleManagementService.createRole("reader", "读取者", true, BusinessWriteFixtures.metadata()))
			.thenReturn(role);
		when(this.roleManagementService.updateRole(ROLE_ID, "读取者", true, 0, BusinessWriteFixtures.metadata()))
			.thenReturn(role);
		when(this.rolePermissionService.replaceRolePermissions(ROLE_ID, List.of(), 0, BusinessWriteFixtures.metadata()))
			.thenReturn(role);
		when(this.rolePermissionService.grantRolePermissions(ROLE_ID, List.of(), BusinessWriteFixtures.metadata()))
			.thenReturn(role);
		when(this.rolePermissionService.revokeRolePermissions(ROLE_ID, List.of(), BusinessWriteFixtures.metadata()))
			.thenReturn(role);
		when(this.rolePermissionService.changeRolePermissions(ROLE_ID, List.of(), List.of(),
				BusinessWriteFixtures.metadata()))
			.thenReturn(role);
		when(this.roleMemberService.assignRoleMembers(ROLE_ID, "issuer", List.of("subject"),
				BusinessWriteFixtures.metadata()))
			.thenReturn(role);
		when(this.roleMemberService.revokeRoleMember(ROLE_ID, "issuer", "subject", BusinessWriteFixtures.metadata()))
			.thenReturn(role);
		Map<String, String> commands = Map.of("create", "{\"code\":\"reader\",\"name\":\"读取者\",\"enabled\":true}",
				ROLE_ID + "/update", "{\"name\":\"读取者\",\"enabled\":true,\"version\":0}", ROLE_ID + "/delete", "",
				ROLE_ID + "/permission/replace", "{\"permissionCodes\":[],\"version\":0}",
				ROLE_ID + "/permission/grant", "{\"permissionCodes\":[]}", ROLE_ID + "/permission/revoke",
				"{\"permissionCodes\":[]}", ROLE_ID + "/permission/change",
				"{\"grantedPermissionCodes\":[],\"revokedPermissionCodes\":[]}", ROLE_ID + "/member/assign",
				"{\"issuer\":\"issuer\",\"subjects\":[\"subject\"]}", ROLE_ID + "/member/revoke",
				"{\"issuer\":\"issuer\",\"subject\":\"subject\"}");
		for (var command : commands.entrySet()) {
			String body = this.mockMvc
				.perform(post("/api/system/role/" + command.getKey()).contentType(MediaType.APPLICATION_JSON)
					.content(command.getValue()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.code").value(200))
				.andExpect(jsonPath("$.msg").isString())
				.andExpect(header().string("Cache-Control", "no-store"))
				.andReturn()
				.getResponse()
				.getContentAsString();
			assertThat(body).contains(command.getKey().endsWith("/delete") ? "\"code\":200" : ROLE_ID);
		}
		verify(this.roleManagementService).updateRole(ROLE_ID, "读取者", true, 0, BusinessWriteFixtures.metadata());
		verify(this.roleManagementService).deleteRole(ROLE_ID, BusinessWriteFixtures.metadata());
		verify(this.rolePermissionService).changeRolePermissions(ROLE_ID, List.of(), List.of(),
				BusinessWriteFixtures.metadata());
		verify(this.roleMemberService).assignRoleMembers(ROLE_ID, "issuer", List.of("subject"),
				BusinessWriteFixtures.metadata());
		verify(this.roleMemberService).revokeRoleMember(ROLE_ID, "issuer", "subject", BusinessWriteFixtures.metadata());
	}

	/** DTO迁移不能遗漏Bean Validation，非法版本或缺失集合在调用服务前拒绝。 */
	@Test
	void rejectsInvalidCommandsBeforeCallingServices() throws Exception {
		this.mockMvc
			.perform(post("/api/system/role/" + ROLE_ID + "/update").contentType(MediaType.APPLICATION_JSON)
				.content("{\"name\":\"读取者\",\"enabled\":true,\"version\":-1}"))
			.andExpect(status().isBadRequest());
		this.mockMvc
			.perform(post("/api/system/role/" + ROLE_ID + "/permission/grant").contentType(MediaType.APPLICATION_JSON)
				.content("{\"permissionCodes\":null}"))
			.andExpect(status().isBadRequest());
		verifyNoInteractions(this.roleManagementService, this.rolePermissionService);
	}

	/** 公共分页请求统一默认值，响应包含完整分页元数据。 */
	@Test
	void returnsDefaultPageEnvelope() throws Exception {
		when(this.roleManagementService.findRoles("", 1, 20)).thenReturn(new AccessPage<>(List.of(), 0));
		this.mockMvc.perform(get("/api/system/role/list"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.code").value(200))
			.andExpect(jsonPath("$.data.items").isArray())
			.andExpect(jsonPath("$.data.total").value(0))
			.andExpect(jsonPath("$.data.page").value(1))
			.andExpect(jsonPath("$.data.pageSize").value(20))
			.andExpect(jsonPath("$.items").doesNotExist());
	}

	/** 自定义分页与搜索条件按VO绑定，越界与非法文本在调用服务前返回整型400。 */
	@Test
	void bindsCustomPageAndRejectsInvalidPage() throws Exception {
		when(this.roleManagementService.findRoles("reader", 2, 5)).thenReturn(new AccessPage<>(List.of(), 7));
		this.mockMvc
			.perform(get("/api/system/role/list").param("q", "reader").param("page", "2").param("pageSize", "5"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.page").value(2))
			.andExpect(jsonPath("$.data.pageSize").value(5))
			.andExpect(jsonPath("$.data.total").value(7));
		verify(this.roleManagementService).findRoles("reader", 2, 5);
		for (String page : List.of("0", "-1", "100001", "invalid")) {
			this.mockMvc.perform(get("/api/system/identity/list").param("page", page))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value(400))
				.andExpect(jsonPath("$.msg").isString())
				.andExpect(jsonPath("$.data").doesNotExist());
		}
		for (String size : List.of("0", "101")) {
			this.mockMvc.perform(get("/api/system/identity/list").param("pageSize", size))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value(400));
		}
		verifyNoInteractions(this.identityDirectoryService);
	}

	/** 删除只返回基础响应，列表与对象使用各自的数据包装。 */
	@Test
	void distinguishesBaseListAndObjectResponses() throws Exception {
		this.mockMvc.perform(post("/api/system/role/" + ROLE_ID + "/delete"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.code").value(200))
			.andExpect(jsonPath("$.data").doesNotExist())
			.andExpect(jsonPath("$.success").doesNotExist());
		when(this.permissionCatalogService.findDefinitions()).thenReturn(List.of());
		this.mockMvc.perform(get("/api/system/permission/list"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data").isArray());
		RoleDTO role = new RoleDTO(ROLE_ID, "reader", "读取者", true, false, 0, null);
		when(this.roleManagementService.createRole("reader", "读取者", true, BusinessWriteFixtures.metadata()))
			.thenReturn(role);
		this.mockMvc
			.perform(post("/api/system/role/create").contentType(MediaType.APPLICATION_JSON)
				.content("{\"code\":\"reader\",\"name\":\"读取者\",\"enabled\":true}"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.id").value(ROLE_ID));
	}

	/** 省略编码的HTTP请求交给服务生成，响应返回实际业务编码。 */
	@Test
	void acceptsRoleCreationWithoutCode() throws Exception {
		RoleDTO role = new RoleDTO(ROLE_ID, "role_0123456789abcdef0123456789abcdef", "自动编码角色", true, false, 0, null);
		when(this.roleManagementService.createRole(null, "自动编码角色", true, BusinessWriteFixtures.metadata()))
			.thenReturn(role);
		this.mockMvc
			.perform(post("/api/system/role/create").contentType(MediaType.APPLICATION_JSON)
				.content("{\"name\":\"自动编码角色\",\"enabled\":true}"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.code").value(role.code()));
	}

}
