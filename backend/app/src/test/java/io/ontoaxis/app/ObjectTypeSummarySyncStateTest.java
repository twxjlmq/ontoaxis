package io.ontoaxis.app;

import java.sql.DriverManager;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import io.ontoaxis.core.audit.ResourceAuditService;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.object.repository.impl.JooqObjectTypeRepository;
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
 * 验证类型目录只在存在运行中的正式同步时报告正在同步。
 *
 * @author 乌草坡
 * @since 0.3.0
 */
@Testcontainers
class ObjectTypeSummarySyncStateTest {

	@Container
	static final PostgreSQLContainer postgres = new PostgreSQLContainer(
			DockerImageName.parse("postgres@sha256:e742a2668255221388004f3a42b6150a2103f5054ab3a4a93ae9e4f01e551c35")
				.asCompatibleSubstituteFor("postgres"));

	@Test
	void reportsSyncingOnlyWhileFullSyncIsRunning() throws Exception {
		Flyway.configure()
			.dataSource(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword())
			.load()
			.migrate();
		try (var connection = DriverManager.getConnection(postgres.getJdbcUrl(), postgres.getUsername(),
				postgres.getPassword())) {
			var db = DSL.using(connection, SQLDialect.POSTGRES);
			var repository = new JooqObjectTypeRepository(Optional.of(db), new ResourceAuditService(event -> {
			}));
			var actor = new AuthenticatedIdentity("issuer", "owner", "负责人");
			UUID typeId = UUID.randomUUID();
			db.execute("""
					insert into ont_object_type(id,issuer,subject,owner_name,code,definition)
					values(?,?,?,?,?,cast(? as jsonb))
					""", typeId, actor.issuer(), actor.subject(), "负责人", "Order",
					"{\"code\":\"Order\",\"name\":\"Order\",\"description\":\"订单\",\"pluralName\":\"订单\",\"status\":\"ACTIVE\",\"visibility\":\"NORMAL\"}");
			db.execute("""
					insert into ont_object_type_release(type_id,release_no,definition,schema_json)
					values(?,1,'{}','{}')
					""", typeId);
			UUID runId = UUID.randomUUID();
			db.execute("""
					insert into ont_object_sync_run(id,read_id,type_id,release_no,dataset_id,revision,preview,status)
					values(?,gen_random_uuid(),?,1,gen_random_uuid(),1,true,'RUNNING')
					""", runId, typeId);

			assertThat(repository.loadTypeSummary(actor, typeId.toString()).syncing()).isFalse();
			assertThat(repository.search(actor, "Order", "", "", 1, 20).items().getFirst().syncing()).isFalse();
			assertThat(repository.explore(actor, "Order", 1, 20, Set.of()).items().getFirst().syncing()).isFalse();

			db.execute("update ont_object_sync_run set preview=false where id=?", runId);
			assertThat(repository.loadTypeSummary(actor, typeId.toString()).syncing()).isTrue();
			assertThat(repository.search(actor, "Order", "", "", 1, 20).items().getFirst().syncing()).isTrue();
			assertThat(repository.explore(actor, "Order", 1, 20, Set.of()).items().getFirst().syncing()).isTrue();

			db.execute("update ont_object_sync_run set status='SUCCEEDED',finished_at=now() where id=?", runId);
			assertThat(repository.loadTypeSummary(actor, typeId.toString()).syncing()).isFalse();
		}
	}

}
