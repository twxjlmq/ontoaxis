package io.ontoaxis.app;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

import io.ontoaxis.basic.audit.AuditCategory;
import io.ontoaxis.basic.config.BasicConfiguration;
import io.ontoaxis.basic.dto.DataChangeMetadataDTO;
import io.ontoaxis.basic.entity.SysRole;
import io.ontoaxis.basic.event.SystemAuditEvents;
import io.ontoaxis.core.audit.ChangeAuditLogService;
import io.ontoaxis.core.dto.ChangeAuditLogDTO;
import io.ontoaxis.core.event.DataChangeEvent.ChangeType;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import org.flywaydb.core.Flyway;
import org.jooq.DSLContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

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
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 使用真实隔离 PostgreSQL 18 验证统一普通操作审计、JSON 快照、提交后通知与消费者隔离。
 *
 * <p>
 * 字典仅为临时测试资源，不代表字典业务功能已实现；不读取本机部署凭据。
 * </p>
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Testcontainers
class ChangeAuditLogIntegrationTest {

	private static final AuthenticatedIdentity ACTOR = new AuthenticatedIdentity(
			"https://idp.invalid/realms/audit-test", "actor-subject", "actor");

	private static final AuthenticatedIdentity TARGET = new AuthenticatedIdentity(
			"https://idp.invalid/realms/audit-test", "target-subject", "target");

	@Container
	static final PostgreSQLContainer postgres = new PostgreSQLContainer(
			DockerImageName.parse("postgres@sha256:e742a2668255221388004f3a42b6150a2103f5054ab3a4a93ae9e4f01e551c35")
				.asCompatibleSubstituteFor("postgres"))
		.withDatabaseName("ontoaxis_operation_audit_test")
		.withUsername("operation_audit_test")
		.withPassword(UUID.randomUUID().toString());

	/** 仅清理本测试新建容器内的 schema，不连接任何实际业务数据库。 */
	@BeforeEach
	void resetIsolatedDatabase() {
		Flyway.configure()
			.dataSource(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword())
			.schemas("public")
			.cleanDisabled(false)
			.load()
			.clean();
	}

	/** 不同资源共用一表，同一资源 ID 可通过类型区分，新增类型不创建专用审计表。 */
	@Test
	void storesDifferentResourceTypesInOneTableWithoutLegacyTables() {
		withContext(context -> {
			DSLContext dsl = context.getBean(DSLContext.class);
			ChangeAuditLogService audit = context.getBean(ChangeAuditLogService.class);
			TransactionTemplate transaction = transaction(context);
			String id = UUID.randomUUID().toString();
			transaction.executeWithoutResult(status -> {
				for (String type : new String[] { "ROLE", "MENU", "DICTIONARY" }) {
					audit.recordChange(audit(type, id, "CREATE", null, Map.of("name", type)));
				}
			});
			assertThat(auditCount(dsl)).isEqualTo(3);
			for (String type : new String[] { "ROLE", "MENU", "DICTIONARY" }) {
				assertThat(dsl
					.fetchOne("select count(*) from sys_change_audit_log where resource_type=? and resource_id=?", type,
							id)
					.get(0, Integer.class)).isEqualTo(1);
			}
			assertThat(dsl.fetchOne("""
					select count(*) from pg_tables where schemaname='public'
					and tablename in ('ont_security_audit_event','ont_role_change_audit','ont_menu_audit_event')
					""").get(0, Integer.class)).isZero();
			assertThat(dsl.fetchOne("""
					select count(*) from pg_tables where schemaname='public'
					and tablename like '%dictionary%' and tablename like '%audit%'
					""").get(0, Integer.class)).isZero();
		});
	}

