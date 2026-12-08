package io.ontoaxis.app;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

import io.ontoaxis.platform.audit.OperationAuditEvent;
import io.ontoaxis.platform.audit.OperationAuditService;
import io.ontoaxis.platform.web.BusinessException;
import io.ontoaxis.platform.security.identity.AuthenticatedIdentity;
import io.ontoaxis.system.config.OperationAuditConfiguration;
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
import org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration;
import org.springframework.boot.jdbc.autoconfigure.DataSourceTransactionManagerAutoConfiguration;
import org.springframework.boot.jooq.autoconfigure.JooqAutoConfiguration;
import org.springframework.boot.test.context.assertj.AssertableApplicationContext;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.transaction.autoconfigure.TransactionAutoConfiguration;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 使用真实隔离 PostgreSQL 18 验证统一普通操作审计、JSON 快照和业务同事务约束。
 *
 * <p>
 * 字典仅为临时测试资源，不代表字典业务功能已实现；不读取本机部署凭据。
 * </p>
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Testcontainers
class OperationAuditIntegrationTest {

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
			OperationAuditService audit = context.getBean(OperationAuditService.class);
			TransactionTemplate transaction = transaction(context);
			String id = UUID.randomUUID().toString();
			transaction.executeWithoutResult(status -> {
				for (String type : new String[] { "ROLE", "MENU", "DICTIONARY" }) {
					audit.recordOperation(event(type, id, "CREATE", null, Map.of("name", type)));
				}
			});
			assertThat(auditCount(dsl)).isEqualTo(3);
			for (String type : new String[] { "ROLE", "MENU", "DICTIONARY" }) {
				assertThat(dsl
					.fetchOne("select count(*) from public.ont_operation_audit where resource_type=? and resource_id=?",
							type, id)
					.get(0, Integer.class)).isEqualTo(1);
			}
			assertThat(dsl.fetchOne("""
					select count(*) from pg_tables where schemaname='public'
					and tablename in ('ont_security_audit_event','ont_role_change_audit','ont_menu_audit_event')
					""").get(0, Integer.class)).isZero();
			assertThat(dsl.fetchOne("""
					select count(*) from pg_tables where schemaname='public'
					and tablename like '%dictionary%'
					""").get(0, Integer.class)).isZero();
		});
	}

	/** 快照根对象可含 null，操作者、目标身份和版本如实存储，删除资源后历史仍存在。 */
	@Test
	void preservesNullableJsonIdentityVersionAndDeletedResourceHistory() {
		withContext(context -> {
			DSLContext dsl = context.getBean(DSLContext.class);
			OperationAuditService audit = context.getBean(OperationAuditService.class);
			String id = UUID.randomUUID().toString();
			Map<String, Object> before = new LinkedHashMap<>();
			before.put("name", "删除前");
			before.put("parentId", null);
			transaction(context).executeWithoutResult(status -> {
				dsl.execute("insert into public.ont_audit_test_resource(id,name) values (?::uuid,?)", id, "资源");
				audit.recordOperation(
						new OperationAuditEvent("MENU", id, "DELETE", ACTOR, "删除测试资源", before, null, TARGET, 7L));
				dsl.execute("delete from public.ont_audit_test_resource where id=?::uuid", id);
			});
			var row = dsl.fetchOne("""
					select actor_issuer,actor_subject,target_issuer,target_subject,resource_version,
					previous_state ->> 'name' as previous_name,
					previous_state -> 'parentId' = 'null'::jsonb as has_json_null,
					jsonb_typeof(previous_state) as previous_kind,
					resulting_state is null as result_absent, occurred_at is not null as has_time
					from public.ont_operation_audit where resource_type='MENU' and resource_id=?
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
					where conrelid='public.ont_operation_audit'::regclass and contype='f'
					""").get(0, Integer.class)).isZero();
		});
	}

	/** 完整审计用例可独立开启事务，业务调用时仍加入业务事务。 */
	@Test
	void recordsStandaloneAuditAtomicallyWithoutRequiringCallerTransaction() {
		withContext(context -> {
			OperationAuditService audit = context.getBean(OperationAuditService.class);
			OperationAuditEvent event = event("ROLE", UUID.randomUUID().toString(), "CREATE", null, null);
			audit.recordOperation(event);
			assertThat(auditCount(context.getBean(DSLContext.class))).isEqualTo(1);
			assertThatThrownBy(() -> audit.recordOperation(null)).isInstanceOf(BusinessException.class);
			assertThat(auditCount(context.getBean(DSLContext.class))).isEqualTo(1);
		});
	}

	/** 提交与主动回滚均同时作用于业务写入和审计，不得遗留独立成功审计。 */
	@Test
	void commitsAndRollsBackBusinessAndAuditTogether() {
		withContext(context -> {
			DSLContext dsl = context.getBean(DSLContext.class);
			OperationAuditService audit = context.getBean(OperationAuditService.class);
			TransactionTemplate transaction = transaction(context);
			transaction.executeWithoutResult(status -> insertBusinessAndAudit(dsl, audit, "CREATE"));
			assertThat(businessCount(dsl)).isEqualTo(1);
			assertThat(auditCount(dsl)).isEqualTo(1);
			transaction.executeWithoutResult(status -> {
				insertBusinessAndAudit(dsl, audit, "CREATE");
				status.setRollbackOnly();
			});
			assertThat(businessCount(dsl)).isEqualTo(1);
			assertThat(auditCount(dsl)).isEqualTo(1);
		});
	}

	/** 数据库审计约束故障必须回滚前面的业务变更。 */
	@Test
	void rollsBackBusinessWhenAuditConstraintFails() {
		withContext(context -> {
			DSLContext dsl = context.getBean(DSLContext.class);
			OperationAuditService audit = context.getBean(OperationAuditService.class);
			dsl.execute(
					"alter table public.ont_operation_audit add constraint reject_test_operation check (operation <> 'REJECT_TEST')");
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
			OperationAuditService audit = context.getBean(OperationAuditService.class);
			Map<String, Object> oversized = Map.of("name", "汉".repeat(44000));
			for (boolean previous : new boolean[] { true, false }) {
				assertThatThrownBy(() -> transaction(context).executeWithoutResult(status -> {
					String id = UUID.randomUUID().toString();
					dsl.execute("insert into public.ont_audit_test_resource(id,name) values (?::uuid,?)", id, "资源");
					audit.recordOperation(event("DICTIONARY", id, "CREATE", previous ? oversized : null,
							previous ? null : oversized));
				})).isInstanceOf(RuntimeException.class);
				assertThat(businessCount(dsl)).isZero();
				assertThat(auditCount(dsl)).isZero();
			}
			Map<String, Object> allowed = Map.of("name", "汉".repeat(43000));
			transaction(context).executeWithoutResult(status -> audit
				.recordOperation(event("DICTIONARY", UUID.randomUUID().toString(), "CREATE", null, allowed)));
			assertThat(dsl.fetchOne("""
					select length(resulting_state ->> 'name') from public.ont_operation_audit
					""").get(0, Integer.class)).isEqualTo(43000);
		});
	}

	/**
	 * 装配真实数据库与独立审计配置，测试只创建临时业务资源表。
	 * @param assertions 已完成迁移的隔离上下文断言
	 */
	private void withContext(Consumer<AssertableApplicationContext> assertions) {
		new ApplicationContextRunner()
			.withConfiguration(AutoConfigurations.of(DataSourceAutoConfiguration.class,
					DataSourceTransactionManagerAutoConfiguration.class, TransactionAutoConfiguration.class,
					JooqAutoConfiguration.class, FlywayAutoConfiguration.class))
			.withUserConfiguration(OperationAuditConfiguration.class)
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
	private OperationAuditEvent event(String type, String id, String operation, Map<String, Object> previous,
			Map<String, Object> resulting) {
		return new OperationAuditEvent(type, id, operation, ACTOR, "测试普通操作", previous, resulting, null, null);
	}

	/**
	 * 在同一调用方事务内先写业务资源，再调用代理审计服务。
	 * @param dsl 隔离数据库上下文
	 * @param audit 代理审计服务
	 * @param operation 操作编码
	 */
	private void insertBusinessAndAudit(DSLContext dsl, OperationAuditService audit, String operation) {
		String id = UUID.randomUUID().toString();
		dsl.execute("insert into public.ont_audit_test_resource(id,name) values (?::uuid,?)", id, "测试资源");
		audit.recordOperation(event("DICTIONARY", id, operation, null, Map.of("name", "测试资源")));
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
		return dsl.fetchOne("select count(*) from public.ont_operation_audit").get(0, Integer.class);
	}

}
