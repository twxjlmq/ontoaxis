package io.ontoaxis.app;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.function.Consumer;

import io.ontoaxis.basic.capability.MenuPermissions;
import io.ontoaxis.basic.capability.RolePermissions;
import io.ontoaxis.basic.config.BasicConfiguration;
import io.ontoaxis.basic.controller.DictionaryController;
import io.ontoaxis.basic.controller.MenuController;
import io.ontoaxis.basic.controller.SystemParameterController;
import io.ontoaxis.basic.dto.DictionaryCommandDTO;
import io.ontoaxis.basic.dto.MenuCommandDTO;
import io.ontoaxis.basic.dto.MenuDTO;
import io.ontoaxis.basic.dto.MenuOperationDTO;
import io.ontoaxis.basic.dto.OperationTypeCommandDTO;
import io.ontoaxis.basic.dto.OperationTypeDTO;
import io.ontoaxis.basic.service.DictionaryService;
import io.ontoaxis.basic.service.MenuService;
import io.ontoaxis.basic.service.OperationTypeService;
import io.ontoaxis.basic.service.SystemParameterService;
import io.ontoaxis.core.capability.CapabilityRegistry;
import io.ontoaxis.core.dto.EffectiveAuthorizationDTO;
import io.ontoaxis.core.enums.MenuType;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.security.authorization.AuthorizationService;
import io.ontoaxis.web.controller.ApiExceptionHandler;
import org.flywaydb.core.Flyway;
import org.jooq.DSLContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;
import tools.jackson.databind.json.JsonMapper;

import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.flyway.autoconfigure.FlywayAutoConfiguration;
import org.springframework.boot.hibernate.autoconfigure.HibernateJpaAutoConfiguration;
import org.springframework.boot.jackson.autoconfigure.JacksonAutoConfiguration;
import org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration;
import org.springframework.boot.jdbc.autoconfigure.DataSourceTransactionManagerAutoConfiguration;
import org.springframework.boot.jooq.autoconfigure.JooqAutoConfiguration;
import org.springframework.boot.persistence.autoconfigure.PersistenceExceptionTranslationAutoConfiguration;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.boot.test.context.assertj.AssertableApplicationContext;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.transaction.autoconfigure.TransactionAutoConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.http.converter.json.JacksonJsonHttpMessageConverter;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;