	/** 快照根对象可含 null，操作者、目标身份和版本如实存储，删除资源后历史仍存在。 */
	@Test
	void preservesNullableJsonIdentityVersionAndDeletedResourceHistory() {
		withContext(context -> {
			DSLContext dsl = context.getBean(DSLContext.class);
			ChangeAuditLogService audit = context.getBean(ChangeAuditLogService.class);
			String id = UUID.randomUUID().toString();
			Map<String, Object> before = new LinkedHashMap<>();
			before.put("name", "删除前");
			before.put("parentId", null);
			transaction(context).executeWithoutResult(status -> {
				dsl.execute("insert into public.ont_audit_test_resource(id,name) values (?::uuid,?)", id, "资源");
				audit.recordChange(
						new ChangeAuditLogDTO("MENU", id, "DELETE", ACTOR, "删除测试资源", before, null, TARGET, 7L));
				dsl.execute("delete from public.ont_audit_test_resource where id=?::uuid", id);
			});
			var row = dsl.fetchOne("""
					select actor_issuer,actor_subject,target_issuer,target_subject,resource_version,
					previous_state ->> 'name' as previous_name,
					previous_state -> 'parentId' = 'null'::jsonb as has_json_null,
					jsonb_typeof(previous_state) as previous_kind,
					resulting_state is null as result_absent, occurred_at is not null as has_time
					from sys_change_audit_log where resource_type='MENU' and resource_id=?
					""", id);
			assertThat(row).isNotNull();
			assertThat(row.get("actor_issuer", String.class)).isEqualTo(ACTOR.issuer());
			assertThat(row.get("actor_subject", String.class)).isEqualTo(ACTOR.subject());
			assertThat(row.get("target_issuer", String.class)).isEqualTo(TARGET.issuer());
			assertThat(row.get("target_subject", String.class)).isEqualTo(TARGET.subject());
			assertThat(row.get("resource_version", Long.class)).isEqualTo(7L);
			assertThat(row.get("previous_name", String.class)).isEqualTo("删除前");
			assertThat(row.get("previous_kind", String.class)).isEqualTo("object");
			assertThat(row.get("has_json_null", Boolean.class)).isTrue();
			assertThat(row.get("result_absent", Boolean.class)).isTrue();
			assertThat(row.get("has_time", Boolean.class)).isTrue();
			assertThat(businessCount(dsl)).isZero();
			assertThat(auditCount(dsl)).isEqualTo(1);
			assertThat(dsl.fetchOne("""
					select count(*) from pg_constraint
					where conrelid='sys_change_audit_log'::regclass and contype='f'
					""").get(0, Integer.class)).isZero();
		});
	}

	/** 底层审计持久化独立开启事务，业务通过事件消费者间接使用。 */
	@Test
	void recordsStandaloneAuditAtomicallyWithoutRequiringCallerTransaction() {
		withContext(context -> {
			ChangeAuditLogService audit = context.getBean(ChangeAuditLogService.class);
			ChangeAuditLogDTO auditData = audit("ROLE", UUID.randomUUID().toString(), "CREATE", null, null);
			audit.recordChange(auditData);
			assertThat(auditCount(context.getBean(DSLContext.class))).isEqualTo(1);
			assertThatThrownBy(() -> audit.recordChange(null)).isInstanceOf(BusinessException.class);
			assertThat(auditCount(context.getBean(DSLContext.class))).isEqualTo(1);
		});
	}

	/** 底层审计用例独立提交；业务应经提交后通知调用，不能提前直接写审计。 */
	@Test
	void directAuditUsesIndependentTransaction() {
		withContext(context -> {
			DSLContext dsl = context.getBean(DSLContext.class);
			ChangeAuditLogService audit = context.getBean(ChangeAuditLogService.class);
			TransactionTemplate transaction = transaction(context);
			transaction.executeWithoutResult(status -> insertBusinessAndAudit(dsl, audit, "CREATE"));
			assertThat(businessCount(dsl)).isEqualTo(1);
			assertThat(auditCount(dsl)).isEqualTo(1);
			transaction.executeWithoutResult(status -> {
				insertBusinessAndAudit(dsl, audit, "CREATE");
				status.setRollbackOnly();
			});
			assertThat(businessCount(dsl)).isEqualTo(1);
			assertThat(auditCount(dsl)).isEqualTo(2);
		});
	}

