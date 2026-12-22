package io.ontoaxis.app;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.function.Consumer;

import io.ontoaxis.access.security.ExternalAuthenticationManager;
import io.ontoaxis.access.security.PersonalToken;
import io.ontoaxis.access.service.CredentialService;
import io.ontoaxis.basic.capability.RolePermissions;
import io.ontoaxis.basic.config.BasicConfiguration;
import io.ontoaxis.basic.entity.SysRole;
import io.ontoaxis.basic.entity.SysSubjectRole;
import io.ontoaxis.basic.repository.IdentityMappingRepository;
import io.ontoaxis.basic.repository.RoleDataScopeRepository;
import io.ontoaxis.basic.repository.RoleRepository;
import io.ontoaxis.basic.service.IdentityDirectoryService;
import io.ontoaxis.basic.service.PermissionCatalogService;
import io.ontoaxis.basic.service.RoleManagementService;
import io.ontoaxis.basic.service.RoleMemberService;
import io.ontoaxis.basic.service.RolePermissionService;
import io.ontoaxis.core.dto.UserDataScopeDTO;
import io.ontoaxis.core.enums.MenuType;
import io.ontoaxis.core.event.DataChangeEvent;
import io.ontoaxis.core.event.DataChangeEvent.ChangeType;
import io.ontoaxis.core.repository.jooq.DataScopeConditionFactory;
import io.ontoaxis.core.repository.jpa.DataScopeSpecification;
import io.ontoaxis.core.security.authorization.AuthorizationService;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.security.identity.DirectoryUser;
import io.ontoaxis.core.security.identity.IdentityInitializationService;
import io.ontoaxis.core.security.policy.DataScopeMode;
import org.flywaydb.core.Flyway;
import org.jooq.DSLContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.flyway.autoconfigure.FlywayAutoConfiguration;
import org.springframework.boot.hibernate.autoconfigure.HibernateJpaAutoConfiguration;
import org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration;
import org.springframework.boot.jdbc.autoconfigure.DataSourceTransactionManagerAutoConfiguration;
import org.springframework.boot.jooq.autoconfigure.JooqAutoConfiguration;
import org.springframework.boot.persistence.autoconfigure.PersistenceExceptionTranslationAutoConfiguration;
import org.springframework.boot.test.context.assertj.AssertableApplicationContext;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.transaction.autoconfigure.TransactionAutoConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.client.registration.InMemoryClientRegistrationRepository;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser;
import org.springframework.security.oauth2.server.resource.authentication.BearerTokenAuthenticationToken;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import static io.ontoaxis.app.RepositoryTestTransactions.write;
import static io.ontoaxis.app.RepositoryTestTransactions.writeResult;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 在隔离 PostgreSQL 上验证角色管理安全、版本冲突及事务审计回滚。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Testcontainers
class AccessManagementTest {

	private static final String ISSUER = "https://idp.invalid/realms/test";

	@Container
	static final PostgreSQLContainer postgres = new PostgreSQLContainer(
			DockerImageName.parse("postgres@sha256:e742a2668255221388004f3a42b6150a2103f5054ab3a4a93ae9e4f01e551c35")
				.asCompatibleSubstituteFor("postgres"))
		.withDatabaseName("access_management_test")
		.withUsername("access_test")
		.withPassword(UUID.randomUUID().toString());

	/**
	 * 每项测试重新创建容器内隔离模式。
	 */
	@BeforeEach
	void reset() {
		SecurityContextHolder.clearContext();
		this.scopeDirectory.available = true;
		Flyway.configure()
			.dataSource(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword())
			.cleanDisabled(false)
			.load()
			.clean();
	}

	/** 清除手工登录的主体，避免后续 MockMvc 在匿名请求中复用上一项测试身份。 */
	@AfterEach
	void clearIdentity() {
		org.springframework.security.test.context.TestSecurityContextHolder.clearContext();
	}

	/** 通用 CRUD 发布实体标识与增改删类型，删除缺失对象不重复通知。 */
	@Test
	@SuppressWarnings("unchecked")
	void publishesCrudEventsWithoutCallingBusinessService() {
		withContext(context -> {
			var repository = (io.ontoaxis.core.service.BaseService<SysRole>) context.getBean("fixtureRoleService");
			var events = context.getBean(RepositoryEvents.class);
			assertThat(org.springframework.aop.support.AopUtils.isAopProxy(context.getBean(RoleRepository.class)))
				.isTrue();
			events.changes.clear();
			var role = repositoryRole("repository_crud", "初始名称");
			repository.save(role);
			assertThat(role.getId()).isNotBlank();
			assertThat(role.getVersion()).isZero();
			var changed = repository.find(role.getId());
			changed.setName("更新名称");
			repository.update(changed);
			assertThat(repository.find(role.getId()).getVersion()).isEqualTo(1);
			changed.setName("后续内存修改");
			assertThat(repository.find(role.getId()).getName()).isEqualTo("更新名称");
			repository.delete(repository.find(role.getId()));
			repository.delete(role.getId());
			assertThat(repository.find(role.getId())).isNull();
			assertThat(events.changes).extracting(DataChangeEvent::changeType)
				.containsExactly(ChangeType.CREATE, ChangeType.UPDATE, ChangeType.DELETE);
			assertThat(events.changes).extracting(change -> (Object) change.entity().getId())
				.containsOnly(role.getId());
		});
	}

	/** 批量新增失败整体回滚，已排队事件也不能在回滚后被成功监听器消费。 */
	@Test
	@SuppressWarnings("unchecked")
	void rollsBackBatchCrudAndRejectsStaleEntities() {
		withContext(context -> {
			var repository = (io.ontoaxis.core.service.BaseService<SysRole>) context.getBean("fixtureRoleService");
			var events = context.getBean(RepositoryEvents.class);
			var first = repositoryRole("batch_first", "第一项");
			var second = repositoryRole("batch_second", "第二项");
			repository.batchSave(List.of(first, second));
			assertThat(events.changes).hasSize(2);
			var stale = repository.find(first.getId());
			var latest = repository.find(first.getId());
			latest.setName("已更新");
			repository.update(latest);
			events.changes.clear();
			stale.setName("陈旧修改");
			assertThatThrownBy(() -> repository.update(stale)).isInstanceOfAny(
					jakarta.persistence.OptimisticLockException.class,
					org.springframework.dao.OptimisticLockingFailureException.class);
			assertThatThrownBy(() -> repository.delete(stale)).isInstanceOfAny(
					jakarta.persistence.OptimisticLockException.class,
					org.springframework.dao.OptimisticLockingFailureException.class);
			var unsaved = repositoryRole("unsaved", "同 ID 的未保存角色");
			unsaved.setId(first.getId());
			repository.delete(unsaved);
			assertThat(repository.find(first.getId()).getName()).isEqualTo("已更新");
			assertThat(events.changes).isEmpty();
			var good = repositoryRole("batch_rollback", "应回滚");
			var duplicate = repositoryRole("batch_second", "重复编码");
			assertThatThrownBy(() -> repository.batchSave(List.of(good, duplicate)))
				.isInstanceOf(RuntimeException.class);
			assertThat(repository.find(good.getId())).isNull();
			assertThat(events.changes).isEmpty();
			var updateOne = repository.find(first.getId());
			updateOne.setName("批量修改");
			var updateTwo = repository.find(second.getId());
			updateTwo.setName("批量修改二");
			repository.batchUpdate(List.of(updateOne, updateTwo));
			assertThat(events.changes).hasSize(2);
			repository.delete(List.of(repository.find(first.getId()), repository.find(second.getId())));
			assertThat(events.changes).hasSize(4);
			var a = repositoryRole("varargs_a", "A");
			var b = repositoryRole("varargs_b", "B");
			repository.batchSave(List.of(a, b));
			repository.delete(a.getId(), b.getId(), a.getId());
			assertThat(repository.find(a.getId())).isNull();
			assertThat(repository.find(b.getId())).isNull();
		});
	}

	/** 基础仓储沿用 JPA 列表和批量写入能力；角色业务仓储仍校验外部 ID 格式。 */
	@Test
	@SuppressWarnings("unchecked")
	void usesNativeRepositoryReadsAndBatchesWithoutFixedLimits() {
		withContext(context -> {
			var repository = (io.ontoaxis.core.service.BaseService<SysRole>) context.getBean("fixtureRoleService");
			assertThatThrownBy(() -> context.getBean(RoleRepository.class).getRoleById("1-1-1-1-1"))
				.isInstanceOfSatisfying(io.ontoaxis.core.exception.BusinessException.class,
						error -> assertThat(error.status()).isEqualTo(400));
			var saved = repository.batchSave(java.util.stream.IntStream.range(0, 501)
				.mapToObj(index -> repositoryRole("batch_" + index, "批量角色"))
				.toList());
			assertThat(saved).hasSize(501);
			context.getBean(DSLContext.class)
				.execute("insert into sys_role(code,name) select 'bulk_'||n,'批量角色' from generate_series(1,501) n");
			assertThat(repository.finds()).hasSizeGreaterThan(1000);
		});
	}

	/** 基础模块实体按类名使用默认JPA名称，JPQL不依赖另起的一套System名称。 */
	@Test
	void usesDefaultEntityNamesForBasicData() {
		withContext(context -> {
			var metamodel = context.getBean(jakarta.persistence.EntityManagerFactory.class).getMetamodel();
			assertThat(metamodel.getEntities()).isNotEmpty();
			for (var entity : metamodel.getEntities())
				if (entity.getJavaType().getPackageName().startsWith("io.ontoaxis.basic"))
					assertThat(entity.getName()).isEqualTo(entity.getJavaType().getSimpleName());
		});
	}

	/** 真实数据库与实体均具有说明、默认schema及String稳定主键。 */
	@Test
	void validatesSystemSchemaCommentsAndStringIdentifiers() {
		withContext(context -> {
			var metamodel = context.getBean(jakarta.persistence.EntityManagerFactory.class).getMetamodel();
			for (var type : metamodel.getEntities()) {
				if (!type.getJavaType().getPackageName().startsWith("io.ontoaxis.basic.entity"))
					continue;
				var table = type.getJavaType().getAnnotation(jakarta.persistence.Table.class);
				assertThat(table.name()).startsWith("sys_");
				assertThat(table.comment()).isNotBlank();
				assertThat(table.schema()).isEmpty();
			}
			assertThat(metamodel.entity(SysRole.class).getIdType().getJavaType()).isEqualTo(String.class);
			assertThat(metamodel.entity(io.ontoaxis.basic.entity.SysIdentity.class).getIdType().getJavaType())
				.isEqualTo(String.class);
			var database = context.getBean(DSLContext.class);
			assertThat(database.fetchSingle(
					"select count(*) from information_schema.columns c where c.table_schema=current_schema() and c.table_name like 'sys_%' and col_description(to_regclass(c.table_schema||'.'||c.table_name),c.ordinal_position) is null")
				.get(0, Integer.class)).isZero();
		});
	}

	/** 原生JPA保存返回结果，已有实体通过save合并；全部删除入口仍生成一次真实变更。 */
	@Test
	void supportsNativeJpaSaveAndDeleteEntrypoints() {
		withContext(context -> {
			var repository = context.getBean(RoleRepository.class);
			var events = context.getBean(RepositoryEvents.class);
			var first = writeResult(context, () -> repository.saveAndFlush(repositoryRole("native_first", "初始")));
			assertThat(first.getId()).isNotBlank();
			var detached = repository.find(first.getId());
			detached.setName("save合并");
			var merged = writeResult(context, () -> repository.save(detached));
			assertThat(merged.getName()).isEqualTo("save合并");
			assertThat(merged.getVersion()).isEqualTo(1L);
			var created = writeResult(context, () -> repository.saveAllAndFlush(
					List.of(repositoryRole("native_second", "第二个"), repositoryRole("native_third", "第三个"))));
			assertThat(created).hasSize(2);
			assertThat(repository.findById(first.getId())).isPresent();
			assertThat(repository.find(first.getId())).isNotNull();
			assertThat(events.changes).hasSize(4);
			write(context, () -> repository.deleteById(first.getId()));
			write(context, () -> repository.deleteById(first.getId()));
			write(context, () -> repository.deleteAllByIdInBatch(List.of(created.getFirst().getId())));
			write(context, () -> repository.deleteAllInBatch(List.of(created.getLast())));
			assertThat(events.changes).hasSize(7);
			assertThat(created).allSatisfy(role -> assertThat(repository.find(role.getId())).isNull());
		});
	}

	/** 基础Service只委托仓储，统一通知不重复，加入外层事务时回滚不被成功监听器消费。 */
	@Test
	@SuppressWarnings("unchecked")
	void genericServiceDelegatesWithoutDuplicatingEvents() {
		withContext(context -> {
			var repository = context.getBean(RoleRepository.class);
			var service = (io.ontoaxis.core.service.BaseService<SysRole>) context.getBean("fixtureRoleService");
			var events = context.getBean(RepositoryEvents.class);
			var entity = service.save(repositoryRole("service_entity", "服务新增"));
			assertThat(events.changes).hasSize(1);
			var changed = service.find(entity.getId());
			changed.setName("服务更新");
			service.update(changed);
			assertThat(events.changes).hasSize(2);
			var transaction = new org.springframework.transaction.support.TransactionTemplate(
					context.getBean(org.springframework.transaction.PlatformTransactionManager.class));
			transaction.executeWithoutResult(status -> {
				repository.save(repositoryRole("rolled_back_native", "回滚"));
				assertThat(events.changes).hasSize(2);
				status.setRollbackOnly();
			});
			assertThat(events.changes).hasSize(2);
			assertThat(context.getBean(RoleRepository.class).findRoleByCode("rolled_back_native")).isEmpty();
			service.delete(changed.getId());
			assertThat(events.changes).hasSize(3);
		});
	}

	/**
	 * 测试通用Service，不包含业务授权或通知逻辑。
	 *
	 * @author 乌草坡
	 * @since 0.1.0
	 */
	static class FixtureRoleService extends io.ontoaxis.core.service.impl.AbstractService<SysRole, RoleRepository> {

		/**
		 * @param roleRepository 已由Spring管理的仓储
		 */
		FixtureRoleService(RoleRepository roleRepository) {
			super(roleRepository);
		}

	}

	/**
	 * @param code 稳定编码
	 * @param name 展示名称
	 * @return 未持久化且没有主键/版本的实体
	 */
	private static SysRole repositoryRole(String code, String name) {
		var role = new SysRole();
		role.setCode(code);
		role.setName(name);
		role.setEnabled(true);
		role.setBuiltin(false);
		return role;
	}

	/**
	 * 在Spring提交后消费真实仓储事件，回滚时不消费。
	 *
	 * @author 乌草坡
	 * @since 0.1.0
	 */
	static class RepositoryEvents {

		final List<io.ontoaxis.core.event.DataChangeEvent> changes = new java.util.concurrent.CopyOnWriteArrayList<>();

		@org.springframework.transaction.event.TransactionalEventListener(fallbackExecution = true)
		public void onDataChange(io.ontoaxis.core.event.DataChangeEvent change) {
			changes.add(change);
		}

	}

	/** 系统JPA与jOOQ写入必须属于同一事务，回滚不能留下业务或辅助审计数据。 */
	@Test
	void rollsBackJpaAndJooqTogether() {
		withContext(context -> {
			var manager = context.getBean(org.springframework.transaction.PlatformTransactionManager.class);
			assertThat(manager.getClass().getSimpleName()).isEqualTo("JpaTransactionManager");
			var transaction = new org.springframework.transaction.support.TransactionTemplate(manager);
			var roles = context.getBean(RoleManagementService.class);
			var database = context.getBean(DSLContext.class);
			assertThatThrownBy(() -> transaction.executeWithoutResult(status -> {
				var role = roles.createRole("mixed_rollback", "混合事务", true, BusinessWriteFixtures.metadata());
				assertThat(database.execute("update sys_role set name=? where id=?::varchar(50)", "事务内SQL", role.id()))
					.isEqualTo(1);
				throw new IllegalStateException("expected mixed rollback");
			})).isInstanceOf(IllegalStateException.class).hasMessage("expected mixed rollback");
			assertThat(database.fetchOne("select count(*) from sys_role where code='mixed_rollback'")
				.get(0, Integer.class)).isZero();
			assertThat(database
				.fetchOne("select count(*) from sys_change_audit_log where resulting_state->>'code'='mixed_rollback'")
				.get(0, Integer.class)).isZero();
		});
	}

	/** 混合提交须可读到刷新后的JPA状态，原生SQL写入后须清理缓存再读取。 */
	@Test
	void commitsJpaAndJooqWithExplicitCacheBoundaries() {
		withContext(context -> {
			var factory = context.getBean(jakarta.persistence.EntityManagerFactory.class);
			assertThat(factory.getProperties().get("hibernate.hbm2ddl.auto")).isEqualTo("validate");
			var entityManager = context.getBean(jakarta.persistence.EntityManager.class);
			var transaction = new org.springframework.transaction.support.TransactionTemplate(
					context.getBean(org.springframework.transaction.PlatformTransactionManager.class));
			var roles = context.getBean(RoleManagementService.class);
			var repository = context.getBean(RoleRepository.class);
			var database = context.getBean(DSLContext.class);
			String id = transaction.execute(status -> {
				var role = roles.createRole("mixed_commit", "JPA新增", true, BusinessWriteFixtures.metadata());
				var entity = entityManager.find(SysRole.class, role.id());
				entity.setName("JPA脏检查");
				entityManager.flush();
				assertThat(database.fetchSingle("select name from sys_role where id=?::varchar(50)", role.id())
					.get(0, String.class)).isEqualTo("JPA脏检查");
				// 仅为验证混用边界而直接SQL写入系统表；生产仍由JPA仓储拥有写入路径。
				database.execute("update sys_role set name=? where id=?::varchar(50)", "SQL写入后清理", role.id());
				entityManager.clear();
				assertThat(repository.getRoleById(role.id()).name()).isEqualTo("SQL写入后清理");
				return role.id();
			});
			assertThat(repository.getRoleById(id).name()).isEqualTo("SQL写入后清理");
			assertThat(database.fetchSingle("select count(*) from sys_change_audit_log where resource_id=?", id)
				.get(0, Integer.class)).isEqualTo(1);
		});
	}

	/** 重复同步更新名称但保留停用状态、主键及普通角色已有授权。 */
	@Test
	void preservesDisabledPermissionsAndOrdinaryGrantsDuringCatalogSynchronization() {
		withContext(context -> {
			var roles = context.getBean(RoleManagementService.class);
			var grants = context.getBean(RolePermissionService.class);
			var catalog = context.getBean(PermissionCatalogService.class);
			var database = context.getBean(DSLContext.class);
			var role = roles.createRole("catalog_reader", "目录读者", true, BusinessWriteFixtures.metadata());
			grants.grantRolePermissions(role.id(), List.of("system:role:read"), BusinessWriteFixtures.metadata());
			String beforeId = database.fetchSingle("select id from sys_permission where code=?", "system:role:read")
				.get(0, String.class);
			database.execute("update sys_permission set name=?, enabled=false where code=?", "旧名称", "system:role:read");
			var before = database.fetch(
					"select role_id,permission_id from sys_role_permission where role_id=?::varchar(50) order by permission_id",
					role.id());
			catalog.synchronizeCapabilities();
			catalog.synchronizeCapabilities();
			var after = database.fetchSingle("select id,name,enabled from sys_permission where code=?",
					"system:role:read");
			assertThat(after.get("id", String.class)).isEqualTo(beforeId);
			assertThat(after.get("name", String.class)).isEqualTo("查看角色");
			assertThat(after.get("enabled", Boolean.class)).isFalse();
			assertThat(database.fetch(
					"select role_id,permission_id from sys_role_permission where role_id=?::varchar(50) order by permission_id",
					role.id()))
				.isEqualTo(before);
			assertThat(before).hasSize(1);
		});
	}

	/** 枚举候选来自统一定义；非法菜单类型在HTTP绑定校验阶段返回400。 */
	@Test
	void exposesMenuTypeOptionsAndRejectsUnknownInputValues() {
		withContext(context -> {
			context.getBean(IdentityInitializationService.class)
				.initializeIfEligible(new AuthenticatedIdentity(ISSUER, "admin", "ontoaxis"));
			login("admin");
			var controller = context.getBean(io.ontoaxis.basic.controller.MenuController.class);
			assertThat(controller.typeOptions().getData())
				.extracting(io.ontoaxis.core.vo.ValueLabelDescriptionVO::value)
				.containsExactly("APPLICATION", "DIRECTORY", "PAGE");
			http(context, "/api/system/menu/create",
					"{\"menuType\":\"BUTTON\",\"name\":\"错误类型\",\"icon\":\"Menu\",\"sortOrder\":0,\"enabled\":true}",
					400);
			http(context, "/api/system/menu/create",
					"{\"menuType\":\"application\",\"name\":\"错误大小写\",\"icon\":\"Menu\",\"sortOrder\":0,\"enabled\":true}",
					400);
		});
	}

	/** 真实PG验证HTTP入口只读与新增权限独立。 */
	@Test
	void separatesReadAndCreatePermissionsAtHttpBoundary() {
		withContext(context -> {
			context.getBean(IdentityInitializationService.class)
				.initializeIfEligible(new AuthenticatedIdentity(ISSUER, "admin", "ontoaxis"));
			login("admin");
			var roles = context.getBean(RoleManagementService.class);
			var permissions = context.getBean(RolePermissionService.class);
			var members = context.getBean(RoleMemberService.class);
			var identities = context.getBean(IdentityDirectoryService.class);
			var reader = roles.createRole("only_read", "只读", true, BusinessWriteFixtures.metadata());
			var creator = roles.createRole("only_create", "新增", true, BusinessWriteFixtures.metadata());
			permissions.grantRolePermissions(reader.id(), List.of("system:role:read"),
					BusinessWriteFixtures.metadata());
			permissions.grantRolePermissions(creator.id(), List.of("system:role:create"),
					BusinessWriteFixtures.metadata());
			for (String subject : List.of("read_user", "create_user"))
				identities.syncVerifiedIdentity(new AuthenticatedIdentity(ISSUER, subject, subject));
			members.assignRoleMembers(reader.id(), ISSUER, List.of("read_user"), BusinessWriteFixtures.metadata());
			members.assignRoleMembers(creator.id(), ISSUER, List.of("create_user"), BusinessWriteFixtures.metadata());
			login("read_user");
			assertListTime(http(context, "/api/system/role/list", null, 200));
			http(context, "/api/system/role/create", "{\"code\":\"denied\",\"name\":\"禁止\",\"enabled\":true}", 403);
			http(context, "/api/system/role/" + reader.id() + "/update",
					"{\"name\":\"禁止\",\"enabled\":true,\"version\":0}", 403);
			http(context, "/api/system/role/" + creator.id() + "/delete", "{}", 403);
			login("create_user");
			http(context, "/api/system/role/create", "{\"code\":\"created_only\",\"name\":\"新增成功\",\"enabled\":true}",
					200);
			http(context, "/api/system/role/list", null, 403);
			http(context, "/api/system/role/" + reader.id() + "/update",
					"{\"name\":\"禁止\",\"enabled\":true,\"version\":0}", 403);
			http(context, "/api/system/role/" + reader.id() + "/delete", "{}", 403);
		});
	}

	/** HTTP入口保留角色委派、成员及范围保护，业务调用不隐式读取调用者。 */
	@Test
	void enforcesTargetPoliciesAtHttpEntryAndPreservesAuditActor() {
		withContext(context -> {
			context.getBean(IdentityInitializationService.class)
				.initializeIfEligible(new AuthenticatedIdentity(ISSUER, "admin", "ontoaxis"));
			login("admin");
			var roles = context.getBean(RoleManagementService.class);
			var permissions = context.getBean(RolePermissionService.class);
			var members = context.getBean(RoleMemberService.class);
			var manager = roles.createRole("entry_manager", "入口管理者", true, BusinessWriteFixtures.metadata());
			var target = roles.createRole("entry_target", "受限目标", true, BusinessWriteFixtures.metadata());
			var empty = roles.createRole("entry_empty", "普通目标", true, BusinessWriteFixtures.metadata());
			permissions.grantRolePermissions(target.id(), List.of("test:secret:manage"),
					BusinessWriteFixtures.metadata());
			permissions.grantRolePermissions(manager.id(),
					List.of("system:role:read", "system:role:update", "system:role:delete", "system:role:authorize",
							"system:role:members", "system:menu:create", "system:menu:update", "system:menu:read"),
					BusinessWriteFixtures.metadata());
			context.getBean(IdentityDirectoryService.class)
				.syncVerifiedIdentity(new AuthenticatedIdentity(ISSUER, "entry-manager", "管理者"));
			members.assignRoleMembers(manager.id(), ISSUER, List.of("entry-manager"), BusinessWriteFixtures.metadata());
			login("entry-manager");
			http(context, "/api/system/role/" + target.id() + "/update",
					"{\"name\":\"越权\",\"enabled\":true,\"version\":1}", 403);
			http(context, "/api/system/role/" + target.id() + "/delete", "{}", 403);
			http(context, "/api/system/role/" + target.id() + "/permission/replace",
					"{\"permissionCodes\":[],\"version\":1}", 403);
			http(context, "/api/system/role/" + empty.id() + "/permission/grant",
					"{\"permissionCodes\":[\"test:secret:manage\"]}", 403);
			http(context, "/api/system/role/" + target.id() + "/permission/revoke",
					"{\"permissionCodes\":[\"test:secret:manage\"]}", 403);
			http(context, "/api/system/role/" + target.id() + "/member/assign",
					"{\"issuer\":\"" + ISSUER + "\",\"subjects\":[\"entry-manager\"]}", 403);
			http(context, "/api/system/role/" + target.id() + "/member/assign",
					"{\"issuer\":\"" + ISSUER + "\",\"subjects\":[\"first\",\"second\"]}", 403);
			http(context, "/api/system/role/" + empty.id() + "/member/assign",
					"{\"issuer\":\"https://untrusted.invalid\",\"subjects\":[\"entry-manager\"]}", 403);
			http(context, "/api/system/role/" + roleId(context, "system_admin") + "/member/revoke",
					"{\"issuer\":\"" + ISSUER + "\",\"subject\":\"admin\"}", 403);
			assertThat(http(context, "/api/system/role/" + empty.id() + "/data-scope", null, 200))
				.contains("\"editable\":false");
			http(context, "/api/system/role/" + empty.id() + "/data-scope/save",
					"{\"mode\":\"ALL\",\"userIds\":[],\"departmentIds\":[],\"version\":0}", 403);
			String operationTypeId = context.getBean(io.ontoaxis.basic.service.OperationTypeService.class)
				.findOperationTypeOptions()
				.stream()
				.filter(type -> "execute".equals(type.code()))
				.findFirst()
				.orElseThrow()
				.id();
			String configuredMenu = "{\"parentId\":\"system\",\"menuType\":\"PAGE\",\"name\":\"配置受限操作\",\"icon\":\"Setting\",\"sortOrder\":30,\"enabled\":true,\"routePath\":\"/custom/denied\",\"accessPermissionCode\":\"system:menu:read\",\"operations\":[{\"operationTypeId\":\""
					+ operationTypeId
					+ "\",\"name\":\"受限执行\",\"permissionCode\":\"test:secret:manage\",\"enabled\":true,\"sortOrder\":1}]}";
			// 菜单绑定只描述页面操作，不向配置者或角色授予权限。
			http(context, "/api/system/menu/create", configuredMenu.replace("/custom/denied", "/custom/created"), 200);
			var configured = context.getBean(io.ontoaxis.basic.service.MenuService.class)
				.create(new io.ontoaxis.basic.dto.MenuCommandDTO("system", MenuType.PAGE, "业务先配置", "Setting", 30, true,
						"/custom/denied", "system:menu:read", List.of()), BusinessWriteFixtures.metadata());
			http(context, "/api/system/menu/" + configured.id() + "/update", configuredMenu, 200);
			assertThat(context.getBean(io.ontoaxis.basic.service.MenuService.class)
				.listMenus()
				.stream()
				.filter(menu -> configured.id().equals(menu.id()))
				.findFirst()
				.orElseThrow()
				.operations()).hasSize(1);
			assertThat(context.getBean(io.ontoaxis.core.security.authorization.AuthorizationService.class)
				.currentPermissions()).doesNotContain("test:secret:manage");
			http(context, "/api/system/role/" + empty.id().toUpperCase(java.util.Locale.ROOT) + "/update",
					"{\"name\":\"合法规范目标\",\"enabled\":true,\"version\":0,\"actor\":\"forged\",\"expectedTargetVersion\":999}",
					200);
			assertThat(context.getBean(DSLContext.class)
				.fetchOne(
						"select actor_subject from sys_change_audit_log where resource_id=? and operation='ROLE_UPDATED'",
						empty.id())
				.get(0, String.class)).isEqualTo("entry-manager");
			login("admin");
			assertThat(http(context, "/api/system/role/" + empty.id() + "/data-scope/save",
					"{\"mode\":\"ALL\",\"userIds\":[],\"departmentIds\":[],\"version\":0}", 200))
				.contains("\"editable\":true", "\"creatorId\":\"admin\"", "\"updaterId\":\"admin\"");
			var scopeView = http(context, "/api/system/role/" + empty.id() + "/data-scope", null, 200);
			assertThat(new tools.jackson.databind.json.JsonMapper().readTree(scopeView)
				.at("/data/audit/creatorId")
				.asString()).isEqualTo("admin");
			assertThat(context.getBean(io.ontoaxis.core.security.context.AuthorizationMetadataContext.class))
				.isNotNull();
		});
	}

	/** 入口读到的目标在进入业务事务前变更时，由目标版本拒绝旧决策且不覆盖新授权。 */
	@Test
	void rejectsTargetChangedBetweenHttpPolicyAndBusinessTransaction() {
		withContext(context -> {
			context.getBean(IdentityInitializationService.class)
				.initializeIfEligible(new AuthenticatedIdentity(ISSUER, "admin", "ontoaxis"));
			login("admin");
			var roles = context.getBean(RoleManagementService.class);
			var permissions = context.getBean(RolePermissionService.class);
			var target = roles.createRole("raced_target", "并发目标", true, BusinessWriteFixtures.metadata());
			var manager = roles.createRole("raced_manager", "仅能删除普通目标", true, BusinessWriteFixtures.metadata());
			permissions.grantRolePermissions(manager.id(), List.of("system:role:delete"),
					BusinessWriteFixtures.metadata());
			context.getBean(IdentityDirectoryService.class)
				.syncVerifiedIdentity(new AuthenticatedIdentity(ISSUER, "raced-manager", "管理者"));
			context.getBean(RoleMemberService.class)
				.assignRoleMembers(manager.id(), ISSUER, List.of("raced-manager"), BusinessWriteFixtures.metadata());
			var concurrentActor = BusinessWriteFixtures.metadata();
			login("raced-manager");
			context.getBean(TargetReadHook.class).action.set(() -> permissions.grantRolePermissions(target.id(),
					List.of("test:secret:manage"), concurrentActor));
			// 独立角色授权读到新增的受限权限时提前拒绝；目标及授权均必须保留。
			http(context, "/api/system/role/" + target.id() + "/delete", "{}", 403);
			assertThat(roles.findRoles("raced_target", 1, 20).items().getFirst().name()).isEqualTo("并发目标");
			assertThat(permissions.findRolePermissions(target.id())).containsExactly("test:secret:manage");
			http(context, "/api/system/role/" + target.id() + "/delete", "{}", 403);
			assertThatThrownBy(
					() -> context.getBean(io.ontoaxis.core.security.context.AuthorizationMetadataContext.class)
						.requireCurrent())
				.isInstanceOf(IllegalStateException.class);
		});
	}

	/** 在读取目标后执行一次并发测试动作。 */
	static class TargetReadHook {

		private final java.util.concurrent.atomic.AtomicReference<Runnable> action = new java.util.concurrent.atomic.AtomicReference<>();

	}

