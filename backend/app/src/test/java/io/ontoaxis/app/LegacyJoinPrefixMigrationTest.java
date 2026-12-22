package io.ontoaxis.app;

import java.sql.DriverManager;
import java.util.UUID;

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
 * 升级时保留历史发布快照的右表前缀语义，避免既有数据集计划失配。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Testcontainers
class LegacyJoinPrefixMigrationTest {

	@Container
	static final PostgreSQLContainer postgres = new PostgreSQLContainer(
			DockerImageName.parse("postgres@sha256:e742a2668255221388004f3a42b6150a2103f5054ab3a4a93ae9e4f01e551c35")
				.asCompatibleSubstituteFor("postgres"));

	/**
	 * 仅历史发布中的空 JOIN 前缀固定为 r_，已配置前缀与其他节点保持不变。
	 * @throws Exception 临时数据库连接失败
	 */
	@Test
	void preservesLegacyReleasedJoinPrefix() throws Exception {
		Flyway.configure()
			.dataSource(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword())
			.target("149")
			.load()
			.migrate();
		var flow = UUID.randomUUID();
		try (var connection = DriverManager.getConnection(postgres.getJdbcUrl(), postgres.getUsername(),
				postgres.getPassword())) {
			var db = DSL.using(connection, SQLDialect.POSTGRES);
			String legacyNodes = """
					[{"id":"s","kind":"SOURCE","inputs":[]},
					 {"id":"j1","kind":"JOIN","inputs":["s","s"],"target":""},
					 {"id":"j2","kind":"JOIN","inputs":["j1","s"],"target":""},
					 {"id":"j3","kind":"JOIN","inputs":["j2","s"],"target":"orders_"},
					 {"id":"out","kind":"OUTPUT","inputs":["j3"],"target":null}]
					""";
			String draftNodes = """
					[{"id":"j","kind":"JOIN","inputs":["s","s"],"target":""}]
					""";
			db.execute("""
					insert into ont_pipeline_flow(id,issuer,subject,name,description,nodes,version,published_version)
					values (?,'issuer','owner','旧管道','历史发布',cast(? as jsonb),2,1)
					""", flow, draftNodes);
			db.execute("""
					insert into ont_pipeline_release(flow_id,release_no,name,description,nodes,inputs)
					values (?,1,'旧管道','历史发布',cast(? as jsonb),'[]'::jsonb)
					""", flow, legacyNodes);
			Flyway.configure()
				.dataSource(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword())
				.load()
				.migrate();
			assertThat(db.fetch(
					"select value->>'target' from ont_pipeline_release, jsonb_array_elements(nodes) where flow_id=? and value->>'kind'='JOIN' order by value->>'id'",
					flow)
				.getValues(0, String.class)).containsExactly("r_", "r_", "orders_");
			assertThat(db.fetchSingle("select nodes->0->>'target' as target from ont_pipeline_flow where id=?", flow)
				.get("target", String.class)).isEmpty();
		}
	}

}