	/** 底层审计直接调用仍抛出存储异常，事件消费者须在边界隔离该异常。 */
	@Test
	void rollsBackBusinessWhenAuditConstraintFails() {
		withContext(context -> {
			DSLContext dsl = context.getBean(DSLContext.class);
			ChangeAuditLogService audit = context.getBean(ChangeAuditLogService.class);
			dsl.execute(
					"alter table sys_change_audit_log add constraint reject_test_operation check (operation <> 'REJECT_TEST')");
			assertThatThrownBy(() -> transaction(context)
				.executeWithoutResult(status -> insertBusinessAndAudit(dsl, audit, "REJECT_TEST")))
				.isInstanceOf(RuntimeException.class);
			assertThat(businessCount(dsl)).isZero();
			assertThat(auditCount(dsl)).isZero();
		});
	}

	/** 每份快照按 UTF-8 字节限额拒绝，多字节内容不能只按 Java 字符数放行或截断。 */
	@Test
	void rejectsOversizedUtf8SnapshotAndRollsBackBusiness() {
		withContext(context -> {
			DSLContext dsl = context.getBean(DSLContext.class);
			ChangeAuditLogService audit = context.getBean(ChangeAuditLogService.class);
			Map<String, Object> oversized = Map.of("name", "汉".repeat(44000));
			for (boolean previous : new boolean[] { true, false }) {
				assertThatThrownBy(() -> transaction(context).executeWithoutResult(status -> {
					String id = UUID.randomUUID().toString();
					dsl.execute("insert into public.ont_audit_test_resource(id,name) values (?::uuid,?)", id, "资源");
					audit.recordChange(audit("DICTIONARY", id, "CREATE", previous ? oversized : null,
							previous ? null : oversized));
				})).isInstanceOf(RuntimeException.class);
				assertThat(businessCount(dsl)).isZero();
				assertThat(auditCount(dsl)).isZero();
			}
			Map<String, Object> allowed = Map.of("name", "汉".repeat(43000));
			transaction(context).executeWithoutResult(status -> audit
				.recordChange(audit("DICTIONARY", UUID.randomUUID().toString(), "CREATE", null, allowed)));
			assertThat(dsl.fetchOne("""
					select length(resulting_state ->> 'name') from sys_change_audit_log
					""").get(0, Integer.class)).isEqualTo(43000);
		});
	}

	/** 提交前无通知，回滚不通知，新增修改删除自动携带对应快照。 */
	@Test
	void crudTemplatesNotifyOnlyAfterSuccessfulCommit() {
		withContext(context -> {
			var dsl = context.getBean(DSLContext.class);
			var crud = new ChangeFixture(context);
			String id = UUID.randomUUID().toString();
			var before = new io.ontoaxis.basic.dto.RoleDTO(id, "fixture", "修改前", true, false, 0, null);
			transaction(context).executeWithoutResult(status -> {
				crud.create(before,
						() -> dsl.execute("insert into public.ont_audit_test_resource(id,name) values (?::uuid,?)", id,
								before.name()));
				assertThat(auditCount(dsl)).isZero();
			});
			assertThat(auditCount(dsl)).isEqualTo(1);
			var after = new io.ontoaxis.basic.dto.RoleDTO(id, "fixture", "修改后", true, false, 1, null);
			transaction(context).executeWithoutResult(status -> crud.modify(before, after, () -> dsl
				.execute("update public.ont_audit_test_resource set name=? where id=?::uuid", after.name(), id)));
			assertThat(dsl.fetchOne(
					"select previous_state->>'name', resulting_state->>'name' from sys_change_audit_log where operation='UPDATE'")
				.intoArray()).containsExactly("修改前", "修改后");
			transaction(context).executeWithoutResult(status -> crud.remove(after,
					() -> dsl.execute("delete from public.ont_audit_test_resource where id=?::uuid", id)));
			assertThat(businessCount(dsl)).isZero();
			assertThat(dsl.fetchOne(
					"select previous_state->>'name', resulting_state is null from sys_change_audit_log where operation='DELETE'")
				.intoArray()).containsExactly("修改后", true);
			transaction(context).executeWithoutResult(status -> {
				crud.create(before,
						() -> dsl.execute("insert into public.ont_audit_test_resource(id,name) values (?::uuid,?)", id,
								before.name()));
				status.setRollbackOnly();
			});
			assertThat(businessCount(dsl)).isZero();
			assertThat(auditCount(dsl)).isEqualTo(3);
		});
	}

