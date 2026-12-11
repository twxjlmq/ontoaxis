package io.ontoaxis.app;

import java.sql.DriverManager;
import static io.ontoaxis.app.RepositoryTestTransactions.write;
import static io.ontoaxis.app.RepositoryTestTransactions.writeResult;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

import jakarta.persistence.EntityManagerFactory;

import io.ontoaxis.core.dto.DataChangeMetadataDTO;
import io.ontoaxis.core.event.AbstractDataChangeListener;
import io.ontoaxis.core.event.DataChangeEvent;
import io.ontoaxis.core.repository.jpa.AbstractJpaRepository;
import io.ontoaxis.core.repository.jpa.AbstractJpaRecordEntity;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.hibernate.autoconfigure.HibernateJpaAutoConfiguration;
import org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.boot.test.context.assertj.AssertableApplicationContext;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.transaction.autoconfigure.TransactionAutoConfiguration;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 在专用PG中验证通用记录实体的创建/更新信息、托管实体前快照及原生事件。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Testcontainers
class RepositoryCrudIntegrationTest {

	@Container
	static final PostgreSQLContainer postgres = new PostgreSQLContainer(
			DockerImageName.parse("postgres@sha256:e742a2668255221388004f3a42b6150a2103f5054ab3a4a93ae9e4f01e551c35")
				.asCompatibleSubstituteFor("postgres"))
		.withDatabaseName("repository_crud_test")
		.withUsername("repository_test")
		.withPassword(UUID.randomUUID().toString());

	/** 只重建本测试容器内的独立测试表，不读取或清理真实开发库。 */
	@BeforeEach
	void prepareFixtureTable() throws Exception {
		try (var connection = DriverManager.getConnection(postgres.getJdbcUrl(), postgres.getUsername(),
				postgres.getPassword()); var statement = connection.createStatement()) {
			statement.execute("drop table if exists repository_test_entity");
			statement.execute(
					"create table repository_test_entity(id uuid primary key,name varchar(80) not null,version bigint not null,creator varchar(255),creator_id varchar(255),create_time timestamp,updater varchar(255),updater_id varchar(255),update_time timestamp)");
		}
	}

	/** 创建/更新来源由可信元数据填入，客户端改写创建信息无效，事件仍是不可变快照。 */
	@Test
	void preservesCreatorAndUpdatesTrustedRecordMetadata() {
		withContext(context -> {
			var repository = context.getBean(TestRepository.class);
			var recorder = context.getBean(Recorder.class);
			var entity = new TestEntity();
			entity.setName("初始");
			entity.setCreatorId("伪造");
			write(context, () -> repository.save(entity, metadata("CREATE", "first")));
			assertThat(entity.getCreatorId()).isEqualTo("first");
			assertThat(entity.getCreator()).isEqualTo("first姓名");
			assertThat(entity.getCreateTime()).isNotNull();
			var created = entity.getCreateTime();
			var update = repository.find(entity.getId());
			update.setName("更新");
			update.setCreatorId("篡改");
			update.setCreateTime(java.time.LocalDateTime.MIN);
			write(context, () -> repository.update(update, metadata("UPDATE", "second")));
			var saved = repository.find(entity.getId());
			assertThat(saved.getCreatorId()).isEqualTo("first");
			assertThat(saved.getCreateTime()).isEqualTo(created);
			assertThat(saved.getUpdaterId()).isEqualTo("second");
			assertThat(saved.getUpdater()).isEqualTo("second姓名");
			assertThat(saved.getUpdateTime()).isAfterOrEqualTo(created);
			assertThat(recorder.events).hasSize(2);
			assertThat(recorder.events.get(1).before()).isEqualTo(new TestSnapshot(entity.getId(), "初始", 0));
			update.setName("稍后修改");
			assertThat(recorder.events.get(1).after()).isEqualTo(new TestSnapshot(entity.getId(), "更新", 1));
		});
	}

