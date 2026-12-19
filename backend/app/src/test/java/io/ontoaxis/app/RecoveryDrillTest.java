package io.ontoaxis.app;

import java.sql.DriverManager;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import io.ontoaxis.core.util.SafeLogger;
import org.flywaydb.core.Flyway;
import org.jooq.SQLDialect;
import org.jooq.impl.DSL;
import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * 所有工具只在一次性容器内运行。跨版本升级后将自定义格式备份还原到全新数据库。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Testcontainers
class RecoveryDrillTest {

	private static final SafeLogger LOG = SafeLogger.getLogger(RecoveryDrillTest.class);

	@Container
	static final PostgreSQLContainer postgres = new PostgreSQLContainer(
			DockerImageName.parse("postgres@sha256:e742a2668255221388004f3a42b6150a2103f5054ab3a4a93ae9e4f01e551c35")
				.asCompatibleSubstituteFor("postgres"));

	/**
	 * 已有数据集定义与新增检查配置必须在升级和旁路恢复后仍可联合查询。
	 * @throws Exception 数据库连接或容器命令异常
	 */
	@Test
	void upgradesAndRestoresWithoutChangingTheSource() throws Exception {
		String source = postgres.getJdbcUrl();
		String restored = source.replace("/" + postgres.getDatabaseName(), "/drill_copy");
		assertThat(restored).isNotEqualTo(source);
		var key = UUID.randomUUID();
		var old = Flyway.configure()
			.dataSource(source, postgres.getUsername(), postgres.getPassword())
			.target("102")
			.load();
		old.migrate();
		try (var connection = DriverManager.getConnection(source, postgres.getUsername(), postgres.getPassword())) {
			var db = DSL.using(connection, SQLDialect.POSTGRES);
			db.execute(
					"""
														with manifest as (
							insert into ont_dataset_manifest(id,issuer,subject,output_id,owner_name,name,category,grain,description,current_version,latest_version,creator_id,updater_id)
							values(?,'drill','owner','out','owner','恢复演练','','','',1,1,'owner','owner') returning id)
							insert into ont_dataset_definition(manifest_id,revision,definition,creator_id)
							select id,1,'{"name":"恢复演练","plan":{"release":1}}'::jsonb,'owner' from manifest
							""",
					key);
			long start = System.nanoTime();
			var upgrade = Flyway.configure().dataSource(source, postgres.getUsername(), postgres.getPassword()).load();
			var applied = upgrade.migrate();
			assertThat(applied.migrationsExecuted).isPositive();
			upgrade.validate();
			LOG.info("隔离升级完成 migrations={} elapsedMs={}", applied.migrationsExecuted, elapsed(start));
			db.execute(
					"""
							insert into ont_dataset_quality_rule(manifest_id,revision,version,minimum_rows,maximum_rows,change_percent,creator_id,updater_id)
							values(?,1,1,5,100,15,'owner','owner')
							""",
					key);
			start = System.nanoTime();
			execute("pg_dump", "--username", postgres.getUsername(), "--format=custom", "--file=/tmp/ontoaxis.dump",
					postgres.getDatabaseName());
			execute("pg_restore", "--list", "/tmp/ontoaxis.dump");
			LOG.info("业务库隔离备份及目录核验完成 elapsedMs={}", elapsed(start));
			db.execute("update ont_dataset_quality_rule set minimum_rows=7 where manifest_id=?", key);
			start = System.nanoTime();
			execute("createdb", "--username", postgres.getUsername(), "--template=template0", "drill_copy");
			execute("pg_restore", "--username", postgres.getUsername(), "--exit-on-error", "--single-transaction",
					"--dbname=drill_copy", "/tmp/ontoaxis.dump");
			var copy = Flyway.configure().dataSource(restored, postgres.getUsername(), postgres.getPassword()).load();
			copy.validate();
			assertThat(copy.migrate().migrationsExecuted).isZero();
			try (var isolated = DriverManager.getConnection(restored, postgres.getUsername(), postgres.getPassword())) {
				var check = DSL.using(isolated, SQLDialect.POSTGRES).fetchSingle("""
						select m.subject,d.definition->>'name',q.minimum_rows,q.creator_id from ont_dataset_manifest m
						join ont_dataset_definition d on d.manifest_id=m.id and d.revision=m.current_version
						join ont_dataset_quality_rule q using(manifest_id,revision)
						where m.id=? and m.issuer='drill'
						""", key);
				assertThat(check.intoArray()).containsExactly("owner", "恢复演练", 5, "owner");
			}
			assertThat(db.fetchSingle("select minimum_rows from ont_dataset_quality_rule where manifest_id=?", key)
				.get(0, Integer.class)).isEqualTo(7);
			LOG.info("业务库旁路恢复、迁移及快照一致性核验完成 elapsedMs={}", elapsed(start));
		}
	}

	/**
	 * @param start 单调时钟起点，单位纳秒
	 * @return 从指定起点到当前的毫秒数
	 */
	private static long elapsed(long start) {
		return TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start);
	}

	/**
	 * 只调用容器自带的 PostgreSQL 客户端。
	 * @param command 工具名和独立的参数
	 * @throws Exception 容器中无法执行指定工具
	 */
	private void execute(String... command) throws Exception {
		var result = postgres.execInContainer(command);
		assertThat(result.getExitCode()).as("%s failed: %s", command[0], result.getStderr()).isZero();
	}

}
