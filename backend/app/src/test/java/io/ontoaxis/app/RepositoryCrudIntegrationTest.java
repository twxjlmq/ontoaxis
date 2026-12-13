package io.ontoaxis.app;

import java.sql.DriverManager;
import static io.ontoaxis.app.RepositoryTestTransactions.write;
import static io.ontoaxis.app.RepositoryTestTransactions.writeResult;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

import jakarta.persistence.EntityManagerFactory;

import io.ontoaxis.core.event.DataChangeEvent;
import io.ontoaxis.core.event.DataChangeEvent.ChangeType;
import io.ontoaxis.core.repository.BaseRepository;
import io.ontoaxis.core.repository.jpa.DefaultJpaRepository;
import io.ontoaxis.core.repository.jpa.EventPublishingJpaRepositoryFactoryBean;
import io.ontoaxis.core.entity.AbstractRecordEntity;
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
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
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
					"create table repository_test_entity(id varchar(50) primary key,name varchar(80) not null,version bigint not null,creator varchar(25),creator_id varchar(50),create_time timestamp,updater varchar(25),updater_id varchar(50),update_time timestamp)");
		}
	}

	/** JPA 原生保留创建字段，仓储只发布实体标识与变更类型。 */
	@Test
	void preservesCreatorAndPublishesActualChangeType() {
		withContext(context -> {
			var repository = repository(context);
			var recorder = context.getBean(Recorder.class);
			var entity = new TestEntity();
			entity.setName("初始");
			entity.setCreatorId("first");
			entity.setCreator("first姓名");
			write(context, () -> repository.save(entity));
			assertThat(entity.getCreatorId()).isEqualTo("first");
			assertThat(entity.getCreator()).isEqualTo("first姓名");
			assertThat(entity.getCreateTime()).isNotNull();
			var created = entity.getCreateTime();
			var update = repository.find(entity.getId());
			update.setName("更新");
			update.setCreatorId("篡改");
			update.setCreateTime(java.time.LocalDateTime.MIN);
			update.setUpdaterId("second");
			update.setUpdater("second姓名");
			write(context, () -> repository.update(update));
			var saved = repository.find(entity.getId());
			assertThat(saved.getCreatorId()).isEqualTo("first");
			assertThat(saved.getCreateTime()).isEqualTo(created);
			assertThat(saved.getUpdaterId()).isEqualTo("second");
			assertThat(saved.getUpdater()).isEqualTo("second姓名");
			assertThat(saved.getUpdateTime()).isAfterOrEqualTo(created);
			assertThat(recorder.events).extracting(DataChangeEvent::changeType)
				.containsExactly(ChangeType.CREATE, ChangeType.UPDATE);
			assertThat(recorder.events).extracting(change -> (Object) change.entity().getId())
				.containsOnly(entity.getId());
			assertThat(recorder.events.getFirst()).isExactlyInstanceOf(io.ontoaxis.core.event.SaveEntityEvent.class);
			assertThat(recorder.events.getLast()).isExactlyInstanceOf(io.ontoaxis.core.event.UpdateEntityEvent.class);
			assertThat(((TestEntity) recorder.events.getFirst().entity()).getName()).isEqualTo("初始");
			assertThat(((TestEntity) recorder.events.getLast().entity()).getName()).isEqualTo("更新");
		});
	}

	/** 托管实体保存时，Spring 监听器在提交后接收更新事件。 */
	@Test
	void publishesManagedEntityUpdateAfterCommit() {
		withContext(context -> {
			var repository = repository(context);
			var recorder = context.getBean(Recorder.class);
			var entity = new TestEntity();
			entity.setName("数据库原值");
			write(context, () -> repository.save(entity));
			recorder.events.clear();
			var transaction = new TransactionTemplate(context.getBean(PlatformTransactionManager.class));
			transaction.executeWithoutResult(status -> {
				var manager = org.springframework.orm.jpa.SharedEntityManagerCreator
					.createSharedEntityManager(context.getBean(EntityManagerFactory.class));
				var managed = manager.find(TestEntity.class, entity.getId());
				managed.setName("托管修改");
				repository.update(managed);
				assertThat(recorder.events).isEmpty();
			});
			assertThat(recorder.events).hasSize(1);
			assertThat(recorder.events.getFirst().changeType()).isEqualTo(ChangeType.UPDATE);
			assertThat(repository.find(entity.getId()).getName()).isEqualTo("托管修改");
		});
	}

	/** 混合保存返回JPA结果，逐实体及全部删除入口保留快照；失败保存不发布成功事件。 */
	@Test
	void supportsMixedSaveAndAllDeleteOverloads() {
		withContext(context -> {
			var repository = repository(context);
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
			assertThat(recorder.events.get(1).changeType()).isEqualTo(ChangeType.UPDATE);
			assertThat(repository.finds()).hasSize(2);
			write(context, () -> repository.deleteAll(List.of(saved.getFirst())));
			assertThat(recorder.events).hasSize(4);
			write(context, () -> repository.deleteAllInBatch());
			assertThat(recorder.events).hasSize(5);
			assertThat(recorder.events.getLast()).isExactlyInstanceOf(io.ontoaxis.core.event.DeleteEntityEvent.class);
			assertThat(((TestEntity) recorder.events.getLast().entity()).getName()).isEqualTo("批量新增");
			assertThat(repository.finds()).isEmpty();
			write(context, () -> repository.deleteAll());
			assertThat(recorder.events).hasSize(5);
			var invalid = new TestEntity();
			assertThat(org.assertj.core.api.Assertions
				.catchThrowable(() -> writeResult(context, () -> repository.saveAndFlush(invalid)))).isNotNull();
			assertThat(recorder.events).hasSize(5);
			assertThat(repository.finds()).isEmpty();
		});
	}

	/** 普通find应复用JPA一级缓存，不进行字段投影或创建另一个实体实例。 */
	@Test
	void findUsesJpaManagedEntityAndFindsUsesNativeQuery() {
		withContext(context -> {
			var repository = repository(context);
			var entity = new TestEntity();
			entity.setName("原生查询");
			var original = entity;
			entity = writeResult(context, () -> repository.save(original));
			String id = entity.getId();
			var transaction = new TransactionTemplate(context.getBean(PlatformTransactionManager.class));
			transaction.executeWithoutResult(status -> {
				var manager = org.springframework.orm.jpa.SharedEntityManagerCreator
					.createSharedEntityManager(context.getBean(EntityManagerFactory.class));
				var managed = manager.find(TestEntity.class, id);
				assertThat(repository.find(id)).isSameAs(managed);
				assertThat(repository.finds()).containsExactly(managed);
			});
			assertThat(repository.find(UUID.randomUUID().toString())).isNull();
		});
	}

	/**
	 * @param context 隔离测试容器
	 * @return 与真实 JPA 事务共享 EntityManager 的仓储
	 */
	private TestRepository repository(AssertableApplicationContext context) {
		return context.getBean(TestRepository.class);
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
	 * 测试 Spring Data 生成的实体仓储。
	 *
	 * @author 乌草坡
	 * @since 0.1.0
	 */
	public interface TestRepository extends BaseRepository<TestEntity> {

	}

	/**
	 * 仅测试用持久化实体，真实业务不包含此表。
	 *
	 * @author 乌草坡
	 * @since 0.1.0
	 */
	@jakarta.persistence.Entity(name = "RepositoryTestEntity")
	@jakarta.persistence.Table(name = "repository_test_entity")
	@jakarta.persistence.Access(jakarta.persistence.AccessType.FIELD)
	public static class TestEntity extends AbstractRecordEntity {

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
	 * 提交后的独立消费者。
	 *
	 * @author 乌草坡
	 * @since 0.1.0
	 */
	static class Recorder {

		final List<DataChangeEvent> events = new CopyOnWriteArrayList<>();

		@org.springframework.transaction.event.TransactionalEventListener(fallbackExecution = true)
		public void onDataChange(DataChangeEvent change) {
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
	@EnableJpaRepositories(basePackageClasses = TestRepository.class, considerNestedRepositories = true,
			includeFilters = @ComponentScan.Filter(type = FilterType.ASSIGNABLE_TYPE, classes = TestRepository.class),
			repositoryBaseClass = DefaultJpaRepository.class,
			repositoryFactoryBeanClass = EventPublishingJpaRepositoryFactoryBean.class,
			enableDefaultTransactions = false)
	static class TestConfiguration {

		/**
		 * @return 提交后观测器
		 */
		@Bean
		Recorder recorder() {
			return new Recorder();
		}

	}

}