	/** 即使调用方传入已被修改的托管对象，变更前快照仍来自数据库投影且提交前不消费。 */
	@Test
	void capturesDatabaseBeforeStateForManagedEntity() {
		withContext(context -> {
			var repository = context.getBean(TestRepository.class);
			var recorder = context.getBean(Recorder.class);
			var entity = new TestEntity();
			entity.setName("数据库原值");
			write(context, () -> repository.save(entity));
			recorder.events.clear();
			var transaction = new TransactionTemplate(context.getBean(PlatformTransactionManager.class));
			transaction.executeWithoutResult(status -> {
				var manager = org.springframework.orm.jpa.SharedEntityManagerCreator
					.createSharedEntityManager(context.getBean(EntityManagerFactory.class));
				var managed = manager.find(TestEntity.class, UUID.fromString(entity.getId()));
				managed.setName("托管修改");
				repository.update(managed);
				assertThat(recorder.events).isEmpty();
			});
			assertThat(recorder.events).hasSize(1);
			assertThat(recorder.events.getFirst().before()).isEqualTo(new TestSnapshot(entity.getId(), "数据库原值", 0));
			assertThat(recorder.events.getFirst().after()).isEqualTo(new TestSnapshot(entity.getId(), "托管修改", 1));
		});
	}

	/** 混合保存返回JPA结果，逐实体及全部删除入口保留快照；失败保存不发布成功事件。 */
	@Test
	void supportsMixedSaveAndAllDeleteOverloads() {
		withContext(context -> {
			var repository = context.getBean(TestRepository.class);
			var recorder = context.getBean(Recorder.class);
			var first = new TestEntity();
			first.setName("原始");
			var originalFirst = first;
			first = writeResult(context, () -> repository.save(originalFirst));
			first.setName("批量更新");
			var second = new TestEntity();
			second.setName("批量新增");
			var updatedFirst = first;
			var saved = writeResult(context, () -> repository.saveAll(List.of(updatedFirst, second)));
			assertThat(saved).hasSize(2);
			assertThat(recorder.events).hasSize(3);
			assertThat(recorder.events.get(1).before()).isEqualTo(new TestSnapshot(first.getId(), "原始", 0));
			assertThat(repository.count()).isEqualTo(2);
			write(context, () -> repository.deleteAll(List.of(saved.getFirst())));
			assertThat(recorder.events).hasSize(4);
			write(context, () -> repository.deleteAllInBatch());
			assertThat(recorder.events).hasSize(5);
			assertThat(repository.count()).isZero();
			write(context, () -> repository.deleteAll());
			assertThat(recorder.events).hasSize(5);
			var invalid = new TestEntity();
			assertThat(org.assertj.core.api.Assertions
				.catchThrowable(() -> writeResult(context, () -> repository.saveAndFlush(invalid)))).isNotNull();
			assertThat(recorder.events).hasSize(5);
			assertThat(repository.count()).isZero();
		});
	}

	/** 普通find应复用JPA一级缓存，不进行字段投影或创建另一个实体实例。 */
	@Test
	void findUsesJpaManagedEntityAndFindsUsesNativeQuery() {
		withContext(context -> {
			var repository = context.getBean(TestRepository.class);
			var entity = new TestEntity();
			entity.setName("原生查询");
			var original = entity;
			entity = writeResult(context, () -> repository.save(original));
			String id = entity.getId();
			var transaction = new TransactionTemplate(context.getBean(PlatformTransactionManager.class));
			transaction.executeWithoutResult(status -> {
				var manager = org.springframework.orm.jpa.SharedEntityManagerCreator
					.createSharedEntityManager(context.getBean(EntityManagerFactory.class));
				var managed = manager.find(TestEntity.class, UUID.fromString(id));
				assertThat(repository.find(id)).isSameAs(managed);
				assertThat(repository.finds()).containsExactly(managed);
			});
			assertThat(repository.find(UUID.randomUUID().toString())).isNull();
		});
	}

