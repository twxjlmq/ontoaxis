package io.ontoaxis.app;

import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;

import io.ontoaxis.access.repository.impl.JooqAuthorizationWriteLock;
import io.ontoaxis.access.repository.impl.JooqIdentityMappingRepository;
import io.ontoaxis.access.repository.impl.JooqPermissionRepository;
import io.ontoaxis.access.repository.impl.JooqRolePermissionRepository;
import io.ontoaxis.access.repository.impl.JooqRoleRepository;
import io.ontoaxis.access.repository.impl.JooqSubjectRoleRepository;
import io.ontoaxis.platform.audit.OperationAuditEvent;
import io.ontoaxis.platform.persistence.jooq.AbstractJooqRepository;
import io.ontoaxis.platform.security.identity.AuthenticatedIdentity;
import io.ontoaxis.platform.web.BusinessException;
import io.ontoaxis.system.repository.JooqMenuRepository;
import io.ontoaxis.system.repository.JooqOperationAuditRepository;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.jooq.DSLContext;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

/**
 * 验证公共仓储的数据库生命周期、严格ID及各业务仓储原有的缺省行为。
 * <p>
 * 不模拟业务SQL；实际事务、锁及查询由已有PG18集成测试验证。
 * </p>
 *
 * @author 乌草坡
 * @since 0.1.0
 */
class JooqRepositorySupportTest {

	private static final String ROLE_ID = "123e4567-e89b-12d3-a456-426614174000";

	/** 获取上下文不复制、不新建连接，也不提前创建缺少数据库的异常。 */
	@Test
	void reusesConfiguredContextWithoutCreatingFailure() {
		DSLContext dslContext = mock(DSLContext.class);
		AtomicInteger failures = new AtomicInteger();
		var repository = new TestJooqRepository(Optional.of(dslContext), () -> {
			failures.incrementAndGet();
			return new IllegalStateException("unexpected");
		});
		assertThat(repository.available()).isTrue();
		assertThat(repository.context()).isSameAs(dslContext);
		assertThat(failures.get()).isZero();
		verifyNoInteractions(dslContext);
	}

	/** 可用性检查没有副作用，实际请求缺少的数据库时才按模块策略创建异常。 */
	@Test
	void createsModuleFailureOnlyWhenDatabaseIsRequired() {
		AtomicInteger failures = new AtomicInteger();
		var repository = new TestJooqRepository(Optional.empty(), () -> {
			failures.incrementAndGet();
			return new BusinessException(503, "CUSTOM_UNAVAILABLE", "测试策略");
		});
		assertThat(repository.available()).isFalse();
		assertThat(failures.get()).isZero();
		assertDatabaseFailure(repository::context, 503, "CUSTOM_UNAVAILABLE");
		assertThat(failures.get()).isEqualTo(1);
	}

	/** 规范大小写均可，宽松短格式、空值与无效文本必须是受控400。 */
	@Test
	void parsesOnlyCanonicalUuidStrings() {
		var repository = new TestJooqRepository(mock(DSLContext.class));
		assertThat(repository.identifier(ROLE_ID)).isEqualTo(UUID.fromString(ROLE_ID));
		assertThat(repository.identifier(ROLE_ID.toUpperCase(java.util.Locale.ROOT)))
			.isEqualTo(UUID.fromString(ROLE_ID));
		for (String invalid : new String[] { null, "", " ", "1-1-1-1-1", "not-a-uuid", ROLE_ID + " " }) {
			assertDatabaseFailure(() -> repository.identifier(invalid), 400, "INVALID_ID");
		}
	}

	/** 验证缺少数据库上下文时准入查询的空结果与授权锁可用性契约。 */
	@Test
	void preservesEmptyAdmissionResultsWithoutDatabase() {
		assertThat(new JooqSubjectRoleRepository(Optional.empty()).findEffectiveRoleCodes("issuer", "subject"))
			.isEmpty();
		assertThat(new JooqRolePermissionRepository(Optional.empty())
			.findEffectivePermissionCodes(new AuthenticatedIdentity("issuer", "subject", null))).isEmpty();
		assertThat(new JooqAuthorizationWriteLock(Optional.empty()).hasDataSource()).isFalse();
	}