	/** 身份事件不能写入角色快照，未标记的数据仍通知其他消费者，审计故障不影响业务。 */
	@Test
	void auditFailureDoesNotAffectBusinessOrOtherConsumers() {
		withContext(context -> {
			var dsl = context.getBean(DSLContext.class);
			var notified = context.getBean(RecordingChangeListener.class).notifications;
			org.springframework.context.ApplicationEventPublisher publisher = context;
			var crud = new ChangeFixture(publisher);
			var unmarked = new io.ontoaxis.basic.dto.RoleDTO(UUID.randomUUID().toString(), "fixture", "未标记实体的同形快照",
					true, false, 0, null);
			SystemAuditEvents.publish(publisher, io.ontoaxis.basic.entity.SysPermission.class, null, unmarked,
					ChangeFixture.metadata("CREATE", unmarked));
			SystemAuditEvents.publish(publisher, io.ontoaxis.basic.entity.SysIdentity.class, null, unmarked,
					ChangeFixture.metadata("CREATE", unmarked));
			assertThat(notified.get()).isZero();
			assertThat(auditCount(dsl)).isZero();
			dsl.execute("alter table sys_change_audit_log add constraint reject_consumer check(operation <> 'CREATE')");
			String id = UUID.randomUUID().toString();
			var model = new io.ontoaxis.basic.dto.RoleDTO(id, "fixture", "业务保存成功", true, false, 0, null);
			transaction(context).executeWithoutResult(status -> crud.create(model, () -> dsl
				.execute("insert into public.ont_audit_test_resource(id,name) values (?::uuid,?)", id, model.name())));
			assertThat(businessCount(dsl)).isEqualTo(1);
			assertThat(notified.get()).isEqualTo(1);
			assertThat(auditCount(dsl)).isZero();
			dsl.execute("alter table sys_change_audit_log drop constraint reject_consumer");
			SystemAuditEvents.publish(publisher, SysRole.class, null, model, ChangeFixture.metadata("CREATE", model));
			assertThat(auditCount(dsl)).isEqualTo(1);
			assertThat(notified.get()).isEqualTo(1);
		});
	}

	/**
	 * 用轻量测试仓储验证真实框架发布入口及提交后监听。
	 *
	 * @author 乌草坡
	 * @since 0.1.0
	 */
	static class ChangeFixture {

		private final org.springframework.context.ApplicationEventPublisher publisher;

		/**
		 * @param publisher 测试发布能力
		 */
		ChangeFixture(org.springframework.context.ApplicationEventPublisher publisher) {
			this.publisher = publisher;
		}

		/**
		 * @param model 业务快照
		 * @param writer 实际写入
		 * @return 业务结果
		 */
		Object create(Object model, Runnable writer) {
			writer.run();
			notifyAndAudit(ChangeType.CREATE, null, model);
			return model;
		}

		/**
		 * @param before 旧值
		 * @param after 新值
		 * @param writer 实际更新
		 * @return 新值
		 */
		Object modify(Object before, Object after, Runnable writer) {
			writer.run();
			notifyAndAudit(ChangeType.UPDATE, before, after);
			return after;
		}

		/**
		 * @param before 删除前快照
		 * @param writer 实际删除
		 */
		void remove(Object before, Runnable writer) {
			writer.run();
			notifyAndAudit(ChangeType.DELETE, before, null);
		}