/**
 * 在真实 PostgreSQL 上验证菜单约束、导航过滤、乐观并发和事务审计。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Testcontainers
class MenuManagementTest {

	@Container
	static final PostgreSQLContainer postgres = new PostgreSQLContainer(
			DockerImageName.parse("postgres@sha256:e742a2668255221388004f3a42b6150a2103f5054ab3a4a93ae9e4f01e551c35")
				.asCompatibleSubstituteFor("postgres"));

	/**
	 * 每项用例只重置临时容器中的测试 schema。
	 */
	@BeforeEach
	void reset() {
		Flyway.configure()
			.dataSource(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword())
			.cleanDisabled(false)
			.load()
			.clean();
	}

	/** 同一字典的两个兄弟节点并发互挂，只能有一个成功。 */
	@Test
	void serializesDictionaryMoves() {
		withContext(context -> {
			var service = context.getBean(DictionaryService.class);
			var metadata = BusinessWriteFixtures.metadata();
			var root = service.create(new DictionaryCommandDTO("region", "地区", true, 0, null, null), metadata);
			var first = service.create(new DictionaryCommandDTO("a", "甲", true, 0, root.id(), null), metadata);
			var second = service.create(new DictionaryCommandDTO("b", "乙", true, 0, root.id(), null), metadata);
			CountDownLatch start = new CountDownLatch(1);
			try (var executor = Executors.newFixedThreadPool(2)) {
				List<CompletableFuture<Boolean>> tasks = java.util.stream.IntStream.range(0, 2)
					.mapToObj(index -> CompletableFuture.supplyAsync(() -> {
						login();
						try {
							start.await();
							var own = index == 0 ? first : second;
							var other = index == 0 ? second : first;
							service.update(own.id(),
									new DictionaryCommandDTO(own.code(), own.name(), true, 0, other.id(), null),
									BusinessWriteFixtures.metadata());
							return true;
						}
						catch (InterruptedException exception) {
							Thread.currentThread().interrupt();
							throw new IllegalStateException(exception);
						}
						catch (BusinessException exception) {
							assertThat(exception).hasMessageContaining("循环");
							return false;
						}
						finally {
							SecurityContextHolder.clearContext();
						}
					}, executor))
					.toList();
				start.countDown();
				assertThat(tasks.stream().map(CompletableFuture::join).filter(Boolean::booleanValue).count())
					.isEqualTo(1);
			}
		});
	}

	/** 超过旧上限时仍能独立添加节点，管理和业务查询都在数据库分页。 */
	@Test
	void pagesLargeDictionary() {
		withContext(context -> {
			var service = context.getBean(DictionaryService.class);
			var metadata = BusinessWriteFixtures.metadata();
			var root = service.create(new DictionaryCommandDTO("region", "地区", true, 0, null, null), metadata);
			context.getBean(DSLContext.class).execute("""
					insert into sys_dictionary(parent_id, code, name, enabled, sort_order)
					select ?, i::text, i::text, true, i from generate_series(1,200) i
					""", root.id());
			var last = service.create(new DictionaryCommandDTO("201", "末项", true, 201, root.id(), null), metadata);
			assertThat(service.findDictionaries(root.id(), "", 1, 100).total()).isEqualTo(201);
			assertThat(service.findChildren("region", null, 3, 100).items()).containsExactly(last);
			assertThat(service.findTree("region")).hasSize(201);
		});
	}

	/** 同时维护父项与直接下级，验证授权、增量更新和整批回滚。 */
	@Test
	void savesDictionaryWithChildren() {
		withContext(context -> {
			var mvc = configurationMvc(context);
			var service = context.getBean(DictionaryService.class);
			String create = """
					{"code":"level","name":"级别","enabled":true,"sortOrder":0,"children":[
					{"code":"a","name":"甲","enabled":true,"sortOrder":1},
					{"code":"b","name":"乙","enabled":true,"sortOrder":2}]}
					""";
			assertThatCode(() -> {
				mvc.perform(post("/api/system/dictionary/create").contentType("application/json")
					.content(create.replace("\"b\"", "\"a\""))).andExpect(status().isBadRequest());
				assertThat(service.findDictionaries(null, "", 1, 20).total()).isZero();
				mvc.perform(post("/api/system/dictionary/create").contentType("application/json").content(create))
					.andExpect(status().isOk());
				var root = service.findDictionaries(null, "", 1, 20).items().getFirst();
				assertThat(root.audit().creator()).isEqualTo("菜单管理员");
				assertThat(root.audit().createTime()).isNotNull();
				mvc.perform(get("/api/system/dictionary/list"))
					.andExpect(status().isOk())
					.andExpect(jsonPath("$.data.items[0].audit.creator").value("菜单管理员"))
					.andExpect(jsonPath("$.data.items[0].audit.createTime").isNotEmpty());
				mvc.perform(get("/api/system/dictionary/list").param("parentId", root.id()))
					.andExpect(status().isOk())
					.andExpect(jsonPath("$.data.items[0].audit.creator").value("菜单管理员"))
					.andExpect(jsonPath("$.data.items[0].audit.createTime").isNotEmpty());
				var first = service.findTree("level").getFirst();
				var leaf = service.create(new DictionaryCommandDTO("leaf", "孙项", true, 3, first.id(), null),
						BusinessWriteFixtures.metadata());
				String update = """
						{"code":"level","name":"等级","enabled":true,"sortOrder":0,"children":[
						{"id":"%s","code":"a","name":"甲一","enabled":true,"sortOrder":1},
						{"code":"c","name":"丙","enabled":true,"sortOrder":4}]}
						""".formatted(first.id());
				String url = "/api/system/dictionary/" + root.id() + "/update";
				mvc.perform(post(url).contentType("application/json").content(update))
					.andExpect(status().isForbidden());
				when(context.getBean(AuthorizationService.class).currentPermissions())
					.thenReturn(Set.of("system:dictionary:create", "system:dictionary:update"));
				mvc.perform(post(url).contentType("application/json").content(update.replace(first.id(), leaf.id())))
					.andExpect(status().isConflict());
				mvc.perform(post(url).contentType("application/json").content(update.replace("\"c\"", "\"b\"")))
					.andExpect(status().isConflict());
				assertThat(service.findDictionaries(null, "", 1, 20).items().getFirst().name()).isEqualTo("级别");
				assertThat(service.findTree("level").getFirst().name()).isEqualTo("甲");
				mvc.perform(post(url).contentType("application/json").content(update)).andExpect(status().isOk());
				assertThat(service.findChildren("level", null, 1, 20).items()).extracting(item -> item.name())
					.containsExactly("甲一", "乙", "丙");
				assertThat(service.findChildren(null, first.id(), 1, 20).items()).containsExactly(leaf);
			}).doesNotThrowAnyException();
		});
	}

	/** 验证单节点写入、同级查询、父链校验和停用分支。 */
	@Test
	void managesDictionaryTree() {
		withContext(context -> {
			var service = context.getBean(DictionaryService.class);
			var metadata = BusinessWriteFixtures.metadata();
			var root = service.create(new DictionaryCommandDTO("region", "地区", true, 0, null, null), metadata);
			var province = service.create(new DictionaryCommandDTO("A", "省", true, 2, root.id(), null), metadata);
			var city = service.create(new DictionaryCommandDTO("B", "市", true, 1, province.id(), "备注"), metadata);
			var district = service.create(new DictionaryCommandDTO("C", "区", true, 0, city.id(), null), metadata);
			assertThat(service.findChildren("region", null, 1, 20).items()).containsExactly(province);
			assertThat(service.findChildren(null, city.id(), 1, 20).items()).containsExactly(district);
			var tree = io.ontoaxis.basic.vo.DictionaryTreeVO.tree(service.findTree("region"));
			assertThatCode(() -> {
				var mvc = configurationMvc(context);
				mvc.perform(get("/api/system/dictionary/tree").param("code", "region"))
					.andExpect(status().isOk())
					.andExpect(jsonPath("$.data[0].children[0].children[0].code").value("C"));
				mvc.perform(get("/api/system/dictionary/children").param("parentId", province.id()))
					.andExpect(status().isOk())
					.andExpect(jsonPath("$.data.items[0].code").value("B"));
			}).doesNotThrowAnyException();
			assertThat(tree.getFirst().children().getFirst().children().getFirst().id()).isEqualTo(district.id());
			assertThatThrownBy(() -> service.delete(city.id(), metadata)).hasMessageContaining("下级");
			assertThatThrownBy(() -> service.update(province.id(),
					new DictionaryCommandDTO("A", "省", true, 2, district.id(), null), metadata))
				.hasMessageContaining("循环");
			assertThatThrownBy(
					() -> service.create(new DictionaryCommandDTO("B", "重复", true, 1, province.id(), null), metadata))
				.hasMessageContaining("已存在");
			var sibling = service.create(new DictionaryCommandDTO("B", "另一省", true, 1, root.id(), null), metadata);
			assertThat(service.findTree("region")).hasSize(4);
			assertThatThrownBy(() -> service.update(city.id(),
					new DictionaryCommandDTO("B", "市", true, 1, root.id(), null), metadata))
				.hasMessageContaining("已存在");
			service.delete(sibling.id(), metadata);
			service.update(province.id(), new DictionaryCommandDTO("A", "省", false, 2, root.id(), null), metadata);
			assertThat(service.findOptions(root.id())).isEmpty();
			assertThat(service.findChildren(null, city.id(), 1, 20).items()).isEmpty();
			assertThat(service.findDictionaries(city.id(), "", 1, 20).items().getFirst().id()).isEqualTo(district.id());
			service.update(city.id(), new DictionaryCommandDTO("B", "市", true, 1, root.id(), null), metadata);
			assertThat(service.findTree("region")).hasSize(2);
			service.delete(province.id(), metadata);
		});
	}

	/**
	 * 参数由已声明编码限定，写入成功后操作类型立即使用新上限。
	 */
	@Test
	void enforcesDeclaredParameterLimits() {
		withContext(context -> {
			var service = context.getBean(SystemParameterService.class);
			var metadata = BusinessWriteFixtures.metadata();
			var limits = service.findParameters();
			assertThat(limits).hasSize(1);

			var operation = limits.getLast();
			var db = context.getBean(DSLContext.class);
			String unknown = db.fetchOne("insert into sys_parameter(code) values ('unregistered') returning id")
				.get(0, String.class);
			assertThatThrownBy(() -> service.update(unknown, 10, metadata)).hasMessageContaining("未声明");
			assertThat(service.findParameters()).hasSize(1);
			assertThatThrownBy(() -> service.update(operation.id(), 501, metadata)).hasMessageContaining("之间");
			service.update(operation.id(), 14, metadata);
			assertThatThrownBy(() -> context.getBean(OperationTypeService.class)
				.create(new OperationTypeCommandDTO("test", "新操作", "", true, 10), metadata))
				.hasMessageContaining("最多14项");
			assertThat(db.fetchOne("select count(*) from sys_change_audit_log where resource_type='PARAMETER'")
				.get(0, Integer.class)).isEqualTo(1);
		});
	}

	/**
	 * @param context 已启用方法授权和应用 JSON 配置的测试上下文
	 * @return 使用受保护控制器的 MVC 入口
	 */
	private MockMvc configurationMvc(AssertableApplicationContext context) {
		var authorization = context.getBean(AuthorizationService.class);
		when(authorization.currentAuthorization()).thenReturn(new EffectiveAuthorizationDTO(
				BusinessWriteFixtures.metadata().actor(), Set.of(), Set.of(), Map.of(), Map.of()));
		return MockMvcBuilders
			.standaloneSetup(context.getBean(SystemParameterController.class),
					context.getBean(DictionaryController.class), context.getBean(MenuController.class))
			.setControllerAdvice(new ApiExceptionHandler())
			.setMessageConverters(new JacksonJsonHttpMessageConverter(context.getBean(JsonMapper.class)))
			.build();
	}

	/**
	 * 验证管理请求的数值绑定、字典项校验和实际保存结果。
	 */
	@Test
	void bindsConfigurationRequestsWithoutTruncatingFractions() {
		withContext(context -> {
			var parameters = context.getBean(SystemParameterService.class);
			var parameter = parameters.findParameters().getFirst();
			var dictionaries = context.getBean(DictionaryService.class);
			var mvc = configurationMvc(context);
			assertThatCode(() -> {
				mvc.perform(post("/api/system/parameter/{id}/update", parameter.id()).contentType("application/json")
					.content("{\"value\":\"20\"}")).andExpect(status().isBadRequest());
				mvc.perform(post("/api/system/parameter/{id}/update", parameter.id()).contentType("application/json")
					.content("{\"value\":2.5}")).andExpect(status().isBadRequest());
				mvc.perform(post("/api/system/parameter/{id}/update", parameter.id()).contentType("application/json")
					.content("{\"value\":20,\"actor\":\"untrusted\"}")).andExpect(status().isOk());
				String input = """
						{"code":"priority","name":"优先级","sortOrder":0,"enabled":true}
						""";
				mvc.perform(post("/api/system/dictionary/create").contentType("application/json")
					.content(input.replace("priority", "!"))).andExpect(status().isBadRequest());
				mvc.perform(post("/api/system/dictionary/create").contentType("application/json")
					.content(input.replace("Order\":0", "Order\":0.5"))).andExpect(status().isBadRequest());
				mvc.perform(post("/api/system/dictionary/create").contentType("application/json")
					.content(input.replace("true", "\"true\""))).andExpect(status().isBadRequest());
				mvc.perform(post("/api/system/dictionary/create").contentType("application/json").content(input))
					.andExpect(status().isOk());
				var draft = dictionaries.findDictionaries(null, "priority", 1, 20).items().getFirst();
				dictionaries.update(draft.id(), new DictionaryCommandDTO(draft.code(), "紧急程度", true, 0, null, null),
						BusinessWriteFixtures.metadata());
				assertThat(dictionaries.findDictionaries(null, "紧急程度", 1, 20).total()).isOne();
				mvc.perform(post("/api/system/dictionary/{id}/delete", draft.id()).contentType("application/json")
					.content("{}")).andExpect(status().isOk());
			}).doesNotThrowAnyException();
			assertThat(parameters.findParameters().getFirst().value()).isEqualTo(20);
			var audit = context.getBean(DSLContext.class).fetchOne("""
					select actor_subject, previous_state->>'value', resulting_state->>'value'
					from sys_change_audit_log where resource_type='PARAMETER'
					""");
			assertThat(audit.intoArray()).containsExactly("menu-admin", "500", "20");
			assertThat(dictionaries.findDictionaries(null, "priority", 1, 20).total()).isZero();
		});
	}

	/**
	 * 验证真实代理在撤销权限后的下一次调用阻止读写，拒绝请求不留下数据和审计。
	 */
	@Test
	void protectsConfigurationEndpointsAfterRevocation() {
		withContext(context -> {
			var parameters = context.getBean(SystemParameterService.class);
			var parameter = parameters.findParameters().getFirst();
			var authorization = context.getBean(AuthorizationService.class);
			var mvc = configurationMvc(context);
			assertThat(context.getEnvironment().getProperty("spring.jpa.hibernate.ddl-auto")).isEqualTo("validate");
			assertThatCode(() -> {
				context.getBean(DSLContext.class).execute("""
						update sys_menu set creator=null, updater=null, update_time=null,
						create_time=timestamp '2026-01-02 09:10:11'
						""");
				mvc.perform(get("/api/system/menu/list"))
					.andExpect(status().isOk())
					.andExpect(jsonPath("$.data[0].audit.createTime")
						.value(java.time.LocalDateTime.of(2026, 1, 2, 9, 10, 11)
							.atZone(java.time.ZoneId.systemDefault())
							.toInstant()
							.toString()));
				mvc.perform(get("/api/system/parameter/list"))
					.andExpect(status().isOk())
					.andExpect(jsonPath("$.data[0].audit.createTime").isNotEmpty());
				mvc.perform(get("/api/system/dictionary/list")).andExpect(status().isOk());
				for (String permission : List.of("system:parameter:read", "system:parameter:update",
						"system:dictionary:read", "system:dictionary:create")) {
					doThrow(new BusinessException(403, "ACCESS_DENIED", "无权操作")).when(authorization)
						.checkPermission(permission);
				}
				mvc.perform(get("/api/system/parameter/list")).andExpect(status().isForbidden());
				mvc.perform(get("/api/system/dictionary/list")).andExpect(status().isForbidden());
				mvc.perform(get("/api/system/dictionary/tree?code=priority")).andExpect(status().isForbidden());
				mvc.perform(post("/api/system/parameter/{id}/update", parameter.id()).contentType("application/json")
					.content("{\"value\":10}")).andExpect(status().isForbidden());
				mvc.perform(post("/api/system/dictionary/create").contentType("application/json").content("""
						{"code":"priority","name":"优先级","sortOrder":0,"enabled":true}
						""")).andExpect(status().isForbidden());
			}).doesNotThrowAnyException();
			assertThat(parameters.findParameters().getFirst()).isEqualTo(parameter);
			assertThat(context.getBean(DictionaryService.class).findDictionaries(null, "", 1, 20).total()).isZero();
			assertThat(context.getBean(DSLContext.class)
				.fetchOne("select count(*) from sys_change_audit_log where resource_type in ('PARAMETER','DICTIONARY')")
				.get(0, Integer.class)).isZero();
		});
	}

	/** 操作字典与动态路由使用同一菜单配置，停用旧引用可保留且禁止新挂载。 */
	@Test
	void configuresDynamicRoutesAndOperationTypesAtomically() {
		withContext(context -> {
			when(context.getBean(AuthorizationService.class).currentPermissions())
				.thenReturn(Set.of("system:menu:read", "system:menu:update"));
			var types = context.getBean(io.ontoaxis.basic.service.OperationTypeService.class);
			var custom = types.create(
					new io.ontoaxis.basic.dto.OperationTypeCommandDTO("reconcile", "核对", "业务语义", true, 10),
					BusinessWriteFixtures.metadata());
			var menus = context.getBean(MenuService.class);
			var operation = new io.ontoaxis.basic.dto.MenuOperationDTO(custom.id(), "核对数据", "system:menu:update", true,
					10);
			var menu = menus.create(new MenuCommandDTO("system", MenuType.PAGE, "动态页面", "Setting", 40, true,
					"/custom/page", "system:menu:read", List.of(operation)), BusinessWriteFixtures.metadata());
			assertThat(menu.routePath()).isEqualTo("/custom/page");
			assertThat(menu.operations()).singleElement()
				.satisfies(binding -> assertThat(binding.operationCode()).isEqualTo("reconcile"));
			assertThatThrownBy(() -> types.delete(custom.id(), BusinessWriteFixtures.metadata()))
				.hasMessageContaining("引用");
			var disabled = types.update(custom.id(),
					new io.ontoaxis.basic.dto.OperationTypeCommandDTO("reconcile", "核对", "说明", false, 10),
					BusinessWriteFixtures.metadata());
			assertThat(types.findOperationTypeOptions()).extracting(io.ontoaxis.basic.dto.OperationTypeDTO::id)
				.contains(custom.id());
			assertThat(menus
				.update(menu.id(),
						new MenuCommandDTO("system", MenuType.PAGE, "保留引用", "Setting", 40, true, "/custom/page",
								"system:menu:read", List.of(operation)),
						BusinessWriteFixtures.metadata())
				.name()).isEqualTo("保留引用");
			assertThatThrownBy(() -> menus.create(new MenuCommandDTO("system", MenuType.PAGE, "新引用", "Setting", 50,
					true, "/another/page", "system:menu:read", List.of(operation)), BusinessWriteFixtures.metadata()))
				.hasMessageContaining("停用");
		});
	}

	/** 目录编码稳定、内置保护、审计失败均在真实PG事务验证。 */
	@Test
	void protectsOperationTypeContractsAndRollsBackAuditFailure() {
		withContext(context -> {
			var types = context.getBean(io.ontoaxis.basic.service.OperationTypeService.class);
			var custom = types.create(new io.ontoaxis.basic.dto.OperationTypeCommandDTO("inspect", "检查", "", true, 10),
					BusinessWriteFixtures.metadata());
			assertThatThrownBy(
					() -> types.create(new io.ontoaxis.basic.dto.OperationTypeCommandDTO("inspect", "重复", "", true, 10),
							BusinessWriteFixtures.metadata()))
				.hasMessageContaining("已存在");
			assertThatThrownBy(() -> types.update(custom.id(),
					new io.ontoaxis.basic.dto.OperationTypeCommandDTO("other", "改编码", "", true, 10),
					BusinessWriteFixtures.metadata()))
				.hasMessageContaining("不可修改");
			types.update(custom.id(),
					new io.ontoaxis.basic.dto.OperationTypeCommandDTO("inspect", "新名称", "", false, 10),
					BusinessWriteFixtures.metadata());
			var builtin = types.findOperationTypeOptions()
				.stream()
				.filter(type -> "read".equals(type.code()))
				.findFirst()
				.orElseThrow();
			assertThatThrownBy(() -> types.delete(builtin.id(), BusinessWriteFixtures.metadata()))
				.hasMessageContaining("内置");
			types.delete(custom.id(), BusinessWriteFixtures.metadata());
			assertThat(types.findTypes("inspect", 1, 20).total()).isZero();
			var database = context.getBean(DSLContext.class);
			database.execute(
					"alter table sys_change_audit_log add constraint reject_type_audit check (resource_type <> 'OPERATION_TYPE' OR operation <> 'CREATE') not valid");
			types.create(new io.ontoaxis.basic.dto.OperationTypeCommandDTO("rollback", "保存成功", "", true, 10),
					BusinessWriteFixtures.metadata());
			assertThat(types.findTypes("rollback", 1, 20).total()).isEqualTo(1);
		});
	}

	/** 动态路径、权限绑定、唯一操作和新增绑定委派失败时不能留下部分配置。 */
	@Test
	void rejectsUnsafeRoutesDuplicatesAndUnauthorizedBindings() {
		withContext(context -> {
			var menus = context.getBean(MenuService.class);
			for (String route : List.of("https://outside.invalid/page", "//outside/page", "/a/../b", "/a/%2f/b",
					"/a?x=1", "/a#fragment", "/a\\b", "/trailing/")) {
				assertThatThrownBy(() -> menus.create(new MenuCommandDTO("system", MenuType.PAGE, "拒绝", "Setting", 40,
						true, route, "system:menu:read", List.of()), BusinessWriteFixtures.metadata()))
					.hasMessageContaining("路由");
			}
			var first = menus.create(new MenuCommandDTO("system", MenuType.PAGE, "新页面", "Setting", 40, true,
					"/custom/free-path", "system:menu:read", List.of()), BusinessWriteFixtures.metadata());
			assertThat(first.routePath()).isEqualTo("/custom/free-path");
			assertThatThrownBy(
					() -> menus.create(
							new MenuCommandDTO("system", MenuType.PAGE, "重复路由", "Setting", 50, true,
									"/custom/free-path", "system:menu:read", List.of()),
							BusinessWriteFixtures.metadata()))
				.hasMessageContaining("路由已被");
			var type = context.getBean(io.ontoaxis.basic.service.OperationTypeService.class)
				.findOperationTypeOptions()
				.stream()
				.filter(item -> "update".equals(item.code()))
				.findFirst()
				.orElseThrow();
			var binding = new io.ontoaxis.basic.dto.MenuOperationDTO(type.id(), "修改", "system:menu:update", true, 10);
			assertThatThrownBy(() -> menus.update(first.id(),
					new MenuCommandDTO("system", MenuType.PAGE, "重复操作", "Setting", 40, true, "/custom/free-path",
							"system:menu:read", List.of(binding, binding)),
					BusinessWriteFixtures.metadata()))
				.hasMessageContaining("重复");
			menus.update(
					first.id(), new MenuCommandDTO("system", MenuType.PAGE, "业务绑定", "Setting", 40, true,
							"/custom/free-path", "system:menu:read", List.of(binding)),
					BusinessWriteFixtures.metadata());
			var unchanged = menus.listMenus()
				.stream()
				.filter(menu -> first.id().equals(menu.id()))
				.findFirst()
				.orElseThrow();
			assertThat(unchanged.operations()).hasSize(1);
		});
	}

	/** 路由与操作同菜单事务回滚，导航只基于当前页面权限且带全部配置操作。 */
	@Test
	void returnsConfiguredOperationsAndRollsBackTheWholeMenuChange() {
		withContext(context -> {
			var authorization = context.getBean(AuthorizationService.class);
			when(authorization.currentPermissions()).thenReturn(Set.of("system:menu:read", "system:menu:update"));
			var menus = context.getBean(MenuService.class);
			var type = context.getBean(io.ontoaxis.basic.service.OperationTypeService.class)
				.findOperationTypeOptions()
				.stream()
				.filter(item -> "execute".equals(item.code()))
				.findFirst()
				.orElseThrow();
			var operation = new io.ontoaxis.basic.dto.MenuOperationDTO(type.id(), "业务执行", "system:menu:update", true,
					10);
			var menu = menus.create(
					new MenuCommandDTO("system", MenuType.PAGE, "动态页面", "Setting", 40, true,
							"/dynamic/implemented-in-frontend", "system:menu:read", List.of(operation)),
					BusinessWriteFixtures.metadata());
			var navigation = context.getBean(io.ontoaxis.access.service.NavigationService.class).findVisibleMenus();
			assertThat(navigation.stream()
				.filter(item -> menu.id().equals(item.id()))
				.findFirst()
				.orElseThrow()
				.operations()).singleElement().satisfies(item -> assertThat(item.operationCode()).isEqualTo("execute"));
			var database = context.getBean(DSLContext.class);
			database.execute(
					"alter table sys_change_audit_log add constraint reject_menu_update check (resource_type <> 'MENU' OR operation <> 'UPDATE')");
			menus.update(menu.id(), new MenuCommandDTO("system", MenuType.PAGE, "保存成功", "Setting", 40, true,
					"/changed/path", "system:menu:read", List.of()), BusinessWriteFixtures.metadata());
			var unchanged = menus.listMenus()
				.stream()
				.filter(item -> menu.id().equals(item.id()))
				.findFirst()
				.orElseThrow();
			assertThat(unchanged.routePath()).isEqualTo("/changed/path");
			assertThat(unchanged.operations()).isEmpty();
			when(authorization.currentPermissions()).thenReturn(Set.of());
			assertThat(context.getBean(io.ontoaxis.access.service.NavigationService.class).findVisibleMenus())
				.isEmpty();
		});
	}

	/**
	 * 种子、元数据描述实际写入数据库。
	 */
	@Test
	void migratesMenuTreeAndDescriptions() {
		withContext(context -> {
			DSLContext dsl = context.getBean(DSLContext.class);
			assertThat(dsl.fetch("""
					select table_name from information_schema.tables where table_schema='public'
					and table_name in ('sys_dictionary_item','sys_dictionary_release','sys_dictionary_release_archive')
					""")).isEmpty();
			assertThat(context.getBean(MenuService.class).listMenus()).hasSize(42)
				.extracting(MenuDTO::routePath)
				.containsOnlyOnce("/system/llm-providers", "/object/explorer", "/object/links", "/object/actions",
						"/automation/approvals", "/logic/functions", "/automation/rules", "/workshop/apps",
						"/wiki/articles", "/aip/chat", "/aip/agents", "/aip/evals", "/aip/logic", "/lineage",
						"/workflow-lineage", "/aip/observability");
			assertThat(dsl.fetch("""
					select o.permission_code from sys_menu_operation o join sys_menu_route r on o.menu_id=r.menu_id
					where r.route_path='/wiki/articles' and r.access_permission_code='wiki:article:read' and o.enabled
					""").getValues(0, String.class)).containsExactlyInAnyOrder("wiki:article:create",
					"wiki:article:update", "wiki:article:delete", "wiki:article:publish", "wiki:article:review");
			assertThat(dsl.fetch("""
					select o.permission_code from sys_menu_operation o join sys_menu_route r on o.menu_id=r.menu_id
					where r.route_path='/workshop/apps' and r.access_permission_code='workshop:app:read' and o.enabled
					""").getValues(0, String.class)).containsExactlyInAnyOrder("workshop:app:create",
					"workshop:app:update", "workshop:app:delete", "workshop:app:publish", "workshop:app:run");
			assertThat(dsl
				.fetch("""
						select o.permission_code from sys_menu_operation o join sys_menu_route r on o.menu_id=r.menu_id
						where r.route_path='/logic/functions' and r.access_permission_code='logic:function:read' and o.enabled
						""")
				.getValues(0, String.class)).containsExactlyInAnyOrder("logic:function:create", "logic:function:update",
						"logic:function:delete", "logic:function:publish", "logic:function:execute");
			assertThat(dsl.fetch("""
					select o.permission_code from sys_menu_operation o join sys_menu_route r on o.menu_id=r.menu_id
					where r.route_path='/object/links' and r.access_permission_code='object:link:read' and o.enabled
					""").getValues(0, String.class)).containsExactlyInAnyOrder("object:link:create",
					"object:link:update", "object:link:delete", "object:link:execute", "object:link:unlink",
					"object:graph:read", "object:graph:execute", "object:graph:create", "object:graph:delete");
			assertThat(dsl.fetch("""
					select code from sys_permission where code like 'system:file:%' or code like 'system:data-source:%'
					""")).isEmpty();
			assertThat(dsl.fetch("""
					select o.name from sys_menu_operation o join sys_menu_route r on o.menu_id = r.menu_id
					where r.route_path = '/dataconnection/data-sources' and o.enabled
					""").getValues(0, String.class)).containsExactlyInAnyOrder("新增数据源", "修改或启停数据源", "删除接口或原始表登记",
					"预览与同步来源数据");
			assertThat(dsl.fetch("""
					select r.route_path from sys_menu_route r join sys_menu m on m.id=r.menu_id
					join sys_menu a on a.id=m.parent_id
					where a.menu_type='APPLICATION' and a.parent_id is null and a.name='数据接入'
					""").getValues(0, String.class)).containsExactlyInAnyOrder("/dataconnection/files",
					"/dataconnection/data-sources", "/dataconnection/raw-tables");
			assertThat(dsl.fetch("""
					select o.permission_code from sys_menu_operation o join sys_menu_route r on o.menu_id = r.menu_id
					where r.route_path = '/dataconnection/raw-tables'
					and r.access_permission_code = 'dataconnection:data-source:read' and o.enabled
					""").getValues(0, String.class)).containsExactlyInAnyOrder("dataconnection:data-source:update",
					"dataconnection:data-source:execute", "dataconnection:data-source:delete");
			assertThat(dsl.fetchOne(
					"select count(*) from sys_menu_route where route_path='/dataconnection/data-sources' and access_permission_code='dataconnection:data-source:read'")
				.get(0, Integer.class)).isOne();
			assertThat(dsl.fetchOne(
					"select count(*) from sys_menu_operation o join sys_menu_route r on o.menu_id=r.menu_id where r.route_path='/dataconnection/files' and o.permission_code in ('dataconnection:file:create','dataconnection:file:export','dataconnection:file:delete','dataconnection:file:update')")
				.get(0, Integer.class)).isEqualTo(4);
			assertThat(dsl.fetchOne(
					"select count(*) from sys_menu_route where route_path='/system/tasks' and access_permission_code='system:task:read'")
				.get(0, Integer.class)).isOne();
			assertThat(dsl.fetch(
					"select tablename from pg_tables where schemaname='public' and tablename in ('sys_initialization_state','sys_menu','sys_resource_lock','sys_change_audit_log')")
				.getValues(0, String.class)).containsExactlyInAnyOrder("sys_initialization_state", "sys_menu",
						"sys_resource_lock", "sys_change_audit_log");
			assertThat(dsl.fetchOne(
					"select count(*) from pg_tables where schemaname='public' and (tablename like 'system_%' or tablename like 'access_%')")
				.get(0, Integer.class)).isZero();
			assertThat(dsl.fetchOne(
					"select count(*) from pg_attribute where attrelid='sys_menu'::regclass and attnum>0 and not attisdropped and col_description(attrelid,attnum) is null")
				.get(0, Integer.class)).isZero();
		});
	}

	/**
	 * 编辑保存后直接生效，HTTP删除无需请求体或版本并保留引用保护。
	 */
	@Test
	void updatesMenusAndProtectsChildren() {
		withContext(context -> {
			MenuService service = context.getBean(MenuService.class);
			MenuDTO menu = service.create(directory(null, "新增目录"), BusinessWriteFixtures.metadata());
			MenuDTO updated = service.update(menu.id(), directory(null, "修改目录"), BusinessWriteFixtures.metadata());
			assertThat(updated.name()).isEqualTo("修改目录");
			assertThat(menu.audit().creatorId()).isEqualTo(BusinessWriteFixtures.metadata().actor().subject());
			assertThat(menu.audit().createTime()).isNotNull();
			assertThat(updated.audit().creatorId()).isEqualTo(menu.audit().creatorId());
			assertThat(updated.audit().updaterId()).isEqualTo(BusinessWriteFixtures.metadata().actor().subject());
			assertThat(updated.audit().updateTime()).isNotNull();
			assertThatThrownBy(() -> service.delete("system", BusinessWriteFixtures.metadata()))
				.hasMessageContaining("子菜单");
			var noStoreInterceptor = new org.springframework.web.servlet.mvc.WebContentInterceptor();
			noStoreInterceptor.setCacheControl(org.springframework.http.CacheControl.noStore());
			assertThatCode(() -> MockMvcBuilders
				.standaloneSetup(new MenuController(service, BusinessWriteFixtures.bindingContext()))
				.addInterceptors(noStoreInterceptor)
				.build()
				.perform(post("/api/system/menu/{id}/delete", menu.id()))
				.andExpect(status().isOk())
				.andExpect(header().string("Cache-Control", "no-store"))).doesNotThrowAnyException();
			assertThat(service.listMenus()).extracting(MenuDTO::id).doesNotContain(menu.id());
			DSLContext database = context.getBean(DSLContext.class);
			var createdAudit = database.fetchOne("""
					select actor_issuer, actor_subject, resulting_state->'parentId' as parent,
					       array(select jsonb_object_keys(resulting_state)) as fields
					from sys_change_audit_log where resource_type='MENU' and operation='CREATE'
					""");
			assertThat(createdAudit.get("actor_issuer", String.class)).isEqualTo("https://idp.invalid/realms/test");
			assertThat(createdAudit.get("actor_subject", String.class)).isEqualTo("menu-admin");
			assertThat(createdAudit.get("parent", String.class)).isEqualTo("null");
			assertThat(createdAudit.get("fields", String[].class)).containsExactlyInAnyOrder("id", "parentId",
					"menuType", "name", "icon", "sortOrder", "enabled", "routePath", "accessPermissionCode",
					"operations");

			assertThat(context.getBean(DSLContext.class)
				.fetchOne("select count(*) from sys_change_audit_log where resource_type='MENU'")
				.get(0, Integer.class)).isEqualTo(3);
		});
	}

	/** 应用、目录、页面类型独立持久化；非法父级组合不能靠改变层级伪装类型。 */
	@Test
	void persistsExplicitMenuTypesAndValidatesTheirPlacement() {
		withContext(context -> {
			var service = context.getBean(MenuService.class);
			var application = service.create(
					new MenuCommandDTO(null, MenuType.APPLICATION, "独立应用", "Menu", 0, true, null, null, List.of()),
					BusinessWriteFixtures.metadata());
			var directory = service.create(new MenuCommandDTO(application.id(), MenuType.DIRECTORY, "业务目录", "Folder", 0,
					true, null, null, List.of()), BusinessWriteFixtures.metadata());
			var page = service.create(new MenuCommandDTO(directory.id(), MenuType.PAGE, "业务页面", "Menu", 0, true,
					"/custom/type-page", "system:menu:read", List.of()), BusinessWriteFixtures.metadata());
			assertThat(service.listMenus()).filteredOn(menu -> menu.id().equals(application.id()))
				.extracting(MenuDTO::menuType)
				.containsExactly(MenuType.APPLICATION);
			assertThat(service.listMenus()).filteredOn(menu -> menu.id().equals(directory.id()))
				.extracting(MenuDTO::menuType)
				.containsExactly(MenuType.DIRECTORY);
			assertThat(page.menuType()).isEqualTo(MenuType.PAGE);
			assertThatThrownBy(() -> service.create(new MenuCommandDTO(application.id(), MenuType.APPLICATION, "嵌套应用",
					"Menu", 0, true, null, null, List.of()), BusinessWriteFixtures.metadata()))
				.hasMessageContaining("根节点");
			assertThatThrownBy(() -> service.create(
					new MenuCommandDTO(null, MenuType.DIRECTORY, "根目录", "Menu", 0, true, null, null, List.of()),
					BusinessWriteFixtures.metadata()))
				.hasMessageContaining("目录和页面");
			assertThatThrownBy(() -> service.create(
					new MenuCommandDTO(page.id(), MenuType.DIRECTORY, "页面下目录", "Menu", 0, true, null, null, List.of()),
					BusinessWriteFixtures.metadata()))
				.hasMessageContaining("父菜单");
		});
	}

	/** 新图标可创建和回读；未知名称、远程地址及脚本仍被拒绝。 */
	@Test
	void acceptsOfflineLucideCatalogAndRejectsUnknownIcons() {
		withContext(context -> {
			MenuService service = context.getBean(MenuService.class);
			MenuDTO created = service.create(new MenuCommandDTO(null, MenuType.APPLICATION, "图标测试", "lucide:database",
					0, true, null, null, List.of()), BusinessWriteFixtures.metadata());
			assertThat(created.icon()).isEqualTo("lucide:database");
			MenuDTO legacyIcon = service.create(
					new MenuCommandDTO(null, MenuType.APPLICATION, "原图标", "Menu", 1, true, null, null, List.of()),
					BusinessWriteFixtures.metadata());
			assertThat(legacyIcon.icon()).isEqualTo("Menu");
			for (String invalidIcon : List.of("lucide:unknown-not-real", "https://example.com/icon.svg",
					"<svg onload=alert(1)>")) {
				assertThatThrownBy(() -> service.create(new MenuCommandDTO(null, MenuType.APPLICATION, "拒绝",
						invalidIcon, 0, true, null, null, List.of()), BusinessWriteFixtures.metadata()))
					.hasMessageContaining("图标");
			}
		});
	}

	/**
	 * 校验全部后代，禁止成环、无效父级、未知入口和越界深度。
	 */
	@Test
	void rejectsInvalidTreesAndInputs() {
		withContext(context -> {
			MenuService service = context.getBean(MenuService.class);
			MenuDTO parent = service.create(directory(null, "父目录"), BusinessWriteFixtures.metadata());
			MenuDTO child = service.create(directory(parent.id(), "子目录"), BusinessWriteFixtures.metadata());
			assertThatThrownBy(
					() -> service.update(parent.id(), directory(child.id(), "环"), BusinessWriteFixtures.metadata()))
				.hasMessageContaining("循环");
			assertThatThrownBy(() -> service.create(directory("missing", "无效父级"), BusinessWriteFixtures.metadata()))
				.hasMessageContaining("父菜单");
			assertThatThrownBy(
					() -> service.create(directory("system-menus", "无效父级"), BusinessWriteFixtures.metadata()))
				.hasMessageContaining("父菜单");
			assertThatThrownBy(() -> service.create(new MenuCommandDTO("system", MenuType.PAGE, "未知", "Setting", 0,
					true, "/unknown", "unknown:read", List.of()), BusinessWriteFixtures.metadata()))
				.hasMessageContaining("已注册");
			assertThatThrownBy(() -> service.create(
					new MenuCommandDTO(null, MenuType.APPLICATION, "无效", "<script>", 0, true, null, null, List.of()),
					BusinessWriteFixtures.metadata()))
				.hasMessageContaining("图标");
			String id = child.id();
			for (int depth = 3; depth <= 8; depth++)
				id = service.create(directory(id, "目录" + depth), BusinessWriteFixtures.metadata()).id();
			String deepest = id;
			assertThatThrownBy(() -> service.create(directory(deepest, "第九层"), BusinessWriteFixtures.metadata()))
				.hasMessageContaining("8层");
			assertThatThrownBy(
					() -> service.update(parent.id(), directory("system", "移动超深子树"), BusinessWriteFixtures.metadata()))
				.hasMessageContaining("8层");
		});
	}

	/** 页面不能成为根应用，必须归属应用或分组。 */
	@Test
	void requiresApplicationAncestorForPages() {
		withContext(context -> {
			MenuService service = context.getBean(MenuService.class);
			assertThatThrownBy(() -> service.create(new MenuCommandDTO(null, MenuType.PAGE, "根页面", "Setting", 0, true,
					"/root-page", "system:menu:read", List.of()), BusinessWriteFixtures.metadata()))
				.hasMessageContaining("页面必须");
		});
	}

	/**
	 * 一次权限快照过滤导航，空目录和停用父级隐藏，撤权后即时消失。
	 */
	@Test
	void filtersNavigationAndRechecksPermissions() {
		withContext(context -> {
			MenuService service = context.getBean(MenuService.class);
			AuthorizationService authorization = context.getBean(AuthorizationService.class);
			service.create(directory(null, "空目录"), BusinessWriteFixtures.metadata());
			assertThat(context.getBean(io.ontoaxis.access.service.NavigationService.class).findVisibleMenus())
				.extracting(io.ontoaxis.core.dto.NavigationItemDTO::id)
				.containsExactly("system-menus", "system");
			when(authorization.currentPermissions()).thenReturn(Set.of());
			assertThat(context.getBean(io.ontoaxis.access.service.NavigationService.class).findVisibleMenus())
				.isEmpty();
			when(authorization.currentPermissions()).thenReturn(Set.of(MenuPermissions.READ_PERMISSION));
			service.update("system", new MenuCommandDTO(null, MenuType.APPLICATION, "系统管理", "Setting", 100, false, null,
					null, List.of()), BusinessWriteFixtures.metadata());
			assertThat(context.getBean(io.ontoaxis.access.service.NavigationService.class).findVisibleMenus())
				.isEmpty();
			assertThat(service.listMenus()).isNotEmpty();
			assertThat(service.create(directory(null, "无调用者业务写入"), BusinessWriteFixtures.metadata())).isNotNull();
			org.mockito.Mockito.verify(authorization, org.mockito.Mockito.never())
				.checkPermission(org.mockito.ArgumentMatchers.anyString());
		});
	}

	/**
	 * 审计失败不回滚菜单，消费者恢复后后续事件可正常记录。
	 */
	@Test
	void keepsBusinessWhenAuditFails() {
		withContext(context -> {
			DSLContext dsl = context.getBean(DSLContext.class);
			MenuService service = context.getBean(MenuService.class);
			dsl.execute(
					"alter table sys_change_audit_log add constraint reject_audit check (resource_type <> 'MENU' OR operation <> 'CREATE')");
			var created = service.create(directory(null, "保存成功"), BusinessWriteFixtures.metadata());
			assertThat(service.listMenus()).extracting(MenuDTO::id).contains(created.id());
			assertThat(dsl.fetchOne("select count(*) from sys_change_audit_log where resource_type='MENU'")
				.get(0, Integer.class)).isZero();
			dsl.execute("alter table sys_change_audit_log drop constraint reject_audit");
			assertThat(service.create(directory(null, "恢复"), BusinessWriteFixtures.metadata())).isNotNull();
		});
	}

	/** 资源锁只阻塞同一行，提交/回滚后均释放；资源记录缺失时拒绝继续。 */
	@Test
	void isolatesResourceLocksAndReleasesWithTransaction() {
		withContext(context -> {
			var repository = context.getBean(io.ontoaxis.core.repository.ResourceLockOperations.class);
			var transaction = new org.springframework.transaction.support.TransactionTemplate(
					context.getBean(org.springframework.transaction.PlatformTransactionManager.class));
			context.getBean(DSLContext.class).execute("insert into sys_resource_lock(lock_key) values ('test:other')");
			transaction.executeWithoutResult(status -> {
				repository.lockResource("menu:tree");
				try (var connection = context.getBean(javax.sql.DataSource.class).getConnection();
						var statement = connection.createStatement()) {
					connection.setAutoCommit(false);
					statement.execute("set local lock_timeout='250ms'");
					try (var result = statement.executeQuery(
							"select lock_key from sys_resource_lock where lock_key='test:other' for update")) {
						assertThat(result.next()).isTrue();
					}
					connection.rollback();
					statement.execute("set local lock_timeout='250ms'");
					assertThatThrownBy(() -> statement
						.executeQuery("select lock_key from sys_resource_lock where lock_key='menu:tree' for update"))
						.isInstanceOfSatisfying(java.sql.SQLException.class,
								error -> assertThat(error.getSQLState()).isEqualTo("55P03"));
					connection.rollback();
				}
				catch (java.sql.SQLException exception) {
					throw new IllegalStateException(exception);
				}
			});
			transaction.executeWithoutResult(status -> {
				repository.lockResource("menu:tree");
				status.setRollbackOnly();
			});
			transaction.executeWithoutResult(status -> repository.lockResource("menu:tree"));
			assertThatThrownBy(
					() -> transaction.executeWithoutResult(status -> repository.lockResource("missing:resource")))
				.isInstanceOf(IllegalStateException.class)
				.hasMessageContaining("资源锁记录缺失");
		});
	}

	/**
	 * 接近上限的两个连接并发写入只能成功一个，树锁防止越界。
	 */
	@Test
	void serializesConcurrentCapacityChecks() {
		withContext(context -> {
			DSLContext dsl = context.getBean(DSLContext.class);
			dsl.execute("""
					insert into sys_menu (id,parent_id,menu_type,name,icon,sort_order,enabled)
					select 'bulk-' || i,null,'APPLICATION','目录','Folder',0,true
					from generate_series(1, 499 - (select count(*) from sys_menu)) i
					""");
			MenuService service = context.getBean(MenuService.class);
			CountDownLatch start = new CountDownLatch(1);
			try (var executor = Executors.newFixedThreadPool(2)) {
				List<CompletableFuture<Boolean>> tasks = java.util.stream.IntStream.range(0, 2)
					.mapToObj(index -> CompletableFuture.supplyAsync(() -> {
						login();
						try {
							start.await();
							service.create(directory(null, "并发" + index), BusinessWriteFixtures.metadata());
							return true;
						}
						catch (InterruptedException exception) {
							Thread.currentThread().interrupt();
							throw new IllegalStateException(exception);
						}
						catch (io.ontoaxis.core.exception.BusinessException exception) {
							return false;
						}
						finally {
							SecurityContextHolder.clearContext();
						}
					}, executor))
					.toList();
				start.countDown();
				assertThat(tasks.stream().map(CompletableFuture::join).filter(Boolean::booleanValue).count())
					.isEqualTo(1);
			}
			assertThat(service.listMenus()).hasSize(500);
		});
	}

	/**
	 * 并发互相设置父级时全局树锁仅允许一项成功，不能形成环。
	 */
	@Test
	void serializesConcurrentCycleChecks() {
		withContext(context -> {
			MenuService service = context.getBean(MenuService.class);
			MenuDTO first = service.create(directory(null, "甲"), BusinessWriteFixtures.metadata());
			MenuDTO second = service.create(directory(null, "乙"), BusinessWriteFixtures.metadata());
			CountDownLatch start = new CountDownLatch(1);
			try (var executor = Executors.newFixedThreadPool(2)) {
				List<CompletableFuture<Boolean>> tasks = java.util.stream.IntStream.range(0, 2)
					.mapToObj(index -> CompletableFuture.supplyAsync(() -> {
						login();
						try {
							start.await();
							MenuDTO own = index == 0 ? first : second;
							MenuDTO other = index == 0 ? second : first;
							service.update(own.id(), directory(other.id(), own.name()),
									BusinessWriteFixtures.metadata());
							return true;
						}
						catch (InterruptedException exception) {
							Thread.currentThread().interrupt();
							throw new IllegalStateException(exception);
						}
						catch (io.ontoaxis.core.exception.BusinessException exception) {
							return false;
						}
						finally {
							SecurityContextHolder.clearContext();
						}
					}, executor))
					.toList();
				start.countDown();
				assertThat(tasks.stream().map(CompletableFuture::join).filter(Boolean::booleanValue).count())
					.isEqualTo(1);
			}
		});
	}

	/** 角色管理者可读取完整菜单权限目录，菜单配置权限不是此查询的前置条件。 */
	@Test
	void exposesAuthorizationCatalogWithRoleManagementPermission() {
		withContext(context -> {
			var authorization = context.getBean(AuthorizationService.class);
			when(authorization.currentPermissions())
				.thenReturn(Set.of(io.ontoaxis.basic.capability.RolePermissions.MANAGE_PERMISSION));
			var service = context.getBean(io.ontoaxis.basic.service.MenuAuthorizationService.class);
			var menus = service.findAuthorizationMenus();
			assertThat(menus).extracting(menu -> menu.routePath())
				.contains("/dataconnection/files", "/dataconnection/data-sources", "/dataconnection/raw-tables",
						"/pipeline/flows", "/dataset/definitions", "/object/types");
			assertThat(menus.stream()
				.filter(menu -> "/system/menus".equals(menu.routePath()))
				.findFirst()
				.orElseThrow()
				.requiredPermissions()).containsExactly(MenuPermissions.READ_PERMISSION);
			org.mockito.Mockito.verify(authorization, org.mockito.Mockito.never())
				.checkPermission(org.mockito.ArgumentMatchers.anyString());
		});
	}

	/**
	 * 缺少数据库上下文时仍注册受控能力，但读取菜单失败关闭。
	 */
	@Test
	void keepsCapabilityCatalogWithoutDatabase() {
		new ApplicationContextRunner()
			.withBean(io.ontoaxis.core.security.identity.IdentityPlatformDirectory.class,
					() -> org.mockito.Mockito.mock(io.ontoaxis.core.security.identity.IdentityPlatformDirectory.class))
			.withUserConfiguration(io.ontoaxis.web.config.CapabilityConfiguration.class, TestConfiguration.class)
			.run(context -> {
				assertThat(context).hasNotFailed();
				assertThat(context.getBean(CapabilityRegistry.class).permissions()).hasSize(14);
				assertThatThrownBy(
						() -> context.getBean(io.ontoaxis.access.service.NavigationService.class).findVisibleMenus())
					.isInstanceOf(io.ontoaxis.core.exception.BusinessException.class)
					.hasMessageContaining("数据库");
			});
	}

	/** 建立仅测试使用的已验证OIDC主体，统一审计保存稳定issuer和subject。 */
	private void login() {
		OidcIdToken token = new OidcIdToken("test", Instant.now(), Instant.now().plusSeconds(300),
				Map.of("iss", "https://idp.invalid/realms/test", "sub", "menu-admin", "name", "菜单管理员"));
		DefaultOidcUser user = new DefaultOidcUser(List.of(new SimpleGrantedAuthority("OIDC_USER")), token);
		SecurityContextHolder.getContext()
			.setAuthentication(new UsernamePasswordAuthenticationToken(user, "", user.getAuthorities()));
	}

	/**
	 * 构造目录输入。
	 * @param parent 父级
	 * @param name 名称
	 * @return 输入
	 */
	private MenuCommandDTO directory(String parent, String name) {
		return new MenuCommandDTO(parent, parent == null ? MenuType.APPLICATION : MenuType.DIRECTORY, name, "Folder", 0,
				true, null, null, List.of());
	}

	/**
	 * 装配真实事务和模块用例。
	 * @param assertions 业务断言
	 */
	private void withContext(Consumer<AssertableApplicationContext> assertions) {
		login();
		try {
			new ApplicationContextRunner().withInitializer(new ConfigDataApplicationContextInitializer())
				.withPropertyValues("spring.config.location=classpath:/application.yaml")
				.withConfiguration(AutoConfigurations.of(DataSourceAutoConfiguration.class,
						HibernateJpaAutoConfiguration.class, PersistenceExceptionTranslationAutoConfiguration.class,
						DataSourceTransactionManagerAutoConfiguration.class, TransactionAutoConfiguration.class,
						JooqAutoConfiguration.class, FlywayAutoConfiguration.class, JacksonAutoConfiguration.class))
				.withBean(io.ontoaxis.core.security.identity.IdentityPlatformDirectory.class,
						() -> org.mockito.Mockito
							.mock(io.ontoaxis.core.security.identity.IdentityPlatformDirectory.class))
				.withUserConfiguration(TestConfiguration.class)
				.withPropertyValues("spring.datasource.url=" + postgres.getJdbcUrl(),
						"spring.datasource.username=" + postgres.getUsername(),
						"spring.datasource.password=" + postgres.getPassword())
				.run(context -> {
					assertThat(context).hasNotFailed();
					assertions.accept(context);
				});
		}
		finally {
			SecurityContextHolder.clearContext();
		}
	}

	/**
	 * 装配菜单模块及可控制的授权边界，数据库和Spring事务均使用真实实现。
	 *
	 * @author 乌草坡
	 * @since 0.1.0
	 *
	 */
	@Configuration(proxyBeanMethods = false)
	@Import({ io.ontoaxis.web.config.CapabilityConfiguration.class, BasicConfiguration.class, MenuController.class,
			io.ontoaxis.basic.controller.OperationTypeController.class, DictionaryController.class,
			SystemParameterController.class, io.ontoaxis.access.config.PermissionInterceptionConfiguration.class })
	static class TestConfiguration {

		/**
		 * 模拟实时授权边界。
		 * @return 可撤销的权限服务
		 */
		@Bean(name = { "authorizationService", "defaultAuthorizationService" })
		AuthorizationService authorizationService() {
			AuthorizationService authorization = mock(AuthorizationService.class);
			when(authorization.currentPermissions()).thenReturn(Set.of(MenuPermissions.READ_PERMISSION));
			return authorization;
		}

		@Bean
		io.ontoaxis.core.security.authorization.DataScopeService dataScopeService() {
			return org.mockito.Mockito.mock(io.ontoaxis.core.security.authorization.DataScopeService.class);
		}

		@Bean
		io.ontoaxis.access.service.NavigationService navigationService(
				io.ontoaxis.core.security.authorization.NavigationDataProvider data,
				AuthorizationService authorization) {
			return new io.ontoaxis.access.service.impl.DefaultNavigationService(data, authorization);
		}

	}

}