	/** 真实角色授权控制目录候选及动态页面，菜单绑定不改变既有角色权限含义。 */
	@Test
	void appliesRealRolePermissionsToDynamicMenuBindingsAndTypeOptions() {
		withContext(context -> {
			context.getBean(IdentityInitializationService.class)
				.initializeIfEligible(new AuthenticatedIdentity(ISSUER, "admin", "ontoaxis"));
			login("admin");
			var roles = context.getBean(RoleManagementService.class);
			var permissions = context.getBean(RolePermissionService.class);
			var members = context.getBean(RoleMemberService.class);
			var types = context.getBean(io.ontoaxis.basic.service.OperationTypeService.class);
			var menus = context.getBean(io.ontoaxis.basic.service.MenuService.class);
			var type = types.findOperationTypeOptions()
				.stream()
				.filter(item -> "execute".equals(item.code()))
				.findFirst()
				.orElseThrow();
			var menu = menus.create(new io.ontoaxis.basic.dto.MenuCommandDTO("system", MenuType.PAGE, "动态业务", "Setting",
					40, true, "/dynamic/permission-proof", "system:menu:read",
					List.of(new io.ontoaxis.basic.dto.MenuOperationDTO(type.id(), "执行修改", "system:menu:update", true,
							10))),
					BusinessWriteFixtures.metadata());
			var role = roles.createRole("page_reader", "页面读取", true, BusinessWriteFixtures.metadata());
			permissions.grantRolePermissions(role.id(), List.of("system:menu:read"), BusinessWriteFixtures.metadata());
			context.getBean(IdentityDirectoryService.class)
				.syncVerifiedIdentity(new AuthenticatedIdentity(ISSUER, "page-user", "只读"));
			members.assignRoleMembers(role.id(), ISSUER, List.of("page-user"), BusinessWriteFixtures.metadata());
			login("page-user");
			assertThat(types.findOperationTypeOptions()).isNotEmpty();
			assertThat(menus.findPermissionOptions()).isNotEmpty();
			http(context, "/api/system/permission/list", null, 403);
			try {
				var http = org.springframework.test.web.servlet.setup.MockMvcBuilders
					.standaloneSetup(new io.ontoaxis.basic.controller.MenuController(menus,
							BusinessWriteFixtures.bindingContext()))
					.setControllerAdvice(new io.ontoaxis.web.controller.ApiExceptionHandler())
					.build();
				http.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
					.get("/api/system/menu/permission-options"))
					.andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isOk());
			}
			catch (Exception exception) {
				throw new AssertionError(exception);
			}

			http(context, "/api/system/operation-type/list", null, 403);
			http(context, "/api/system/operation-type/create",
					"{\"code\":\"denied\",\"name\":\"禁止\",\"description\":\"\",\"enabled\":true,\"sortOrder\":1}", 403);
			var navigation = context.getBean(io.ontoaxis.access.service.NavigationService.class).findVisibleMenus();
			assertThat(navigation.stream()
				.filter(item -> menu.id().equals(item.id()))
				.findFirst()
				.orElseThrow()
				.operations()).hasSize(1);
			assertThat(context.getBean(AuthorizationService.class).currentPermissions())
				.doesNotContain("system:menu:update");
			http(context, "/api/system/menu/" + menu.id() + "/update",
					"{\"parentId\":\"system\",\"menuType\":\"PAGE\",\"name\":\"越权\",\"icon\":\"Setting\",\"sortOrder\":40,\"enabled\":true,\"version\":0,\"routePath\":\"/dynamic/permission-proof\",\"accessPermissionCode\":\"system:menu:read\",\"operations\":[]}",
					403);
			login("admin");
			permissions.revokeRolePermissions(role.id(), List.of("system:menu:read"), BusinessWriteFixtures.metadata());
			login("page-user");
			assertThat(context.getBean(io.ontoaxis.access.service.NavigationService.class).findVisibleMenus())
				.isEmpty();
		});
	}

	/** 不同角色用例没有全局授权锁，目标角色事务仍保持自己的版本与并发边界。 */
	@Test
	void unrelatedRoleWritesCompleteWhileAnotherRoleTransactionRemainsOpen() {
		withContext(context -> {
			context.getBean(IdentityInitializationService.class)
				.initializeIfEligible(new AuthenticatedIdentity(ISSUER, "admin", "ontoaxis"));
			login("admin");
			var roles = context.getBean(RoleManagementService.class);
			var first = roles.createRole("first_write", "甲", true, BusinessWriteFixtures.metadata());
			var second = roles.createRole("second_write", "乙", true, BusinessWriteFixtures.metadata());
			var transaction = new org.springframework.transaction.support.TransactionTemplate(
					context.getBean(org.springframework.transaction.PlatformTransactionManager.class));
			try (var executor = Executors.newFixedThreadPool(1)) {
				transaction.executeWithoutResult(status -> {
					roles.updateRole(first.id(), "甲事务尚未提交", true, 0, BusinessWriteFixtures.metadata());
					var independent = executor.submit(() -> {
						login("admin");
						try {
							return roles.updateRole(second.id(), "乙独立完成", true, 0, BusinessWriteFixtures.metadata());
						}
						finally {
							SecurityContextHolder.clearContext();
						}
					});
					try {
						assertThat(independent.get(5, java.util.concurrent.TimeUnit.SECONDS).version()).isEqualTo(1);
					}
					catch (Exception exception) {
						throw new AssertionError("无关角色写入不应被授权层串行化", exception);
					}
				});
			}
		});
	}

	/** 已完成鉴权的在途写可提交，撤权不等待无关业务事务，后续写重新鉴权拒绝。 */
	@Test
	void concurrentRevocationDoesNotCancelCheckedWriteButRejectsNextWrite() {
		withContext(context -> {
			context.getBean(IdentityInitializationService.class)
				.initializeIfEligible(new AuthenticatedIdentity(ISSUER, "admin", "ontoaxis"));
			login("admin");
			var roles = context.getBean(RoleManagementService.class);
			var permissions = context.getBean(RolePermissionService.class);
			var writer = roles.createRole("concurrent_writer", "写入者", true, BusinessWriteFixtures.metadata());
			var target = roles.createRole("concurrent_target", "目标", true, BusinessWriteFixtures.metadata());
			permissions.grantRolePermissions(writer.id(), List.of(RolePermissions.UPDATE_PERMISSION),
					BusinessWriteFixtures.metadata());
			context.getBean(IdentityDirectoryService.class)
				.syncVerifiedIdentity(new AuthenticatedIdentity(ISSUER, "writer-user", "writer-user"));
			context.getBean(RoleMemberService.class)
				.assignRoleMembers(writer.id(), ISSUER, List.of("writer-user"), BusinessWriteFixtures.metadata());
			login("writer-user");
			var transaction = new org.springframework.transaction.support.TransactionTemplate(
					context.getBean(org.springframework.transaction.PlatformTransactionManager.class));
			try (var executor = Executors.newFixedThreadPool(1)) {
				transaction.executeWithoutResult(status -> {
					roles.updateRole(target.id(), "在途写允许完成", true, 0, BusinessWriteFixtures.metadata());
					var revoked = executor.submit(() -> {
						login("admin");
						try {
							return permissions.revokeRolePermissions(writer.id(),
									List.of(RolePermissions.UPDATE_PERMISSION), BusinessWriteFixtures.metadata());
						}
						finally {
							SecurityContextHolder.clearContext();
						}
					});
					try {
						revoked.get(5, java.util.concurrent.TimeUnit.SECONDS);
					}
					catch (Exception exception) {
						throw new AssertionError("撤权不应等待无关业务事务", exception);
					}
				});
			}
			http(context, "/api/system/role/" + target.id() + "/update",
					"{\"name\":\"后续应拒绝\",\"enabled\":true,\"version\":1}", 403);
			login("admin");
			assertThat(roles.findRoles("concurrent_target", 1, 20).items().getFirst().name()).isEqualTo("在途写允许完成");
		});
	}

	/** 删除与成员分配由同一目标角色边界协调，不能插入悬空成员或泄漏外键错误。 */
	@Test
	void concurrentRoleDeletionRejectsWaitingMemberAssignmentWithoutOrphans() {
		withContext(context -> {
			context.getBean(IdentityInitializationService.class)
				.initializeIfEligible(new AuthenticatedIdentity(ISSUER, "admin", "ontoaxis"));
			login("admin");
			var roles = context.getBean(RoleManagementService.class);
			var members = context.getBean(RoleMemberService.class);
			context.getBean(IdentityDirectoryService.class)
				.syncVerifiedIdentity(new AuthenticatedIdentity(ISSUER, "waiting-member", "waiting-member"));
			var role = roles.createRole("delete_target", "删除目标", true, BusinessWriteFixtures.metadata());
			var transaction = new org.springframework.transaction.support.TransactionTemplate(
					context.getBean(org.springframework.transaction.PlatformTransactionManager.class));
			try (var executor = Executors.newFixedThreadPool(1)) {
				var result = transaction.execute(status -> {
					roles.deleteRole(role.id(), BusinessWriteFixtures.metadata());
					var started = new CountDownLatch(1);
					var assignment = executor.submit(() -> {
						login("admin");
						started.countDown();
						try {
							members.assignRoleMembers(role.id(), ISSUER, List.of("waiting-member"),
									BusinessWriteFixtures.metadata());
							return 200;
						}
						catch (io.ontoaxis.core.exception.BusinessException exception) {
							return exception.status();
						}
						finally {
							SecurityContextHolder.clearContext();
						}
					});
					try {
						assertThat(started.await(5, java.util.concurrent.TimeUnit.SECONDS)).isTrue();
					}
					catch (InterruptedException exception) {
						Thread.currentThread().interrupt();
						throw new AssertionError(exception);
					}
					return assignment;
				});
				try {
					assertThat(result.get(5, java.util.concurrent.TimeUnit.SECONDS)).isEqualTo(404);
				}
				catch (Exception exception) {
					throw new AssertionError(exception);
				}
			}
			assertThat(context.getBean(DSLContext.class)
				.fetchOne("select count(*) from sys_subject_role where role_id=cast(? as varchar(50))", role.id())
				.get(0, Integer.class)).isZero();
		});
	}

	/** 业务调用无需登录上下文，HTTP入口仍拒绝匿名访问。 */
	@Test
	void permitsExplicitBusinessCallsButRejectsUnauthenticatedHttpEntries() {
		withContext(context -> {
			SecurityContextHolder.clearContext();
			var roles = context.getBean(RoleManagementService.class);
			var role = roles.createRole("trusted_business", "无登录业务调用", true, BusinessWriteFixtures.metadata());
			assertThat(roles.findRoles("trusted_business", 1, 20).items()).hasSize(1);
			roles.updateRole(role.id(), "显式审计身份", true, 0, BusinessWriteFixtures.metadata());
			context.getBean(RolePermissionService.class)
				.grantRolePermissions(role.id(), List.of("system:role:read"), BusinessWriteFixtures.metadata());
			assertThat(context.getBean(IdentityDirectoryService.class).findIdentities("", 1, 20)).isNotNull();
			http(context, "/api/system/role/list", null, 401);
			http(context, "/api/system/role/create", "{\"name\":\"禁止\",\"enabled\":true}", 401);
			http(context, "/api/system/role/" + role.id() + "/permission/list", null, 401);
			http(context, "/api/system/role/" + role.id() + "/member/list", null, 401);
		});
	}

	/** 验证缺省、空值及空白编码由后端生成，名称必填且编码与审计保持稳定。 */
	@Test
	void generatesRoleCodesWhenOmittedAndPreservesExplicitCodes() {
		withContext(context -> {
			context.getBean(IdentityInitializationService.class)
				.initializeIfEligible(new AuthenticatedIdentity(ISSUER, "admin", "ontoaxis"));
			login("admin");
			var roleManagementService = context.getBean(RoleManagementService.class);
			var database = context.getBean(DSLContext.class);
			var codes = new java.util.HashSet<String>();
			for (String input : new String[] { null, "", "   " }) {
				var created = roleManagementService.createRole(input, "自动编码角色", true, BusinessWriteFixtures.metadata());
				assertThat(created.code()).matches("role_[0-9a-f]{32}");
				assertThat(codes.add(created.code())).isTrue();
				assertThat(roleManagementService
					.updateRole(created.id(), "更新名称", false, created.version(), BusinessWriteFixtures.metadata())
					.code()).isEqualTo(created.code());
				assertThat(database.fetchOne(
						"select resulting_state ->> 'code' from sys_change_audit_log where operation='ROLE_CREATED' and resource_id=?",
						created.id())
					.get(0, String.class)).isEqualTo(created.code());
			}
			assertThat(
					roleManagementService.createRole("custom_reader", "自定义编码", true, BusinessWriteFixtures.metadata())
						.code())
				.isEqualTo("custom_reader");
			assertThatThrownBy(() -> roleManagementService.createRole("custom_reader", "重复编码", true,
					BusinessWriteFixtures.metadata()))
				.isInstanceOfSatisfying(io.ontoaxis.core.exception.BusinessException.class,
						exception -> assertThat(exception.status()).isEqualTo(409));
			for (String input : new String[] { "INVALID", "bad.code", "a".repeat(65), " ".repeat(65) }) {
				assertThatThrownBy(
						() -> roleManagementService.createRole(input, "非法编码", true, BusinessWriteFixtures.metadata()))
					.isInstanceOfSatisfying(io.ontoaxis.core.exception.BusinessException.class,
							exception -> assertThat(exception.status()).isEqualTo(400));
			}
			assertThatThrownBy(
					() -> roleManagementService.createRole(null, " ", true, BusinessWriteFixtures.metadata()))
				.isInstanceOfSatisfying(io.ontoaxis.core.exception.BusinessException.class,
						exception -> assertThat(exception.status()).isEqualTo(400));
			assertThat(database.fetchOne("select count(*) from sys_change_audit_log where operation='ROLE_CREATED'")
				.get(0, Integer.class)).isEqualTo(4);
		});
	}

	/**
	 * 验证未认证、内置角色保护、版本及事务回滚。
	 */
	@Test
	void protectsManagementAndRollsBackAuditFailure() {
		withContext(context -> {
			var roleManagementService = context.getBean(RoleManagementService.class);
			var rolePermissionService = context.getBean(RolePermissionService.class);
			var roleMemberService = context.getBean(RoleMemberService.class);
			var identityDirectoryService = context.getBean(IdentityDirectoryService.class);
			var permissionCatalogService = context.getBean(PermissionCatalogService.class);
			var authorizationService = context.getBean(AuthorizationService.class);
			var database = context.getBean(DSLContext.class);
			http(context, "/api/system/role/create", "{\"code\":\"reader\",\"name\":\"读取者\",\"enabled\":true}", 401);
			context.getBean(IdentityInitializationService.class)
				.initializeIfEligible(new AuthenticatedIdentity(ISSUER, "admin", "ontoaxis"));
			login("admin");
			permissionCatalogService.synchronizeCapabilities();
			identityDirectoryService.syncVerifiedIdentity(new AuthenticatedIdentity(ISSUER, "member", "成员"));
			var role = roleManagementService.createRole("reader", "读取者", true, BusinessWriteFixtures.metadata());
			assertThat(role.version()).isZero();
			assertThatThrownBy(() -> roleManagementService.updateRole(roleId(context, "system_admin"), "管理员", false, 0,
					BusinessWriteFixtures.metadata()))
				.isInstanceOf(io.ontoaxis.core.exception.BusinessException.class);
			role = rolePermissionService.replaceRolePermissions(roleId(context, "reader"),
					List.of(RolePermissions.MANAGE_PERMISSION), role.version(), BusinessWriteFixtures.metadata());
			assertThat(role.version()).isEqualTo(1);
			assertThatThrownBy(() -> roleManagementService.updateRole(roleId(context, "reader"), "旧请求", true, 0,
					BusinessWriteFixtures.metadata()))
				.isInstanceOf(io.ontoaxis.core.exception.BusinessException.class);
			role = roleMemberService.assignRoleMembers(roleId(context, "reader"), ISSUER, List.of("member"),
					BusinessWriteFixtures.metadata());
			login("member");
			assertThat(authorizationService.currentPermissions()).contains(RolePermissions.MANAGE_PERMISSION);
			long delegatedVersion = role.version();
			http(context, "/api/system/role/" + roleId(context, "reader") + "/permission/replace",
					"{\"permissionCodes\":[\"test:secret:manage\"],\"version\":" + delegatedVersion + "}", 403);
			http(context, "/api/system/role/" + roleId(context, "system_admin") + "/member/assign",
					"{\"issuer\":\"" + ISSUER + "\",\"subjects\":[\"member\"]}", 403);
			login("admin");
			role = roleMemberService.revokeRoleMember(roleId(context, "reader"), ISSUER, "member",
					BusinessWriteFixtures.metadata());
			login("member");
			assertThat(authorizationService.currentPermissions()).isEmpty();
			http(context, "/api/system/role/list", null, 403);
			login("admin");
			assertThatThrownBy(() -> roleMemberService.revokeRoleMember(roleId(context, "system_admin"), ISSUER,
					"admin", BusinessWriteFixtures.metadata()))
				.isInstanceOf(io.ontoaxis.core.exception.BusinessException.class);
			database.execute(
					"alter table sys_change_audit_log add constraint reject_test_audit check (operation <> 'ROLE_UPDATED')");
			long version = role.version();
			roleManagementService.updateRole(roleId(context, "reader"), "业务保存成功", false, version,
					BusinessWriteFixtures.metadata());
			assertThat(roleManagementService.findRoles("reader", 1, 20).items().getFirst().name()).isEqualTo("业务保存成功");
			assertThat(database.fetchOne(
					"select resulting_state -> 'permissionCodes' from sys_change_audit_log where resource_type='ROLE' and resource_id=? and operation='ROLE_PERMISSIONS_UPDATED'",
					roleId(context, "reader"))
				.get(0, String.class)).contains(RolePermissions.MANAGE_PERMISSION);
			SecurityContextHolder.clearContext();
		});
	}

	/**
	 * 两个连接同时撤销管理员时只能提交一次并保留最后一人。
	 */
	@Test
	void serializesConcurrentAdministratorRevocation() {
		withContext(context -> {
			var roleMemberService = context.getBean(RoleMemberService.class);
			var identityDirectoryService = context.getBean(IdentityDirectoryService.class);
			var permissionCatalogService = context.getBean(PermissionCatalogService.class);
			context.getBean(IdentityInitializationService.class)
				.initializeIfEligible(new AuthenticatedIdentity(ISSUER, "admin", "ontoaxis"));
			login("admin");
			permissionCatalogService.synchronizeCapabilities();
			identityDirectoryService.syncVerifiedIdentity(new AuthenticatedIdentity(ISSUER, "second", "第二管理员"));
			var role = roleMemberService.assignRoleMembers(roleId(context, "system_admin"), ISSUER, List.of("second"),
					BusinessWriteFixtures.metadata());
			CountDownLatch start = new CountDownLatch(1);
			try (var executor = Executors.newFixedThreadPool(2)) {
				var tasks = List.of("admin", "second").stream().map(subject -> CompletableFuture.supplyAsync(() -> {
					login("admin");
					try {
						start.await();
						roleMemberService.revokeRoleMember(roleId(context, "system_admin"), ISSUER, subject,
								BusinessWriteFixtures.metadata());
						return true;
					}
					catch (io.ontoaxis.core.exception.BusinessException exception) {
						return false;
					}
					catch (InterruptedException exception) {
						Thread.currentThread().interrupt();
						throw new IllegalStateException(exception);
					}
					finally {
						SecurityContextHolder.clearContext();
					}
				}, executor)).toList();
				start.countDown();
				assertThat(tasks.stream().map(CompletableFuture::join).filter(Boolean::booleanValue).count())
					.isEqualTo(1);
			}
			assertThat(context.getBean(DSLContext.class)
				.fetchOne(
						"select count(*) from sys_subject_role where role_id=(select id from sys_role where code='system_admin')")
				.get(0, Long.class)).isEqualTo(1);
			SecurityContextHolder.clearContext();
		});
	}

	/**
	 * 按唯一业务编码获取测试角色ID。
	 * @param context 测试上下文
	 * @param code 角色编码
	 * @return UUID
	 */
	private String roleId(AssertableApplicationContext context, String code) {
		return context.getBean(DSLContext.class)
			.fetchOne("select id from sys_role where code=?", code)
			.get(0, String.class)
			.toString();
	}

	/** 并发增量成员操作不改聚合版本，重复请求只保留一次审计；删除无需版本。 */
	@Test
	void incrementalMembersAreIdempotentAndDeleteNeedsNoVersion() {
		withContext(context -> {
			var roleManagementService = context.getBean(RoleManagementService.class);
			var rolePermissionService = context.getBean(RolePermissionService.class);
			var roleMemberService = context.getBean(RoleMemberService.class);
			var identityDirectoryService = context.getBean(IdentityDirectoryService.class);
			var permissionCatalogService = context.getBean(PermissionCatalogService.class);
			context.getBean(IdentityInitializationService.class)
				.initializeIfEligible(new AuthenticatedIdentity(ISSUER, "admin", "ontoaxis"));
			login("admin");
			permissionCatalogService.synchronizeCapabilities();
			identityDirectoryService.syncVerifiedIdentity(new AuthenticatedIdentity(ISSUER, "member", "成员"));
			var role = roleManagementService.createRole("reader", "读取者", true, BusinessWriteFixtures.metadata());
			try (var executor = Executors.newFixedThreadPool(2)) {
				var tasks = List.of(1, 2).stream().map(i -> CompletableFuture.runAsync(() -> {
					login("admin");
					try {
						roleMemberService.assignRoleMembers(role.id(), ISSUER, List.of("member"),
								BusinessWriteFixtures.metadata());
					}
					finally {
						SecurityContextHolder.clearContext();
					}
				}, executor)).toList();
				tasks.forEach(CompletableFuture::join);
			}
			assertThat(roleManagementService.findRoles("reader", 1, 20).items().getFirst().version()).isZero();
			assertThat(context.getBean(DSLContext.class)
				.fetchOne(
						"select count(*) from sys_change_audit_log where resource_type='ROLE' and resource_id=? and operation='ROLE_MEMBER_ASSIGNED'",
						role.id())
				.get(0, Long.class)).isEqualTo(1);
			roleMemberService.revokeRoleMember(role.id(), ISSUER, "member", BusinessWriteFixtures.metadata());
			roleMemberService.revokeRoleMember(role.id(), ISSUER, "member", BusinessWriteFixtures.metadata());
			var memberChanges = context.getBean(RepositoryEvents.class).changes.stream()
				.filter(event -> event.entity() instanceof SysSubjectRole member
						&& role.id().equals(member.getRoleId()))
				.toList();
			assertThat(memberChanges).extracting(DataChangeEvent::changeType)
				.containsExactly(ChangeType.CREATE, ChangeType.DELETE);
			var granted = (SysSubjectRole) memberChanges.getFirst().entity();
			var revoked = (SysSubjectRole) memberChanges.getLast().entity();
			assertThat(revoked.getSubject()).isEqualTo("member");
			assertThat(granted.getGrantedAt()).isNotNull();
			assertThat(revoked.getGrantedAt()).isEqualTo(granted.getGrantedAt());
			var changed = rolePermissionService.replaceRolePermissions(role.id(), List.of(), 0,
					BusinessWriteFixtures.metadata());
			assertThatThrownBy(() -> rolePermissionService.replaceRolePermissions(role.id(), List.of(), 0,
					BusinessWriteFixtures.metadata()))
				.isInstanceOf(io.ontoaxis.core.exception.BusinessException.class);
			roleManagementService.deleteRole(changed.id(), BusinessWriteFixtures.metadata());
			assertThat(roleManagementService.findRoles("reader", 1, 20).items()).isEmpty();
			SecurityContextHolder.clearContext();
		});
	}

	/** 身份查询以平台为准，已登记的旧账号不能混入候选或在目录故障时变成授权依据。 */
	@Test
	void readsIdentityCandidatesFromPlatformOnly() {
		withContext(context -> {
			var directory = context.getBean(IdentityDirectoryService.class);
			directory.syncVerifiedIdentity(new AuthenticatedIdentity(ISSUER, "old-id", "selected"));
			var result = directory.findIdentities("selected", 1, 20);
			assertThat(result.total()).isOne();
			assertThat(result.items()).singleElement().satisfies(user -> {
				assertThat(user.subject()).isEqualTo("selected");
				assertThat(user.issuer()).isEqualTo(ISSUER);
			});
			this.scopeDirectory.available = false;
			assertThatThrownBy(() -> directory.findIdentities("selected", 1, 20))
				.isInstanceOf(io.ontoaxis.core.exception.BusinessException.class)
				.extracting("status")
				.isEqualTo(503);
		});
	}

	/** 成员关联写入失败时，新建的显示缓存也必须回滚。 */
	@Test
	void rollsBackDisplayCacheWhenMemberInsertFails() {
		withContext(context -> {
			var role = context.getBean(RoleManagementService.class)
				.createRole("member_rollback", "成员回滚", true, BusinessWriteFixtures.metadata());
			DSLContext database = context.getBean(DSLContext.class);
			database.execute("alter table sys_subject_role add constraint reject_member check (subject <> 'fail')");
			var members = context.getBean(RoleMemberService.class);
			assertThatThrownBy(() -> members.assignRoleMembers(role.id(), ISSUER, List.of("before", "fail"),
					BusinessWriteFixtures.metadata()))
				.isInstanceOf(org.springframework.dao.DataIntegrityViolationException.class);
			assertThat(database.fetch("select subject from sys_identity where subject in ('before', 'fail')"))
				.isEmpty();
			assertThat(members.findRoleMembers(role.id())).isEmpty();
		});
	}

	/** 目录只展示同一签发者下本地记录的时间，重复登录不覆盖实际变更时间。 */
	@Test
	void showsLocalDirectoryRecordTime() {
		withContext(context -> {
			var directory = context.getBean(IdentityDirectoryService.class);
			var repository = context.getBean(IdentityMappingRepository.class);
			var users = List.of(new DirectoryUser("selected", "alice", "Alice", true));
			directory.syncVerifiedIdentity(new AuthenticatedIdentity("https://other.invalid", "selected", "alice"));
			assertThat(directory.withLocalRecordTimes(users).getFirst().audit()).isNull();
			var identity = new AuthenticatedIdentity(ISSUER, "selected", "alice");
			directory.syncVerifiedIdentity(identity);
			var created = repository.findByIssuerAndSubject(ISSUER, "selected").orElseThrow().getCreateTime();
			assertThat(directory.withLocalRecordTimes(users).getFirst().audit().createTime())
				.isEqualTo(created.atZone(java.time.ZoneId.systemDefault()).toInstant());
			directory.syncVerifiedIdentity(identity);
			assertThat(repository.findByIssuerAndSubject(ISSUER, "selected").orElseThrow().getUpdateTime()).isNull();
			directory.syncVerifiedIdentity(new AuthenticatedIdentity(ISSUER, "selected", "renamed"));
			var summary = directory.withLocalRecordTimes(users).getFirst();
			assertThat(summary.audit().creator()).isEqualTo("alice");
			assertThat(summary.audit().creatorId()).isEqualTo("selected");
			assertThat(summary.audit().updater()).isEqualTo("renamed");
			assertThat(summary.audit().updaterId()).isEqualTo("selected");
			var updated = summary.audit().updateTime();
			assertThat(updated).isAfter(created.atZone(java.time.ZoneId.systemDefault()).toInstant());
			directory.syncVerifiedIdentity(new AuthenticatedIdentity(ISSUER, "selected", "renamed"));
			assertThat(directory.withLocalRecordTimes(users).getFirst().audit().updateTime()).isEqualTo(updated);
		});
	}

	/** 目录用户无需先登录即可分配，已停用或目录故障时不能通过历史登记绕过复核。 */
	@Test
	void assignsDirectoryUserBeforeFirstLogin() {
		withContext(context -> {
			context.getBean(IdentityInitializationService.class)
				.initializeIfEligible(new AuthenticatedIdentity(ISSUER, "admin", "ontoaxis"));
			login("admin");
			var role = context.getBean(RoleManagementService.class)
				.createRole("directory_member", "目录分配", true, BusinessWriteFixtures.metadata());
			String path = "/api/system/role/" + role.id() + "/member/";
			String target = "{\"issuer\":\"" + ISSUER + "\",\"subjects\":[\"selected\"]}";
			http(context, path + "assign", target, 200);
			assertListTime(http(context, path + "list", null, 200));
			var local = context.getBean(IdentityMappingRepository.class)
				.findByIssuerAndSubject(ISSUER, "selected")
				.orElseThrow();
			assertThat(local.getCreatorId()).isEqualTo("admin");
			assertThat(
					context.getBean(RoleMemberService.class).findRoleMembers(role.id()).getFirst().audit().creatorId())
				.isEqualTo("admin");
			assertThat(http(context, path + "list", null, 200)).contains("姓名-selected");
			this.scopeDirectory.renamed = true;
			assertThat(http(context, path + "list", null, 200)).contains("新姓名-selected");
			context.getBean(IdentityDirectoryService.class)
				.syncVerifiedIdentity(new AuthenticatedIdentity(ISSUER, "disabled", "已停用"));
			http(context, path + "assign", target.replace("selected", "disabled"), 400);
			this.scopeDirectory.available = false;
			assertThat(http(context, path + "list", null, 200)).contains("姓名-selected");
			http(context, path + "revoke", "{\"issuer\":\"" + ISSUER + "\",\"subject\":\"selected\"}", 200);
			http(context, path + "assign", target, 503);
			assertThat(context.getBean(RoleMemberService.class).findRoleMembers(role.id())).isEmpty();
		});
	}

	/** 一次分配多名成员，任一身份不合法时整批拒绝，重复成员只审计一次。 */
	@Test
	void assignsRoleMembersAtomically() {
		withContext(context -> {
			context.getBean(IdentityInitializationService.class)
				.initializeIfEligible(new AuthenticatedIdentity(ISSUER, "admin", "ontoaxis"));
			login("admin");
			var role = context.getBean(RoleManagementService.class)
				.createRole("multi_member", "多成员", true, BusinessWriteFixtures.metadata());
			var members = context.getBean(RoleMemberService.class);
			var database = context.getBean(DSLContext.class);
			String path = "/api/system/role/" + role.id() + "/member/assign";
			String body = "{\"issuer\":\"" + ISSUER + "\",\"subjects\":[\"first\",\"second\"]}";
			http(context, path, body.replace("second", "disabled"), 400);
			http(context, path, body.replace("\"first\",\"second\"",
					String.join(",", java.util.Collections.nCopies(101, "\"many\""))), 400);
			http(context, path, body.replace("\"first\",\"second\"", ""), 400);
			http(context, path, "{\"issuer\":\"" + ISSUER + "\",\"subject\":\"one\"}", 400);
			assertThat(members.findRoleMembers(role.id())).isEmpty();
			http(context, path, body.replace("\"first\",\"second\"", "\"first\""), 200);
			http(context, path, body, 200);
			http(context, path, body.replace("second", "first"), 200);
			assertThat(members.findRoleMembers(role.id())).extracting("subject").containsExactly("first", "second");
			assertThat(database.fetchOne(
					"select count(*) from sys_change_audit_log where resource_id=? and operation='ROLE_MEMBER_ASSIGNED'",
					role.id())
				.get(0, Integer.class)).isEqualTo(2);

			database.execute("""
					insert into sys_subject_role (role_id, issuer, subject, granted_at)
					select ?, ?, 'filler-' || n, now() from generate_series(1, 997) as t(n)
					""", role.id(), ISSUER);
			http(context, path, body.replace("first", "third").replace("second", "fourth"), 409);
			assertThat(database.fetchOne("select count(*) from sys_subject_role where role_id=?", role.id())
				.get(0, Integer.class)).isEqualTo(999);
			http(context, path, body.replace("second", "third"), 200);
			http(context, path, body, 200);
			http(context, path, body.replace("second", "fourth"), 409);
			assertThat(database.fetchOne("select count(*) from sys_subject_role where role_id=?", role.id())
				.get(0, Integer.class)).isEqualTo(1000);
		});
	}

	/** 角色成员候选实时取自目录，浏览不登记身份。 */
	@Test
	void browsesMemberDirectoryWithoutRegisteringAccounts() {
		withContext(context -> {
			context.getBean(IdentityInitializationService.class)
				.initializeIfEligible(new AuthenticatedIdentity(ISSUER, "admin", "ontoaxis"));
			login("admin");
			String base = "/api/system/identity-platform/member/";
			assertThat(http(context, base + "user/list", null, 200)).contains("selected", ISSUER);
			assertThat(http(context, base + "department/list", null, 200)).contains("dept-a");
			assertThat(http(context, base + "user/list?departmentId=dept-a", null, 200)).contains("dept-member");
			assertThat(context.getBean(DSLContext.class)
				.fetch("select subject from sys_identity where subject = ?", "selected")).isEmpty();
			login("unauthorized");
			http(context, base + "user/list", null, 403);
			http(context, base + "department/list", null, 403);
		});
	}

	/** 姓名缓存可关联和更新，同名不同主体仍隔离，缺失名称清空旧值且不丢成员。 */
	@Test
	void synchronizesDisplayNamesWithoutChangingRoleMembership() {
		withContext(context -> {
			var initializer = context.getBean(IdentityInitializationService.class);
			initializer.initializeIfEligible(new AuthenticatedIdentity(ISSUER, "admin", "ontoaxis"));
			login("admin");
			var directory = context.getBean(IdentityDirectoryService.class);
			var roles = context.getBean(RoleManagementService.class);
			var members = context.getBean(RoleMemberService.class);
			directory.syncVerifiedIdentity(new AuthenticatedIdentity(ISSUER, "member-a", "alice", "张三"));
			directory.syncVerifiedIdentity(new AuthenticatedIdentity(ISSUER, "member-b", "bob", "张三"));
			var database = context.getBean(DSLContext.class);
			assertThat(database.fetch("select subject from sys_identity where display_name = ?", "张三")).hasSize(2);
			this.scopeDirectory.displayName = "张三";
			var role = roles.createRole("name_test", "名称测试", true, BusinessWriteFixtures.metadata());
			members.assignRoleMembers(role.id(), ISSUER, List.of("member-a"), BusinessWriteFixtures.metadata());
			assertThat(members.findRoleMembers(role.id())).singleElement()
				.satisfies(member -> assertThat(member.displayName()).isEqualTo("张三"));
			directory.syncVerifiedIdentity(new AuthenticatedIdentity(ISSUER, "member-a", "alice-new", "李四"));
			this.scopeDirectory.available = false;
			assertThat(members.findRoleMembers(role.id())).singleElement().satisfies(member -> {
				assertThat(member.subject()).isEqualTo("member-a");
				assertThat(member.username()).isEqualTo("alice-new");
				assertThat(member.displayName()).isEqualTo("李四");
			});
			directory.syncVerifiedIdentity(new AuthenticatedIdentity(ISSUER, "member-a", "alice-new", ""));
			assertThat(members.findRoleMembers(role.id())).singleElement()
				.satisfies(member -> assertThat(member.displayName()).isEmpty());
			assertThatThrownBy(() -> directory
				.syncVerifiedIdentity(new AuthenticatedIdentity(ISSUER, "member-a", "alice", "长".repeat(256))))
				.isInstanceOf(io.ontoaxis.core.exception.BusinessException.class);
			directory.syncVerifiedIdentity(
					new AuthenticatedIdentity("https://untrusted.invalid", "member-a", "alice", "伪造姓名"));
			assertThat(members.findRoleMembers(role.id()).getFirst().displayName()).isEmpty();
		});
	}

	/** 验证范围配置的独立版本、目录核实、管理员保护及审计失败回滚。 */
	@Test
	void configuresDataScopesWithVersionAndAtomicAudit() {
		withContext(context -> {
			context.getBean(IdentityInitializationService.class)
				.initializeIfEligible(new AuthenticatedIdentity(ISSUER, "admin", "ontoaxis"));
			login("admin");
			var roles = context.getBean(RoleManagementService.class);
			var scopes = context.getBean(io.ontoaxis.basic.service.RoleDataScopeService.class);
			var permissions = context.getBean(RolePermissionService.class);
			var members = context.getBean(RoleMemberService.class);
			var database = context.getBean(DSLContext.class);
			var role = roles.createRole("scoped", "数据角色", true, BusinessWriteFixtures.metadata());
			assertThat(scopes.getRoleDataScope(role.id()).mode())
				.isEqualTo(io.ontoaxis.core.security.policy.DataScopeMode.SELF);
			assertThat(scopes.getRoleDataScope(role.id()).version()).isZero();
			assertThat(scopes.getRoleDataScope(role.id()).audit()).isNull();
			var saved = scopes.saveRoleDataScope(role.id(), io.ontoaxis.core.security.policy.DataScopeMode.CUSTOM,
					List.of("selected"), List.of("dept-b"), 0, BusinessWriteFixtures.metadata().actor().issuer(),
					BusinessWriteFixtures.metadata());
			assertThat(saved.version()).isEqualTo(1);
			assertThat(saved.users().getFirst().displayName()).isEqualTo("姓名-selected");
			assertThat(saved.audit().creatorId()).isEqualTo(BusinessWriteFixtures.metadata().actor().subject());
			assertThat(saved.audit().createTime()).isNotNull();
			assertThat(saved.audit().updateTime()).isNotNull();
			assertThat(scopes.getRoleDataScope(role.id()).audit()).isEqualTo(saved.audit());
			assertThat(database
				.fetchSingle("select creator_id, updater_id from sys_role_data_scope where role_id=?", role.id())
				.intoArray()).containsExactly(BusinessWriteFixtures.metadata().actor().subject(),
						BusinessWriteFixtures.metadata().actor().subject());
			assertThat(database.fetch("select creator_id from sys_role_data_scope_target where role_id=?", role.id())
				.getValues(0, String.class)).containsOnly(BusinessWriteFixtures.metadata().actor().subject());
			assertThat(scopes.getRoleDataScope(role.id()).userIds()).containsExactly("selected");
			this.scopeDirectory.renamed = true;
			var refreshed = scopes.getRoleDataScope(role.id());
			assertThat(refreshed.users().getFirst().displayName()).isEqualTo("新姓名-selected");
			assertThat(refreshed.departments().getFirst().name()).isEqualTo("新部门-dept-b");
			this.scopeDirectory.available = false;
			assertThat(scopes.getRoleDataScope(role.id()).departments().getFirst().name()).isEqualTo("部门-dept-b");
			this.scopeDirectory.available = true;
			this.scopeDirectory.renamed = false;
			this.scopeDirectory.missing = true;
			var missing = scopes.getRoleDataScope(role.id());
			assertThat(missing.userIds()).containsExactly("selected");
			assertThat(missing.users().getFirst().username()).isEmpty();
			assertThat(missing.users().getFirst().displayName()).isEqualTo("姓名-selected（已失效）");
			assertThat(missing.users().getFirst().enabled()).isFalse();
			assertThat(missing.departmentIds()).containsExactly("dept-b");
			assertThat(missing.departments().getFirst().path()).isEqualTo("/部门-dept-b（已失效）");
			this.scopeDirectory.missing = false;
			assertThatThrownBy(() -> scopes.saveRoleDataScope(role.id(),
					io.ontoaxis.core.security.policy.DataScopeMode.ALL, List.of(), List.of(), 0,
					BusinessWriteFixtures.metadata().actor().issuer(), BusinessWriteFixtures.metadata()))
				.isInstanceOfSatisfying(io.ontoaxis.core.exception.BusinessException.class,
						e -> assertThat(e.status()).isEqualTo(409));
			assertThatThrownBy(() -> scopes.saveRoleDataScope(role.id(),
					io.ontoaxis.core.security.policy.DataScopeMode.CUSTOM, List.of("disabled"), List.of(), 1,
					BusinessWriteFixtures.metadata().actor().issuer(), BusinessWriteFixtures.metadata()))
				.isInstanceOfSatisfying(io.ontoaxis.core.exception.BusinessException.class,
						e -> assertThat(e.status()).isEqualTo(400));
			assertThatThrownBy(() -> scopes.saveRoleDataScope(role.id(),
					io.ontoaxis.core.security.policy.DataScopeMode.CUSTOM, List.of(), List.of(), 1,
					BusinessWriteFixtures.metadata().actor().issuer(), BusinessWriteFixtures.metadata()))
				.isInstanceOf(io.ontoaxis.core.exception.BusinessException.class);
			assertThatThrownBy(() -> scopes.saveRoleDataScope(role.id(),
					io.ontoaxis.core.security.policy.DataScopeMode.SELF, List.of("selected"), List.of(), 1,
					BusinessWriteFixtures.metadata().actor().issuer(), BusinessWriteFixtures.metadata()))
				.isInstanceOf(io.ontoaxis.core.exception.BusinessException.class);
			scopes.saveRoleDataScope(role.id(), io.ontoaxis.core.security.policy.DataScopeMode.ALL, List.of(),
					List.of(), 1, BusinessWriteFixtures.metadata().actor().issuer(), BusinessWriteFixtures.metadata());
			database.execute(
					"alter table sys_change_audit_log add constraint reject_scope_update check (operation <> 'ROLE_DATA_SCOPE_UPDATED' or resource_version < 3)");
			scopes.saveRoleDataScope(role.id(), io.ontoaxis.core.security.policy.DataScopeMode.SELF, List.of(),
					List.of(), 2, BusinessWriteFixtures.metadata().actor().issuer(), BusinessWriteFixtures.metadata());
			var reloaded = scopes.getRoleDataScope(role.id());
			assertThat(reloaded.version()).isEqualTo(3);
			assertThat(reloaded.audit().createTime()).isEqualTo(saved.audit().createTime());
			assertThat(reloaded.audit().updaterId()).isEqualTo(BusinessWriteFixtures.metadata().actor().subject());
			assertThat(reloaded.audit().updateTime()).isAfterOrEqualTo(saved.audit().updateTime());
			assertThat(scopes.getRoleDataScope(role.id()).mode())
				.isEqualTo(io.ontoaxis.core.security.policy.DataScopeMode.SELF);
			assertThat(database
				.fetchOne("select count(*) from sys_change_audit_log where operation='ROLE_DATA_SCOPE_UPDATED'")
				.get(0, Integer.class)).isEqualTo(2);
			var adminScope = scopes.getRoleDataScope(roleId(context, "system_admin"));
			assertThat(adminScope.mode()).isEqualTo(io.ontoaxis.core.security.policy.DataScopeMode.ALL);
			assertThat(adminScope.editable()).isFalse();
			assertThatThrownBy(() -> scopes.saveRoleDataScope(adminScope.roleId(),
					io.ontoaxis.core.security.policy.DataScopeMode.SELF, List.of(), List.of(), 0,
					BusinessWriteFixtures.metadata().actor().issuer(), BusinessWriteFixtures.metadata()))
				.isInstanceOfSatisfying(io.ontoaxis.core.exception.BusinessException.class,
						e -> assertThat(e.status()).isEqualTo(403));
			var manager = roles.createRole("scope_manager", "受限管理者", true, BusinessWriteFixtures.metadata());
			context.getBean(PermissionCatalogService.class).synchronizeCapabilities();
			permissions.grantRolePermissions(manager.id(), List.of(RolePermissions.MANAGE_PERMISSION),
					BusinessWriteFixtures.metadata());
			context.getBean(IdentityDirectoryService.class)
				.syncVerifiedIdentity(new AuthenticatedIdentity(ISSUER, "manager", "manager"));
			members.assignRoleMembers(manager.id(), ISSUER, List.of("manager"), BusinessWriteFixtures.metadata());
			login("manager");
			assertThat(scopes.getRoleDataScope(role.id()).editable()).isFalse();
			http(context, "/api/system/role/" + role.id() + "/data-scope/save",
					"{\"mode\":\"ALL\",\"userIds\":[],\"departmentIds\":[],\"version\":2}", 403);
			SecurityContextHolder.clearContext();
			http(context, "/api/system/role/" + role.id() + "/data-scope", null, 401);
		});
	}

	/** 在真实PG中验证五种范围在分页、计数、更新及删除前生效，不跨角色串用全量范围。 */
	@Test
	void appliesDataScopesBeforePaginationAndWritesForTheSamePermission() {
		withContext(context -> {
			context.getBean(IdentityInitializationService.class)
				.initializeIfEligible(new AuthenticatedIdentity(ISSUER, "admin", "ontoaxis"));
			login("admin");
			context.getBean(PermissionCatalogService.class).synchronizeCapabilities();
			var roles = context.getBean(RoleManagementService.class);
			var permissions = context.getBean(RolePermissionService.class);
			var members = context.getBean(RoleMemberService.class);
			var scopes = context.getBean(io.ontoaxis.basic.service.RoleDataScopeService.class);
			var dataScopeService = context.getBean(io.ontoaxis.core.security.authorization.DataScopeService.class);
			var database = context.getBean(DSLContext.class);
			var role = roles.createRole("scope_reader", "读取数据", true, BusinessWriteFixtures.metadata());
			permissions.grantRolePermissions(role.id(), List.of("test:secret:manage"),
					BusinessWriteFixtures.metadata());
			var unrelated = roles.createRole("unrelated_all", "其它操作全部可见", true, BusinessWriteFixtures.metadata());
			permissions.grantRolePermissions(unrelated.id(), List.of(RolePermissions.MANAGE_PERMISSION),
					BusinessWriteFixtures.metadata());
			scopes.saveRoleDataScope(unrelated.id(), io.ontoaxis.core.security.policy.DataScopeMode.ALL, List.of(),
					List.of(), 0, BusinessWriteFixtures.metadata().actor().issuer(), BusinessWriteFixtures.metadata());
			context.getBean(IdentityDirectoryService.class)
				.syncVerifiedIdentity(new AuthenticatedIdentity(ISSUER, "member-a", "member-a"));
			members.assignRoleMembers(role.id(), ISSUER, List.of("member-a"), BusinessWriteFixtures.metadata());
			members.assignRoleMembers(unrelated.id(), ISSUER, List.of("member-a"), BusinessWriteFixtures.metadata());
			// 跨批次核对每个操作的角色集合，未授予的编码不能借用其他操作的范围。
			var repository = context.getBean(RoleDataScopeRepository.class);
			var identity = new AuthenticatedIdentity(ISSUER, "member-a", "member-a");
			var requested = new java.util.LinkedHashSet<String>();
			requested.add("test:secret:manage");
			for (int index = 0; index < 32; index++) {
				requested.add("test:missing:read" + index);
			}
			requested.add(RolePermissions.MANAGE_PERMISSION);
			var byPermission = repository.findEffectiveScopes(identity, Set.of(role.id(), unrelated.id()), requested);
			assertThat(byPermission.get("test:secret:manage")).extracting(scope -> scope.roleId())
				.containsExactly(role.id());
			assertThat(byPermission.get(RolePermissions.MANAGE_PERMISSION)).extracting(scope -> scope.roleId())
				.containsExactly(unrelated.id());
			assertThat(byPermission.get("test:missing:read31")).isEmpty();
			assertThat(repository.findEffectiveScopes(identity, Set.of(role.id(), unrelated.id()), Set.of())).isEmpty();
			database.execute("""
					create table public.test_scoped_resource(
					id varchar(10) primary key, creator_id varchar(50), label varchar(50))
					""");
			database.execute("""
					insert into public.test_scoped_resource(id,creator_id) values
					('1','member-a'),('2','colleague'),('3','child'),('4','other'),('5','selected'),
					('6','outside'),('7',null),('8',' '),('9','child-b')
					""");
			var table = org.jooq.impl.DSL.table(org.jooq.impl.DSL.name("public", "test_scoped_resource"));
			var id = org.jooq.impl.DSL.field(org.jooq.impl.DSL.name("id"), String.class);
			var issuer = org.jooq.impl.DSL.val(ISSUER);
			var creator = org.jooq.impl.DSL.field(org.jooq.impl.DSL.name("creator_id"), String.class);
			var modes = io.ontoaxis.core.security.policy.DataScopeMode.values();
			var expected = Map.of(io.ontoaxis.core.security.policy.DataScopeMode.SELF, List.of("1"),
					io.ontoaxis.core.security.policy.DataScopeMode.DEPARTMENT, List.of("1", "2"),
					io.ontoaxis.core.security.policy.DataScopeMode.DEPARTMENT_AND_DESCENDANTS, List.of("1", "2", "3"),
					io.ontoaxis.core.security.policy.DataScopeMode.CUSTOM, List.of("4", "5"),
					io.ontoaxis.core.security.policy.DataScopeMode.ALL, List.of("1", "2", "3", "4", "5", "6", "9"));
			long version = 0;
			for (var mode : modes) {
				login("admin");
				scopes.saveRoleDataScope(role.id(), mode,
						mode == io.ontoaxis.core.security.policy.DataScopeMode.CUSTOM ? List.of("selected") : List.of(),
						mode == io.ontoaxis.core.security.policy.DataScopeMode.CUSTOM ? List.of("dept-b") : List.of(),
						version++, BusinessWriteFixtures.metadata().actor().issuer(), BusinessWriteFixtures.metadata());
				login("member-a");
				var resolved = dataScopeService.getCurrentUserDataScope("test:secret:manage");
				assertThat(resolved.hasDataPermission("https://foreign.invalid", "member-a")).isFalse();
				assertThat(resolved.hasDataPermission(ISSUER, null)).isFalse();
				var condition = DataScopeConditionFactory.createDataScopeCondition(resolved, issuer, creator);
				assertThat(database.fetchCount(table, DataScopeConditionFactory.createDataScopeCondition(resolved,
						org.jooq.impl.DSL.val("https://foreign.invalid"), creator)))
					.isZero();
				assertThat(database.select(id).from(table).where(condition).orderBy(id).fetch(id))
					.isEqualTo(expected.get(mode));
				assertThat(database.fetchCount(table, condition)).isEqualTo(expected.get(mode).size());
				assertThat(database.select(id).from(table).where(condition).orderBy(id).limit(1).fetch(id)).hasSize(1);
				assertThat(database.update(table)
					.set(org.jooq.impl.DSL.field(org.jooq.impl.DSL.name("label"), String.class), "forbidden")
					.where(condition.and(id.eq("8")))
					.execute()).isZero();
				assertThat(database.deleteFrom(table).where(condition.and(id.eq("8"))).execute()).isZero();
			}
			login("admin");
			scopes.saveRoleDataScope(role.id(), io.ontoaxis.core.security.policy.DataScopeMode.DEPARTMENT, List.of(),
					List.of(), version, BusinessWriteFixtures.metadata().actor().issuer(),
					BusinessWriteFixtures.metadata());
			login("member-a");
			this.scopeDirectory.available = false;
			assertThatThrownBy(() -> dataScopeService.getCurrentUserDataScope("test:secret:manage"))
				.isInstanceOfSatisfying(io.ontoaxis.core.exception.BusinessException.class,
						e -> assertThat(e.status()).isEqualTo(503));
			this.scopeDirectory.available = true;
			login("admin");
			var current = roles.findRoles("scope_reader", 1, 20).items().getFirst();
			roles.updateRole(current.id(), current.name(), false, current.version(), BusinessWriteFixtures.metadata());
			login("member-a");
			assertThatThrownBy(() -> dataScopeService.getCurrentUserDataScope("test:secret:manage"))
				.isInstanceOfSatisfying(io.ontoaxis.core.exception.BusinessException.class,
						e -> assertThat(e.status()).isEqualTo(403));
		});
	}

	/**
	 * 使用普通创建人映射验证 JPA 条件，不改变系统配置资源自身的授权策略。
	 */
	@Test
	void filtersJpaCreatorWithoutDepartmentColumn() {
		withContext(context -> {
			var roles = context.getBean(RoleManagementService.class);
			var repository = context.getBean(RoleRepository.class);
			login("colleague");
			var first = roles.createRole("owned_first", "创建记录一", true, BusinessWriteFixtures.metadata());
			login("other");
			roles.createRole("owned_other", "其他记录", true, BusinessWriteFixtures.metadata());
			var scope = new UserDataScopeDTO(ISSUER, false, Set.of("colleague"));
			var page = repository.findAll(DataScopeSpecification.forCreator(scope, ISSUER),
					org.springframework.data.domain.PageRequest.of(0, 1));
			assertThat(page.getTotalElements()).isOne();
			assertThat(page.getContent().getFirst().getId()).isEqualTo(first.id());
			assertThat(repository.count(DataScopeSpecification.forCreator(scope, "foreign"))).isZero();
			assertThat(repository
				.count(DataScopeSpecification.forCreator(new UserDataScopeDTO(ISSUER, false, Set.of()), ISSUER)))
				.isZero();
		});
	}

	/**
	 * 同一请求复用当前操作和相同部门，下一次请求重新读取调动后的成员。
	 */
	@Test
	void scopesAuditListsByActorAndRefreshesMembershipOnNextRequest() {
		withContext(context -> {
			String roleId = prepareOwnedResourceFixture(context);
			var permissions = context.getBean(RolePermissionService.class);
			permissions.grantRolePermissions(roleId,
					List.of("system:operation-log:read", "system:login-log:read", "system:security-log:read"),
					BusinessWriteFixtures.metadata());
			var scopes = context.getBean(io.ontoaxis.basic.service.RoleDataScopeService.class);
			scopes.saveRoleDataScope(roleId, DataScopeMode.DEPARTMENT, List.of(), List.of(), 0, ISSUER,
					BusinessWriteFixtures.metadata());
			for (String subject : List.of("limited", "colleague", "child", "outside")) {
				var actor = new AuthenticatedIdentity(ISSUER, subject, subject);
				context.publishEvent(new io.ontoaxis.core.dto.ChangeAuditLogDTO("MENU", UUID.randomUUID().toString(),
						"CREATE", actor, "范围测试", null, Map.of("name", "scope-" + subject), null, null));
				context.publishEvent(new io.ontoaxis.core.dto.ChangeAuditLogDTO("SESSION", "keycloak", "LOGIN_SUCCESS",
						actor, "登录成功", null, null, null, null));
			}
			io.ontoaxis.core.audit.SessionAudit.LOGIN_FAILURE.publish(context, null);
			login("limited");
			var dataScopes = context.getBean(io.ontoaxis.core.security.authorization.DataScopeService.class);
			var request = new ServletRequestAttributes(new MockHttpServletRequest());
			RequestContextHolder.setRequestAttributes(request);
			try {
				var operation = dataScopes.getCurrentUserDataScope("system:operation-log:read");
				assertThat(operation.userIds()).contains("colleague").doesNotContain("child");
				assertThat(dataScopes.getCurrentUserDataScope("system:operation-log:read")).isSameAs(operation);
				assertThat(dataScopes.getCurrentUserDataScope("system:login-log:read").userIds()).contains("colleague");
				assertThat(this.scopeDirectory.memberReads).isOne();
				login("admin");
				assertThat(dataScopes.getCurrentUserDataScope("system:operation-log:read").all()).isTrue();
			}
			finally {
				request.requestCompleted();
				RequestContextHolder.resetRequestAttributes();
			}
			login("limited");
			String base = "/api/system/audit/";
			String path = base + "operation/list?q=scope-&pageSize=1";
			assertThat(http(context, path, null, 200)).contains("\"total\":2").doesNotContain("scope-outside");
			assertThat(http(context, base + "operation/list?q=outside", null, 200)).contains("\"total\":0");
			assertThat(http(context, base + "login/list", null, 200)).contains("\"total\":2", "colleague")
				.doesNotContain("LOGIN_FAILURE", "child");
			assertThat(http(context, base + "security/list?q=login_failure", null, 200)).contains("\"total\":0");
			this.scopeDirectory.transferred = true;
			assertThat(http(context, path + "&userIds=colleague&all=true", null, 200))
				.contains("\"total\":1", "scope-limited")
				.doesNotContain("scope-colleague");
			this.scopeDirectory.available = false;
			http(context, path, null, 503);
			login("admin");
			assertThat(http(context, path, null, 200)).contains("\"total\":4");
			assertThat(http(context, base + "security/list?q=login_failure", null, 200)).contains("\"total\":1",
					"LOGIN_FAILURE");
		});
	}

	/** 隔离身份平台读取，不在数据库回归中使用真实管理员凭据。 */
	private final ScopeDirectory scopeDirectory = new ScopeDirectory();

	/**
	 * 数据范围测试目录，仅提供固定且有界的用户与部门。
	 *
	 * @author 乌草坡
	 * @since 0.1.0
	 */
	static class ScopeDirectory implements io.ontoaxis.core.security.identity.IdentityPlatformDirectory {

		boolean available = true;

		boolean transferred;

		int memberReads;

		boolean renamed;

		boolean missing;

		String displayName;

		@Override
		public org.springframework.data.domain.Slice<String> findMachineClients(String query, int page, int pageSize) {
			check();
			return new org.springframework.data.domain.SliceImpl<>(List.of("sync", "other"));
		}

		@Override
		public String getServiceAccountSubject(String clientId) {
			check();
			return "service-" + clientId;
		}

		@Override
		public String issuer() {
			return ISSUER;
		}

		@Override
		public io.ontoaxis.core.pagination.AccessPage<io.ontoaxis.core.security.identity.DirectoryUser> findUsers(
				String q, int page, int pageSize) {
			return new io.ontoaxis.core.pagination.AccessPage<>(List.of(getUser("selected")), 1);
		}

		@Override
		public org.springframework.data.domain.Slice<io.ontoaxis.core.security.identity.DirectoryUser> findMemberCandidates(
				String q, String departmentId, int page, int pageSize) {
			return new org.springframework.data.domain.SliceImpl<>(
					List.of(getUser(departmentId == null ? "selected" : "dept-member")));
		}

		@Override
		public List<io.ontoaxis.core.security.identity.DirectoryDepartment> findDepartments(String parentId) {
			return List.of(getDepartment("dept-a"));
		}

		@Override
		public io.ontoaxis.core.security.identity.DirectoryUser getUser(String id) {
			check();
			String name = this.displayName != null ? this.displayName : (this.renamed ? "新姓名-" : "姓名-") + id;
			return new io.ontoaxis.core.security.identity.DirectoryUser(id, id, name, !"disabled".equals(id));
		}

		@Override
		public io.ontoaxis.core.security.identity.DirectoryDepartment getDepartment(String id) {
			check();
			String name = (this.renamed ? "新部门-" : "部门-") + id;
			return new io.ontoaxis.core.security.identity.DirectoryDepartment(id, null, name, "/" + name, false);
		}

		@Override
		public java.util.Set<String> findUserDepartmentIds(String id) {
			check();
			return java.util.Set.of("dept-a");
		}

		@Override
		public Set<String> findDepartmentMemberIds(String departmentId) {
			check();
			this.memberReads++;
			return switch (departmentId) {
				case "dept-a" ->
					this.transferred ? Set.of("member-a", "limited") : Set.of("member-a", "limited", "colleague");
				case "dept-a-child" -> Set.of("child", "member-a");
				case "dept-b" -> this.transferred ? Set.of("other", "colleague") : Set.of("other");
				case "dept-b-child" -> Set.of("child-b");
				default -> Set.of();
			};
		}

		@Override
		public java.util.Set<String> findDepartmentAndDescendantIds(java.util.Set<String> ids) {
			check();
			var result = new java.util.HashSet<>(ids);
			for (String id : ids)
				result.add(id + "-child");
			return java.util.Set.copyOf(result);
		}

		/** 模拟上游不可用或引用已失效。 */
		private void check() {
			if (!available)
				throw new io.ontoaxis.core.exception.BusinessException(503, "DIRECTORY_UNAVAILABLE", "目录不可用");
			if (missing)
				throw new io.ontoaxis.core.exception.BusinessException(404, "DIRECTORY_NOT_FOUND", "用户或部门不存在");
		}

	}

	/**
	 * 建立仅测试使用的已验证 OIDC 上下文。
	 * @param subject 稳定主体
	 */
	private void login(String subject) {
		var token = new OidcIdToken("test", Instant.now(), Instant.now().plusSeconds(300),
				Map.of("iss", ISSUER, "sub", subject));
		var user = new DefaultOidcUser(List.of(new SimpleGrantedAuthority("OIDC_USER")), token);
		SecurityContextHolder.getContext()
			.setAuthentication(new UsernamePasswordAuthenticationToken(user, "", user.getAuthorities()));
	}

	/**
	 * 为通用数据权限测试准备真实角色关联与临时资源表。
	 * @param context 实际模块装配
	 * @return 受限角色ID
	 */
	private String prepareOwnedResourceFixture(AssertableApplicationContext context) {
		context.getBean(IdentityInitializationService.class)
			.initializeIfEligible(new AuthenticatedIdentity(ISSUER, "admin", "ontoaxis"));
		login("admin");
		var role = context.getBean(RoleManagementService.class)
			.createRole("owned_reader", "数据范围测试", true, BusinessWriteFixtures.metadata());
		context.getBean(RolePermissionService.class)
			.grantRolePermissions(role.id(), List.of("test:secret:manage"), BusinessWriteFixtures.metadata());
		context.getBean(IdentityDirectoryService.class)
			.syncVerifiedIdentity(new AuthenticatedIdentity(ISSUER, "limited", "limited"));
		context.getBean(RoleMemberService.class)
			.assignRoleMembers(role.id(), ISSUER, List.of("limited"), BusinessWriteFixtures.metadata());
		context.getBean(DSLContext.class)
			.execute(
					"create table public.test_owned_resource (id text primary key, owner_issuer text, creator_id text, version bigint not null default 0)");
		return role.id();
	}

	/** 功能允许后仍按数据库真实归属拒绝越权，客户端伪造的归属无效。 */
	@Test
	void enforcesDataPermissionAtHttpEntryAndIgnoresForgedOwnership() {
		withContext(context -> {
			String roleId = prepareOwnedResourceFixture(context);
			DSLContext database = context.getBean(DSLContext.class);
			database.execute(
					"insert into public.test_owned_resource(id,owner_issuer,creator_id) values ('own',?,'limited'), ('other',?,'other'), ('cross',?,'limited')",
					ISSUER, ISSUER, "https://other.invalid");
			login("limited");
			http(context, "/api/test-owned/own/delete", "{}", 200);
			http(context, "/api/test-owned/other/delete", "{}", 403);
			http(context, "/api/test-owned/cross/delete", "{}", 403);
			http(context, "/api/test-owned/delete",
					"{\"id\":\"other\",\"ownerSubject\":\"limited\",\"departmentId\":\"dept-a\"}", 403);
			http(context, "/api/test-owned/missing/delete", "{}", 404);
			assertThat(database.fetchCount(org.jooq.impl.DSL.table("public.test_owned_resource"))).isEqualTo(2);
			int reads = context.getBean(OwnedResourceDataProvider.class).reads.get();
			login("admin");
			context.getBean(RolePermissionService.class)
				.revokeRolePermissions(roleId, List.of("test:secret:manage"), BusinessWriteFixtures.metadata());
			login("limited");
			http(context, "/api/test-owned/other/delete", "{}", 403);
			assertThat(context.getBean(OwnedResourceDataProvider.class).reads.get()).isEqualTo(reads);
			SecurityContextHolder.clearContext();
		});
	}

	/** 五种角色范围通过同一注解生效，全量范围也不绕过来源及归属完整性。 */
	@Test
	void appliesAllFiveConfiguredScopesThroughTheUnifiedAnnotation() {
		withContext(context -> {
			String roleId = prepareOwnedResourceFixture(context);
			var scopeService = context.getBean(io.ontoaxis.basic.service.RoleDataScopeService.class);
			DSLContext database = context.getBean(DSLContext.class);
			var modes = io.ontoaxis.core.security.policy.DataScopeMode.values();
			long version = 0;
			for (var mode : modes) {
				login("admin");
				scopeService.saveRoleDataScope(roleId, mode,
						mode == io.ontoaxis.core.security.policy.DataScopeMode.CUSTOM ? List.of("selected") : List.of(),
						mode == io.ontoaxis.core.security.policy.DataScopeMode.CUSTOM ? List.of("dept-b") : List.of(),
						version++, ISSUER, BusinessWriteFixtures.metadata());
				database.execute("delete from public.test_owned_resource");
				database.execute("""
						insert into public.test_owned_resource(id,owner_issuer,creator_id) values
						('own',?,'limited'),('dept',?,'colleague'),('child',?,'child'),('selected',?,'selected'),
						('custom-dept',?,'other'),('outside',?,'outside'),('cross',?,'limited'),('missing',?,null)
						""", ISSUER, ISSUER, ISSUER, ISSUER, ISSUER, ISSUER, "https://other.invalid", ISSUER);
				java.util.Set<String> allowed = switch (mode) {
					case SELF -> java.util.Set.of("own");
					case DEPARTMENT -> java.util.Set.of("own", "dept");
					case DEPARTMENT_AND_DESCENDANTS -> java.util.Set.of("own", "dept", "child");
					case CUSTOM -> java.util.Set.of("selected", "custom-dept");
					case ALL -> java.util.Set.of("own", "dept", "child", "selected", "custom-dept", "outside");
				};
				login("limited");
				for (String id : List.of("own", "dept", "child", "selected", "custom-dept", "outside", "cross",
						"missing")) {
					http(context, "/api/test-owned/" + id + "/delete", "{}", allowed.contains(id) ? 200 : 403);
				}
			}
			SecurityContextHolder.clearContext();
		});
	}

	/** 检查后资源转移并推进版本时，纯业务 CAS 拒绝陈旧删除。 */
	@Test
	void rejectsOwnershipChangeBetweenAuthorizationAndBusinessWrite() {
		withContext(context -> {
			prepareOwnedResourceFixture(context);
			DSLContext database = context.getBean(DSLContext.class);
			database.execute(
					"insert into public.test_owned_resource(id,owner_issuer,creator_id) values ('moving',?,'limited')",
					ISSUER);
			context.getBean(OwnedResourceDataProvider.class).afterRead.set(() -> database.execute(
					"update public.test_owned_resource set creator_id='other',version=version+1 where id='moving'"));
			login("limited");
			http(context, "/api/test-owned/moving/delete", "{}", 409);
			assertThat(database.fetchOne("select creator_id from public.test_owned_resource where id='moving'")
				.get(0, String.class)).isEqualTo("other");
			assertThatThrownBy(
					() -> context.getBean(io.ontoaxis.core.security.context.AuthorizationMetadataContext.class)
						.requireCurrent())
				.hasMessageContaining("缺少入口");
			SecurityContextHolder.clearContext();
		});
	}

	/**
	 * 装配真实数据源及业务配置。
	 * @param assertions 用例断言
	 */
	private void withContext(Consumer<AssertableApplicationContext> assertions) {
		withContext(false, assertions);
	}

	private void withContext(boolean scheduling, Consumer<AssertableApplicationContext> assertions) {
		withContext(scheduling, null, assertions);
	}

	private void withContext(boolean scheduling, java.nio.file.Path volume,
			Consumer<AssertableApplicationContext> assertions) {
		withContext(scheduling, volume, null, assertions);
	}

	private void withContext(boolean scheduling, java.nio.file.Path volume,
			io.ontoaxis.dataconnection.integration.RemoteSourceClient remote,
			Consumer<AssertableApplicationContext> assertions, String... properties) {
		var runner = new ApplicationContextRunner().withPropertyValues(properties);
		if (remote != null)
			runner = runner.withBean("remoteFixture", io.ontoaxis.dataconnection.integration.RemoteSourceClient.class,
					() -> remote, definition -> definition.setPrimary(true));
		runner
			.withConfiguration(AutoConfigurations.of(DataSourceAutoConfiguration.class,
					HibernateJpaAutoConfiguration.class, PersistenceExceptionTranslationAutoConfiguration.class,
					DataSourceTransactionManagerAutoConfiguration.class, TransactionAutoConfiguration.class,
					JooqAutoConfiguration.class, FlywayAutoConfiguration.class))
			.withBean(io.ontoaxis.core.security.identity.IdentityPlatformDirectory.class, () -> this.scopeDirectory)
			.withUserConfiguration(TestConfiguration.class, io.ontoaxis.basic.config.BasicConfiguration.class)
			.withPropertyValues("ontoaxis.wiki.retrieval.dimensions=3",
					"ontoaxis.trino.coordinator=http://127.0.0.1:18081",
					"ontoaxis.trino.credential-key=" + java.util.Base64.getEncoder().encodeToString(new byte[32]),
					"ontoaxis.sources.feishu.app-id=test-app", "ontoaxis.sources.feishu.app-secret=demo-secret",
					"ontoaxis.sources.feishu.redirect-uri=https://test.example/api/dataconnection/data-source/feishu/callback",
					"ontoaxis.trino.catalogs.erp.connector=postgresql",
					"ontoaxis.trino.catalogs.erp.address=pg:5432/erp",
					"ontoaxis.trino.catalogs.erp.credential-ref=catalog:erp",
					"ontoaxis.trino.catalogs.ontoaxis.connector=postgresql",
					"ontoaxis.trino.catalogs.ontoaxis.address=pg:5432/ontoaxis",
					"ontoaxis.trino.catalogs.ontoaxis.credential-ref=catalog:ontoaxis",
					"ontoaxis.files.root=" + (volume == null ? "" : volume.toString()), "ontoaxis.files.max-bytes=32",
					"ontoaxis.files.quota-bytes=40", "ontoaxis.tasks.enabled=" + scheduling,
					"spring.datasource.url=" + postgres.getJdbcUrl(),
					"spring.datasource.username=" + postgres.getUsername(),
					"spring.datasource.password=" + postgres.getPassword(),
					"ontoaxis.system.initialization.enabled=true",
					"ontoaxis.system.initialization.admin-username=ontoaxis")
			.run(context -> {
				assertThat(context).hasNotFailed();
				context.getBean(ApplicationRunner.class).run(new DefaultApplicationArguments());
				assertions.accept(context);
			});
	}

	/** 验证普通列表和分页列表在序列化后仍包含可解析的变更时间。 */
	private void assertListTime(String response) {
		var data = new tools.jackson.databind.json.JsonMapper().readTree(response).get("data");
		var items = data.isArray() ? data : data.get("items");
		assertThat(items.size()).isPositive();
		for (var item : items) {
			String time = item.at("/audit/createTime").asString();
			assertThat(java.time.OffsetDateTime.parse(time)).isNotNull();
		}
	}

	/** 通过真实代理控制器发送HTTP请求并验证状态。 */
	static String http(AssertableApplicationContext context, String path, String json, int status) {
		return http(context, path, json, status, null);
	}

	/**
	 * 仅授权登录测试跨请求复用同一浏览器会话。
	 * @param context 测试上下文
	 * @param path 控制器相对路径
	 * @param json 请求正文，空值使用 GET
	 * @param status 预期状态
	 * @param session 模拟会话，可空
	 * @return 响应正文
	 */
	private static String http(AssertableApplicationContext context, String path, String json, int status,
			org.springframework.mock.web.MockHttpSession session) {
		try {
			Object[] controllers = { context.getBean(OwnedResourceController.class),
					context.getBean(io.ontoaxis.dataconnection.controller.SourceFileController.class),
					context.getBean(io.ontoaxis.dataconnection.controller.SourceFolderController.class),
					context.getBean(io.ontoaxis.dataconnection.controller.DataSourceController.class),
					context.getBean(io.ontoaxis.dataconnection.controller.RawTableController.class),
					context.getBean(io.ontoaxis.dataconnection.controller.RawTableManagementController.class),
					context.getBean(io.ontoaxis.pipeline.controller.FlowController.class),
					context.getBean(io.ontoaxis.dataset.controller.DatasetController.class),
					context.getBean(io.ontoaxis.dataset.controller.DatasetQualityController.class),
					context.getBean(io.ontoaxis.dataset.controller.DatasetFieldLineageController.class),
					context.getBean(io.ontoaxis.object.controller.ObjectFieldImpactController.class),
					context.getBean(io.ontoaxis.object.controller.ObjectTypeController.class),
					context.getBean(io.ontoaxis.object.controller.LinkTypeController.class),
					context.getBean(io.ontoaxis.object.controller.LinkSyncController.class),
					context.getBean(io.ontoaxis.object.controller.ObjectGraphController.class),
					context.getBean(io.ontoaxis.object.controller.GraphViewController.class),
					context.getBean(io.ontoaxis.object.controller.SavedObjectSetController.class),
					context.getBean(io.ontoaxis.object.controller.ActionTypeController.class),
					context.getBean(io.ontoaxis.object.controller.ActionExecutionController.class),
					context.getBean(io.ontoaxis.automation.controller.ActionReviewController.class),
					context.getBean(io.ontoaxis.automation.controller.AutomationRuleController.class),
					context.getBean(io.ontoaxis.automation.controller.AutomationApprovalController.class),
					context.getBean(io.ontoaxis.automation.controller.AutomationRunController.class),
					context.getBean(io.ontoaxis.app.controller.LineageController.class),
					context.getBean(io.ontoaxis.workshop.controller.LineageViewController.class),
					context.getBean(io.ontoaxis.workshop.controller.LineageBranchController.class),
					context.getBean(io.ontoaxis.app.controller.LineagePermissionController.class),
					context.getBean(io.ontoaxis.aip.controller.AgentEvalController.class),
					context.getBean(io.ontoaxis.aip.controller.EvalSourceController.class),
					context.getBean(io.ontoaxis.aip.controller.EvalSuiteController.class),
					context.getBean(io.ontoaxis.aip.controller.AiLogicEvalController.class),
					context.getBean(io.ontoaxis.aip.controller.AgentFunctionController.class),
					context.getBean(io.ontoaxis.aip.controller.AiLogicController.class),
					context.getBean(io.ontoaxis.aip.controller.AiLogicRunController.class),
					context.getBean(io.ontoaxis.aip.controller.AgentController.class),
					context.getBean(io.ontoaxis.aip.controller.AgentRunController.class),
					context.getBean(io.ontoaxis.aip.controller.AgentMetricsController.class),
					context.getBean(io.ontoaxis.aip.controller.ObservabilityController.class),
					context.getBean(io.ontoaxis.aip.controller.ExecutionHistoryController.class),
					context.getBean(io.ontoaxis.aip.controller.ChatController.class),
					context.getBean(io.ontoaxis.aip.controller.ChatToolController.class),
					context.getBean(io.ontoaxis.aip.controller.ChatActionController.class),
					context.getBean(io.ontoaxis.wiki.controller.WikiArticleController.class),
					context.getBean(io.ontoaxis.wiki.controller.WikiCandidateController.class),
					context.getBean(io.ontoaxis.wiki.controller.WikiRetrievalController.class),
					context.getBean(io.ontoaxis.workshop.controller.WorkshopAppController.class),
					context.getBean(io.ontoaxis.workshop.controller.WorkshopFunctionController.class),
					context.getBean(io.ontoaxis.logic.controller.LogicFunctionController.class),
					context.getBean(io.ontoaxis.logic.controller.LogicExecutionController.class),
					context.getBean(io.ontoaxis.object.controller.ObjectSyncController.class),
					context.getBean(io.ontoaxis.object.controller.ObjectSecurityController.class),
					context.getBean(io.ontoaxis.object.controller.ObjectInstanceController.class),
					context.getBean(io.ontoaxis.object.controller.ObjectScheduleController.class),
					context.getBean(io.ontoaxis.object.controller.StandaloneObjectTypeController.class),
					context.getBean(io.ontoaxis.dataconnection.controller.ApiEndpointController.class),
					context.getBean(io.ontoaxis.dataconnection.controller.OnlineDocumentController.class),
					context.getBean(io.ontoaxis.dataconnection.controller.SourceSyncPlanController.class),
					context.getBean(io.ontoaxis.dataconnection.controller.SourceVersionController.class),
					context.getBean(io.ontoaxis.dataconnection.controller.FeishuLoginController.class),
					context.getBean(io.ontoaxis.basic.controller.TaskController.class),
					context.getBean(io.ontoaxis.basic.controller.IdentityPlatformController.class),
					context.getBean(io.ontoaxis.basic.controller.DirectoryController.class),
					context.getBean(io.ontoaxis.basic.controller.RoleGroupController.class),
					context.getBean(io.ontoaxis.basic.controller.ProfileController.class),
					context.getBean(io.ontoaxis.basic.controller.RoleController.class),
					context.getBean(io.ontoaxis.basic.controller.RolePermissionController.class),
					context.getBean(io.ontoaxis.basic.controller.RoleMemberController.class),
					context.getBean(io.ontoaxis.basic.controller.RoleDataScopeController.class),
					context.getBean(io.ontoaxis.basic.controller.PermissionController.class),
					context.getBean(io.ontoaxis.basic.controller.MenuController.class),
					context.getBean(io.ontoaxis.access.controller.PersonalTokenController.class),
					context.getBean(io.ontoaxis.access.controller.MachineApplicationController.class),
					context.getBean(io.ontoaxis.aip.controller.McpConfirmationController.class),
					context.getBean(io.ontoaxis.basic.controller.AuditLogController.class),
					context.getBean(io.ontoaxis.basic.controller.NotificationController.class),
					context.getBean(io.ontoaxis.basic.controller.IntegrationOptionController.class),
					context.getBean(io.ontoaxis.basic.controller.OperationTypeController.class) };
			var mvc = org.springframework.test.web.servlet.setup.MockMvcBuilders.standaloneSetup(controllers)
				.setControllerAdvice(new io.ontoaxis.web.controller.ApiExceptionHandler())
				.build();
			var request = json == null ? org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get(path)
					: org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post(path)
						.contentType(org.springframework.http.MediaType.APPLICATION_JSON)
						.content(json);
			if (session != null)
				request.session(session);
			var result = mvc.perform(request).andReturn();
			assertThat(result.getResponse().getStatus()).as(path + " " + result.getResponse().getContentAsString())
				.isEqualTo(status);
			return result.getResponse().getContentAsString();
		}
		catch (Exception exception) {
			throw new AssertionError(exception);
		}
	}

	/**
	 * 仅测试使用的嵌套删除请求，伪造归属字段不参与鉴权。
	 *
	 * @param id 目标记录
	 * @param ownerSubject 不可信客户端归属
	 * @param departmentId 不可信客户端部门
	 * @author 乌草坡
	 * @since 0.1.0
	 */
	public record OwnedDeleteVO(String id, String ownerSubject, String departmentId) {
	}

	/**
	 * 临时 PG 资源事实来源，使用真实数据库值并提供版本竞争故障注入点。
	 *
	 * @author 乌草坡
	 * @since 0.1.0
	 */
	public static class OwnedResourceDataProvider
			implements io.ontoaxis.core.security.authorization.PermissionResourceDataProvider {

		private final DSLContext dslContext;

		final java.util.concurrent.atomic.AtomicReference<Runnable> afterRead = new java.util.concurrent.atomic.AtomicReference<>();

		final java.util.concurrent.atomic.AtomicInteger reads = new java.util.concurrent.atomic.AtomicInteger();

		/**
		 * @param dslContext 临时测试数据库
		 */
		public OwnedResourceDataProvider(DSLContext dslContext) {
			this.dslContext = dslContext;
		}

		@Override
		public io.ontoaxis.core.dto.PermissionResourceDTO getResource(String id) {
			this.reads.incrementAndGet();
			var row = this.dslContext.fetchOne(
					"select id, owner_issuer, creator_id, version from public.test_owned_resource where id = ?", id);
			if (row == null)
				throw new io.ontoaxis.core.exception.BusinessException(404, "RESOURCE_NOT_FOUND", "记录不存在");
			var resource = new io.ontoaxis.core.dto.PermissionResourceDTO(row.get("id", String.class),
					row.get("version", Long.class), row.get("owner_issuer", String.class),
					row.get("creator_id", String.class), false, java.util.Set.of());
			Runnable action = this.afterRead.getAndSet(null);
			if (action != null)
				action.run();
			return resource;
		}

	}

	/**
	 * 纯业务版本写入示例，不读取身份、权限或数据范围。
	 *
	 * @author 乌草坡
	 * @since 0.1.0
	 */
	public static class OwnedResourceWriter {

		private final DSLContext dslContext;

		/**
		 * @param dslContext 临时测试数据库
		 */
		public OwnedResourceWriter(DSLContext dslContext) {
			this.dslContext = dslContext;
		}

		/**
		 * @param id 记录
		 * @param version 业务版本前置条件
		 */
		public void delete(String id, long version) {
			if (this.dslContext.execute("delete from public.test_owned_resource where id = ? and version = ?", id,
					version) != 1) {
				throw new io.ontoaxis.core.exception.BusinessException(409, "TARGET_VERSION_CONFLICT", "记录已变更");
			}
		}

	}

	/**
	 * 使用生产权限拦截器的 HTTP 数据范围测试入口。
	 *
	 * @author 乌草坡
	 * @since 0.1.0
	 */
	@org.springframework.web.bind.annotation.RestController
	@org.springframework.web.bind.annotation.RequestMapping("/api/test-owned")
	public static class OwnedResourceController {

		private final io.ontoaxis.core.security.context.AuthorizationMetadataContext authorizationContext;

		private final OwnedResourceWriter ownedResourceWriter;

		/**
		 * @param authorizationContext 入口元数据
		 * @param ownedResourceWriter 纯业务写入
		 */
		public OwnedResourceController(
				io.ontoaxis.core.security.context.AuthorizationMetadataContext authorizationContext,
				OwnedResourceWriter ownedResourceWriter) {
			this.authorizationContext = authorizationContext;
			this.ownedResourceWriter = ownedResourceWriter;
		}

		/**
		 * @param id 目标
		 * @return 成功状态
		 */
		@org.springframework.web.bind.annotation.PostMapping("/{id}/delete")
		@io.ontoaxis.core.security.permission.RequiresPermission(value = "test:secret:manage", label = "受限测试权限",
				dataProvider = "ownedResourceDataProvider", resourceId = "#id")
		public io.ontoaxis.web.web.BaseResponse delete(
				@org.springframework.web.bind.annotation.PathVariable("id") String id) {
			this.ownedResourceWriter.delete(id, this.authorizationContext.requireMatchingTarget(id).targetVersion());
			return io.ontoaxis.web.web.BaseResponse.success();
		}

		/**
		 * @param request 客户端请求
		 * @return 成功状态
		 */
		@org.springframework.web.bind.annotation.PostMapping("/delete")
		@io.ontoaxis.core.security.permission.RequiresPermission(value = "test:secret:manage", label = "受限测试权限",
				dataProvider = "ownedResourceDataProvider", resourceId = "#request.id")
		public io.ontoaxis.web.web.BaseResponse deleteRequest(
				@org.springframework.web.bind.annotation.RequestBody OwnedDeleteVO request) {
			this.ownedResourceWriter.delete(request.id(),
					this.authorizationContext.requireMatchingTarget(request.id()).targetVersion());
			return io.ontoaxis.web.web.BaseResponse.success();
		}

	}

	/**
	 * 提供测试能力目录和可信身份源。
	 *
	 * @author 乌草坡
	 * @since 0.1.0
	 */
	@Configuration(proxyBeanMethods = false)
	@ComponentScan({ "io.ontoaxis.access.service.impl", "io.ontoaxis.pipeline", "io.ontoaxis.dataset",
			"io.ontoaxis.object", "io.ontoaxis.automation", "io.ontoaxis.logic", "io.ontoaxis.workshop",
			"io.ontoaxis.wiki", "io.ontoaxis.aip.integration.mcp" })
	@Import({ io.ontoaxis.mcp.McpToolCatalog.class, io.ontoaxis.mcp.integration.McpPersonalAccessAdapter.class,
			io.ontoaxis.core.audit.ResourceAuditService.class, io.ontoaxis.app.integration.CurrentWikiReferences.class,
			io.ontoaxis.app.integration.CurrentWikiSources.class, io.ontoaxis.app.integration.WorkflowLineage.class,
			io.ontoaxis.app.controller.LineageController.class,
			io.ontoaxis.app.controller.LineagePermissionController.class,
			io.ontoaxis.app.integration.LineagePermissionAnalysis.class,
			io.ontoaxis.dataconnection.service.impl.SourceLineageProvider.class,
			io.ontoaxis.aip.controller.ObservabilityController.class,
			io.ontoaxis.aip.service.impl.ObservabilityService.class, io.ontoaxis.core.trace.ExecutionTracer.class,
			io.ontoaxis.aip.service.impl.ExecutionHistoryService.class,
			io.ontoaxis.aip.service.impl.ExecutionRecordService.class,
			io.ontoaxis.aip.controller.ExecutionHistoryController.class,
			io.ontoaxis.aip.repository.impl.JooqExecutionRepository.class,
			io.ontoaxis.aip.repository.impl.JooqExecutionScopeRepository.class,
			io.ontoaxis.aip.repository.impl.JooqObservabilityRepository.class,
			io.ontoaxis.aip.service.impl.AipLineageProvider.class,
			io.ontoaxis.aip.repository.impl.JooqAipLineageRepository.class,
			io.ontoaxis.dataconnection.repository.impl.JooqSourceLineageRepository.class,
			io.ontoaxis.aip.controller.AgentFunctionController.class,
			io.ontoaxis.aip.service.impl.AgentFunctionService.class,
			io.ontoaxis.aip.controller.AgentEvalController.class, io.ontoaxis.aip.service.impl.AgentEvalService.class,
			io.ontoaxis.aip.service.impl.AgentEvalStorageService.class,
			io.ontoaxis.aip.service.impl.EvalGraderService.class, io.ontoaxis.aip.service.impl.EvalHistoryService.class,
			io.ontoaxis.aip.service.impl.EvalAnalysisService.class,
			io.ontoaxis.aip.repository.impl.JooqEvalHistoryRepository.class,
			io.ontoaxis.aip.service.impl.EvalSourceService.class, io.ontoaxis.aip.controller.EvalSourceController.class,
			io.ontoaxis.aip.repository.impl.JooqAgentEvalRepository.class,
			io.ontoaxis.aip.controller.AiLogicEvalController.class,
			io.ontoaxis.aip.service.impl.AiLogicEvalService.class,
			io.ontoaxis.aip.service.impl.AiLogicEvalStorageService.class,
			io.ontoaxis.aip.repository.impl.JooqAiLogicEvalRepository.class,
			io.ontoaxis.aip.controller.EvalSuiteController.class,
			io.ontoaxis.aip.repository.impl.JooqEvalSuiteRepository.class,
			io.ontoaxis.aip.service.impl.EvalSuiteEvaluator.class, io.ontoaxis.aip.service.impl.EvalSuiteService.class,
			io.ontoaxis.aip.service.impl.EvalSuiteStorageService.class,
			io.ontoaxis.aip.controller.AiLogicController.class, io.ontoaxis.aip.controller.AiLogicRunController.class,
			io.ontoaxis.aip.service.impl.AiLogicService.class, io.ontoaxis.aip.service.impl.AiLogicRunService.class,
			io.ontoaxis.aip.controller.McpConfirmationController.class,
			io.ontoaxis.aip.service.impl.McpConfirmationService.class,

			io.ontoaxis.aip.repository.impl.JooqMcpConfirmationRepository.class,
			io.ontoaxis.aip.service.impl.McpToolService.class, io.ontoaxis.aip.service.impl.McpDiscoveryService.class,
			io.ontoaxis.aip.service.impl.AiLogicExecutor.class, io.ontoaxis.aip.service.impl.AiLogicOntology.class,
			io.ontoaxis.aip.service.impl.EvalSuggestionService.class,
			io.ontoaxis.aip.service.impl.EvalFunctionSuggestionService.class,
			io.ontoaxis.aip.repository.impl.JooqAiLogicRepository.class,
			io.ontoaxis.aip.repository.impl.JooqAiLogicRunRepository.class,
			io.ontoaxis.aip.service.impl.AiLogicTraceService.class,
			io.ontoaxis.app.config.AutomationAgentConfiguration.class,
			io.ontoaxis.app.config.WorkshopAgentConfiguration.class, io.ontoaxis.aip.controller.AgentController.class,
			io.ontoaxis.aip.service.impl.AgentService.class, io.ontoaxis.aip.security.AgentAccess.class,
			io.ontoaxis.aip.service.impl.AgentToolService.class, io.ontoaxis.aip.controller.AgentRunController.class,
			io.ontoaxis.aip.service.impl.AgentRunService.class, io.ontoaxis.aip.controller.AgentMetricsController.class,
			io.ontoaxis.aip.repository.impl.JooqAgentRunRepository.class,
			io.ontoaxis.aip.service.impl.AgentRunStorageService.class,
			io.ontoaxis.aip.repository.impl.JooqAgentRepository.class,
			io.ontoaxis.aip.service.impl.DefaultChatSourceReader.class, io.ontoaxis.aip.controller.ChatController.class,
			io.ontoaxis.aip.controller.ChatToolController.class, io.ontoaxis.aip.service.impl.ChatToolService.class,
			io.ontoaxis.aip.controller.ChatActionController.class, io.ontoaxis.aip.service.impl.ChatActionService.class,
			io.ontoaxis.aip.service.impl.ChatConfirmationService.class,
			io.ontoaxis.aip.repository.impl.JooqChatConfirmationRepository.class,
			io.ontoaxis.aip.service.impl.ChatService.class, io.ontoaxis.aip.service.impl.ChatStorageService.class,
			io.ontoaxis.aip.security.ChatAccess.class, io.ontoaxis.aip.repository.impl.JooqChatRepository.class,
			io.ontoaxis.dataconnection.repository.impl.JpaSourceWriteRepository.class,
			io.ontoaxis.dataconnection.config.TrinoConfiguration.class,
			io.ontoaxis.dataconnection.service.impl.DefaultDataConnectionService.class,
			io.ontoaxis.dataconnection.controller.DataSourceController.class,
			io.ontoaxis.dataconnection.controller.RawTableController.class,
			io.ontoaxis.dataconnection.controller.RawTableManagementController.class,
			io.ontoaxis.dataconnection.service.impl.RawTableService.class,
			io.ontoaxis.dataconnection.controller.ApiEndpointController.class,
			io.ontoaxis.dataconnection.controller.OnlineDocumentController.class,
			io.ontoaxis.dataconnection.controller.SourceSyncPlanController.class,
			io.ontoaxis.dataconnection.service.impl.ApiEndpointService.class,
			io.ontoaxis.dataconnection.service.impl.ApiEndpointFetchService.class,
			io.ontoaxis.dataconnection.service.impl.OnlineDocumentService.class,
			io.ontoaxis.dataconnection.service.impl.OnlineDocumentSyncService.class,
			io.ontoaxis.dataconnection.service.impl.SourceSyncPlanService.class,
			io.ontoaxis.dataconnection.controller.SourceVersionController.class,
			io.ontoaxis.dataconnection.controller.FeishuLoginController.class,
			io.ontoaxis.dataconnection.controller.FeishuLoginSession.class,
			io.ontoaxis.dataconnection.integration.FeishuClient.class,
			io.ontoaxis.dataconnection.service.impl.FeishuRotationService.class,
			io.ontoaxis.dataconnection.service.impl.FeishuDocumentService.class,
			io.ontoaxis.dataconnection.service.impl.SourceVersionService.class,
			io.ontoaxis.dataconnection.service.impl.RawTableSyncService.class,
			io.ontoaxis.dataconnection.service.impl.SourceActivityService.class,
			io.ontoaxis.dataconnection.service.impl.SourceInspectionService.class,
			io.ontoaxis.dataconnection.service.impl.DataSourceService.class,
			io.ontoaxis.dataconnection.integration.TrinoMetadataClient.class,
			io.ontoaxis.dataconnection.service.impl.DynamicCatalogService.class,
			io.ontoaxis.dataconnection.service.impl.ResourceConnectionService.class,
			io.ontoaxis.dataconnection.integration.RemoteSourceClient.class,
			io.ontoaxis.dataconnection.integration.SourceDocumentReader.class,
			io.ontoaxis.dataconnection.integration.SourceCredentials.class,
			io.ontoaxis.dataconnection.config.SourceFileConfiguration.class,
			io.ontoaxis.dataconnection.config.SourceFilePolicy.class,
			io.ontoaxis.dataconnection.controller.SourceFileController.class,
			io.ontoaxis.dataconnection.controller.SourceFolderController.class,
			io.ontoaxis.dataconnection.service.impl.SourceFolderService.class,
			io.ontoaxis.dataconnection.service.impl.SourceFileService.class,
			io.ontoaxis.dataconnection.service.impl.SourceFileMetadataService.class,
			io.ontoaxis.web.config.CapabilityConfiguration.class, io.ontoaxis.web.config.TaskConfiguration.class,
			io.ontoaxis.web.config.TaskSchedulingConfiguration.class, io.ontoaxis.web.service.impl.TaskService.class,
			io.ontoaxis.web.task.TaskWorker.class, io.ontoaxis.access.task.DirectoryCheckHandler.class,
			io.ontoaxis.basic.controller.TaskController.class, BasicConfiguration.class,
			io.ontoaxis.access.config.IdentityPlatformConfiguration.class,
			io.ontoaxis.access.config.PermissionInterceptionConfiguration.class,
			io.ontoaxis.basic.controller.RoleController.class,
			io.ontoaxis.basic.controller.IdentityPlatformController.class,
			io.ontoaxis.basic.controller.DirectoryController.class,
			io.ontoaxis.basic.controller.ProfileController.class,
			io.ontoaxis.basic.controller.RoleGroupController.class,
			io.ontoaxis.basic.controller.RolePermissionController.class,
			io.ontoaxis.basic.controller.RoleMemberController.class,
			io.ontoaxis.basic.controller.RoleDataScopeController.class,
			io.ontoaxis.basic.controller.PermissionController.class, io.ontoaxis.basic.controller.MenuController.class,
			io.ontoaxis.access.controller.PersonalTokenController.class,
			io.ontoaxis.access.controller.MachineApplicationController.class, ExternalAuthenticationManager.class,
			io.ontoaxis.basic.controller.AuditLogController.class,
			io.ontoaxis.basic.controller.NotificationController.class,
			io.ontoaxis.basic.controller.IntegrationOptionController.class,
			io.ontoaxis.basic.controller.OperationTypeController.class })
	static class TestConfiguration {

		/**
		 * @return 独立事件观测器
		 */
		/**
		 * @param roleRepository 测试仓储
		 * @return 启用真实事务代理的通用服务
		 */
		@Bean
		FixtureRoleService fixtureRoleService(RoleRepository roleRepository) {
			return new FixtureRoleService(roleRepository);
		}

		/** 将真实模型能力声明纳入测试权限目录，不访问提供商配置或网络。 */
		@Bean
		io.ontoaxis.llm.controller.LlmProviderController llmProviderController(
				io.ontoaxis.core.security.identity.CurrentIdentityProvider currentIdentityProvider) {
			return new io.ontoaxis.llm.controller.LlmProviderController(
					org.mockito.Mockito.mock(io.ontoaxis.llm.service.impl.ModelRegistry.class), currentIdentityProvider,
					org.mockito.Mockito.mock(io.ontoaxis.llm.integration.ChatCompletionsClient.class),
					org.mockito.Mockito.mock(io.ontoaxis.llm.config.ModelPresetProperties.class));
		}

		/** 仅用于测试结构化工具请求及最终答复。 */
		@Bean
		io.ontoaxis.aip.integration.AgentModelGateway agentModelGateway() {
			return (definition, prompt, nativeTools) -> fields -> {
				var question = fields.get("question");
				return question.startsWith("test:") && !fields.containsKey("result1") ? question.substring(5) : "模拟回答";
			};
		}

		/** 使用固定三维向量验证建索引和排序，不向外传输资料。 */
		@Bean
		io.ontoaxis.llm.service.EmbeddingGateway wikiEmbeddingGateway() {
			return (provider, version, model, text) -> new float[] { 1f, 0f, 1f };
		}

		/** 测试模型只处理合成问题，不与任何外部服务通信。 */
		@Bean
		io.ontoaxis.llm.service.TextModelGateway textModelGateway() {
			return (provider, version, model, prompt) -> fields -> "function-test".equals(model)
					? EvalFunctionFixtures.REPLY : "judge-test".equals(model) ? "true" : "模拟回答";
		}

		@Bean
		RepositoryEvents repositoryEvents() {
			return new RepositoryEvents();
		}

		/**
		 * @param dslContext 临时数据库
		 * @return 只读测试来源
		 */
		@Bean
		OwnedResourceDataProvider ownedResourceDataProvider(DSLContext dslContext) {
			return new OwnedResourceDataProvider(dslContext);
		}

		/**
		 * @param dslContext 临时数据库
		 * @return 纯业务写入
		 */
		@Bean
		OwnedResourceWriter ownedResourceWriter(DSLContext dslContext) {
			return new OwnedResourceWriter(dslContext);
		}

		/**
		 * @param context 可信入口上下文
		 * @param writer 测试业务
		 * @return 真实代理入口
		 */
		@Bean
		OwnedResourceController ownedResourceController(
				io.ontoaxis.core.security.context.AuthorizationMetadataContext context, OwnedResourceWriter writer) {
			return new OwnedResourceController(context, writer);
		}

		@Bean
		TargetReadHook targetReadHook() {
			return new TargetReadHook();
		}

		/** 保留真实只读 Bean 的事务代理，并在读取完成后注入版本竞争。 */
		@Bean
		static org.springframework.beans.factory.config.BeanPostProcessor observeRoleResourceReads(
				org.springframework.beans.factory.ObjectProvider<TargetReadHook> hooks) {
			return new org.springframework.beans.factory.config.BeanPostProcessor() {
				@Override
				public Object postProcessAfterInitialization(Object bean, String beanName) {
					if (!beanName.equals("rolePermissionDataProvider")
							|| !(bean instanceof io.ontoaxis.core.security.authorization.PermissionResourceDataProvider original))
						return bean;
					return (io.ontoaxis.core.security.authorization.PermissionResourceDataProvider) resourceId -> {
						var target = original.getResource(resourceId);
						var action = hooks.getObject().action.getAndSet(null);
						if (action != null)
							action.run();
						return target;
					};
				}
			};
		}

		/**
		 * 创建不访问网络的可信注册仓库。
		 * @return OIDC注册信息
		 */
		@Bean
		ClientRegistrationRepository clientRegistrationRepository() {
			return new InMemoryClientRegistrationRepository(ClientRegistration.withRegistrationId("keycloak")
				.clientId("test")
				.authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
				.redirectUri("http://localhost/callback")
				.scope("openid", "profile")
				.authorizationUri("https://idp.invalid/auth")
				.tokenUri("https://idp.invalid/token")
				.jwkSetUri("https://idp.invalid/certs")
				.issuerUri(ISSUER)
				.build());
		}

	}

	/** 直属群组在线授权，禁用、目录故障、解除映射都不能保留群组授予。 */
	@Test
	void resolvesLiveGroupGrantsAndSuspension() {
		withContext(context -> {
			context.getBean(IdentityInitializationService.class)
				.initializeIfEligible(new AuthenticatedIdentity(ISSUER, "admin", "ontoaxis"));
			login("admin");
			context.getBean(PermissionCatalogService.class).synchronizeCapabilities();
			var role = context.getBean(RoleManagementService.class)
				.createRole("group_reader", "群组读者", true, BusinessWriteFixtures.metadata());
			context.getBean(RolePermissionService.class)
				.grantRolePermissions(role.id(), List.of("system:directory:read", "system:operation-type:read"),
						BusinessWriteFixtures.metadata());
			String prefix = "/api/system/role/" + role.id() + "/group";
			http(context, prefix + "/bind", "{\"groupId\":\"dept-a\"}", 200);
			http(context, prefix + "/bind", "{\"groupId\":\"dept-a\"}", 200);
			assertListTime(http(context, prefix + "/list", null, 200));
			assertListTime(http(context, "/api/system/operation-type/list", null, 200));
			var links = context.getBean(io.ontoaxis.basic.service.RoleGroupService.class).findGroups(role.id());
			assertThat(links).hasSize(1);
			var roles = context.getBean(io.ontoaxis.basic.service.RoleService.class);
			assertThat(roles.hasPermission(ISSUER, "viewer", "system:directory:read")).isTrue();
			login("viewer");
			String response = http(context, "/api/access/personal-token/create", """
					{"name":"群组读取","scopes":["system:operation-type:read"]}
					""", 200);
			var bearer = new BearerTokenAuthenticationToken(
					new tools.jackson.databind.json.JsonMapper().readTree(response).at("/data/token").asString());
			var manager = context.getBean(ExternalAuthenticationManager.class);
			SecurityContextHolder.getContext().setAuthentication(manager.authenticate(bearer));
			http(context, "/api/integration/operation-type/options", null, 200);
			login("admin");
			assertThat(roles.hasRole("https://other.invalid", "viewer", "group_reader")).isFalse();
			assertThat(context.getBean(RoleMemberService.class).findRoleMembers(role.id())).isEmpty();
			assertThat(http(context, "/api/system/identity-platform/directory/detail?subject=viewer", null, 200))
				.contains("dept-a", "群组读者");
			this.scopeDirectory.available = false;
			assertThat(roles.hasAnyRole(ISSUER, "viewer")).isFalse();
			assertThat(roles.hasRole(ISSUER, "admin", "system_admin")).isTrue();
			this.scopeDirectory.available = true;
			String access = "/api/system/identity-platform/directory/access";
			http(context, access, "{\"subject\":\"admin\",\"suspended\":true,\"version\":0}", 409);
			http(context, access, "{\"subject\":\"viewer\",\"suspended\":true,\"version\":0}", 200);
			assertThat(roles.isSuspended(ISSUER, "viewer")).isTrue();
			assertThatThrownBy(() -> manager.authenticate(bearer)).isInstanceOf(BadCredentialsException.class);
			var admission = new io.ontoaxis.access.service.impl.DefaultIdentityAdmissionService(
					new io.ontoaxis.access.IdentityAdmissionProperties(Set.of("viewer")),
					context.getBean(ClientRegistrationRepository.class), roles);
			assertThat(admission.isAdmitted(ISSUER, "viewer")).isFalse();
			assertThat(roles.hasAnyRole(ISSUER, "viewer")).isFalse();
			http(context, access, "{\"subject\":\"viewer\",\"suspended\":false,\"version\":0}", 409);
			http(context, access, "{\"subject\":\"viewer\",\"suspended\":false,\"version\":1}", 200);
			login("viewer");
			assertThat(http(context, "/api/system/identity-platform/directory/user/list", null, 200))
				.contains("selected");
			http(context, access, "{\"subject\":\"admin\",\"suspended\":true,\"version\":0}", 403);
			http(context, "/api/system/profile/time-zone", "{\"timeZone\":\"Asia/Shanghai\"}", 200);
			http(context, "/api/system/profile/time-zone", "{\"timeZone\":\"invalid-zone\"}", 400);
			assertThat(http(context, "/api/system/profile", null, 200)).contains("Asia/Shanghai");
			login("admin");
			assertThat(http(context, "/api/system/profile", null, 200)).doesNotContain("Asia/Shanghai");
			http(context, prefix + "/" + links.getFirst().id() + "/unbind", "{}", 200);
			SecurityContextHolder.getContext().setAuthentication(manager.authenticate(bearer));
			http(context, "/api/integration/operation-type/options", null, 403);
			login("admin");
			assertThat(admission.isAdmitted(ISSUER, "viewer")).isTrue();
			assertThat(context.getBean(DSLContext.class)
				.fetch("select operation from sys_change_audit_log where operation in ('ROLE_GROUP_BOUND','ROLE_GROUP_UNBOUND','ACCESS_SUSPENDED','ACCESS_RESTORED')")
				.getValues(0, String.class)).containsExactlyInAnyOrder("ROLE_GROUP_BOUND", "ROLE_GROUP_UNBOUND",
						"ACCESS_SUSPENDED", "ACCESS_RESTORED");
			assertThat(roles.hasAnyRole(ISSUER, "viewer")).isFalse();
		});
	}

	/** 验证站内消息的接收主体、已读、当前授权、去重和静默偏好。 */
	@Test
	void personalNotificationLifecycle() {
		withContext(context -> {
			context.getBean(IdentityInitializationService.class)
				.initializeIfEligible(new AuthenticatedIdentity(ISSUER, "admin", "ontoaxis"));
			login("admin");
			var role = context.getBean(RoleManagementService.class)
				.createRole("inbox_role", "测试消息角色", true, BusinessWriteFixtures.metadata());
			String members = "/api/system/role/" + role.id() + "/member/";
			String target = "{\"issuer\":\"" + ISSUER + "\",\"subjects\":[\"viewer\"]}";
			String inbox = "/api/system/notification";
			var json = new tools.jackson.databind.json.JsonMapper();
			http(context, members + "assign", target, 200);
			http(context, members + "assign", target, 200);
			login("viewer");
			assertThat(json.readTree(http(context, inbox + "/unread-count", null, 200)).path("data").asInt()).isOne();
			var page = json.readTree(http(context, inbox + "/list?unreadOnly=true", null, 200)).path("data");
			assertThat(page.path("total").asInt()).isOne();
			assertThat(page.toString()).doesNotContain(role.name(), role.id());
			String read = inbox + "/" + page.path("items").get(0).path("id").asString() + "/read";
			login("admin");
			http(context, read, "{}", 404);
			login("viewer");
			assertThat(http(context, read, "{}", 200)).contains(role.name());
			http(context, read, "{}", 200);
			assertThat(json.readTree(http(context, inbox + "/unread-count", null, 200)).path("data").asInt()).isZero();
			login("admin");
			http(context, members + "revoke", "{\"issuer\":\"" + ISSUER + "\",\"subject\":\"viewer\"}", 200);
			login("viewer");
			http(context, read, "{}", 404);
			assertThat(http(context, inbox + "/list", null, 200)).contains("角色授权已撤销")
				.doesNotContain("已分配新角色", role.name());
			http(context, inbox + "/read-all", "{}", 200);
			http(context, inbox + "/preferences", "{\"roles\":false,\"tokens\":true}", 200);
			assertThat(json.readTree(http(context, inbox + "/preferences", null, 200))
				.path("data")
				.path("roles")
				.asBoolean()).isFalse();
			login("admin");
			http(context, members + "assign", target, 200);
			login("viewer");
			http(context, read, "{}", 404);
			assertThat(json.readTree(http(context, inbox + "/unread-count", null, 200)).path("data").asInt()).isZero();
			assertThat(context.getBean(DSLContext.class)
				.fetchCount(org.jooq.impl.DSL.table("sys_notification"),
						org.jooq.impl.DSL.condition("subject='viewer' and delivery_status='MUTED'")))
				.isOne();
		});
	}

	/** 消息投递与业务事务隔离，失败状态可以观测，重复投递不增加消息。 */
	@Test
	void retriesNotificationDeliveryWithoutRepeatingSourceAction() {
		withContext(context -> {
			var actor = new AuthenticatedIdentity(ISSUER, "viewer", "viewer");
			var event = new io.ontoaxis.core.dto.ChangeAuditLogDTO("PERSONAL_TOKEN", UUID.randomUUID().toString(),
					"TOKEN_CREATED", actor, "个人令牌", null, null, null, 0L);
			var database = context.getBean(DSLContext.class);
			var transaction = new org.springframework.transaction.support.TransactionTemplate(
					context.getBean(org.springframework.transaction.PlatformTransactionManager.class));
			transaction.executeWithoutResult(status -> {
				context.publishEvent(event);
				status.setRollbackOnly();
			});
			assertThat(database.fetchCount(org.jooq.impl.DSL.table("sys_notification"))).isZero();

			database.execute(
					"alter table sys_notification add constraint reject_delivery check (delivery_status <> 'DELIVERED')");
			transaction.executeWithoutResult(status -> context.publishEvent(event));
			var failed = database.fetchSingle("select delivery_status,attempts from sys_notification where source_id=?",
					event.resourceId());
			assertThat(failed.get(0, String.class)).isEqualTo("FAILED");
			assertThat(failed.get(1, Integer.class)).isEqualTo(2);

			database.execute("alter table sys_notification drop constraint reject_delivery");
			context.publishEvent(event);
			context.publishEvent(event);
			var delivered = database.fetchSingle(
					"select delivery_status,attempts from sys_notification where source_id=?", event.resourceId());
			assertThat(delivered.get(0, String.class)).isEqualTo("DELIVERED");
			assertThat(delivered.get(1, Integer.class)).isEqualTo(3);
		});
	}

	/** 个人令牌限定范围、撤权、一次性明文和轮换事务。 */
	@Test
	void personalCredentialLifecycle() {
		withContext(context -> {
			var actor = new AuthenticatedIdentity(ISSUER, "admin", "ontoaxis");
			context.getBean(IdentityInitializationService.class).initializeIfEligible(actor);
			login("admin");
			context.getBean(PermissionCatalogService.class).synchronizeCapabilities();
			var service = context.getBean(CredentialService.class);
			var manager = context.getBean(ExternalAuthenticationManager.class);
			String base = "/api/access/personal-token";
			String json = """
					{"name":"同步工具","scopes":["system:operation-type:read"]}
					""";
			http(context, base + "/create", json.replace("同步工具\"", "同步工具\",\"days\":31"), 400);
			http(context, base + "/create", json.replace("operation-type:read", "role:read"), 403);
			String response = http(context, base + "/create", json, 200);
			String token = new tools.jackson.databind.json.JsonMapper().readTree(response)
				.path("data")
				.path("token")
				.asString();
			assertThat(token).startsWith(PersonalToken.PREFIX);
			String digest = PersonalToken.digest(token);
			var first = service.findToken(digest);
			assertThat(java.time.Duration.between(first.validAfter(), first.expiresAt()))
				.isEqualTo(java.time.Duration.ofDays(7));
			assertListTime(http(context, base + "/list", null, 200));
			assertThat(http(context, base + "/list", null, 200)).doesNotContain(token, digest);
			assertThat(service.findPersonalTokens(new AuthenticatedIdentity(ISSUER, "viewer", "viewer"), 1, 20).total())
				.isZero();
			assertThatThrownBy(() -> service.revokeToken(new AuthenticatedIdentity(ISSUER, "viewer", "viewer"),
					first.id(), first.version()))
				.isInstanceOf(io.ontoaxis.core.exception.BusinessException.class);
			var bearer = new BearerTokenAuthenticationToken(token);
			this.scopeDirectory.available = false;
			assertThatThrownBy(() -> manager.authenticate(bearer)).isInstanceOf(BadCredentialsException.class);
			this.scopeDirectory.available = true;
			var authentication = manager.authenticate(bearer);
			SecurityContextHolder.getContext().setAuthentication(authentication);
			assertThat(context.getBean(AuthorizationService.class).currentPermissions())
				.containsExactly("system:operation-type:read");
			http(context, "/api/integration/operation-type/options", null, 200);
			http(context, "/api/integration/dictionary/unknown/options", null, 403);
			assertThat(service.findPersonalTokens(actor, 1, 20).items().getFirst().lastUsedAt()).isNotNull();
			login("admin");
			assertThatThrownBy(() -> service.rotateToken(actor, Set.of(), first.id(), first.version()))
				.isInstanceOf(io.ontoaxis.core.exception.BusinessException.class);
			assertThat(service.findToken(digest)).isEqualTo(first);
			String rotated = service.rotateToken(actor, first.scopes(), first.id(), first.version()).token();
			assertThatThrownBy(() -> manager.authenticate(bearer)).isInstanceOf(BadCredentialsException.class);
			assertThatThrownBy(() -> service.recordUse(first, actor))
				.isInstanceOf(io.ontoaxis.core.exception.BusinessException.class);
			var replacement = service.findToken(PersonalToken.digest(rotated));
			service.revokeToken(actor, replacement.id(), replacement.version());
			assertThatThrownBy(() -> service.findToken(PersonalToken.digest(rotated)))
				.isInstanceOf(io.ontoaxis.core.exception.BusinessException.class);
			var audit = context.getBean(DSLContext.class)
				.fetch("select * from sys_change_audit_log where resource_type='PERSONAL_TOKEN'")
				.formatJSON();
			var notifications = context.getBean(DSLContext.class)
				.fetch("select kind from sys_notification where subject='admin' and delivery_status='DELIVERED' and kind like 'TOKEN_%'")
				.getValues(0, String.class);
			assertThat(notifications).containsExactlyInAnyOrder("TOKEN_CREATED", "TOKEN_ROTATED", "TOKEN_REVOKED");
			assertThat(audit).contains("TOKEN_CREATED", "TOKEN_ROTATED", "TOKEN_REVOKED", "CREDENTIAL_USED")
				.doesNotContain(token, digest, rotated);
		});
	}

	/** 同一版本同时轮换只能生成一份有效凭据，过期值不能继续访问或轮换。 */
	@Test
	void serializesTokenRotationAndRejectsExpiredTokens() {
		withContext(context -> {
			var actor = new AuthenticatedIdentity(ISSUER, "member", "member");
			var service = context.getBean(CredentialService.class);
			var scopes = Set.of("system:operation-type:read");
			String token = service.createToken(actor, scopes, "任务同步", scopes, 30).token();
			var original = service.findToken(PersonalToken.digest(token));
			assertThat(java.time.Duration.between(original.validAfter(), original.expiresAt()))
				.isEqualTo(java.time.Duration.ofDays(30));
			var start = new java.util.concurrent.CyclicBarrier(2);
			try (var executor = Executors.newFixedThreadPool(2)) {
				var attempts = List.of(1, 2).stream().map(index -> CompletableFuture.supplyAsync(() -> {
					try {
						start.await(5, java.util.concurrent.TimeUnit.SECONDS);
						service.rotateToken(actor, scopes, original.id(), original.version());
						return 200;
					}
					catch (io.ontoaxis.core.exception.BusinessException exception) {
						return exception.status();
					}
					catch (Exception exception) {
						throw new IllegalStateException(exception);
					}
				}, executor)).toList();
				assertThat(attempts.stream().map(CompletableFuture::join)).containsExactlyInAnyOrder(200, 409);
			}
			assertThat(service.findPersonalTokens(actor, 1, 20).items()).filteredOn(row -> row.revokedAt() == null)
				.hasSize(1);
			String expiring = service.createToken(actor, scopes, "已过期", scopes, 1).token();
			String digest = PersonalToken.digest(expiring);
			var value = service.findToken(digest);
			context.getBean(DSLContext.class)
				.execute(
						"""
								update ont_access_credential set valid_after=now()-interval '2 days',expires_at=now()-interval '1 day'
								where id=?
								""",
						value.id());
			assertThatThrownBy(() -> service.findToken(digest))
				.isInstanceOf(io.ontoaxis.core.exception.BusinessException.class);
			assertThatThrownBy(() -> service.recordUse(value, actor))
				.isInstanceOf(io.ontoaxis.core.exception.BusinessException.class);
			assertThatThrownBy(() -> service.rotateToken(actor, scopes, value.id(), value.version()))
				.isInstanceOf(io.ontoaxis.core.exception.BusinessException.class);
		});
	}

	/** 在本机 Trino 上创建独立测试目录，验证密码不回显并清理本次正式目录。 */
	@Test
	@org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable(named = "ONTOAXIS_TEST_SOURCE_PASSWORD",
			matches = ".+")
	void probeBeforeRegistration() {
		withContext(context -> {
			var actor = new AuthenticatedIdentity(ISSUER, "admin", "ontoaxis");
			context.getBean(IdentityInitializationService.class).initializeIfEligible(actor);
			login("admin");
			context.getBean(PermissionCatalogService.class).synchronizeCapabilities();
			String base = "/api/dataconnection/data-source";
			var json = new tools.jackson.databind.json.JsonMapper();
			var secret = System.getenv("ONTOAXIS_TEST_SOURCE_PASSWORD");
			var input = java.util.Map.of("connector", "postgresql", "host", "postgresql", "port", 5432, "database",
					"ontoaxis", "username", "ontoaxis", "password", secret, "parameters",
					java.util.Map.of("statement_timeout", "30000", "ApplicationName", "OntoAxis QA", "preferQueryMode",
							"simple"));
			String response = http(context, base + "/test", json.writeValueAsString(input), 200);
			assertThat(json.readTree(response).get("data").asInt()).isPositive();
			assertThat(json.readTree(http(context, base + "/list", null, 200)).at("/data/total").asInt()).isZero();
			String body = json
				.writeValueAsString(java.util.Map.of("name", "开发库", "purpose", "验证", "connection", input));
			String created = http(context, base + "/create", body, 200);
			var data = json.readTree(created).get("data");
			String catalog = data.get("catalog").asString();
			assertThat(catalog).matches("oa_src_[a-f0-9]{32}");
			try {
				String id = data.get("id").asString();
				assertThat(created.contains(secret)).isFalse();
				assertThat(created).doesNotContain("password", "username", "encryptedCredentials");
				assertThat(http(context, base + "/" + id + "/metadata", null, 200)).contains("public");
				var service = context.getBean(io.ontoaxis.dataconnection.service.impl.DataSourceService.class);
				var binding = service.activeCatalog(actor, id);
				assertThat(binding.encryptedCredentials().contains(secret)).isFalse();
				String path = base + "/" + id;
				verifyRawTablePull(context, actor, path);
				String username = http(context, path + "/username?version=0&connector=postgresql", null, 200);
				assertThat(json.readTree(username).get("data").asString()).isEqualTo("ontoaxis");
				assertThat(username.contains(secret)).isFalse();
				assertThat(username).doesNotContain("password", "encryptedCredentials", "_user=");
				http(context, path + "/username?version=0&connector=mysql", null, 400);
				assertThatThrownBy(
						() -> context.getBean(io.ontoaxis.dataconnection.service.impl.DynamicCatalogService.class)
							.editUsername(new AuthenticatedIdentity(ISSUER, "other", "other"), id, 0, "postgresql"))
					.hasMessageContaining("不存在");
				assertThat(data.at("/parameters/preferQueryMode").asString()).isEqualTo("simple");
				assertThat(data.at("/parameters/statement_timeout").asString()).isEqualTo("30000");
				var rotation = new java.util.HashMap<String, Object>(input);
				rotation.remove("parameters");
				rotation.put("username", "");
				String change = json.writeValueAsString(
						java.util.Map.of("name", "更新库", "purpose", "验证", "connection", rotation, "version", 0));
				http(context, path + "/test?version=0", json.writeValueAsString(rotation), 200);
				assertThat(service.activeCatalog(actor, id)).isEqualTo(binding);
				rotation.put("database", "oa_missing_db");
				http(context, path + "/test?version=0", json.writeValueAsString(rotation), 400);
				rotation.put("username", "ontoaxis");
				http(context, path + "/update", json.writeValueAsString(
						java.util.Map.of("name", "不应提交", "purpose", "失败", "connection", rotation, "version", 0)), 503);
				assertThat(service.activeCatalog(actor, id)).isEqualTo(binding);
				assertThat(http(context, base + "/list", null, 200)).contains("开发库").doesNotContain("不应提交");
				assertThat(http(context, path + "/metadata", null, 200)).contains("public");
				var responseBody = http(context, path + "/update", change, 200);
				var updated = json.readTree(responseBody).get("data");
				catalog = updated.get("catalog").asString();
				assertThat(catalog).isNotEqualTo(binding.catalog());
				assertThat(updated.get("id").asString()).isEqualTo(id);
				assertThat(updated.get("version").asLong()).isEqualTo(1);
				assertThat(updated.at("/parameters/preferQueryMode").asString()).isEqualTo("simple");
				assertThat(updated.at("/parameters/ApplicationName").asString()).isEqualTo("OntoAxis QA");
				assertThat(responseBody.contains(secret)).isFalse();
				assertThat(responseBody).doesNotContain("username", "password", "encryptedCredentials");
				http(context, path + "/update", change, 409);
				http(context, path + "/username?version=0&connector=postgresql", null, 409);
				http(context, path + "/test?version=0", json.writeValueAsString(input), 409);
				assertThat(service.activeCatalog(actor, id).catalog()).isEqualTo(catalog);
				assertThat(http(context, path + "/metadata", null, 200)).contains("public");
				http(context, path + "/update", "{\"name\":\"只改名称\",\"purpose\":\"验证\",\"version\":1}", 200);
				assertThat(service.activeCatalog(actor, id).catalog()).isEqualTo(catalog);
				http(context, base + "/" + id + "/switch", "{\"enabled\":false,\"version\":2}", 200);
				http(context, base + "/" + id + "/metadata", null, 409);
				http(context, path + "/username?version=3&connector=postgresql", null, 200);
				http(context, base + "/" + id + "/switch", "{\"enabled\":true,\"version\":3}", 200);
				assertThat(http(context, base + "/" + id + "/metadata", null, 200)).contains("public");
				var options = new java.util.HashMap<String, Object>(input);
				options.put("username", "");
				options.put("password", "");
				options.put("parameters",
						java.util.Map.of("statement_timeout", "12000", "preferQueryMode", "extended"));
				http(context, path + "/test?version=4", json.writeValueAsString(options), 200);
				assertThat(service.activeCatalog(actor, id).catalog()).isEqualTo(catalog);
				for (int version = 4; version <= 5; version++) {
					if (version == 5)
						options.put("parameters", java.util.Map.of());
					var last = catalog;
					var result = json
						.readTree(
								http(context, path + "/update",
										json.writeValueAsString(java.util.Map.of("name", "参数测试", "purpose", "验证",
												"connection", options, "version", version)),
										200))
						.get("data");
					catalog = result.get("catalog").asString();
					assertThat(catalog).isNotEqualTo(last);
					assertThat(service.activeCatalog(actor, id).parameters()).isEqualTo(options.get("parameters"));
					assertThat(result.get("parameters")).isEqualTo(json.valueToTree(options.get("parameters")));
					assertThat(http(context, path + "/metadata", null, 200)).contains("public");
				}
			}
			finally {
				context.getBean(io.ontoaxis.dataconnection.integration.TrinoMetadataClient.class).drop(catalog);
			}
		});
	}

	/** 对象类型可在没有数据来源时保存。编辑不会覆盖历史，也不能通过无来源入口读取数据集。 */
	@Test
	void standaloneObjectTypes() {
		withContext(context -> {
			var actor = new AuthenticatedIdentity(ISSUER, "admin", "ontoaxis");
			context.getBean(IdentityInitializationService.class).initializeIfEligible(actor);
			login("admin");
			context.getBean(PermissionCatalogService.class).synchronizeCapabilities();
			var json = new tools.jackson.databind.json.JsonMapper();
			String base = "/api/object/type";
			String body = objectDefinition("");
			String created = http(context, base + "/standalone/create", body, 200);
			String id = json.readTree(created).at("/data/summary/id").asString();
			assertThat(json.readTree(created).at("/data/summary/audit/creatorId").asString()).isEqualTo("admin");
			assertThat(json.readTree(created).at("/data/versions/0/audit/creatorId").asString()).isEqualTo("admin");
			String path = base + "/" + id;
			assertThat(http(context, base + "/list?query=Migration", null, 200)).contains(id);
			http(context, base + "/standalone/create", body, 409);
			http(context, base + "/standalone/preview", objectDefinition(java.util.UUID.randomUUID().toString()), 422);
			http(context, base + "/standalone/preview",
					body.replace("\"options\":[]", "\"options\":[],\"customSql\":\"invalid\""), 400);
			String update = body.replace("\"version\":0", "\"version\":1")
				.replace("\"name\":\"变更记录\",\"pluralName\":\"变更记录\"",
						"\"name\":\"MigrationInfo\",\"pluralName\":\"迁移信息\"")
				.replace("EXPERIMENTAL", "ACTIVE");
			String edit = base + "/standalone/" + id + "/update";
			http(context, edit, update, 200);
			http(context, edit, update, 409);
			http(context, edit,
					update.replace("\"version\":1", "\"version\":2").replace("Migration", "MigrationRenamed"), 409);
			assertThat(http(context, path + "/detail?release=1", null, 200)).contains("变更记录");
			assertThat(http(context, path + "/detail", null, 200)).contains("MigrationInfo", "迁移信息", "ACTIVE");
			assertThat(http(context, base + "/list?query=Migration", null, 200)).contains(id, "\"name\":\"迁移信息\"");
			assertThat(http(context, base + "/list?query=迁移", null, 200)).contains(id);
			var log = http(context, "/api/system/audit/operation/list?q=" + id, null, 200);
			assertThat(log).contains("OBJECT_TYPE", "CREATE", "UPDATE").doesNotContain("迁移信息");
			assertThatThrownBy(() -> context.getBean(io.ontoaxis.object.service.impl.ObjectTypeService.class)
				.detail(new AuthenticatedIdentity(ISSUER, "foreign", "other"), id, 0)).hasMessageContaining("不存在");
			http(context, path + "/delete", "{\"version\":2}", 409);
			http(context, edit, update.replace("\"version\":1", "\"version\":2").replace("ACTIVE", "EXPERIMENTAL"),
					200);
			http(context, path + "/delete", "{\"version\":1}", 409);
			http(context, path + "/delete", "{\"version\":3}", 200);
			http(context, path + "/detail", null, 404);
			assertThat(http(context, base + "/standalone/create", body, 200)).doesNotContain(id);
		});
	}

	private String objectDefinition(String datasetId) {
		return """
				{"version":0,"definition":{"code":"Migration","name":"变更记录","pluralName":"变更记录","description":"测试",
				"status":"EXPERIMENTAL","visibility":"NORMAL","color":"#2463EB","icon":"lucide:boxes",
				"deprecationDate":"","deprecationReason":"","replacementId":"","titleProperty":"rank","identity":["rank"],
				"datasetId":"%s","revision":%d,"properties":[{"code":"rank","name":"迁移序号","type":"INTEGER","required":true,
				"options":[],"defaultValue":"","precision":0,"scale":0,"unit":"","description":"","display":"NUMBER","indexed":true,
				"source":"%s","field":"%s","referenceTypeId":""}]}}
				"""
			.formatted(datasetId, datasetId.isEmpty() ? 0 : 1, datasetId.isEmpty() ? "ACTION" : "DATASET",
					datasetId.isEmpty() ? "" : "installed_rank");
	}

	private void verifyObjectMapping(AssertableApplicationContext context, String datasetId) {
		String base = "/api/object/type";
		var json = new tools.jackson.databind.json.JsonMapper();
		String body = objectDefinition(datasetId);
		var preview = json.readTree(http(context, base + "/preview", body, 200)).get("data");
		assertThat(preview.get("rows").size()).isBetween(1, 20);
		assertThat(preview.get("fields").get(0).asString()).isEqualTo("rank");
		assertThat(preview.get("schema").asString()).contains("integer", "additionalProperties");
		http(context, base + "/create", body.replace("installed_rank", "missing_field"), 422);
		String id = json.readTree(http(context, base + "/create", body, 200)).at("/data/summary/id").asString();
		http(context, base + "/standalone/" + id + "/update",
				objectDefinition("").replace("\"version\":0", "\"version\":1"), 422);
		String dataset = "/api/dataset/definition/" + datasetId;
		String impacts = base + "/field-impact?datasetId=" + datasetId + "&revision=";
		assertThat(http(context, impacts + 1, null, 200)).contains("Migration", "installed_rank", "rank");
		assertThat(http(context, impacts + 2, null, 200)).doesNotContain("Migration");
		assertThat(http(context, dataset + "/field-lineage?revision=1", null, 200))
			.contains(".installed_rank", "\"complete\":true")
			.doesNotContain("SELECT ", "jdbc:");
		http(context, dataset + "/field-lineage?revision=0", null, 422);
		assertThat(http(context, dataset + "/mappings", null, 200)).contains("Migration V1", "数据集 V1");
		http(context, dataset + "/delete", "{\"version\":2}", 409);
		assertThat(http(context, base + "/" + id + "/detail", null, 200)).contains(datasetId, "installed_rank")
			.doesNotContain("SELECT ", "jdbc:");
		http(context, base + "/" + id + "/delete", "{\"version\":1}", 200);
		assertThat(http(context, dataset + "/mappings", null, 200)).doesNotContain("Migration");
	}

	/** Trino 从迁移序号读取，重放边界不重复创建，也不将未返回的对象标记为缺失。 */
	private void verifyIncrementalSync(AssertableApplicationContext context, String sync, String request,
			int expected) {
		var json = new tools.jackson.databind.json.JsonMapper();
		String incremental = request.replace("\"retryOf\":\"\"", "\"retryOf\":\"\",\"cursorField\":\"installed_rank\"");
		String endpoint = sync + "/run";
		var first = json
			.readTree(http(context, endpoint, incremental.formatted(java.util.UUID.randomUUID(), false), 200))
			.path("data");
		assertThat(first.path("status").asString()).as(first.toString()).isEqualTo("SUCCEEDED");
		assertThat(first.path("unchanged").asInt()).isEqualTo(expected);
		assertThat(first.path("cursorValue").asString()).isNotEmpty();
		var preview = json
			.readTree(http(context, endpoint, incremental.formatted(java.util.UUID.randomUUID(), true), 200))
			.path("data");
		assertThat(preview.path("unchanged").asInt()).isOne();
		assertThat(preview.path("missing").asInt()).isZero();
		String id = java.util.UUID.randomUUID().toString();
		var next = json.readTree(http(context, endpoint, incremental.formatted(id, false), 200)).path("data");
		assertThat(next.path("unchanged").asInt()).isOne();
		assertThat(next.path("missing").asInt()).isZero();
		assertThat(next.path("cursorValue")).isEqualTo(first.path("cursorValue"));
		http(context, endpoint, request.formatted(id, false), 409);
	}

	/** 真实读取来源，覆盖差异预览、幂等、授权范围、可追溯性和定时计划并发保护。 */
	private String verifyObjectExplorer(AssertableApplicationContext context, String datasetId) {
		var json = new tools.jackson.databind.json.JsonMapper();
		String type = json.readTree(http(context, "/api/object/type/create", objectDefinition(datasetId), 200))
			.at("/data/summary/id")
			.asString();
		String sync = "/api/object/sync/" + type;
		String objects = "/api/object/instance/" + type;
		String request = """
				{"release":1,"runId":"%s","preview":%s,"retryOf":""}
				""";
		String query = """
				{"search":"","filters":[{"property":"rank","operator":"GT","value":"1"}],
				"sort":"rank","descending":false,"page":1,"pageSize":2}
				""";
		assertThat(http(context, "/api/object/instance/types?keyword=Migration", null, 200)).contains(type);
		var preview = json
			.readTree(http(context, sync + "/run", request.formatted(java.util.UUID.randomUUID(), true), 200));
		assertThat(preview.at("/data/status").asString()).as(preview.toString()).isEqualTo("SUCCEEDED");
		assertThat(preview.at("/data/created").asInt()).isGreaterThan(2);
		assertThat(json.readTree(http(context, objects + "/query", query, 200)).at("/data/total").asInt()).isZero();
		var db = context.getBean(DSLContext.class);
		// 仅在隔离容器制造事件落库失败，验证实例、事件同事务回滚，失败运行可用新请求重试。
		db.execute("alter table ont_object_event add constraint reject_test_events check (version < 1) not valid");
		String failed = java.util.UUID.randomUUID().toString();
		try {
			assertThat(http(context, sync + "/run", request.formatted(failed, false), 200)).contains("FAILED");
			assertThat(json.readTree(http(context, objects + "/query", query, 200)).at("/data/total").asInt()).isZero();
			assertThat(db.fetchCount(org.jooq.impl.DSL.table("ont_object_sync_stage"))).isZero();
		}
		finally {
			db.execute("alter table ont_object_event drop constraint reject_test_events");
		}
		String run = java.util.UUID.randomUUID().toString();
		String execute = request.formatted(run, false).replace("\"retryOf\":\"\"", "\"retryOf\":\"" + failed + "\"");
		var result = json.readTree(http(context, sync + "/run", execute, 200)).get("data");
		assertThat(result.get("status").asString()).as(result.toString()).isEqualTo("SUCCEEDED");
		assertThat(json.readTree(http(context, sync + "/run", execute, 200)).get("data")).isEqualTo(result);
		http(context, sync + "/run", request.formatted(run, true), 409);
		var repeated = json
			.readTree(http(context, sync + "/run", request.formatted(java.util.UUID.randomUUID(), false), 200));
		assertThat(repeated.at("/data/unchanged").asInt()).isEqualTo(result.get("created").asInt());
		verifyIncrementalSync(context, sync, request, result.get("created").asInt());
		var rows = json.readTree(http(context, objects + "/query", query, 200)).get("data");
		assertThat(rows.get("items").size()).isEqualTo(2);
		assertThat(rows.at("/items/0/properties/rank").asString()).isEqualTo("2");
		assertThat(rows.get("total").asInt()).isGreaterThan(2);
		String id = rows.at("/items/0/id").asString();
		var detail = json.readTree(http(context, objects + "/" + id + "/detail", null, 200)).get("data");
		assertThat(detail.get("events").size()).isOne();
		assertThat(detail.at("/events/0/runId").asString()).isEqualTo(run);
		assertThat(detail.get("datasetId").asString()).isEqualTo(datasetId);
		assertThat(detail.get("readId")).isEqualTo(result.get("readId"));
		http(context, objects + "/query", query.replace("rank", "unknown"), 422);
		assertThat(http(context, objects + "/query", query.replace("\"search\":\"\"", "\"search\":\"2\""), 200))
			.contains(id);
		assertThatThrownBy(() -> context.getBean(io.ontoaxis.object.service.impl.ObjectExplorerService.class)
			.detail(new AuthenticatedIdentity(ISSUER, "foreign", "foreign"), type, id)).hasMessageContaining("不存在");
		http(context, "/api/object/type/" + type + "/delete", "{\"version\":1}", 409);
		String schedule = "{\"version\":0,\"release\":1,\"intervalMinutes\":15}";
		http(context, objects + "/schedule/update", schedule.replace("15", "2"), 422);
		http(context, objects + "/schedule/update", schedule, 200);
		http(context, objects + "/schedule/update", schedule, 409);
		assertThat(http(context, objects + "/schedule", null, 200)).contains("\"intervalMinutes\":15");
		// 历史标题即使未刷新也不能绕过当前标题键和属性范围。
		db.execute("update ont_object_instance set title='old-hidden-title' where id=cast(? as uuid)", id);
		assertThat(http(context, objects + "/" + id + "/detail", null, 200)).doesNotContain("old-hidden-title");
		assertThat(http(context, objects + "/query", query, 200)).doesNotContain("old-hidden-title");
		assertThat(db
			.fetchSingle(
					"""
							select count(*) from sys_menu_operation o join sys_menu_route r on o.menu_id=r.menu_id
							where r.route_path='/object/explorer' and o.permission_code in ('object:sync:read','object:sync:execute')
							""")
			.get(0, Integer.class)).isEqualTo(2);
		db.execute("update ont_object_schedule set next_run=now() where type_id=cast(? as uuid)", type);
		var plans = context.getBean(io.ontoaxis.object.repository.impl.JooqObjectScheduleRepository.class);
		var transactions = context.getBean(io.ontoaxis.object.service.impl.ObjectSyncTransactionService.class);
		var scheduler = new io.ontoaxis.object.config.ObjectSyncScheduler(plans, this.scopeDirectory,
				context.getBean(io.ontoaxis.object.service.ObjectSyncAuthorization.class),
				context.getBean(io.ontoaxis.object.service.impl.ObjectSyncService.class), transactions);
		scheduler.dispatchDuePlan();
		assertThat(http(context, objects + "/schedule", null, 200)).contains("同步成功");
		assertThat(plans.claim()).isEmpty();
		http(context, objects + "/schedule/update", "{\"version\":1,\"release\":1,\"intervalMinutes\":0}", 200);
		verifyObjectChanges(context, type, id, transactions);
		return type;
	}

	/** 直接向短事务交付受控批次，覆盖跨批重复键、取消、缺失及恢复。 */
	private void verifyObjectChanges(AssertableApplicationContext context, String type, String id,
			io.ontoaxis.object.service.impl.ObjectSyncTransactionService transactions) {
		var actor = new AuthenticatedIdentity(ISSUER, "admin", "ontoaxis");
		var db = context.getBean(DSLContext.class);
		var row = java.util.Map.of("rank", "2");
		var duplicate = transactions.begin(actor, type, 1, java.util.UUID.randomUUID().toString(), false, "");
		transactions.stage(actor, duplicate.run(), "rank", List.of(row), 0);
		assertThatThrownBy(() -> transactions.stage(actor, duplicate.run(), "rank", List.of(row), 1))
			.hasMessageContaining("重复主键");
		String cancel = "/api/object/sync/" + type + "/" + duplicate.run().id() + "/cancel";
		assertThat(http(context, cancel, "{}", 200)).contains("CANCELLED");
		assertThat(transactions.commit(actor, duplicate.run(), duplicate.definition(), 1).status())
			.isEqualTo("CANCELLED");
		assertThat(db.fetchCount(org.jooq.impl.DSL.table("ont_object_sync_stage"))).isZero();

		// 模拟人工维护的独立属性和变化的来源值。其它对象此次缺失，下一次全量读取会恢复。
		db.execute("""
				update ont_object_instance set properties=cast(? as jsonb) where id=cast(? as uuid)
				""", "{\"rank\":\"99\",\"manual\":\"confirmed\"}", id);
		var batch = transactions.begin(actor, type, 1, java.util.UUID.randomUUID().toString(), false, "");
		transactions.stage(actor, batch.run(), "rank", List.of(row), 0);
		var changes = transactions.commit(actor, batch.run(), batch.definition(), 1);
		assertThat(changes.updated()).isOne();
		assertThat(changes.missing()).isPositive();
		assertThat(db.fetchSingle(
				"select properties->>'manual',properties->>'rank' from ont_object_instance where id=cast(? as uuid)",
				id)
			.intoArray()).containsExactly("confirmed", "2");
		var restored = context.getBean(io.ontoaxis.object.service.impl.ObjectSyncService.class)
			.syncObjects(actor, type, 1, java.util.UUID.randomUUID().toString(), false, "");
		assertThat(restored.updated()).isEqualTo(changes.missing());
		assertThat(db
			.fetchSingle("select count(*) from ont_object_event where run_id=cast(? as uuid) and kind='RESTORE'",
					restored.id())
			.get(0, Integer.class)).isEqualTo(changes.missing());
	}

	/** 开启真实调度，自动化创建的同类型对象不会递归触发同一条规则。 */
	@Test
	void automationScheduler() {
		withContext(true, null, null, context -> {
			initializeObjectOwner(context);
			new AutomationFixtures(context, this::login).verifyScheduledDelivery();
		}, "ontoaxis.automation.poll-ms=250");
	}

	/** 固定版本效果、事件重放、自动化接管与死信重试。 */
	@Test
	void automationLifecycle() {
		withContext(context -> new AutomationFixtures(context, this::login).verify(initializeObjectOwner(context)));
	}

	/** 在隔离库验证问答、运行指标和建议移交。 */
	@Test
	void agentRunLifecycle() {
		withContext(context -> new AgentRunFixtures(context, this::login).verify(initializeObjectOwner(context)));
	}

	/** 受保护对象的关联、动作、事件与图查询。 */
	@Test
	void objectAccessLifecycle() {
		withContext(context -> ObjectAccessFixtures.verify(context, initializeObjectOwner(context)));
	}

	/**
	 * 受保护对象的人工操作、审批恢复、自动化和个人令牌写入授权。
	 */
	@Test
	void objectWriteLifecycle() {
		withContext(context -> ObjectWriteFixtures.verify(context, initializeObjectOwner(context), this::login));
	}

	/** 行权限、属性脱敏、个人集合及角色撤权。 */
	@Test
	void objectSecurityLifecycle() {
		withContext(context -> ObjectSecurityFixtures.verify(context, initializeObjectOwner(context)));
	}

	/** 个人动作申请、本人确认和审批。 */
	@Test
	void mcpConfirmationLifecycle() {
		withContext(context -> {
			initializeObjectOwner(context);
			McpConfirmationFixtures.verify(context);
		});
	}

	/** 个人与机器凭据的可见工具和 MVC 协议验证。 */
	@Test
	void mcpToolsLifecycle() {
		withContext(context -> {
			initializeObjectOwner(context);
			McpFixtures.verify(context);
		});
	}

	/** AI 函数修订、试跑与发布调用。 */
	@Test
	void aiLogicLifecycle() {
		withContext(context -> {
			initializeObjectOwner(context);
			new AiLogicFixtures(context, this::login).verify();
		});
	}

	/** 个人助手的保存、发布、试用和版本保护。 */
	@Test
	void agentLifecycle() {
		withContext(context -> new AgentFixtures(context, this::login).verify(initializeObjectOwner(context)));
	}

	/** 真实会话与知识授权，外部推理用无网络的测试实现。 */
	@Test
	void aipChatLifecycle() {
		withContext(context -> new ChatFixtures(context, this::login).verify(initializeObjectOwner(context)));
	}

	/** 跨工作稿分支提案与合并回滚。 */
	@Test
	void workflowLineageBranch() {
		withContext(context -> new LineageBranchFixtures(context).verify(initializeObjectOwner(context)));
	}

	/** 覆盖数据接入到数据集的直接引用与权限收缩。 */
	@Test
	void workflowLineage() {
		withContext(context -> LineageFixtures.verify(context, initializeObjectOwner(context)));
	}

	/** 保存查询条件及对象清单，验证两类集合的成员变化。 */
	@Test
	void savedObjectSets() {
		withContext(context -> {
			initializeObjectOwner(context);
			new SavedSetFixtures(context).verify();
		});
	}

	/** 验证词条审核、发布快照、引用和失效过滤。 */
	@Test
	void wikiLifecycle() {
		withContext(context -> {
			initializeObjectOwner(context);
			new WikiFixtures(context).verify();
		});
	}

	/** 应用工作版本、在线发布、函数来源、绑定变更及权限撤销。 */
	@Test
	void workshopLifecycle() {
		withContext(context -> new WorkshopFixtures(context, this::login).verify(initializeObjectOwner(context)));
	}

	/** 时间计划、集合、冷却、多步骤和逐级放行。 */
	@Test
	void automationAdvanced() {
		withContext(context -> new AutomationFixtures(context, this::login).advanced(initializeObjectOwner(context)));
	}

	/** 验证自动化集合绑定、触发时计数与审批后的实时范围。 */
	@Test
	void automationObjectSets() {
		withContext(context -> new AutomationFixtures(context, this::login).objectSets(initializeObjectOwner(context)));
	}

	/** 验证函数草稿、试算、断言、并发发布、调用方和负责人过滤。 */
	@Test
	void logicLifecycle() {
		withContext(context -> new LogicFixtures(context, this::login).verify(initializeObjectOwner(context)));
	}

	/** 验证本体模拟、评估和显式提交的事务边界。 */
	@Test
	void ontologySimulationLifecycle() {
		withContext(
				context -> new OntologySimulationFixtures(context, this::login).verify(initializeObjectOwner(context)));
	}

	/** 在真实事务及权限拦截下执行对象动作、审核及冲突回归。 */
	@Test
	void actionLifecycle() {
		withContext(context -> new ActionFixtures(context, this::login).verify(initializeObjectOwner(context)));
	}

	/** 不启动图库时也能建立、查询、同步和解除关联。 */
	@Test
	void linkLifecycle() {
		withContext(context -> {
			var actor = initializeObjectOwner(context);
			ObjectLinkFixtures.verify(context, actor);
		});
	}

	/** 只在隔离容器执行约束、图写入及重建，禁止连接开发环境中的个人图库。 */
	@Test
	@org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable(named = "ONTOAXIS_TEST_NEO4J", matches = "true")
	void objectGraphLifecycle() {
		var image = DockerImageName
			.parse("neo4j@sha256:0bf0ec1c55ca60ea3841fe33615921909b3dd355cd77c1f37ef121fb7192cc88");
		String password = UUID.randomUUID().toString();
		try (var graph = new org.testcontainers.containers.GenericContainer<>(image)
			.withEnv("NEO4J_AUTH", "neo4j/" + password)
			.withEnv("NEO4J_server_memory_heap_initial__size", "256m")
			.withEnv("NEO4J_server_memory_heap_max__size", "512m")
			.withEnv("NEO4J_server_memory_pagecache_size", "128m")
			.withExposedPorts(7687)
			.waitingFor(org.testcontainers.containers.wait.strategy.Wait.forLogMessage(".*Started\\..*\\n", 1))
			.withStartupTimeout(java.time.Duration.ofMinutes(2))) {
			graph.start();
			withContext(false, null, null,
					context -> ObjectGraphFixtures.verify(context, initializeObjectOwner(context)),
					"ontoaxis.graph.enabled=true", "ontoaxis.graph.username=neo4j",
					"ontoaxis.graph.password=" + password,
					"ontoaxis.graph.uri=bolt://" + graph.getHost() + ":" + graph.getMappedPort(7687));
		}
	}

	/**
	 * 在隔离业务库初始化已授权的对象负责人。
	 * @param context 测试上下文
	 * @return 登录后的可信执行身份
	 */
	private AuthenticatedIdentity initializeObjectOwner(AssertableApplicationContext context) {
		var actor = new AuthenticatedIdentity(ISSUER, "admin", "ontoaxis");
		context.getBean(IdentityInitializationService.class).initializeIfEligible(actor);
		login("admin");
		context.getBean(PermissionCatalogService.class).synchronizeCapabilities();
		return actor;
	}

	/** 只读取本地 Trino 的迁移序号和成功标志，业务元数据均写入隔离测试库。 */
	@Test
	@org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable(named = "ONTOAXIS_TEST_TRINO", matches = "true")
	void pipelineDatasetLifecycle() {
		withContext(false, null, null, context -> {
			var actor = new AuthenticatedIdentity(ISSUER, "admin", "ontoaxis");
			context.getBean(IdentityInitializationService.class).initializeIfEligible(actor);
			login("admin");
			context.getBean(PermissionCatalogService.class).synchronizeCapabilities();
			var sources = context.getBean(io.ontoaxis.dataconnection.service.impl.DataSourceService.class);
			var source = sources.create(actor, "开发库",
					new io.ontoaxis.dataconnection.dto.CatalogDTO("ontoaxis", null, null, null, java.util.Map.of()),
					"结构验证");
			var json = new tools.jackson.databind.json.JsonMapper();
			var table = json
				.readTree(http(context, "/api/dataconnection/data-source/" + source.id() + "/raw-tables/pull", """
						{"schemaName":"public","tableName":"flyway_schema_history","sourceVersion":0}
						""", 200))
				.at("/data/id")
				.asString();
			String flows = "/api/pipeline/flow";
			String draft = """
					{"name":"迁移清洗","description":"验证","version":0,"nodes":[
					 {"id":"src","kind":"SOURCE","x":0,"y":0,"inputs":[],"sourceId":"%s","tableId":"%s","fields":["installed_rank"]},
					 {"id":"filtered","kind":"FILTER","x":200,"y":0,"inputs":["src"],"field":"installed_rank","operator":"GT","value":"0"},
					 {"id":"out","kind":"OUTPUT","x":400,"y":0,"inputs":["filtered"]}]}
					"""
				.formatted(source.id(), table);
			String flow = json.readTree(http(context, flows + "/create", draft, 200)).at("/data/id").asString();
			String path = flows + "/" + flow;
			assertThat(json.readTree(http(context, path + "/detail", null, 200)).at("/data/audit/creatorId").asString())
				.isEqualTo("admin");
			String base = "/api/dataset/definition";
			String deploy = "{\"flowId\":\"" + flow + "\",\"version\":0}";
			assertThat(http(context, path + "/validate-deployment", "{\"version\":0}", 200)).contains("installed_rank");
			assertThat(http(context, base + "/outputs?flowId=" + flow, null, 200)).contains("\"data\":[]");
			var output = json.readTree(http(context, base + "/deploy", deploy, 200)).at("/data/0");
			assertThat(output.get("outputId").asString()).isEqualTo("out");
			String id = output.get("id").asString();
			String target = base + "/" + id;
			assertThat(output.get("name").asString()).isEqualTo("迁移清洗");
			assertThat(output.at("/audit/creatorId").asString()).isEqualTo("admin");
			assertThat(json.readTree(http(context, path + "/detail?release=1", null, 200))
				.at("/data/audit/creatorId")
				.asString()).isEqualTo("admin");
			assertThat(http(context, "/api/system/audit/operation/list?q=" + flow, null, 200)).contains("PIPELINE_FLOW",
					"PUBLISH");
			assertThat(http(context, base + "/outputs?flowId=" + flow, null, 200)).contains(id)
				.doesNotContain("archived");
			assertThat(json.readTree(http(context, base + "/outputs?flowId=" + flow, null, 200))
				.at("/data/0/outputId")
				.asString()).isEqualTo("out");
			http(context, base + "/deploy", deploy, 409);
			assertThat(http(context, path + "/detail?release=1", null, 200)).contains("installed_rank");
			http(context, "/api/dataconnection/data-source/" + source.id() + "/raw-tables/" + table + "/delete",
					"{\"version\":0}", 409);
			http(context, path + "/issues", null, 200);
			assertThat(http(context, target + "/detail", null, 200)).contains("installed_rank")
				.doesNotContain(flow, source.id(), table, "SELECT ");
			String plan = http(context, target + "/logic", null, 200);
			assertThat(plan).contains("installed_rank", "?").doesNotContain("credentials", "parameters");
			String definition = """
					{"name":"迁移清洗","category":"测试","description":"回归","grain":"一次迁移","flowId":"%s","release":1,"version":0,
					 "fields":[{"name":"installed_rank","meaning":"迁移序号","unit":"","timeBasis":"","unique":true,"required":true}]}
					"""
				.formatted(flow);
			assertThat(http(context, base + "/list", null, 200)).contains(id);
			http(context, target + "/update", definition.replace("回归", "第二版"), 200);
			http(context, target + "/update", definition, 409);
			http(context, target + "/update",
					definition.replace("\"version\":0", "\"version\":1").replace("\"release\":1", "\"release\":2"),
					409);
			String updated = draft.replace("\"version\":0", "\"version\":1")
				.replace("\"kind\":\"OUTPUT\"", "\"kind\":\"OUTPUT\",\"label\":\"迁移记录\"");
			http(context, path + "/update", updated, 200);
			assertThat(json.readTree(http(context, target + "/detail", null, 200)).at("/data/revision").asLong())
				.isEqualTo(2);
			assertThat(http(context, base + "/deploy", deploy.replace("\"version\":0", "\"version\":2"), 200))
				.contains(id, "迁移记录");
			var detail = json.readTree(http(context, target + "/logic", null, 200)).get("data");
			assertThat(detail.get("revision").asLong()).isEqualTo(3);
			assertThat(detail.at("/fields/0/meaning").asString()).isEqualTo("迁移序号");
			assertThat(detail.at("/plan/release").asLong()).isEqualTo(2);
			// 不兼容输出导致整次部署回滚，原管道版本及数据集定义继续有效。
			String incompatible = updated.replace("\"version\":1", "\"version\":3")
				.replace("installed_rank", "success")
				.replace("\"GT\"", "\"EQ\"")
				.replace("\"value\":\"0\"", "\"value\":\"true\"");
			http(context, path + "/update", incompatible, 200);
			http(context, base + "/deploy", deploy.replace("\"version\":0", "\"version\":4"), 409);
			assertThat(json.readTree(http(context, path + "/detail", null, 200)).at("/data/publishedVersion").asLong())
				.isEqualTo(2);
			assertThat(json.readTree(http(context, target + "/detail", null, 200)).at("/data/revision").asLong())
				.isEqualTo(3);
			String query = """
					{"revision":1,"field":"installed_rank","value":"1","limit":2,"requestId":"%s","retryOf":""}
					""".formatted(java.util.UUID.randomUUID());
			assertThat(json.readTree(http(context, target + "/preview", query, 200)).at("/data/rows/0/0").asString())
				.isEqualTo("1");
			http(context, target + "/preview", query, 409);
			String sorted = query.replaceFirst("[0-9a-f-]{36}", java.util.UUID.randomUUID().toString())
				.replace("\"limit\":2",
						"\"limit\":2,\"exclude\":true,\"sortField\":\"installed_rank\",\"sortDirection\":\"ASC\"");
			assertThat(json.readTree(http(context, target + "/preview", sorted, 200)).at("/data/rows/0/0").asString())
				.isEqualTo("2");
			http(context, target + "/preview", sorted.replace("ASC", "UNKNOWN"), 422);
			http(context, target + "/preview", sorted.replace("installed_rank", "undefined_field"), 422);
			var datasets = context.getBean(io.ontoaxis.dataset.service.DatasetService.class);
			String qualityPath = target + "/quality";
			String limits = """
					{"revision":1,"version":0,"minimumRows":10,"maximumRows":0,"changePercent":0}
					""";
			http(context, qualityPath, limits, 200);
			http(context, qualityPath, limits, 409);
			var quality = context.getBean(io.ontoaxis.core.service.DatasetPublicationReader.class);
			assertThat(quality.qualityHead(actor, id)).isZero();
			String rules = "/api/automation/rule";
			String qualityRule = """
					{"version":0,"definition":{"name":"检查异常","description":"","triggerType":"DATASET",
					 "sourceId":"%s","eventKind":"QUALITY","matchMode":"EVERY","field":"","operator":"ALWAYS","expected":"",
					 "functionId":"","functionRelease":0,"inputs":{},"requireTrue":false,
					 "actionId":"","actionVersion":0,"parameters":{},"notification":"请核对异常报告"}}
					"""
				.formatted(id);
			String subscription = rules + "/"
					+ json.readTree(http(context, rules + "/create", qualityRule, 200))
						.at("/data/summary/id")
						.asString();
			http(context, subscription + "/publish", "{\"version\":1}", 200);
			var batches = new java.util.ArrayList<Integer>();
			var report = datasets.readBatches(actor, id, new io.ontoaxis.dataset.dto.DatasetQueryDTO(1, "", "", 5,
					java.util.UUID.randomUUID().toString(), ""), 2, rows -> batches.add(rows.size()));
			assertThat(batches).containsExactly(2, 2, 1);
			assertThat(report.complete()).isFalse();
			assertThat(report.rowCount()).isEqualTo(5);
			var filtered = datasets.readBatches(actor, id,
					new io.ontoaxis.dataset.dto.DatasetQueryDTO(1, "installed_rank", "1", 5,
							java.util.UUID.randomUUID().toString(), ""),
					2, rows -> assertThat(rows).containsExactly(List.of("1")));
			assertThat(filtered.complete()).isTrue();
			assertThat(filtered.rowCount()).isOne();
			var reports = json.readTree(http(context, qualityPath + "?revision=1", null, 200)).at("/data/reports");
			assertThat(reports.size()).isEqualTo(2);
			assertThat(reports.at("/0/status").asString()).isEqualTo("PASSED");
			assertThat(reports.at("/1/status").asString()).isEqualTo("FAILED");
			assertThat(quality.qualityHead(actor, id)).isOne();
			assertThat(quality.qualityEvent(actor, id, 1).rowCount()).isEqualTo(5);
			var dispatcher = context.getBean(io.ontoaxis.automation.service.AutomationService.class);
			dispatcher.dispatch();
			dispatcher.dispatch();
			var delivered = json.readTree(http(context, subscription + "/runs", null, 200)).get("data");
			assertThat(delivered.get("total").asLong()).isOne();
			assertThat(delivered.at("/items/0/status").asString()).isEqualTo("SUCCEEDED");
			assertThat(delivered.at("/items/0/kind").asString()).isEqualTo("QUALITY");
			assertThat(delivered.at("/items/0/eventId").asString())
				.isEqualTo(quality.qualityEvent(actor, id, 1).runId());
			http(context, subscription + "/disable", "{\"version\":2}", 200);
			// 管道在数据集筛选前标记重复。只选一条迁移记录也不能绕开上游唯一性门禁。
			String checkedDraft = """
					{"name":"迁移状态检查","description":"质量范围","version":0,"nodes":[
					 {"id":"src","kind":"SOURCE","x":0,"y":0,"inputs":[],"sourceId":"%s","tableId":"%s","fields":["installed_rank","success"]},
					 {"id":"gate","kind":"QUALITY","x":200,"y":0,"inputs":["src"],"field":"success","operator":"UNIQUE","value":"REJECT"},
					 {"id":"out","kind":"OUTPUT","x":400,"y":0,"inputs":["gate"]}]}
					"""
				.formatted(source.id(), table);
			String checkedFlow = json.readTree(http(context, flows + "/create", checkedDraft, 200))
				.at("/data/id")
				.asString();
			String checkedOutput = json
				.readTree(http(context, base + "/deploy", deploy.replace(flow, checkedFlow), 200))
				.at("/data/0/id")
				.asString();
			var pipelines = context.getBean(io.ontoaxis.pipeline.service.PipelineService.class);
			var checkedPlan = context.getBean(io.ontoaxis.dataset.service.impl.DatasetCatalogService.class)
				.detail(actor, checkedOutput, 1)
				.definition()
				.plan();
			assertThatThrownBy(() -> pipelines.execute(actor, checkedPlan, "installed_rank", "1", 2))
				.hasMessageContaining("质量门禁未通过");
			http(context, target + "/export",
					query.replaceFirst("[0-9a-f-]{36}", java.util.UUID.randomUUID().toString()), 200);
			verifyObjectMapping(context, id);
			verifyPipelineOutputs(context, source.id(), table);
			http(context, flows + "/" + checkedFlow + "/delete", "{\"version\":1}", 200);
			http(context, flows + "/" + checkedFlow + "/detail", null, 404);
			http(context, flows + "/" + checkedFlow + "/detail?release=1", null, 404);
			http(context, flows + "/" + checkedFlow + "/preview?release=1&outputId=out", "{}", 404);
			http(context, path + "/delete", "{\"version\":4}", 200);
			http(context, target + "/preview",
					query.replaceFirst("[0-9a-f-]{36}", java.util.UUID.randomUUID().toString()), 200);
			assertThat(http(context, base + "/" + checkedOutput + "/logic", null, 200)).contains(checkedFlow);
			http(context, base + "/" + checkedOutput + "/delete", "{\"version\":1}", 409);
			http(context, base + "/" + checkedOutput + "/delete", "{\"version\":0}", 200);
			http(context, base + "/" + checkedOutput + "/detail", null, 404);
			assertThat(http(context, base + "/list", null, 200)).doesNotContain(checkedOutput);
			checkDatasetConcurrency(context, actor, id);
			String instanceType = verifyObjectExplorer(context, id);
			String linkDraft = """
					{"name":"迁移关联","description":"同步关系数据集","version":0,"nodes":[
					 {"id":"src","kind":"SOURCE","x":0,"y":0,"inputs":[],"sourceId":"%s","tableId":"%s","fields":["installed_rank"]},
					 {"id":"copy","kind":"TRANSFORM","inputs":["src"],"x":200,"y":0,
					  "steps":[{"kind":"DERIVE","target":"target","expression":{"op":"COLUMN","value":"installed_rank"}}]},
					 {"id":"out","kind":"OUTPUT","x":400,"y":0,"inputs":["copy"]}]}
					"""
				.formatted(source.id(), table);
			String linkFlow = json.readTree(http(context, flows + "/create", linkDraft, 200)).at("/data/id").asString();
			String linkOutput = json.readTree(http(context, base + "/deploy", deploy.replace(flow, linkFlow), 200))
				.at("/data/0/id")
				.asString();
			ObjectLinkFixtures.verifyDataset(context, linkOutput, instanceType);
			sources.switchEnabled(actor, source.id(), false, 0);
			String sync = "/api/object/sync/" + instanceType;
			String runBody = """
					{"release":1,"runId":"%s","preview":false,"retryOf":""}
					""".formatted(java.util.UUID.randomUUID());
			assertThat(http(context, sync + "/run", runBody, 200)).contains("FAILED");
			assertThat(http(context, sync + "/list", null, 200)).contains("FAILED", "SUCCEEDED");
			assertThat(context.getBean(DSLContext.class).fetchCount(org.jooq.impl.DSL.table("ont_object_sync_stage")))
				.isZero();
			assertThat(context.getBean(DSLContext.class).fetchCount(org.jooq.impl.DSL.table("ont_object_instance")))
				.isPositive();
			String failedRun = java.util.UUID.randomUUID().toString();
			http(context, target + "/preview", query.replaceFirst("[0-9a-f-]{36}", failedRun), 409);
			String changedScope = query.replaceFirst("[0-9a-f-]{36}", java.util.UUID.randomUUID().toString())
				.replace("\"retryOf\":\"\"", "\"retryOf\":\"" + failedRun + "\"")
				.replace("\"value\":\"1\"", "\"value\":\"2\"");
			assertThat(http(context, target + "/preview", changedScope, 409)).contains("仅可重试同一读取范围");
			assertThat(http(context, target + "/runs", null, 200)).contains("FAILED", "SUCCEEDED",
					"\"creatorId\":\"admin\"");
			assertThat(http(context, target + "/detail?revision=2", null, 200)).contains("第二版");
			assertThatThrownBy(() -> context.getBean(io.ontoaxis.dataset.service.impl.DatasetCatalogService.class)
				.detail(new AuthenticatedIdentity(ISSUER, "foreign", "other"), id, 1)).hasMessageContaining("不存在");
			var role = context.getBean(RoleManagementService.class)
				.createRole("query_without_source", "无来源执行权", true, BusinessWriteFixtures.metadata());
			context.getBean(RolePermissionService.class)
				.grantRolePermissions(role.id(),
						List.of("dataset:definition:read", "dataset:definition:execute", "object:type:read",
								"object:type:execute", "object:type:create", "pipeline:flow:read",
								"dataconnection:data-source:read"),
						BusinessWriteFixtures.metadata());
			context.getBean(IdentityDirectoryService.class)
				.syncVerifiedIdentity(new AuthenticatedIdentity(ISSUER, "viewer", "viewer"));
			context.getBean(RoleMemberService.class)
				.assignRoleMembers(role.id(), ISSUER, List.of("viewer"), BusinessWriteFixtures.metadata());
			login("viewer");
			http(context, base + "/deploy", deploy, 403);
			http(context, "/api/object/instance/types", null, 403);
			http(context, sync + "/run", runBody, 403);
			http(context, target + "/delete", "{\"version\":3}", 403);
			assertThat(http(context, base + "/list", null, 200)).doesNotContain(id);
			http(context, target + "/preview", query, 403);
			http(context, "/api/object/type/preview", objectDefinition(id), 403);
			http(context, "/api/object/type/create", objectDefinition(id), 403);
			http(context, "/api/object/type/standalone/create", objectDefinition(""), 200);
		}, "ontoaxis.data-read.max-rows=125000", "ontoaxis.data-read.batch-size=7");
	}

	/** 用同一记录验证嵌套函数、参数引用、拆分、重复行保留及多输出的原子性。 */
	private void verifyPipelineOutputs(AssertableApplicationContext context, String source, String table) {
		var json = new tools.jackson.databind.json.JsonMapper();
		String flows = "/api/pipeline/flow";
		String datasets = "/api/dataset/definition";
		String nodes = """
				[
				  {"id":"s","kind":"SOURCE","inputs":[],"x":0,"y":0,"sourceId":"%s","tableId":"%s","fields":["installed_rank"]},
				  {"id":"t","kind":"TRANSFORM","inputs":["s"],"x":100,"y":0,
				   "parameters":[{"name":"序号","type":"NUMBER","value":"1"}],
				   "steps":[{"kind":"DERIVE","target":"tag","expression":{"op":"UPPER","args":[{"op":"TRIM","args":[{"op":"STRING","value":" ok "}]}]}}]},
				  {"id":"b","kind":"SPLIT","inputs":["t"],"x":200,"y":0,
				   "steps":[{"kind":"FILTER","expression":{"op":"EQ","args":[{"op":"COLUMN","value":"installed_rank"},{"op":"PARAMETER","value":"序号"}]}}]},
				  {"id":"copy","kind":"TRANSFORM","inputs":["b:true"],"x":300,"y":0,
				   "steps":[{"kind":"SELECT","fields":["tag","installed_rank"]}]},
				  {"id":"u","kind":"UNION","inputs":["b:true","copy"],"x":400,"y":0},
				  {"id":"a","kind":"OUTPUT","inputs":["u"],"x":500,"y":0,"label":"匹配记录"},
				  {"id":"z","kind":"OUTPUT","inputs":["b:false"],"x":500,"y":100,"label":"其他记录"}
				]
				"""
			.formatted(source, table);
		String body = "{\"name\":\"分支验证\",\"description\":\"\",\"version\":0,\"nodes\":" + nodes + "}";
		String id = json.readTree(http(context, flows + "/create", body, 200)).at("/data/id").asString();
		String path = flows + "/" + id;
		String deploy = "{\"flowId\":\"" + id + "\",\"version\":0}";
		assertThat(http(context, path + "/detail", null, 200)).contains("序号", "b:false", "TRIM");
		var check = json.readTree(http(context, path + "/validate-deployment", "{\"version\":0}", 200));
		assertThat(check.at("/data").size()).isEqualTo(2);
		var deployed = json.readTree(http(context, datasets + "/deploy", deploy, 200)).get("data");
		assertThat(deployed.size()).isEqualTo(2);
		assertThat(deployed.at("/0/outputId").asString()).isEqualTo("a");
		assertThat(deployed.at("/1/outputId").asString()).isEqualTo("z");
		String first = deployed.at("/0/id").asString();
		String outputs = datasets + "/outputs?flowId=" + id;
		assertThat(http(context, outputs, null, 200)).contains(first, "其他记录", "匹配记录", "\"outputId\":\"a\"");
		assertThat(http(context, datasets + "/list", null, 200)).doesNotContain("\"outputId\":\"a\"");
		assertThat(http(context, datasets + "/" + first + "/detail", null, 200)).doesNotContain("\"outputId\":\"a\"");
		String preview = path + "/preview?release=1&outputId=";
		var rows = json.readTree(http(context, preview + "a", "{}", 200)).at("/data/rows");
		assertThat(rows.size()).isEqualTo(2);
		assertThat(rows.get(0)).isEqualTo(rows.get(1));
		assertThat(rows.at("/0/1").asString()).isEqualTo("OK");
		var rest = json.readTree(http(context, preview + "z", "{}", 200)).at("/data/rows");
		assertThat(rest.size()).isPositive();
		for (var row : rest)
			assertThat(row.get(0).asString()).isNotEqualTo("1");
		String request = """
				{"revision":1,"field":"","value":"","limit":5,"requestId":"%s","retryOf":""}
				""".formatted(java.util.UUID.randomUUID());
		assertThat(json.readTree(http(context, datasets + "/" + first + "/preview", request, 200)).at("/data/rows"))
			.isEqualTo(rows);
		// 第二个输出丢字段，第一项的改名和本次发布都必须撤销。
		String update = body.replace("\"version\":0", "\"version\":1").replace("匹配记录", "第一组");
		String invalid = update.replace("\"id\":\"z\"", """
				"id":"drop","kind":"SELECT","inputs":["b:false"],"fields":["installed_rank"],"x":450,"y":100},
				{"id":"z"
				""")
			.replace("\"kind\":\"OUTPUT\",\"inputs\":[\"b:false\"]", "\"kind\":\"OUTPUT\",\"inputs\":[\"drop\"]");
		http(context, path + "/update", invalid, 200);
		http(context, datasets + "/deploy", deploy.replace("\"version\":0", "\"version\":2"), 409);
		assertThat(http(context, outputs, null, 200)).contains(first, "匹配记录").doesNotContain("第一组");
		http(context, path + "/update", update.replace("\"version\":1", "\"version\":2"), 200);
		assertThat(http(context, datasets + "/deploy", deploy.replace("\"version\":0", "\"version\":3"), 200))
			.contains(first, "第一组");
		assertThat(json.readTree(http(context, preview + "a", "{}", 200)).at("/data/rows")).isEqualTo(rows);
		var current = json.readTree(http(context, outputs, null, 200)).get("data");
		var other = current.get(0).get("id").asString().equals(first) ? current.get(1) : current.get(0);
		var single = (tools.jackson.databind.node.ObjectNode) json.readTree(update);
		single.put("version", 4);
		((tools.jackson.databind.node.ArrayNode) single.get("nodes")).remove(6);
		http(context, path + "/update", single.toString(), 200);
		http(context, datasets + "/deploy", deploy.replace("\"version\":0", "\"version\":5"), 200);
		assertThat(http(context, outputs, null, 200)).contains(first).doesNotContain("其他记录");
		assertThat(http(context, datasets + "/" + other.get("id").asString() + "/detail", null, 200)).contains("其他记录");
		assertThat(http(context, preview + "z", "{}", 200)).contains("installed_rank");
	}

	/** 两个发布者竞争同一目录版本，只应产生一个新定义，取消交付不能推进版本或返回成功。 */
	private void checkDatasetConcurrency(AssertableApplicationContext context, AuthenticatedIdentity actor, String id) {
		var catalog = context.getBean(io.ontoaxis.dataset.service.impl.DatasetCatalogService.class);
		var publications = context.getBean(io.ontoaxis.dataset.service.impl.DatasetPublicationService.class);
		var current = catalog.detail(actor, id, 0);
		var start = new java.util.concurrent.CyclicBarrier(2);
		try (var executor = Executors.newFixedThreadPool(2)) {
			var attempts = List.of(1, 2).stream().map(index -> CompletableFuture.supplyAsync(() -> {
				try {
					start.await(5, java.util.concurrent.TimeUnit.SECONDS);
					publications.update(actor, id, current.summary().version(), current.definition());
					return 200;
				}
				catch (io.ontoaxis.core.exception.BusinessException exception) {
					return exception.status();
				}
				catch (Exception exception) {
					throw new IllegalStateException(exception);
				}
			}, executor)).toList();
			assertThat(attempts.stream().map(CompletableFuture::join)).containsExactlyInAnyOrder(200, 409);
			var datasets = context.getBean(io.ontoaxis.dataset.service.impl.DefaultDatasetService.class);
			String run = java.util.UUID.randomUUID().toString();
			var query = new io.ontoaxis.dataset.dto.DatasetQueryDTO(1, "", "", 5, run, "");
			var entered = new CompletableFuture<Void>();
			var interrupted = new CompletableFuture<Void>();
			var read = CompletableFuture.supplyAsync(() -> datasets.readBatches(actor, id, query, 2, rows -> {
				entered.complete(null);
				try {
					new CountDownLatch(1).await(15, java.util.concurrent.TimeUnit.SECONDS);
				}
				catch (InterruptedException cancelled) {
					interrupted.complete(null);
					throw new io.ontoaxis.core.exception.BusinessException(409, "QUERY_CANCELLED", "读取已取消", cancelled);
				}
			}), executor);
			entered.orTimeout(15, java.util.concurrent.TimeUnit.SECONDS).join();
			assertThatThrownBy(() -> catalog.delete(actor, id, catalog.detail(actor, id, 0).summary().version()))
				.hasMessageContaining("正在执行");
			assertThat(datasets.cancel(actor, id, run)).isTrue();
			assertThatThrownBy(read::join).hasRootCauseMessage("本次数据集读取已取消");
			interrupted.orTimeout(5, java.util.concurrent.TimeUnit.SECONDS).join();
			assertThat(catalog.runs(actor, id)).anyMatch(r -> run.equals(r.id()) && "CANCELLED".equals(r.status()));
			assertThat(catalog.detail(actor, id, 0).versions()).hasSize(4);
		}
	}

	/** 通过本地只读目录验证原始表流程，登记和删除仅写入隔离的应用测试库。 */
	@Test
	@org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable(named = "ONTOAXIS_TEST_TRINO", matches = "true")
	void rawTableTrinoLifecycle() {
		withContext(context -> {
			var actor = new AuthenticatedIdentity(ISSUER, "admin", "ontoaxis");
			context.getBean(IdentityInitializationService.class).initializeIfEligible(actor);
			login("admin");
			context.getBean(PermissionCatalogService.class).synchronizeCapabilities();
			var catalog = new io.ontoaxis.dataconnection.dto.CatalogDTO("ontoaxis", null, null, null,
					java.util.Map.of());
			var source = context.getBean(io.ontoaxis.dataconnection.service.impl.DataSourceService.class)
				.create(actor, "开发库", catalog, "结构验证");
			verifyRawTablePull(context, actor, "/api/dataconnection/data-source/" + source.id());
		});
	}

	/** 对预配置和动态目录执行相同的结构登记、冲突检测和删除验证。 */
	private void verifyRawTablePull(AssertableApplicationContext context, AuthenticatedIdentity actor, String path) {
		var json = new tools.jackson.databind.json.JsonMapper();
		String base = path + "/raw-tables";
		String sourceId = path.substring(path.lastIndexOf('/') + 1);
		assertThat(http(context, path + "/detail", null, 200)).contains("开发库").doesNotContain("password", "username");
		assertThat(http(context, path + "/history?category=CHANGE", null, 200)).contains("创建数据源");
		http(context, path + "/history?category=UNKNOWN", null, 400);
		http(context, path + "/check", "{}", 200);
		assertThat(http(context, path + "/history?category=HEALTH", null, 200)).contains("可访问")
			.doesNotContain("password", "username");
		var names = json.readTree(http(context, path + "/metadata?schema=public", null, 200)).get("data");
		String table = names.get(0).get("name").asString();
		var input = new java.util.HashMap<String, Object>();
		input.put("sourceVersion", 0);
		input.put("schemaName", "public");
		input.put("tableName", table);
		var first = json.readTree(http(context, base + "/pull", json.writeValueAsString(input), 200)).get("data");
		String id = first.get("id").asString();
		String managed = "/api/dataconnection/raw-table/list?sourceId=" + sourceId;
		assertThat(http(context, managed, null, 200)).contains(id, table);
		assertThat(json.readTree(http(context, base + "/names?schema=public", null, 200)).at("/data/0").asString())
			.isEqualTo(table);
		assertThat(first.get("tableName").asString()).isEqualTo(table);
		assertThat(first.get("fieldCount").asInt()).isPositive();
		assertThat(first.get("fingerprint").asString()).matches("[0-9a-f]{64}");
		assertThat(first.get("version").asLong()).isZero();
		String fields = http(context, base + "/" + id + "/fields", null, 200);
		assertThat(json.readTree(fields).get("data").size()).isEqualTo(first.get("fieldCount").asInt());
		assertThat(json.readTree(http(context, base + "/list?query=public", null, 200)).at("/data/total").asLong())
			.isOne();
		assertThat(http(context, base + "/list?query=absent_raw_table_9c799", null, 200)).doesNotContain(id);
		http(context, base + "/pull", json.writeValueAsString(input), 409);
		input.put("id", id);
		input.put("version", 0);
		input.put("tableName", "other_table");
		http(context, base + "/pull", json.writeValueAsString(input), 409);
		input.put("tableName", table);
		input.put("sourceVersion", 1);
		http(context, base + "/pull", json.writeValueAsString(input), 409);
		input.put("sourceVersion", 0);
		var service = context.getBean(io.ontoaxis.dataconnection.service.impl.RawTableService.class);
		var other = new AuthenticatedIdentity(ISSUER, "other", "other");
		assertThatThrownBy(() -> service.fields(other, sourceId, id)).hasMessageContaining("不存在");
		assertThatThrownBy(() -> service.delete(other, sourceId, id, 0)).hasMessageContaining("不存在");
		var request = new io.ontoaxis.dataconnection.dto.RawTablePullDTO("public", table, 0, id, 0L);
		assertThatThrownBy(() -> service.save(actor, sourceId, request, java.util.List.of()))
			.hasMessageContaining("没有可访问的字段");
		assertThat(http(context, base + "/" + id + "/fields", null, 200)).isEqualTo(fields);
		var synced = json.readTree(http(context, base + "/pull", json.writeValueAsString(input), 200)).get("data");
		assertThat(synced.get("id").asString()).isEqualTo(id);
		assertThat(synced.get("fingerprint")).isEqualTo(first.get("fingerprint"));
		assertThat(synced.get("version").asLong()).isOne();
		http(context, base + "/pull", json.writeValueAsString(input), 409);
		http(context, base + "/" + id + "/delete", "{}", 400);
		http(context, base + "/" + id + "/delete", "{\"version\":0}", 409);
		http(context, base + "/" + id + "/delete", "{\"version\":1}", 200);
		String log = http(context, path + "/history?category=TABLE", null, 200);
		assertThat(log).contains("拉取原始表", "同步结构", "删除登记", "结构未变化").doesNotContain("password", "username");
		assertThat(json.readTree(log).at("/data/total").asInt()).isEqualTo(3);
		http(context, base + "/" + id + "/fields", null, 404);
		assertThat(http(context, base + "/list", null, 200)).doesNotContain(id);
		assertThat(json.readTree(http(context, managed, null, 200)).at("/data/total").asInt()).isZero();
		assertThat(context.getBean(io.ontoaxis.dataconnection.service.impl.DynamicCatalogService.class)
			.metadata(actor, sourceId, "public", table)).hasSize(first.get("fieldCount").asInt());
	}

	/** 跨来源查看本地登记，搜索、过滤、分页和计数都限定在负责人范围。 */
	@Test
	void rawTableManagement() {
		withContext(context -> {
			var actor = new AuthenticatedIdentity(ISSUER, "admin", "ontoaxis");
			context.getBean(IdentityInitializationService.class).initializeIfEligible(actor);
			login("admin");
			context.getBean(PermissionCatalogService.class).synchronizeCapabilities();
			var sources = context.getBean(io.ontoaxis.dataconnection.service.impl.DataSourceService.class);
			var tables = context.getBean(io.ontoaxis.dataconnection.service.impl.RawTableService.class);
			var erp = new io.ontoaxis.dataconnection.dto.CatalogDTO("erp", null, null, null, java.util.Map.of());
			var other = new AuthenticatedIdentity(ISSUER, "another", "another");
			var mine = sources.create(actor, "Buyer", erp, "采购");
			var archived = sources.create(actor, "归档",
					new io.ontoaxis.dataconnection.dto.CatalogDTO("archive", null, null, null, java.util.Map.of()),
					"历史");
			var theirs = sources.create(other, "other-owner", erp, "另一用户");
			var input = new io.ontoaxis.dataconnection.dto.RawTablePullDTO("public", "order_items", 0, null, null);
			var fields = List.of(new io.ontoaxis.dataconnection.dto.SourceMetadataDTO("private_field", "bigint"));
			var saved = tables.save(actor, mine.id(), input, fields);
			tables.save(actor, archived.id(), input, fields);
			tables.save(other, theirs.id(), input, fields);
			sources.switchEnabled(actor, mine.id(), false, 0);
			assertThat(http(context, "/api/dataconnection/data-source/list?databaseOnly=true", null, 200))
				.contains(mine.id(), archived.id())
				.doesNotContain(theirs.id());

			String url = "/api/dataconnection/raw-table/list";
			var json = new tools.jackson.databind.json.JsonMapper();
			var first = json.readTree(http(context, url + "?page=1&pageSize=1", null, 200)).get("data");
			var second = json.readTree(http(context, url + "?page=2&pageSize=1", null, 200)).get("data");
			assertThat(first.get("total").asInt()).isEqualTo(2);
			assertThat(first.get("items").size()).isOne();
			assertThat(List.of(first.at("/items/0/sourceId").asString(), second.at("/items/0/sourceId").asString()))
				.containsExactlyInAnyOrder(mine.id(), archived.id());
			String filtered = http(context, url + "?query=buyer", null, 200);
			assertThat(filtered).doesNotContain("private_field", "catalog", "credentials", "pg:5432", theirs.id());
			var row = json.readTree(filtered).at("/data/items/0");
			assertThat(row.get("id").asString()).isEqualTo(saved.id());
			assertThat(row.get("fingerprint").asString()).isEqualTo(saved.fingerprint());
			assertThat(row.get("sourceName").asString()).isEqualTo("Buyer");
			assertThat(row.get("sourceVersion").asLong()).isOne();
			assertThat(row.get("sourceEnabled").asBoolean()).isFalse();
			assertThat(row.get("connector").asString()).isEqualTo("postgresql");
			assertThat(http(context, url + "?query=PUBLIC&sourceId=" + mine.id(), null, 200)).contains(saved.id())
				.doesNotContain(archived.id());
			assertThat(json.readTree(http(context, url + "?query=ITEMS", null, 200)).at("/data/total").asInt())
				.isEqualTo(2);
			assertThat(
					json.readTree(http(context, url + "?sourceId=" + theirs.id(), null, 200)).at("/data/total").asInt())
				.isZero();
			http(context, url + "?sourceId=bad-id", null, 400);
			http(context, url + "?page=0", null, 400);
			tables.delete(actor, mine.id(), saved.id(), saved.version());
			assertThat(http(context, url, null, 200)).doesNotContain(saved.id()).contains(archived.id());
			login("another");
			http(context, url, null, 403);
		});
	}

	/** 验证动态类型、目标限制、旧目录归属、版本冲突与停用门禁。 */
	@Test
	void dataSourceLifecycle() {
		withContext(context -> {
			var actor = new AuthenticatedIdentity(ISSUER, "admin", "ontoaxis");
			context.getBean(IdentityInitializationService.class).initializeIfEligible(actor);
			login("admin");
			context.getBean(PermissionCatalogService.class).synchronizeCapabilities();
			String base = "/api/dataconnection/data-source";
			String probe = "{\"connector\":\"postgresql\",\"host\":\"127.0.0.1\",\"port\":5432,\"database\":\"orders\",\"username\":\"buyer\",\"password\":\"dummy\"}";
			var types = http(context, base + "/types", null, 200);
			assertThat(types).contains("PostgreSQL", "MySQL", "5432", "3306", "Oracle", "SQL Server", "ClickHouse")
				.doesNotContain("catalog:erp", "pg:5432");
			assertThat(types).contains("statement_timeout", "characterEncoding", "connectionTimeZone");
			http(context, base + "/test", probe, 422);
			String allowed = probe.replace("127.0.0.1", "postgresql");
			http(context, base + "/test", allowed.replace("}",
					",\"parameters\":{\"preferQueryMode\":\"simple\",\"PREFERQUERYMODE\":\"extended\"}}"), 400);
			http(context, base + "/test", allowed.replace("}", ",\"parameters\":{\"new.option\":\"x&user=other\"}}"),
					400);
			http(context, base + "/test", allowed.replace("}", ",\"parameters\":{\"password\":\"x\"}}"), 400);
			http(context, base + "/test", allowed.replace("}", ",\"parameters\":{\"statement_timeout\":\"NaN\"}}"),
					400);
			http(context, base + "/test", probe.replace("127.0.0.1", "postgresql?ssl=false"), 422);
			http(context, base + "/test", probe.replace("postgresql", "system"), 400);
			http(context, base + "/test", probe.replace("dummy", ""), 400);
			http(context, base + "/test", probe.replace("127.0.0.1", "postgresql").replace("orders", "orders?param"),
					400);
			http(context, base + "/create", "{\"name\":\"业务\",\"purpose\":\"日结\",\"connection\":" + probe + "}", 422);
			http(context, base + "/create", "{\"name\":\"业务\",\"purpose\":\"日结\",\"catalog\":\"erp\"}", 400);
			var service = context.getBean(io.ontoaxis.dataconnection.service.impl.DataSourceService.class);
			var id = service.create(actor, "订单",
					new io.ontoaxis.dataconnection.dto.CatalogDTO("erp", null, null, null, java.util.Map.of()), "日结")
				.id();
			assertThat(http(context, base + "/list?query=erp", null, 200)).contains(id, "pg:5432/erp", "postgresql");
			var other = new AuthenticatedIdentity(ISSUER, "other", "other");
			assertThat(service.list(other, "", false, 1, 20).total()).isZero();
			assertThatThrownBy(() -> service.editableCatalog(other, id, 0, "postgresql")).hasMessageContaining("不存在");
			assertThatThrownBy(() -> service.editableCatalog(actor, id, 0, "mysql")).hasMessageContaining("不能更换");
			assertThatThrownBy(() -> service.activeCatalog(other, id)).hasMessageContaining("不存在");
			assertThatThrownBy(() -> service.switchEnabled(other, id, false, 0)).hasMessageContaining("不存在");
			String path = base + "/" + id;
			var raw = context.getBean(io.ontoaxis.dataconnection.service.impl.RawTableService.class);
			var table = raw.save(actor, id,
					new io.ontoaxis.dataconnection.dto.RawTablePullDTO("public", "items", 0, null, null),
					List.of(new io.ontoaxis.dataconnection.dto.SourceMetadataDTO("item_id", "bigint")));
			var sync = new io.ontoaxis.dataconnection.dto.RawTablePullDTO("public", "items", 0, table.id(), 0L);
			try (var executor = Executors.newFixedThreadPool(2)) {
				var start = new CompletableFuture<Void>();
				var tasks = List.of("code_a", "code_b").stream().map(column -> start.thenApplyAsync(ignored -> {
					try {
						raw.save(actor, id, sync,
								List.of(new io.ontoaxis.dataconnection.dto.SourceMetadataDTO(column, "bigint")));
						return 200;
					}
					catch (io.ontoaxis.core.exception.BusinessException ex) {
						return ex.status();
					}
					catch (org.springframework.dao.OptimisticLockingFailureException ex) {
						return 409;
					}
				}, executor)).toList();
				start.complete(null);
				assertThat(tasks.stream().map(CompletableFuture::join).toList()).containsExactlyInAnyOrder(200, 409);
			}
			http(context, path + "/update", "{\"name\":\"采购订单\",\"purpose\":\"结算\",\"version\":0}", 200);
			http(context, path + "/switch", "{\"enabled\":false,\"version\":0}", 409);
			http(context, path + "/switch", "{\"enabled\":false,\"version\":1}", 200);
			http(context, path + "/metadata", null, 409);
			assertThat(http(context, path + "/history?category=TABLE", null, 200)).contains("新增 1，移除 1，类型变化 0");
			assertThat(http(context, path + "/raw-tables/list", null, 200)).contains(table.id(), "items");
			assertThat(http(context, path + "/raw-tables/" + table.id() + "/fields", null, 200)).contains("code_",
					"bigint");
			http(context, path + "/raw-tables/pull",
					"{\"schemaName\":\"public\",\"tableName\":\"items\",\"sourceVersion\":2}", 409);
			http(context, path + "/switch", "{\"enabled\":true,\"version\":2}", 200);
			assertThat(service.activeCatalog(actor, id).catalog()).isEqualTo("erp");
			http(context, path + "/username?version=3&connector=postgresql", null, 400);
			login("other");
			http(context, base + "/list", null, 403);
			http(context, path + "/metadata", null, 403);
			http(context, base + "/types", null, 403);
			http(context, path + "/test?version=3", probe, 403);
			http(context, path + "/username?version=3&connector=postgresql", null, 403);
			http(context, path + "/history?category=CHANGE", null, 403);
			http(context, path + "/detail", null, 403);
			http(context, path + "/sample?schema=public&table=items", null, 403);
			http(context, path + "/check", "{}", 403);
			http(context, path + "/raw-tables/list", null, 403);
			http(context, path + "/raw-tables/" + id + "/delete", "{\"version\":0}", 403);
			http(context, base + "/test", probe, 403);
		});
	}

	@Test
	void resourceSources(@org.junit.jupiter.api.io.TempDir java.nio.file.Path volume) {
		withContext(false, volume, context -> {
			var actor = new AuthenticatedIdentity(ISSUER, "admin", "ontoaxis");
			context.getBean(IdentityInitializationService.class).initializeIfEligible(actor);
			login("admin");
			context.getBean(PermissionCatalogService.class).synchronizeCapabilities();
			var files = context.getBean(io.ontoaxis.dataconnection.service.impl.SourceFileService.class);
			var metadata = context.getBean(io.ontoaxis.dataconnection.service.impl.SourceFileMetadataService.class);
			var json = new tools.jackson.databind.json.JsonMapper();
			String base = "/api/dataconnection/data-source";
			assertThat(http(context, base + "/types", null, 200)).contains("document", "online-document", "rest-api");
			assertThatThrownBy(() -> files.upload(actor, "binary.txt", null, 2,
					new java.io.ByteArrayInputStream(new byte[] { 0, 1 })))
				.hasMessageContaining("文本");
			byte[] data = "a,b\nbody".getBytes(java.nio.charset.StandardCharsets.UTF_8);
			var a = files.upload(actor, "notes.md", null, data.length, new java.io.ByteArrayInputStream(data));
			var b = files.upload(actor, "log.txt", null, data.length, new java.io.ByteArrayInputStream(data));
			var other = files.upload(new AuthenticatedIdentity(ISSUER, "another", "another"), "other.md", null,
					data.length, new java.io.ByteArrayInputStream(data));
			String binding = "{\"connector\":\"document\",\"target\":\"" + a.id() + "\"}";
			http(context, base + "/resource/test", binding.replace(a.id(), other.id()), 404);
			http(context, base + "/resource/test", binding, 200);
			String body = "{\"name\":\"说明\",\"purpose\":\"验证\",\"resource\":" + binding + "}";
			var created = json.readTree(http(context, base + "/create", body, 200)).get("data");
			var second = json.readTree(http(context, base + "/create", body, 200)).get("data");
			assertThat(created.get("catalog").asString()).isEmpty();
			assertThat(created.get("documentId").asString()).isEqualTo(a.id());
			assertThat(
					json.readTree(http(context, base + "/list?databaseOnly=true", null, 200)).at("/data/total").asInt())
				.isZero();
			var path = base + "/" + created.get("id").asString();
			http(context, path + "/resource/check", "{}", 200);
			http(context, path + "/metadata", null, 400);
			http(context, path + "/username?version=0&connector=document", null, 400);
			http(context, path + "/raw-tables/list", null, 400);
			var file = metadata.list(actor, "notes", null, true, false, 1, 20).items().getFirst();
			assertThat(file.removable()).isFalse();
			assertThatThrownBy(() -> files.delete(actor, a.id(), file.version())).hasMessageContaining("引用");
			metadata.rename(actor, a.id(), file.version(), "manual.md");
			assertThat(http(context, base + "/list?query=manual", null, 200)).contains("manual.md");
			var replace = body.replace(a.id(), b.id()).replace("\"name\"", "\"version\":0,\"name\"");
			http(context, path + "/resource/test?version=0", binding.replace(a.id(), b.id()), 200);
			http(context, path + "/update", replace, 200);
			http(context, path + "/update", replace, 409);
			assertThat(metadata.list(actor, "manual", null, true, false, 1, 20).items().getFirst().removable())
				.isFalse();
			http(context, base + "/" + second.get("id").asString() + "/update", replace, 200);
			assertThat(metadata.list(actor, "manual", null, true, false, 1, 20).items().getFirst().removable())
				.isTrue();
			http(context, path + "/switch", "{\"enabled\":false,\"version\":1}", 200);
			http(context, path + "/resource/check", "{}", 409);
			http(context, path + "/switch", "{\"enabled\":true,\"version\":2}", 200);
			http(context, path + "/resource/check", "{}", 200);
			for (String type : java.util.List.of("rest-api", "online-document")) {
				var remote = binding.replace("document", type).replace(a.id(), "https://unapproved.invalid/data");
				http(context, base + "/resource/test", remote, 422);
				http(context, base + "/create", body.replace(binding, remote), 422);
				http(context, path + "/resource/test?version=3", remote, 400);
			}
		});
	}

	/**
	 * 登录草稿绑定、重复回调、私有文档登记和刷新令牌轮换。
	 */
	@Test
	void feishuLogin() {
		var remote = new io.ontoaxis.dataconnection.integration.FeishuFixture();
		withContext(false, null, remote, context -> {
			var actor = new AuthenticatedIdentity(ISSUER, "admin", "ontoaxis");
			context.getBean(IdentityInitializationService.class).initializeIfEligible(actor);
			login("admin");
			context.getBean(PermissionCatalogService.class).synchronizeCapabilities();
			var session = new org.springframework.mock.web.MockHttpSession();
			var json = new tools.jackson.databind.json.JsonMapper();
			String base = "/api/dataconnection/data-source", fs = base + "/feishu";
			String target = "https://team.feishu.cn/docx/TestDoc123";
			String draft = """
					{"version":0,"target":"https://team.feishu.cn/docx/TestDoc123"}
					""";
			http(context, fs + "/start", draft.replace("feishu.cn", "feishu.cn.invalid"), 422, session);
			var start = json.readTree(http(context, fs + "/start", draft, 200, session)).get("data");
			assertThat(start.toString()).doesNotContain("demo-secret", "code_verifier");
			String url = start.get("authorizationUrl").asString();
			assertThat(url).startsWith("https://accounts.feishu.cn/open-apis/authen/v1/authorize?")
				.contains("code_challenge_method=S256", "offline_access");
			String id = start.get("loginId").asString(), state = url.split("state=")[1].split("&")[0];
			String status = fs + "/status?loginId=" + id;
			String callback = fs + "/callback?code=test-code&state=" + state;
			http(context, status, null, 409, new org.springframework.mock.web.MockHttpSession());
			http(context, callback + "wrong", null, 303, session);
			assertThat(http(context, status, null, 200, session)).contains("false");
			http(context, callback, null, 303, session);
			http(context, callback, null, 303, session);
			assertThat(http(context, status, null, 200, session)).contains("true");
			String resource = """
					{"connector":"online-document","target":"%s","auth":{"type":"FEISHU","loginId":"%s"}}
					""".formatted(target, id);
			http(context, base + "/resource/test", resource.replace("TestDoc123", "TestDoc234"), 409, session);
			http(context, base + "/resource/test", resource.replace("online-document", "rest-api"), 409, session);
			http(context, base + "/resource/test", resource, 200, session);
			String body = """
					{"name":"文档","purpose":"登录","resource":%s}
					""".formatted(resource);
			http(context, base + "/create", body.replace("\"target\":", "\"baseOnly\":true,\"target\":"), 400, session);
			assertThat(http(context, status, null, 200, session)).contains("true");
			var result = http(context, base + "/create", body, 200, session);
			assertThat(result).contains("FEISHU").doesNotContain("refresh-1", "access-1", "demo-secret", id);
			http(context, base + "/create", body, 409, session);
			var sourceId = json.readTree(result).at("/data/id").asString();
			var store = context.getBean(io.ontoaxis.dataconnection.service.impl.DataSourceService.class);
			var keys = context.getBean(io.ontoaxis.dataconnection.integration.SourceCredentials.class);
			var source = store.resource(actor, sourceId, 0L);
			assertThat(keys.openRemote(source).secret()).contains("refresh-1");
			var expired = new io.ontoaxis.dataconnection.dto.RemoteAuthDTO(
					io.ontoaxis.dataconnection.entity.RemoteAuthType.FEISHU, "test-app", """
							{"accessToken":"expired","refreshToken":"refresh-1","expiresAt":1}
							""", null, null, null);
			context.getBean(DSLContext.class)
				.execute("update ont_data_source set remote_auth_ciphertext=? where id=?",
						keys.sealRemote(sourceId, "online-document", target, expired), sourceId);
			var path = base + "/" + sourceId;
			assertThat(http(context, path + "/online-document/preview?version=0", null, 200, session))
				.contains("aGVsbG8=");
			assertThat(keys.openRemote(store.resource(actor, sourceId, 0L)).secret()).contains("refresh-2");
			http(context, path + "/online-document/sync?version=0", "{}", 200, session);
			http(context, path + "/resource/check", "{}", 200, session);
			http(context, path + "/feishu/start", draft.replace("0,", "1,"), 409, session);
			http(context, path + "/feishu/start", draft, 200, session);
			// 编辑名称和启停操作仅推进来源版本，历史与当前快照仍可用。
			http(context, path + "/update", """
					{"name":"已改名","purpose":"登录","version":0}
					""", 200, session);
			http(context, path + "/switch", "{\"enabled\":false,\"version\":1}", 200, session);
			http(context, path + "/versions/list?sourceVersion=2", null, 409, session);
			http(context, path + "/switch", "{\"enabled\":true,\"version\":2}", 200, session);
			assertThat(http(context, path + "/online-document/snapshot?version=3", null, 200, session))
				.contains("aGVsbG8=");
			var versions = json.readTree(http(context, path + "/versions/list?sourceVersion=3", null, 200, session));
			assertThat(versions.at("/data/total").asInt()).isEqualTo(1);
			String historyId = versions.at("/data/items/0/id").asString();
			// 重新授权后不允许通过已知标识读取原绑定的历史。
			var again = json.readTree(http(context, path + "/feishu/start", draft.replace("0,", "3,"), 200, session))
				.get("data");
			String nextState = again.get("authorizationUrl").asString().split("state=")[1].split("&")[0];
			http(context, fs + "/callback?code=test-code&state=" + nextState, null, 303, session);
			http(context, path + "/update",
					body.replace(id, again.get("loginId").asString()).replace("\"name\":", "\"version\":3,\"name\":"),
					200, session);
			http(context, path + "/versions/" + historyId + "?sourceVersion=4", null, 404, session);
			http(context, path + "/online-document/snapshot?version=4", null, 404, session);
			login("other");
			http(context, path + "/versions/list?sourceVersion=4", null, 403);
			http(context, path + "/feishu/start", draft, 403);

		});
	}

	/**
	 * 同一套 HTTP 入口、持久化和调度服务验证接口与文档同步，远端返回由测试提供。
	 */
	@Test
	void remoteSync() {
		var remote = org.mockito.Mockito.mock(io.ontoaxis.dataconnection.integration.RemoteSourceClient.class);
		withContext(true, null, remote, context -> {
			var actor = new AuthenticatedIdentity(ISSUER, "admin", "ontoaxis");
			context.getBean(IdentityInitializationService.class).initializeIfEligible(actor);
			login("admin");
			context.getBean(PermissionCatalogService.class).synchronizeCapabilities();
			var json = new tools.jackson.databind.json.JsonMapper();
			String base = "/api/dataconnection/data-source", target = "https://docs.example/data";
			String body = """
					{"name":"合作方","purpose":"核验","resource":{"connector":"rest-api","target":"https://docs.example/data","baseOnly":true}}
					""";
			String apiId = json.readTree(http(context, base + "/create", body, 200)).at("/data/id").asString();
			String api = base + "/" + apiId;
			org.mockito.Mockito.verify(remote).validateBase(target, null);
			String endpoints = api + "/endpoints";
			String input = """
					{"sourceVersion":0,"name":"订单","method":"GET","path":"orders","rules":{"query":{"page":"1"},"body":"","recordsPath":"/data/items","fields":{"编号":"/id"}},"enabled":true}
					""";
			http(context, endpoints + "/create", input.replace("orders", "../orders"), 422);
			String getId = json.readTree(http(context, endpoints + "/create", input, 200)).at("/data/id").asString();
			String postId = json
				.readTree(http(context, endpoints + "/create",
						input.replace("GET", "POST")
							.replace("订单", "提交")
							.replace("orders", "submit")
							.replace("\"body\":\"\"", "\"body\":\"{}\""),
						200))
				.at("/data/id")
				.asString();
			assertThat(http(context, endpoints + "/list", null, 200)).contains("订单", "提交");
			String action = """
					{"sourceVersion":0,"version":0,"confirmPost":false}
					""";
			http(context, endpoints + "/" + postId + "/preview", action, 400);
			var response = json.readTree("{\"data\":{\"items\":[{\"id\":42}]}}");
			org.mockito.Mockito
				.when(remote.fetchApi(target + "/orders", "GET", java.util.Map.of("page", "1"), "", null))
				.thenReturn(response);
			org.mockito.Mockito
				.when(remote.fetchApi(target + "/submit", "POST", java.util.Map.of("page", "1"), "{}", null))
				.thenReturn(response);
			http(context, endpoints + "/" + postId + "/preview", action.replace("false", "true"), 200);
			String get = endpoints + "/" + getId;
			assertThat(http(context, get + "/preview", action, 200)).contains("编号", "42");
			http(context, api + "/resource/check", "{}", 200);
			String plan = """
					{"endpointVersion":0,"sourceVersion":0,"version":0,"intervalMinutes":15,"enabled":true}
					""";
			var getPlan = plan.replace("{", "{\"endpointId\":\"" + getId + "\",");
			http(context, api + "/sync-plan", getPlan.replace(getId, postId), 400);
			http(context, api + "/sync-plan",
					getPlan.replace(getId, java.util.UUID.randomUUID().toString()).replace("true", "false"), 404);
			http(context, api + "/sync-plan", getPlan, 200);
			http(context, api + "/sync-plan", getPlan, 409);
			var db = context.getBean(DSLContext.class);
			var admission = org.mockito.Mockito.mock(io.ontoaxis.core.security.identity.RoleAdmissionLookup.class);
			var scheduler = new io.ontoaxis.dataconnection.config.SourceSyncScheduler(this.scopeDirectory, admission,
					context.getBean(io.ontoaxis.core.security.authorization.AuthorizationDataProvider.class),
					context.getBean(io.ontoaxis.dataconnection.service.impl.SourceSyncPlanService.class),
					context.getBean(io.ontoaxis.dataconnection.service.impl.ApiEndpointFetchService.class),
					context.getBean(io.ontoaxis.dataconnection.service.impl.OnlineDocumentSyncService.class));
			String due = "update ont_source_sync_plan set next_run=current_timestamp - interval '2 minutes' where source_id=?";
			db.execute(due, apiId);
			scheduler.dispatchDuePlan();
			assertThat(http(context, api + "/sync-plan?endpointId=" + getId, null, 200)).contains("同步成功");
			assertThat(http(context, get + "/snapshot", null, 200)).contains("编号", "42");
			verifyPagedVersions(context, remote, api, endpoints, target, action);

			assertThat(context.getBean(io.ontoaxis.dataconnection.service.impl.SourceSyncPlanService.class).claim())
				.isEmpty();
			http(context, get + "/switch", action, 200);
			db.execute(due, apiId);
			scheduler.dispatchDuePlan();
			assertThat(http(context, api + "/sync-plan?endpointId=" + getId + "&endpointVersion=1", null, 200))
				.contains("\"enabled\":false");
			http(context, get + "/delete", action.replace("\"version\":0", "\"version\":1"), 200);
			String docId = json
				.readTree(http(context, base + "/create",
						body.replace("rest-api", "online-document").replace(",\"baseOnly\":true", ""), 200))
				.at("/data/id")
				.asString();
			String doc = base + "/" + docId, online = doc + "/online-document";
			var content = new io.ontoaxis.dataconnection.dto.RemoteDocumentDTO("text/plain", new byte[] { 65 });
			org.mockito.Mockito.when(remote.fetchDocument(target, null))
				.thenReturn(content, content, content)
				.thenThrow(new io.ontoaxis.core.exception.BusinessException(424, "AUTH", "private-token"));
			assertThat(http(context, online + "/preview?version=0", null, 200)).contains("QQ==");
			assertThat(http(context, online + "/sync?version=0", "{}", 200)).contains("\"changed\":true");
			http(context, doc + "/sync-plan", plan, 200);
			db.execute(due, docId);
			scheduler.dispatchDuePlan();
			assertThat(http(context, doc + "/sync-plan", null, 200)).contains("同步成功");
			var scheduled = db.fetchSingle("""
					select actor, creator_id, creator, create_time from ont_online_document_record
					where source_id=? and scheduled
					""", docId);
			assertThat(scheduled.get("actor")).isEqualTo("定时同步");
			assertThat(scheduled.get("creator_id")).isNull();
			assertThat(scheduled.get("creator")).isNull();
			assertThat(scheduled.get("create_time")).isNotNull();
			var snapshot = db.fetchSingle("""
					select creator_id, create_time, updater_id, update_time from ont_online_document where source_id=?
					""", docId);
			assertThat(snapshot.get("creator_id")).isEqualTo(actor.subject());
			assertThat(snapshot.get("create_time")).isNotNull();
			assertThat(snapshot.get("updater_id")).isNull();
			assertThat(snapshot.get("update_time")).isNotNull();
			http(context, online + "/sync?version=0", "{}", 424);
			assertThat(http(context, online + "/snapshot?version=0", null, 200)).contains("QQ==");
			assertThat(http(context, online + "/history", null, 200)).contains("远程授权失败", "内容未变化")
				.doesNotContain("private-token", "QQ==");
			var versions = doc + "/versions";
			var list = versions + "/list?sourceVersion=0";
			var initial = json.readTree(http(context, list, null, 200));
			assertThat(initial.at("/data/total").asInt()).isEqualTo(1);
			String first = initial.at("/data/items/0/id").asString();
			org.mockito.Mockito
				.doReturn(new io.ontoaxis.dataconnection.dto.RemoteDocumentDTO("text/plain", new byte[] { 66 }))
				.when(remote)
				.fetchDocument(target, null);
			http(context, online + "/sync?version=0", "{}", 200);
			var changed = json.readTree(http(context, list, null, 200));
			assertThat(changed.at("/data/total").asInt()).isEqualTo(2);
			String latest = changed.at("/data/items/0/id").asString();
			String restore = """
					{"sourceVersion":0,"endpointVersion":0,"currentId":"%s"}
					""".formatted(latest);
			assertThat(json.readTree(http(context, versions + "/" + first + "/restore", restore, 200))
				.at("/data/number")
				.asInt()).isEqualTo(3);
			http(context, versions + "/" + first + "/restore", restore, 409);
			assertThat(http(context, online + "/snapshot?version=0", null, 200)).contains("QQ==");
			http(context, versions + "/" + first + "?sourceVersion=1", null, 409);
			org.mockito.Mockito.doReturn(true).when(admission).isSuspended(ISSUER, "admin");
			db.execute(due, docId);
			scheduler.dispatchDuePlan();
			assertThat(http(context, doc + "/sync-plan", null, 200)).contains("权限已失效");
			var sync = context.getBean(io.ontoaxis.dataconnection.service.impl.OnlineDocumentSyncService.class);
			var serial = new java.util.concurrent.atomic.AtomicInteger(66);
			org.mockito.Mockito
				.doAnswer(call -> new io.ontoaxis.dataconnection.dto.RemoteDocumentDTO("text/plain",
						new byte[] { (byte) serial.incrementAndGet() }))
				.when(remote)
				.fetchDocument(target, null);
			for (int i = 0; i < 20; i++)
				sync.sync(actor, docId, 0, false);
			var retained = json.readTree(http(context, list, null, 200)).get("data");
			assertThat(retained.get("total").asInt()).isEqualTo(20);
			assertThat(retained.at("/items/0/number").asInt()).isEqualTo(23);
			http(context, versions + "/" + first + "?sourceVersion=0", null, 404);

		});
	}

	/**
	 * 校验完整的多页结果一次发布，失败不覆盖快照，恢复只更新本地内容。
	 * @param context 应用上下文
	 * @param remote 模拟远端
	 * @param api 来源地址
	 * @param endpoints 接口集合
	 * @param target 远程基础路径
	 * @param action 已核验配置的同步请求
	 */
	private void verifyPagedVersions(AssertableApplicationContext context,
			io.ontoaxis.dataconnection.integration.RemoteSourceClient remote, String api, String endpoints,
			String target, String action) {
		var json = new tools.jackson.databind.json.JsonMapper();
		String input = """
				{"sourceVersion":0,"name":"分页","method":"GET","path":"pages","rules":{"query":{},"body":"","recordsPath":"/rows","fields":{},"pagination":{"mode":"PAGE","positionParam":"p","sizeParam":"n","start":1,"pageSize":1,"maxPages":3,"hasMorePath":"/hasMore"}},"enabled":true}
				""";
		String id = json.readTree(http(context, endpoints + "/create", input, 200)).at("/data/id").asString();
		String path = endpoints + "/" + id;
		var page1 = json.readTree("""
				{"rows":[{"id":101}],"hasMore":true}
				""");
		var page2 = json.readTree("""
				{"rows":[{"id":102}],"hasMore":false}
				""");
		var changed = json.readTree("""
				{"rows":[{"id":103}],"hasMore":false}
				""");
		org.mockito.Mockito
			.when(remote.fetchApi(target + "/pages", "GET", java.util.Map.of("p", "1", "n", "1"), "", null))
			.thenReturn(page1);
		org.mockito.Mockito
			.when(remote.fetchApi(target + "/pages", "GET", java.util.Map.of("p", "2", "n", "1"), "", null))
			.thenReturn(page2, changed)
			.thenThrow(new io.ontoaxis.core.exception.BusinessException(503, "SOURCE_UNAVAILABLE", "远程不可用"));
		assertThat(http(context, path + "/sync", action, 200)).contains("101", "102");
		assertThat(http(context, path + "/sync", action, 200)).contains("103");
		http(context, path + "/sync", action, 503);
		assertThat(http(context, path + "/snapshot", null, 200)).contains("103");
		String versions = api + "/versions", query = "?sourceVersion=0&endpointId=" + id;
		var list = json.readTree(http(context, versions + "/list" + query, null, 200));
		assertThat(list.at("/data/total").asInt()).isEqualTo(2);
		String previous = list.at("/data/items/1/id").asString(), current = list.at("/data/items/0/id").asString();
		assertThat(http(context, versions + "/" + previous + query, null, 200)).contains("contentBase64");
		String restore = """
				{"sourceVersion":0,"endpointId":"%s","endpointVersion":0,"currentId":"%s"}
				""".formatted(id, current);
		http(context, versions + "/" + previous + "/restore", restore, 200);
		assertThat(http(context, path + "/snapshot", null, 200)).contains("101", "102").doesNotContain("103");
		http(context, versions + "/" + previous + "/restore", restore, 409);
		http(context, path + "/delete", action, 200);
		http(context, versions + "/list" + query, null, 404);
	}

	/**
	 * 使用真实存储和密钥验证授权轮换、失败回退与响应脱敏，外部端点使用替身。
	 */
	@Test
	void remoteAuthorization() {
		withContext(context -> {
			var actor = new AuthenticatedIdentity(ISSUER, "admin", "ontoaxis");
			context.getBean(IdentityInitializationService.class).initializeIfEligible(actor);
			login("admin");
			context.getBean(PermissionCatalogService.class).synchronizeCapabilities();
			var store = context.getBean(io.ontoaxis.dataconnection.service.impl.DataSourceService.class);
			var keys = context.getBean(io.ontoaxis.dataconnection.integration.SourceCredentials.class);
			var remote = org.mockito.Mockito.mock(io.ontoaxis.dataconnection.integration.RemoteSourceClient.class);
			var service = new io.ontoaxis.dataconnection.service.impl.ResourceConnectionService(
					context.getBean(io.ontoaxis.dataconnection.integration.SourceDocumentReader.class), store, remote,
					keys, context.getBean(io.ontoaxis.dataconnection.service.impl.FeishuDocumentService.class));
			String base = "/api/dataconnection/data-source", target = "https://docs.example/data";
			var custom = new io.ontoaxis.dataconnection.dto.RemoteAuthDTO(
					io.ontoaxis.dataconnection.entity.RemoteAuthType.CUSTOM, null, null, null, null,
					java.util.Map.of("X-App-Id", "private-id", "X-Key", "private-value"));
			var bearer = new io.ontoaxis.dataconnection.dto.RemoteAuthDTO(
					io.ontoaxis.dataconnection.entity.RemoteAuthType.BEARER, null, "private-token", null, null, null);
			var none = new io.ontoaxis.dataconnection.dto.RemoteAuthDTO(
					io.ontoaxis.dataconnection.entity.RemoteAuthType.NONE, null, null, null, null, null);
			for (String connector : java.util.List.of("rest-api", "online-document")) {
				boolean api = "rest-api".equals(connector);
				var row = service.save(actor, null, 0, connector, "核验", connector, target, custom);
				var saved = store.resource(actor, row.id(), null);
				assertThat(saved.encryptedAuth()).doesNotContain("private-id", "private-value");
				assertThat(keys.openRemote(saved)).isEqualTo(custom);
				assertThat(http(context, base + "/list", null, 200)).contains("CUSTOM")
					.doesNotContain("private-id", "private-value", "X-Key", "encryptedAuth", saved.encryptedAuth());
				var altered = new io.ontoaxis.dataconnection.dto.ResourceBindingDTO(row.id(), connector,
						target + "/other", saved.authType(), saved.encryptedAuth(), saved.version());
				assertThatThrownBy(() -> keys.openRemote(altered)).hasMessageContaining("密钥");
				service.testSaved(actor, row.id());
				service.testEdit(actor, row.id(), 0, connector, target, null);
				org.mockito.Mockito.verify(remote, org.mockito.Mockito.times(3)).verify(target, api, custom);
				assertThatThrownBy(() -> service.testEdit(actor, row.id(), 0, connector, target + "/other", null))
					.hasMessageContaining("重新配置");
				org.mockito.Mockito.doThrow(new io.ontoaxis.core.exception.BusinessException(424, "AUTH", "拒绝"))
					.doNothing()
					.when(remote)
					.verify(target, api, bearer);
				assertThatThrownBy(() -> service.save(actor, row.id(), 0, connector, "核验", connector, target, bearer))
					.hasMessageContaining("拒绝");
				assertThat(store.resource(actor, row.id(), null)).isEqualTo(saved);
				service.save(actor, row.id(), 0, connector, "核验", connector, target, bearer);
				assertThat(keys.openRemote(store.resource(actor, row.id(), null))).isEqualTo(bearer);
				var activity = context.getBean(io.ontoaxis.dataconnection.service.impl.SourceActivityService.class);
				var checks = new io.ontoaxis.dataconnection.service.impl.SourceInspectionService(store, activity,
						context.getBean(io.ontoaxis.dataconnection.service.impl.DynamicCatalogService.class), service,
						org.mockito.Mockito
							.mock(io.ontoaxis.dataconnection.service.impl.ApiEndpointFetchService.class));
				org.mockito.Mockito
					.doThrow(new io.ontoaxis.core.exception.BusinessException(424, "AUTH", "private-token"))
					.doNothing()
					.when(remote)
					.verify(target, api, bearer);
				assertThatThrownBy(() -> checks.check(actor, row.id(), false))
					.isInstanceOf(io.ontoaxis.core.exception.BusinessException.class);
				String logs = base + "/" + row.id() + "/history?category=HEALTH";
				assertThat(http(context, logs, null, 200)).contains("检查失败", "AUTH")
					.doesNotContain("private-token", target);
				checks.check(actor, row.id(), false);
				assertThat(http(context, logs, null, 200)).contains("来源验证通过");
				assertThatThrownBy(() -> activity.list(new AuthenticatedIdentity(ISSUER, "other", "other"), row.id(),
						"HEALTH", 1, 20))
					.hasMessageContaining("不存在");
				service.save(actor, row.id(), 1, connector, "核验", connector, target, none);
				assertThat(store.resource(actor, row.id(), null).encryptedAuth()).isNull();
			}
			String url = "https://unapproved.invalid/data";
			String input = "{\"connector\":\"rest-api\",\"target\":\"" + url
					+ "\",\"auth\":{\"type\":\"BEARER\",\"secret\":\"private-token\"}}";
			assertThat(http(context, base + "/resource/test", input, 422)).doesNotContain("private-token");
			http(context, base + "/resource/test", input.replace("BEARER", "UNKNOWN"), 400);
			http(context, base + "/resource/test", input.replace("rest-api", "document"), 400);
		});
	}

	/** 自动上传以来源全名建目录，复用已有目录且保持跨用户隔离。 */
	@Test
	void documentUploadFolders(@org.junit.jupiter.api.io.TempDir java.nio.file.Path volume) {
		withContext(false, volume, context -> {
			var actor = new AuthenticatedIdentity(ISSUER, "admin", "ontoaxis");
			var other = new AuthenticatedIdentity(ISSUER, "other", "other");
			context.getBean(IdentityInitializationService.class).initializeIfEligible(actor);
			login("admin");
			context.getBean(PermissionCatalogService.class).synchronizeCapabilities();
			var folders = context.getBean(io.ontoaxis.dataconnection.service.impl.SourceFolderService.class);
			var files = context.getBean(io.ontoaxis.dataconnection.service.impl.SourceFileService.class);
			var bytes = "test".getBytes(java.nio.charset.StandardCharsets.UTF_8);
			var json = new tools.jackson.databind.json.JsonMapper();
			String name = "采购合同";
			var first = files.upload(actor, "合同.txt", null, bytes.length, new java.io.ByteArrayInputStream(bytes), null,
					name);
			assertThat(folders.list(actor)).singleElement().satisfies(folder -> {
				assertThat(folder.name()).isEqualTo(name);
				assertThat(folder.parentId()).isNull();
				assertThat(folder.id()).isEqualTo(first.folderId());
			});
			var again = files.upload(actor, "记录.txt", null, bytes.length, new java.io.ByteArrayInputStream(bytes), null,
					name);
			assertThat(again.folderId()).isEqualTo(first.folderId());
			String body = "{\"name\":\"采购合同\",\"purpose\":\"归档\",\"resource\":{\"connector\":\"document\",\"target\":\""
					+ first.id() + "\"}}";
			String id = json.readTree(http(context, "/api/dataconnection/data-source/create", body, 200))
				.at("/data/id")
				.asString();
			var assigned = folders.list(actor).getFirst();
			var explicit = folders.create(actor, null, "指定目录");
			var custom = files.upload(actor, "补充.txt", explicit.id(), bytes.length,
					new java.io.ByteArrayInputStream(bytes));
			assertThat(custom.folderId()).isEqualTo(explicit.id());
			folders.update(actor, assigned.id(), assigned.version(), explicit.id(), "已归档");
			var saved = files.upload(actor, "新合同.txt", null, bytes.length, new java.io.ByteArrayInputStream(bytes), id,
					null);
			assertThat(saved.folderId()).isEqualTo(first.folderId());
			assertThat(folders.list(actor)).hasSize(2);
			assertThatThrownBy(() -> files.upload(other, "x.txt", null, bytes.length,
					new java.io.ByteArrayInputStream(bytes), id, null))
				.hasMessageContaining("不存在");
			var independent = files.upload(other, "y.txt", null, bytes.length, new java.io.ByteArrayInputStream(bytes),
					null, name);
			assertThat(independent.folderId()).isNotEqualTo(first.folderId());
			assertThatThrownBy(() -> files.upload(actor, "x.txt", null, bytes.length,
					new java.io.ByteArrayInputStream(bytes), null, "合同/错误"))
				.hasMessageContaining("目录名");
			assertThatThrownBy(() -> files.upload(actor, "x.txt", null, bytes.length,
					new java.io.ByteArrayInputStream(bytes), null, " "))
				.hasMessageContaining("数据源名称");
			assertThat(files.upload(actor, "root.txt", null, bytes.length, new java.io.ByteArrayInputStream(bytes))
				.folderId()).isNull();
		});
	}

	/** 目录授权、移动、引用保护及批量操作使用真实文件卷和数据库。 */
	@Test
	void organizesSourceFiles(@org.junit.jupiter.api.io.TempDir java.nio.file.Path volume) {
		withContext(false, volume, context -> {
			var actor = new AuthenticatedIdentity(ISSUER, "admin", "ontoaxis");
			var other = new AuthenticatedIdentity(ISSUER, "another", "another");
			context.getBean(IdentityInitializationService.class).initializeIfEligible(actor);
			login("admin");
			context.getBean(PermissionCatalogService.class).synchronizeCapabilities();
			var folders = context.getBean(io.ontoaxis.dataconnection.service.impl.SourceFolderService.class);
			var files = context.getBean(io.ontoaxis.dataconnection.service.impl.SourceFileService.class);
			var metadata = context.getBean(io.ontoaxis.dataconnection.service.impl.SourceFileMetadataService.class);
			String base = "/api/dataconnection/file", tree = base + "-folder";
			var json = new tools.jackson.databind.json.JsonMapper();
			var parent = json.readTree(http(context, tree + "/create", "{\"name\":\"业务\"}", 200))
				.at("/data/id")
				.asString();
			http(context, tree + "/create", "{\"name\":\"业务\"}", 409);
			http(context, tree + "/create", "{\"name\":\"../a\"}", 400);
			String child = folders.create(actor, parent, "订单").id();
			http(context, tree + "/" + parent + "/update",
					"{\"version\":0,\"parentId\":\"" + child + "\",\"name\":\"业务\"}", 409);
			http(context, tree + "/" + parent + "/delete", "{\"version\":0}", 409);
			assertThat(folders.list(other)).isEmpty();
			assertThatThrownBy(() -> folders.create(other, parent, "隐私")).hasMessageContaining("不存在");
			String foreign = folders.create(other, null, "外部").id();
			byte[] content = "a,b\n1,2".getBytes(java.nio.charset.StandardCharsets.UTF_8);
			var first = files.upload(actor, "first.csv", child, content.length,
					new java.io.ByteArrayInputStream(content));
			var second = files.upload(actor, "second.csv", null, content.length,
					new java.io.ByteArrayInputStream(content));
			var key = metadata.receipt(actor, first.id()).key();
			http(context, tree + "/" + child + "/delete", "{\"version\":0}", 409);
			http(context, tree + "/" + child + "/update", "{\"name\":\"归档\",\"version\":0}", 200);
			http(context, tree + "/" + child + "/delete", "{\"version\":0}", 409);
			assertThat(http(context, tree + "/list", null, 200)).contains("归档");
			http(context, base + "/" + first.id() + "/rename", "{\"name\":\"A.csv\",\"version\":1}", 200);
			http(context, base + "/" + first.id() + "/rename", "{\"name\":\"A.txt\",\"version\":2}", 400);
			assertThat(json.readTree(http(context, base + "/list?query=A.csv", null, 200)).at("/data/total").asLong())
				.isZero();
			assertThat(http(context, base + "/list?allFolders=true&query=A.csv", null, 200)).contains("first.csv",
					"A.csv", child);
			http(context, base + "/list?folderId=" + foreign, null, 404);
			String pair = """
					[{"id":"%s","version":2},{"id":"%s","version":1}]
					""".formatted(first.id(), second.id());
			http(context, base + "/move", "{\"files\":" + pair + ",\"folderId\":\"" + foreign + "\"}", 404);
			String move = "{\"files\":" + pair + ",\"folderId\":\"" + parent + "\"}";
			http(context, base + "/move", move.replace("\"version\":1", "\"version\":0"), 409);
			assertThat(metadata.list(actor, "", child, false, false, 1, 20).total()).isOne();
			http(context, base + "/move", move, 200);
			assertThat(metadata.list(actor, "", parent, false, false, 1, 20).total()).isEqualTo(2);
			assertThat(metadata.receipt(actor, first.id()).key()).isEqualTo(key);
			var db = context.getBean(DSLContext.class);
			db.execute("update ont_source_file set state='BOUND' where id=?", second.id());
			String delete = "{\"files\":"
					+ pair.replace("\"version\":2", "\"version\":3").replace("\"version\":1", "\"version\":2") + "}";
			http(context, base + "/batch-delete", delete, 409);
			assertThat(metadata.receipt(actor, first.id()).key()).isEqualTo(key);
			assertThat(metadata.occupied(actor)).isEqualTo(content.length * 2);
			db.execute("update ont_source_file set state='READY' where id=?", second.id());
			http(context, base + "/batch-delete", delete, 200);
			assertThat(volume).isEmptyDirectory();
			http(context, tree + "/" + parent + "/delete", "{\"version\":0}", 200);
			http(context, tree + "/" + child + "/delete", "{\"version\":1}", 200);
			assertThat(folders.list(actor)).isEmpty();
			login("another");
			http(context, tree + "/list", null, 403);
			http(context, base + "/move", move, 403);
		});
	}

	/** 并发将两个同级目录互相移入时只允许一个成功。 */
	@Test
	void serializesFolderMoves() {
		withContext(context -> {
			var actor = new AuthenticatedIdentity(ISSUER, "admin", "ontoaxis");
			var folders = context.getBean(io.ontoaxis.dataconnection.service.impl.SourceFolderService.class);
			var first = folders.create(actor, null, "A");
			var second = folders.create(actor, null, "B");
			try (var executor = Executors.newFixedThreadPool(2)) {
				var attempts = List.of(first, second).stream().map(node -> CompletableFuture.supplyAsync(() -> {
					try {
						folders.update(actor, node.id(), node.version(), node == first ? second.id() : first.id(),
								node.name());
						return true;
					}
					catch (io.ontoaxis.core.exception.BusinessException conflict) {
						assertThat(conflict).hasMessageContaining("子目录");
						return false;
					}
				}, executor)).toList();
				assertThat(attempts.stream().map(CompletableFuture::join).toList()).containsExactlyInAnyOrder(true,
						false);
			}
		});
	}

	/** 临时卷与真实 PostgreSQL 校验入站、下载、配额和文件删除。 */
	@Test
	void sourceFileLifecycle(@org.junit.jupiter.api.io.TempDir java.nio.file.Path volume) {
		withContext(false, volume, context -> {
			var actor = new AuthenticatedIdentity(ISSUER, "admin", "ontoaxis");
			context.getBean(IdentityInitializationService.class).initializeIfEligible(actor);
			login("admin");
			context.getBean(PermissionCatalogService.class).synchronizeCapabilities();
			var service = context.getBean(io.ontoaxis.dataconnection.service.impl.SourceFileService.class);
			var metadata = context.getBean(io.ontoaxis.dataconnection.service.impl.SourceFileMetadataService.class);
			var mvc = org.springframework.test.web.servlet.setup.MockMvcBuilders
				.standaloneSetup(context.getBean(io.ontoaxis.dataconnection.controller.SourceFileController.class))
				.setControllerAdvice(new io.ontoaxis.web.controller.ApiExceptionHandler())
				.build();
			var path = "/api/dataconnection/file";
			var body = "name,value\r\n\"a,b\",123\r\n".getBytes(java.nio.charset.StandardCharsets.UTF_8);
			try {
				var sample = "%PDF-1.7\n% test\n%%EOF\n".getBytes(java.nio.charset.StandardCharsets.US_ASCII);
				var original = service.upload(actor, "报告.pdf", null, sample.length,
						new java.io.ByteArrayInputStream(sample));
				assertThat(metadata.list(actor, "报告", null, true, true, 1, 20).items()).extracting("id")
					.containsExactly(original.id());
				try (var downloaded = service.download(actor, original.id())) {
					assertThat(downloaded.readAllBytes()).isEqualTo(sample);
				}
				assertThatThrownBy(
						() -> service.download(new AuthenticatedIdentity(ISSUER, "other", "other"), original.id()))
					.isInstanceOf(io.ontoaxis.core.exception.BusinessException.class);
				service.delete(actor, original.id(), original.version());
				assertThatThrownBy(() -> service.upload(actor, "伪造.pdf", null, body.length,
						new java.io.ByteArrayInputStream(body)))
					.isInstanceOf(io.ontoaxis.core.exception.BusinessException.class);
				for (String input : List.of("a,b\n1", "a,\0", "a,\"partial")) {
					mvc.perform(
							org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post(path + "/upload")
								.param("name", "invalid.csv")
								.contentType("application/octet-stream")
								.content(input.getBytes(java.nio.charset.StandardCharsets.UTF_8)))
						.andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().is(422));
				}
				assertThat(metadata.occupied(actor)).isZero();
				assertThat(volume).isEmptyDirectory();
				var response = mvc
					.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post(path + "/upload")
						.param("name", "示例.csv")
						.contentType("application/octet-stream")
						.content(body))
					.andReturn()
					.getResponse();
				assertThat(response.getStatus()).isEqualTo(200);
				String id = new tools.jackson.databind.json.JsonMapper().readTree(response.getContentAsByteArray())
					.at("/data/id")
					.asString();
				assertThat(metadata.occupied(actor)).isEqualTo(body.length);
				assertThat(metadata.list(actor, "示例", null, false, false, 1, 20).total()).isOne();
				mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get(path + "/list"))
					.andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isOk());
				var other = new AuthenticatedIdentity(ISSUER, "another", "another");
				assertThat(metadata.list(other, "", null, false, false, 1, 20).total()).isZero();
				assertThatThrownBy(() -> service.download(other, id))
					.isInstanceOf(io.ontoaxis.core.exception.BusinessException.class);
				assertThatThrownBy(() -> service.delete(other, id, 1))
					.isInstanceOf(io.ontoaxis.core.exception.BusinessException.class);
				assertThatThrownBy(() -> service.upload(actor, "../bad.csv", null, body.length,
						new java.io.ByteArrayInputStream(body)))
					.hasMessageContaining("名称");
				assertThatThrownBy(
						() -> service.upload(actor, "large.csv", null, 33, new java.io.ByteArrayInputStream(body)))
					.hasMessageContaining("大小");
				assertThatThrownBy(() -> service.upload(actor, "more.csv", null, body.length,
						new java.io.ByteArrayInputStream(body)))
					.hasMessageContaining("空间");
				var result = mvc
					.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
						.get(path + "/" + id + "/download"))
					.andReturn()
					.getResponse();
				assertThat(result.getContentAsByteArray()).isEqualTo(body);
				var key = metadata.receipt(actor, id).key();
				java.nio.file.Files.writeString(volume.resolve(key.toString()), "changed");
				assertThatThrownBy(() -> service.download(actor, id)).hasMessageContaining("校验失败");
				var db = context.getBean(DSLContext.class);
				db.execute("update ont_source_file set state='BOUND' where id=?", id);
				assertThatThrownBy(() -> service.delete(actor, id, 1)).hasMessageContaining("引用");
				db.execute("update ont_source_file set state='READY' where id=?", id);
				assertThatThrownBy(() -> service.delete(actor, id, 0)).hasMessageContaining("刷新");
				var target = volume.resolve(key.toString());
				var backup = volume.resolve("backup");
				java.nio.file.Files.move(target, backup);
				java.nio.file.Files.createDirectory(target);
				assertThatThrownBy(() -> service.delete(actor, id, 1)).hasMessageContaining("读写失败");
				assertThat(metadata.occupied(actor)).isEqualTo(body.length);
				var pending = metadata.list(actor, "", null, false, false, 1, 20).items().getFirst();
				assertThat(pending.state().name()).isEqualTo("REMOVING");
				java.nio.file.Files.delete(target);
				java.nio.file.Files.move(backup, target);
				service.delete(actor, id, pending.version());
				assertThat(metadata.occupied(actor)).isZero();
				assertThat(metadata.list(actor, "", null, false, false, 1, 20).total()).isZero();
				assertThat(volume).isEmptyDirectory();
				login("another");
				mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get(path + "/list"))
					.andExpect(
							org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isForbidden());
			}
			catch (Exception ex) {
				throw new AssertionError(ex);
			}
		});
	}

	/** 应用上下文重启后由调度器接管失联的执行批次。 */
	@Test
	void recoversTaskAfterRestart() {
		var actor = new AuthenticatedIdentity(ISSUER, "admin", "ontoaxis");
		var id = new java.util.concurrent.atomic.AtomicReference<String>();
		withContext(context -> {
			context.getBean(IdentityInitializationService.class).initializeIfEligible(actor);
			login("admin");
			context.getBean(PermissionCatalogService.class).synchronizeCapabilities();
			var tasks = context.getBean(io.ontoaxis.web.service.impl.TaskService.class);
			id.set(tasks.submit(actor, "access.directory-check", java.util.UUID.randomUUID().toString()).id());
			assertThat(tasks.claim()).isPresent();
			context.getBean(DSLContext.class)
				.execute("update ont_task set lease_until=now()-interval '1 minute' where id=?", id.get());
		});
		SecurityContextHolder.clearContext();
		withContext(true, context -> {
			var tasks = context.getBean(io.ontoaxis.web.service.TaskManagementService.class);
			org.awaitility.Awaitility.await().atMost(java.time.Duration.ofSeconds(12)).untilAsserted(() -> {
				var result = tasks.detail(actor, id.get());
				assertThat(result.state().name()).isEqualTo("SUCCEEDED");
				assertThat(result.attempt()).isEqualTo(2);
			});
		});
	}

	/** 验证本人隔离、版本、接管、撤权、取消及配额。 */
	@Test
	void persistentTaskLifecycle() {
		withContext(context -> {
			var actor = new AuthenticatedIdentity(ISSUER, "admin", "ontoaxis");
			context.getBean(IdentityInitializationService.class).initializeIfEligible(actor);
			login("admin");
			context.getBean(PermissionCatalogService.class).synchronizeCapabilities();
			var tasks = context.getBean(io.ontoaxis.web.service.impl.TaskService.class);
			var worker = context.getBean(io.ontoaxis.web.task.TaskWorker.class);
			String path = "/api/system/task";
			String request = "{\"requestKey\":\"" + java.util.UUID.randomUUID() + "\"}";
			var json = new tools.jackson.databind.json.JsonMapper();
			String id = json.readTree(http(context, path + "/directory-check", request, 200)).at("/data/id").asString();
			assertThat(http(context, path + "/directory-check", request, 200)).contains(id);
			assertThat(http(context, path + "/list?state=QUEUED", null, 200)).contains(id);
			var taskAudit = tasks.detail(actor, id).audit();
			assertThat(taskAudit.creatorId()).isEqualTo(actor.subject());
			assertThat(taskAudit.createTime()).isNotNull();
			assertThat(taskAudit.updater()).isNull();
			var stranger = new AuthenticatedIdentity(ISSUER, "stranger", "stranger");
			assertThat(tasks.list(stranger, null, 1, 20).total()).isZero();
			org.assertj.core.api.Assertions.assertThatThrownBy(() -> tasks.change(stranger, id, 0, false))
				.isInstanceOf(io.ontoaxis.core.exception.BusinessException.class);
			var old = tasks.claim().orElseThrow();
			assertThat(tasks.claim()).isEmpty();
			context.getBean(DSLContext.class)
				.execute("update ont_task set lease_until=now()-interval '1 minute' where id=?", id);
			worker.runNext();
			assertThat(tasks.checkpoint(old, io.ontoaxis.web.task.TaskState.FAILED, "late", 0, "LATE", null)).isFalse();
			assertThat(http(context, path + "/" + id + "/detail", null, 200)).contains("SUCCEEDED", "重新接管", "检查部门查询")
				.doesNotContain("late");
			var next = tasks.submit(actor, "access.directory-check", java.util.UUID.randomUUID().toString());
			var lease = tasks.claim().orElseThrow();
			var running = tasks.detail(actor, next.id());
			tasks.change(actor, next.id(), running.version(), false);
			assertThat(tasks.checkpoint(lease, io.ontoaxis.web.task.TaskState.SUCCEEDED, "late", 100, null, "late"))
				.isFalse();
			assertThat(tasks.detail(actor, next.id()).state().name()).isEqualTo("CANCELLED");
			var failure = tasks.submit(actor, "access.directory-check", java.util.UUID.randomUUID().toString());
			this.scopeDirectory.available = false;
			try {
				worker.runNext();
			}
			finally {
				this.scopeDirectory.available = true;
			}
			var failed = tasks.detail(actor, failure.id());
			assertThat(failed.canRetry()).isTrue();
			http(context, path + "/" + failure.id() + "/retry", "{\"version\":0}", 409);
			http(context, path + "/" + failure.id() + "/retry", "{\"version\":" + failed.version() + "}", 200);
			worker.runNext();
			assertThat(tasks.detail(actor, failure.id()).state().name()).isEqualTo("SUCCEEDED");
			var unauthorized = tasks.submit(stranger, "access.directory-check", java.util.UUID.randomUUID().toString());
			worker.runNext();
			assertThat(tasks.detail(stranger, unauthorized.id()).errorCode()).isEqualTo("ACCESS_DENIED");
			var timeout = tasks.submit(actor, "access.directory-check", java.util.UUID.randomUUID().toString());
			var timedLease = tasks.claim().orElseThrow();
			context.getBean(DSLContext.class)
				.execute("update ont_task set started_at=now()-interval '50 seconds' where id=?", timeout.id());
			assertThat(tasks.checkpoint(timedLease, io.ontoaxis.web.task.TaskState.SUCCEEDED, "late", 100, null, null))
				.isFalse();
			assertThat(tasks.detail(actor, timeout.id()).state().name()).isEqualTo("TIMED_OUT");
			for (int i = 0; i < 5; i++)
				tasks.submit(actor, "access.directory-check", java.util.UUID.randomUUID().toString());
			org.assertj.core.api.Assertions
				.assertThatThrownBy(
						() -> tasks.submit(actor, "access.directory-check", java.util.UUID.randomUUID().toString()))
				.isInstanceOf(io.ontoaxis.core.exception.BusinessException.class)
				.hasMessageContaining("待处理任务过多");
			login("stranger");
			http(context, path + "/list", null, 403);
		});
	}

	/** 管理员绑定独立客户端，变更版本拒绝过期操作，停用不依赖目录在线。 */
	@Test
	void machineCredentialLifecycle() {
		withContext(context -> {
			var actor = new AuthenticatedIdentity(ISSUER, "admin", "ontoaxis");
			context.getBean(IdentityInitializationService.class).initializeIfEligible(actor);
			login("admin");
			context.getBean(PermissionCatalogService.class).synchronizeCapabilities();
			var service = context.getBean(CredentialService.class);
			var role = context.getBean(RoleManagementService.class)
				.createRole("robot", "机器用户", true, BusinessWriteFixtures.metadata());
			context.getBean(RolePermissionService.class)
				.grantRolePermissions(role.id(), List.of("system:operation-type:read"),
						BusinessWriteFixtures.metadata());
			assertThat(http(context, "/api/system/menu/list", null, 200)).contains("应用接入管理", "新增接入应用", "修改接入应用");
			assertThat(http(context, "/api/system/permission/list", null, 200)).contains("查看接入应用", "新增接入应用", "修改接入应用");
			String base = "/api/access/machine-application";
			String json = """
					{"name":"同步工具","clientId":"sync","ownerSubject":"selected","purpose":"读取选项","roleId":"%s","scopes":["system:operation-type:read"]}
					"""
				.formatted(role.id());
			var roles = context.getBean(RoleManagementService.class);
			roles.createRole("no_external", "无外部权限", true, BusinessWriteFixtures.metadata());
			roles.createRole("disabled_external", "停用角色", false, BusinessWriteFixtures.metadata());
			assertThat(http(context, base + "/roles", null, 200)).contains("机器用户", "无外部权限", "未配置外部接口读取权限")
				.doesNotContain("系统管理员", "停用角色");
			assertThat(http(context, base + "/clients?query=s", null, 200)).contains("sync", "other");
			http(context, base + "/create", json.replace("operation-type:read", "dictionary:read"), 403);
			http(context, base + "/create", json, 200);
			http(context, base + "/create", json, 409);
			assertThat(http(context, base + "/clients", null, 200)).contains("other").doesNotContain("sync");
			assertListTime(http(context, base + "/list", null, 200));
			assertThat(http(context, base + "/list", null, 200)).contains("\"total\":1", "selected");
			context.getBean(RolePermissionService.class)
				.grantRolePermissions(role.id(), List.of("system:machine-application:read"),
						BusinessWriteFixtures.metadata());
			context.getBean(IdentityDirectoryService.class)
				.syncVerifiedIdentity(new AuthenticatedIdentity(ISSUER, "viewer", "viewer"));
			context.getBean(RoleMemberService.class)
				.assignRoleMembers(role.id(), ISSUER, List.of("viewer"), BusinessWriteFixtures.metadata());
			login("viewer");
			http(context, base + "/clients", null, 403);
			assertThat(http(context, base + "/list?ownerSubject=selected", null, 200)).contains("\"total\":0")
				.doesNotContain("selected");
			login("admin");
			context.getBean(io.ontoaxis.basic.service.RoleDataScopeService.class)
				.saveRoleDataScope(role.id(), DataScopeMode.CUSTOM, List.of("selected"), List.of(), 0, ISSUER,
						BusinessWriteFixtures.metadata());
			login("viewer");
			assertThat(http(context, base + "/list?pageSize=1", null, 200)).contains("\"total\":1", "selected");
			login("admin");
			var first = service.findMachine(ISSUER, "sync");
			assertThat(first.subject()).isEqualTo("service-sync");
			String path = base + "/" + first.id();
			http(context, path + "/invalidate", "{\"version\":0}", 200);
			assertThat(service.findMachine(ISSUER, "sync").validAfter()).isAfter(first.validAfter());
			http(context, path + "/disable", "{\"version\":0}", 409);
			this.scopeDirectory.available = false;
			http(context, path + "/disable", "{\"version\":1}", 200);
			assertThatThrownBy(() -> service.findMachine(ISSUER, "sync"))
				.isInstanceOf(io.ontoaxis.core.exception.BusinessException.class);
			this.scopeDirectory.available = true;
			http(context, path + "/enable", "{\"version\":2,\"clientId\":\"other\"}", 409);
			http(context, path + "/enable", "{\"version\":2,\"clientId\":\"sync\"}", 200);
			assertThat(service.findMachine(ISSUER, "sync").version()).isEqualTo(3);
			login("viewer");
			http(context, base + "/create", json, 403);
		});
	}

	/** 替代类型在用时拒绝删除，禁止两个类型互为替代导致引用无法解除。 */
	@Test
	void objectTypeReferences() {
		withContext(context -> {
			var actor = new AuthenticatedIdentity(ISSUER, "admin", "ontoaxis");
			context.getBean(IdentityInitializationService.class).initializeIfEligible(actor);
			login("admin");
			context.getBean(PermissionCatalogService.class).synchronizeCapabilities();
			var json = new tools.jackson.databind.json.JsonMapper();
			String base = "/api/object/type";
			String standalone = base + "/standalone";
			String first = objectDefinition("");
			String next = first.replace("Migration", "NextMigration");
			String source = json.readTree(http(context, standalone + "/create", first, 200))
				.at("/data/summary/id")
				.asString();
			String target = json.readTree(http(context, standalone + "/create", next, 200))
				.at("/data/summary/id")
				.asString();
			String deprecation = first.replace("\"version\":0", "\"version\":1")
				.replace("EXPERIMENTAL", "DEPRECATED")
				.replace("\"deprecationReason\":\"\"", "\"deprecationReason\":\"旧定义停用\"");
			http(context, standalone + "/" + source + "/update",
					deprecation.replace("\"replacementId\":\"\"", "\"replacementId\":\"" + target + "\""), 200);
			String targetPath = base + "/" + target;
			assertThat(http(context, base + "/list?query=migration&status=DEPRECATED&visibility=NORMAL&pageSize=1",
					null, 200))
				.contains(source, "\"total\":1")
				.doesNotContain(target);
			assertThat(http(context, base + "/list?visibility=HIDDEN", null, 200)).contains("\"total\":0");
			assertThat(http(context, base + "/list?status=&visibility=", null, 200)).contains("\"total\":2");
			http(context, base + "/list?status=INVALID", null, 400);
			var detail = json.readTree(http(context, targetPath + "/detail", null, 200));
			assertThat(detail.at("/data/references/0").asString()).contains("Migration", "替代类型");
			http(context, targetPath + "/delete", "{\"version\":1}", 409);
			String cycle = deprecation.replace("Migration", "NextMigration")
				.replace("\"replacementId\":\"\"", "\"replacementId\":\"" + source + "\"");
			http(context, standalone + "/" + target + "/update", cycle, 409);
			String editKey = next.replace("\"version\":0", "\"version\":1").replace("\"rank\"", "\"newRank\"");
			http(context, standalone + "/" + target + "/update", editKey, 409);
			http(context, base + "/" + source + "/delete", "{\"version\":2}", 200);
			assertThat(json.readTree(http(context, targetPath + "/detail", null, 200)).at("/data/references").size())
				.isZero();
			http(context, standalone + "/" + target + "/update", editKey, 200);
			http(context, targetPath + "/delete", "{\"version\":2}", 200);
		});
	}

	/** 已有 B→C、D→A 时，并发新增 A→B 与 C→D 只能提交一条，未关联的 E 不应被锁住。 */
	@Test
	void objectTypeConcurrentReferences() {
		withContext(context -> {
			var actor = new AuthenticatedIdentity(ISSUER, "admin", "ontoaxis");
			var types = context.getBean(io.ontoaxis.object.service.impl.ObjectTypeService.class);
			var db = context.getBean(DSLContext.class);
			var transaction = new org.springframework.transaction.support.TransactionTemplate(
					context.getBean(org.springframework.transaction.PlatformTransactionManager.class));
			var ids = List.of("A", "B", "C", "D", "E")
				.stream()
				.collect(java.util.stream.Collectors.toMap(code -> code,
						code -> types.create(actor, 0, referenceDefinition(code, "")).summary().id()));
			types.updateStandalone(actor, ids.get("B"), 1, referenceDefinition("B", ids.get("C")));
			types.updateStandalone(actor, ids.get("D"), 1, referenceDefinition("D", ids.get("A")));
			try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
				var outcome = transaction.execute(status -> {
					types.updateStandalone(actor, ids.get("A"), 1, referenceDefinition("A", ids.get("B")));
					int blocker = db.fetchSingle("select pg_backend_pid()").get(0, Integer.class);
					var attempt = CompletableFuture.supplyAsync(() -> {
						assertThat(db.fetchOne("select id from ont_object_type where id=? for update skip locked",
								UUID.fromString(ids.get("E"))))
							.isNotNull();
						try {
							types.updateStandalone(actor, ids.get("C"), 1, referenceDefinition("C", ids.get("D")));
							return "SAVED";
						}
						catch (io.ontoaxis.core.exception.BusinessException conflict) {
							return conflict.code();
						}
					}, executor);
					org.awaitility.Awaitility.await()
						.atMost(java.time.Duration.ofSeconds(5))
						.until(() -> attempt.isDone() || db.fetchSingle("""
								select exists(select 1 from pg_stat_activity
								where ?=any(pg_blocking_pids(pid)))
								""", blocker).get(0, Boolean.class));
					assertThat(attempt.isDone()).isFalse();
					return attempt;
				});
				assertThat(outcome.join()).isEqualTo("CYCLIC_TYPE_REFERENCE");
			}
			assertThat(types.detail(actor, ids.get("C"), 0).summary().version()).isEqualTo(1);
		});
	}

	private io.ontoaxis.object.dto.ObjectTypeDefinitionDTO referenceDefinition(String code, String target) {
		String body = objectDefinition("").replace("Migration", code);
		if (!target.isEmpty())
			body = body.replace("EXPERIMENTAL", "DEPRECATED")
				.replace("\"deprecationReason\":\"\"", "\"deprecationReason\":\"旧定义停用\"")
				.replace("\"replacementId\":\"\"", "\"replacementId\":\"" + target + "\"");
		return new tools.jackson.databind.json.JsonMapper()
			.readValue(body, io.ontoaxis.object.vo.ObjectTypeWriteVO.class)
			.definition()
			.toDTO();
	}

}