		/**
		 * 发布测试用的通用变更事件与基础模块审计事件。
		 * @param changeType 持久化操作
		 * @param before 前快照
		 * @param after 后快照
		 */
		private void notifyAndAudit(ChangeType changeType, Object before, Object after) {
			var details = metadata(changeType.name(), after == null ? before : after);
			var entity = new SysRole();
			entity.setId(details.resourceId());
			this.publisher.publishEvent(io.ontoaxis.core.event.DataChangeEvent.of(entity, changeType));
			SystemAuditEvents.publish(this.publisher, SysRole.class, before, after, details);
		}

		/**
		 * @param operation 操作编码
		 * @param model 业务快照
		 * @return 变更上下文
		 */
		static DataChangeMetadataDTO metadata(String operation, Object model) {
			String id = model instanceof io.ontoaxis.basic.dto.RoleDTO role ? role.id() : "unmarked";
			return new DataChangeMetadataDTO("ROLE", id, operation, ACTOR, null, null, Map.of());
		}

	}

	/**
	 * 注册真实 Spring 监听器，验证直接订阅 Spring 事务事件。
	 *
	 * @author 乌草坡
	 * @since 0.1.0
	 */
	@org.springframework.context.annotation.Configuration(proxyBeanMethods = false)
	static class ListenerTestConfiguration {

		/**
		 * @return 独立观察变更次数的监听器
		 */
		@org.springframework.context.annotation.Bean
		RecordingChangeListener recordingChangeListener() {
			return new RecordingChangeListener();
		}

	}

	/**
	 * 记录实际由 Spring 投递的通知次数，不依赖其他监听器执行结果。
	 *
	 * @author 乌草坡
	 * @since 0.1.0
	 */
	static class RecordingChangeListener {

		private final java.util.concurrent.atomic.AtomicInteger notifications = new java.util.concurrent.atomic.AtomicInteger();

		@org.springframework.transaction.event.TransactionalEventListener(fallbackExecution = true)
		public void onDataChange(io.ontoaxis.core.event.DataChangeEvent change) {
			this.notifications.incrementAndGet();
		}

	}

	/**
	 * 装配真实数据库与独立审计配置，测试只创建临时业务资源表。
	 * @param assertions 已完成迁移的隔离上下文断言
	 */
	private void withContext(Consumer<AssertableApplicationContext> assertions) {
		new ApplicationContextRunner()
			.withConfiguration(AutoConfigurations.of(DataSourceAutoConfiguration.class,
					HibernateJpaAutoConfiguration.class, PersistenceExceptionTranslationAutoConfiguration.class,
					DataSourceTransactionManagerAutoConfiguration.class, TransactionAutoConfiguration.class,
					JooqAutoConfiguration.class, FlywayAutoConfiguration.class))
			.withBean(io.ontoaxis.core.security.identity.IdentityPlatformDirectory.class,
					() -> org.mockito.Mockito.mock(io.ontoaxis.core.security.identity.IdentityPlatformDirectory.class))
			.withUserConfiguration(io.ontoaxis.web.config.CapabilityConfiguration.class, BasicConfiguration.class,
					ListenerTestConfiguration.class)
			.withPropertyValues("spring.datasource.url=" + postgres.getJdbcUrl(),
					"spring.datasource.username=" + postgres.getUsername(),
					"spring.datasource.password=" + postgres.getPassword())
			.run(context -> {
				assertThat(context).hasNotFailed();
				context.getBean(DSLContext.class)
					.execute(
							"create table public.ont_audit_test_resource (id uuid primary key, name varchar(80) not null)");
				assertions.accept(context);
			});
	}

	/**
	 * 获取真实 Spring 事务管理器，不手工构造被测服务。
	 * @param context 测试上下文
	 * @return 共享数据库事务模板
	 */
	private TransactionTemplate transaction(AssertableApplicationContext context) {
		return new TransactionTemplate(context.getBean(PlatformTransactionManager.class));
	}

