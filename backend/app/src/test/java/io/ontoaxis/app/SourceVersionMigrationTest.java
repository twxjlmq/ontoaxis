package io.ontoaxis.app;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.sql.DriverManager;
import java.util.HexFormat;
import org.flywaydb.core.Flyway;
import org.jooq.SQLDialect;
import org.jooq.impl.DSL;
import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 使用临时数据库验证数据接入建表、版本约束及接口级联清理。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Testcontainers
class SourceVersionMigrationTest {

	@Container
	static final PostgreSQLContainer postgres = new PostgreSQLContainer(
			DockerImageName.parse("postgres@sha256:e742a2668255221388004f3a42b6150a2103f5054ab3a4a93ae9e4f01e551c35")
				.asCompatibleSubstituteFor("postgres"));

	/**
	 * 验证空库初始化和重复启动，接口删除只清理自身版本。
	 * @throws Exception 临时数据库连接或摘要计算失败
	 */
	@Test
	void preservesSourceSnapshots() throws Exception {
		var migration = Flyway.configure()
			.dataSource(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword())
			.load();
		assertThat(migration.migrate().migrationsExecuted).isPositive();
		assertThat(migration.migrate().migrationsExecuted).isZero();
		try (var connection = DriverManager.getConnection(postgres.getJdbcUrl(), postgres.getUsername(),
				postgres.getPassword())) {
			var database = DSL.using(connection, SQLDialect.POSTGRES);
			database.execute(
					"""
							insert into ont_data_source(id,issuer,subject,owner_name,name,purpose,enabled,updater,created_at,updated_at,version,content_version,connector,source_address)
							values ('api','issuer','user','用户','接口','接入',true,'用户',now(),now(),3,3,'rest-api','https://api.example'),
							('doc','issuer','user','用户','文档','接入',true,'用户',now(),now(),2,2,'online-document','https://docs.example')
							""");
			String json = """
					[{"订单编号":9007199254740993}]
					""".strip();
			database.execute(
					"""
							insert into ont_api_endpoint(id,source_id,name,method,path,rules,enabled,updated_at,config_updater,config_version,record_count,synced_at,snapshot,snapshot_source_version,version)
							values ('orders','api','订单','GET','orders','{}',true,now(),'用户',2,1,now(),?,3,6)
							""",
					json);
			byte[] pdf = { '%', 'P', 'D', 'F', '-', 0, -1 };
			String digest = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(pdf));
			byte[] expected = json.getBytes(StandardCharsets.UTF_8);
			database.execute("""
					insert into ont_source_version(id,source_id,endpoint_id,source_version,generation,version_number,
					    content_type,content,size_bytes,record_count,sha256,created_at,actor,restored_from)
					values ('json','api','orders',3,0,1,'application/json',?,?,1,?,now(),'用户',0),
					       ('pdf','doc',null,2,0,1,'application/pdf',?,?,0,?,now(),'定时同步',0)
					""", expected, expected.length,
					HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(expected)), pdf, pdf.length,
					digest);
			var orders = database.fetchSingle(
					"select content,sha256,record_count from ont_source_version where endpoint_id='orders' and source_version=3 and version_number=1");
			assertThat(orders.get("content", byte[].class)).isEqualTo(expected);
			assertThat(orders.get("sha256", String.class))
				.isEqualTo(HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(expected)));
			assertThat(orders.get("record_count", Integer.class)).isEqualTo(1);
			database.execute(
					"update ont_api_endpoint set record_count=10000,snapshot=repeat('x',4194304) where id='orders'");
			assertThatThrownBy(
					() -> database.execute("update ont_api_endpoint set record_count=10001 where id='orders'"))
				.isInstanceOf(org.jooq.exception.DataAccessException.class)
				.hasMessageContaining("ont_api_endpoint_record_count_check");
			database.execute(
					"update ont_data_source set remote_auth_type='FEISHU',remote_auth_ciphertext='fixture' where id='doc'");
			assertThatThrownBy(() -> database.execute(
					"update ont_data_source set remote_auth_type='FEISHU',remote_auth_ciphertext='fixture' where id='api'"))
				.isInstanceOf(org.jooq.exception.DataAccessException.class)
				.hasMessageContaining("ck_remote_source_auth");
			database.execute("delete from ont_api_endpoint where id='orders'");
			var document = database.fetchSingle("select source_id,content,sha256 from ont_source_version");
			assertThat(document.get("source_id", String.class)).isEqualTo("doc");
			assertThat(document.get("content", byte[].class)).isEqualTo(pdf);
			assertThat(document.get("sha256", String.class)).isEqualTo(digest);
			verifyRawTableFingerprint(database);
		}
	}

	/** 使用实际登记算法验证指纹格式约束及字段顺序。 */
	private void verifyRawTableFingerprint(org.jooq.DSLContext database) {
		var table = new io.ontoaxis.dataconnection.entity.OntRawTable("api", "public", "orders");
		var columns = java.util.List.of(new io.ontoaxis.dataconnection.dto.SourceMetadataDTO("编号", "bigint"),
				new io.ontoaxis.dataconnection.dto.SourceMetadataDTO("a|b", "varchar(32)"));
		table.replace(columns);
		String fingerprint = table.summary().fingerprint();
		database.execute(
				"""
						insert into ont_raw_table(id,source_id,schema_name,table_name,field_count,fields,synced_at,version,fingerprint)
						values ('table','api','public','orders',2,'[{"name":"编号","type":"bigint"},{"name":"a|b","type":"varchar(32)"}]',now(),0,?)
						""",
				fingerprint);
		assertThatThrownBy(() -> database.execute("update ont_raw_table set fingerprint='invalid'"))
			.isInstanceOf(org.jooq.exception.DataAccessException.class)
			.hasMessageContaining("ont_raw_table_fingerprint_format");
		table.replace(columns.reversed());
		assertThat(table.summary().fingerprint()).isNotEqualTo(fingerprint);
	}

}