	/** 管理查询、菜单、审计和授权锁缺少数据库时仍使用各自原有状态与编码。 */
	@Test
	void preservesEachRepositoryDatabaseFailurePolicy() {
		assertDatabaseFailure(() -> new JooqRoleRepository(Optional.empty()).getRoleById(ROLE_ID), 403,
				"DATABASE_REQUIRED");
		assertDatabaseFailure(
				() -> new JooqPermissionRepository(Optional.empty()).findEnabledPermissionCodes(java.util.List.of()),
				403, "DATABASE_REQUIRED");
		assertDatabaseFailure(
				() -> new JooqIdentityMappingRepository(Optional.empty()).existsIdentity("issuer", "subject"), 403,
				"DATABASE_REQUIRED");
		assertDatabaseFailure(() -> new JooqSubjectRoleRepository(Optional.empty()).findRoleMembers(ROLE_ID), 403,
				"DATABASE_REQUIRED");
		assertDatabaseFailure(() -> new JooqRolePermissionRepository(Optional.empty()).findRolePermissionCodes(ROLE_ID),
				403, "DATABASE_REQUIRED");
		assertDatabaseFailure(() -> new JooqMenuRepository(Optional.empty()).findAll(), 503, "MENU_UNAVAILABLE");
		OperationAuditEvent event = new OperationAuditEvent("ROLE", ROLE_ID, "CREATE",
				new AuthenticatedIdentity("issuer", "subject", null), "测试事件", null, null, null, null);
		assertDatabaseFailure(
				() -> new JooqOperationAuditRepository(Optional.empty()).insertOperation(event, null, null), 503,
				"AUDIT_UNAVAILABLE");
		assertDatabaseFailure(() -> new JooqAuthorizationWriteLock(Optional.empty()).acquireAuthorizationWriteLock(),
				403, "DATABASE_REQUIRED");
	}

	/** 必需上下文模式构造时拒绝null，正常上下文保持同一实例。 */
	@Test
	void requiresContextForMandatoryDatabaseMode() {
		DSLContext dslContext = mock(DSLContext.class);
		var repository = new TestJooqRepository(dslContext);
		assertThat(repository.available()).isTrue();
		assertThat(repository.context()).isSameAs(dslContext);
		assertThatThrownBy(() -> new TestJooqRepository((DSLContext) null)).isInstanceOf(NullPointerException.class);
	}

	/**
	 * 核对受控错误，而不是任意异常都算测试通过。
	 * @param operation 待验证调用
	 * @param status 预期状态
	 * @param code 预期稳定编码
	 */
	private void assertDatabaseFailure(ThrowingCallable operation, int status, String code) {
		assertThatThrownBy(operation).isInstanceOfSatisfying(BusinessException.class, exception -> {
			assertThat(exception.status()).isEqualTo(status);
			assertThat(exception.code()).isEqualTo(code);
		});
	}

	/**
	 * 只公开受保护能力供契约测试，不添加生产入口或模拟业务仓储。
	 *
	 * @author 乌草坡
	 * @since 0.1.0
	 */
	private static class TestJooqRepository extends AbstractJooqRepository {

		/**
		 * 装配可缺省上下文及模块失败策略。
		 * @param dslContext 可缺省上下文
		 * @param failureSupplier 模块失败策略
		 */
		TestJooqRepository(Optional<DSLContext> dslContext, Supplier<? extends RuntimeException> failureSupplier) {
			super(dslContext, failureSupplier);
		}

		/**
		 * 装配必需上下文。
		 * @param dslContext 非空上下文
		 */
		TestJooqRepository(DSLContext dslContext) {
			super(dslContext);
		}

		/**
		 * @return 当前上下文可用性
		 */
		boolean available() {
			return hasDslContext();
		}

		/**
		 * @return 配置的上下文；缺少时按策略拒绝
		 */
		DSLContext context() {
			return requireDslContext();
		}

		/**
		 * 验证公共UUID转换。
		 * @param id 字符串标识
		 * @return 规范UUID
		 */
		UUID identifier(String id) {
			return parseUuid(id);
		}

	}

}