	/**
	 * @param operation 操作
	 * @param subject 可信主体
	 * @return 不包含凭据的元数据
	 */
	private DataChangeMetadataDTO metadata(String operation, String subject) {
		return new DataChangeMetadataDTO("TEST_RECORD", "fixture", operation,
				new AuthenticatedIdentity("https://identity.invalid", subject, subject, subject + "姓名"), null, null,
				Map.of());
	}

	/**
	 * @param assertion 真实容器中的断言
	 */
	private void withContext(Consumer<AssertableApplicationContext> assertion) {
		new ApplicationContextRunner()
			.withConfiguration(AutoConfigurations.of(DataSourceAutoConfiguration.class,
					HibernateJpaAutoConfiguration.class, TransactionAutoConfiguration.class))
			.withUserConfiguration(TestConfiguration.class)
			.withPropertyValues("spring.datasource.url=" + postgres.getJdbcUrl(),
					"spring.datasource.username=" + postgres.getUsername(),
					"spring.datasource.password=" + postgres.getPassword(), "spring.jpa.hibernate.ddl-auto=validate")
			.run(context -> {
				assertThat(context).hasNotFailed();
				assertion.accept(context);
			});
	}

	/**
	 * 仅测试用持久化实体，真实业务不包含此表。
	 *
	 * @author 乌草坡
	 * @since 0.1.0
	 */
	@jakarta.persistence.Entity(name = "RepositoryTestEntity")
	@jakarta.persistence.Table(name = "repository_test_entity")
	public static class TestEntity extends AbstractJpaRecordEntity {

		@jakarta.persistence.Column(name = "name", length = 80, nullable = false)
		private String name;

		@jakarta.persistence.Version
		private Long version;

		/**
		 * @return 名称
		 */
		public String getName() {
			return this.name;
		}

		/**
		 * @param name 名称
		 */
		public void setName(String name) {
			this.name = name;
		}

	}

	/**
	 * 测试不可变快照，不使用审计标识也能接收事件。
	 *
	 * @param id 标识
	 * @param name 名称
	 * @param version 版本
	 * @author 乌草坡
	 * @since 0.1.0
	 */
	record TestSnapshot(String id, String name, long version) {
	}

	/**
	 * 测试通用实现，只提供主键转换与白名单快照。
	 *
	 * @author 乌草坡
	 * @since 0.1.0
	 */
	static class TestRepository extends AbstractJpaRepository<TestEntity> {

		/**
		 * @param factory 真实工厂
		 * @param publisher 原生事件
		 */
		TestRepository(Optional<EntityManagerFactory> factory, ApplicationEventPublisher publisher) {
			super(() -> new IllegalStateException("缺少测试数据库"));
		}

		@Override
		protected UUID identifier(String id) {
			return parseUuid(id);
		}

		@Override
		protected TestSnapshot snapshot(TestEntity entity) {
			return new TestSnapshot(entity.getId(), entity.name, entity.version);
		}

	}

	/**
	 * 提交后的独立消费者。
	 *
	 * @author 乌草坡
	 * @since 0.1.0
	 */
	static class Recorder extends AbstractDataChangeListener {

		final List<DataChangeEvent> events = new CopyOnWriteArrayList<>();

		@Override
		protected void handleChange(DataChangeEvent change) {
			this.events.add(change);
		}

	}

	/**
	 * 仅装配测试实体与仓储，不加入实际应用。
	 *
	 * @author 乌草坡
	 * @since 0.1.0
	 */
	@Configuration(proxyBeanMethods = false)
	@org.springframework.transaction.annotation.EnableTransactionManagement(proxyTargetClass = true)
	@EntityScan(basePackageClasses = TestEntity.class)
	@Import(io.ontoaxis.core.config.DataChangeConfiguration.class)
	static class TestConfiguration {

		/**
		 * @param factory 工厂
		 * @param publisher 原生事件
		 * @return 仓储
		 */
		@Bean
		TestRepository testRepository(Optional<EntityManagerFactory> factory, ApplicationEventPublisher publisher) {
			return new TestRepository(factory, publisher);
		}

		/**
		 * @return 提交后观测器
		 */
		@Bean
		Recorder recorder() {
			return new Recorder();
		}

	}

}