	/**
	 * 创建允许 null 快照与空目标身份的公共契约事件。
	 * @param type 资源类型
	 * @param id 资源标识
	 * @param operation 操作编码
	 * @param previous 变更前快照
	 * @param resulting 变更后快照
	 * @return 测试事件
	 */
	private ChangeAuditLogDTO audit(String type, String id, String operation, Map<String, Object> previous,
			Map<String, Object> resulting) {
		return new ChangeAuditLogDTO(type, id, operation, ACTOR, "测试普通操作", previous, resulting, null, null);
	}

	/**
	 * 底层契约测试专用：先写业务资源，再直接调用代理审计服务；不代表业务接入方式。
	 * @param dsl 隔离数据库上下文
	 * @param audit 代理审计服务
	 * @param operation 操作编码
	 */
	private void insertBusinessAndAudit(DSLContext dsl, ChangeAuditLogService audit, String operation) {
		String id = UUID.randomUUID().toString();
		dsl.execute("insert into public.ont_audit_test_resource(id,name) values (?::uuid,?)", id, "测试资源");
		audit.recordChange(audit("DICTIONARY", id, operation, null, Map.of("name", "测试资源")));
	}

	/**
	 * 统计仅属于本测试容器的临时业务行数。
	 * @param dsl 隔离数据库上下文
	 * @return 临时业务资源数
	 */
	private int businessCount(DSLContext dsl) {
		return dsl.fetchOne("select count(*) from public.ont_audit_test_resource").get(0, Integer.class);
	}

	/**
	 * 统计统一普通操作审计行数。
	 * @param dsl 隔离数据库上下文
	 * @return 审计事件数
	 */
	private int auditCount(DSLContext dsl) {
		return dsl.fetchOne("select count(*) from sys_change_audit_log").get(0, Integer.class);
	}

	/** 分页、时间范围与权限分类必须在数据库侧完成，匿名失败只提供固定摘要。 */
	@Test
	void separatesSessionSecurityAndManagementLogs() {
		withContext(context -> {
			var service = context.getBean(io.ontoaxis.basic.service.AuditQueryService.class);
			context.publishEvent(audit("MENU", "m1", "CREATE", null, Map.of("name", "测试菜单", "private", "hidden")));
			context.publishEvent(audit("ROLE", "r1", "ROLE_CREATED", null, Map.of("name", "测试角色")));
			io.ontoaxis.core.audit.SessionAudit.LOGIN_FAILURE.publish(context, null);
			context.publishEvent(audit("SESSION", "keycloak", "LOGIN_SUCCESS", null, null));
			var scope = new io.ontoaxis.core.dto.UserDataScopeDTO(ACTOR.issuer(), true, java.util.Set.of());
			var operations = service.findEntries(scope, AuditCategory.OPERATION, "测试菜单", null, null, 1, 10);
			assertThat(operations.total()).isEqualTo(1);
			assertThat(operations.items().getFirst().resourceName()).isEqualTo("测试菜单");
			assertThat(operations.toString()).doesNotContain("hidden");
			var logins = service.findEntries(scope, AuditCategory.LOGIN, "", null, null, 2, 1);
			assertThat(logins.total()).isEqualTo(2);
			assertThat(logins.items()).hasSize(1);
			assertThat(service.findEntries(scope, AuditCategory.SECURITY, "", null, null, 1, 20).items())
				.extracting(io.ontoaxis.basic.dto.AuditEntryDTO::operation)
				.containsExactlyInAnyOrder("LOGIN_FAILURE", "ROLE_CREATED");
			assertThat(service.findEntries(scope, AuditCategory.LOGIN, "login_failure", null, null, 1, 20)
				.items()
				.getFirst()
				.actor()).isEqualTo("未认证");
			var time = operations.items().getFirst().occurredAt();
			assertThat(service.findEntries(scope, AuditCategory.OPERATION, "", null, time, 1, 10).total()).isZero();
			assertThat(service.findEntries(scope, AuditCategory.OPERATION, "", time, null, 1, 10).total()).isEqualTo(1);
			assertThatThrownBy(() -> service.findEntries(scope, AuditCategory.OPERATION, "", time, time, 1, 10))
				.isInstanceOf(io.ontoaxis.core.exception.BusinessException.class);
		});
	}

}
