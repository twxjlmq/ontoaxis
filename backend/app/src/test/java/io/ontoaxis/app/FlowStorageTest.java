package io.ontoaxis.app;

import java.sql.DriverManager;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import io.ontoaxis.core.audit.ResourceAuditService;
import io.ontoaxis.core.dto.ChangeAuditLogDTO;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.pipeline.dto.FlowFaultDTO;
import io.ontoaxis.pipeline.dto.FlowInputDTO;
import io.ontoaxis.pipeline.dto.FlowNodeDTO;
import io.ontoaxis.pipeline.dto.SaveFlowDTO;
import io.ontoaxis.pipeline.repository.impl.JooqFlowRepository;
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
 * 用隔离的 PostgreSQL 验证真实的规则版本、归属和质量问题记录。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Testcontainers
class FlowStorageTest {

	@Container
	static final PostgreSQLContainer postgres = new PostgreSQLContainer(
			DockerImageName.parse("postgres@sha256:e742a2668255221388004f3a42b6150a2103f5054ab3a4a93ae9e4f01e551c35")
				.asCompatibleSubstituteFor("postgres"));

	/** 修改与删除不应破坏已部署版本、依赖或最初的问题证据。 */
	@Test
	void preservesDeployedRulesAndCheckResults() throws Exception {
		var flyway = Flyway.configure()
			.dataSource(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword())
			.load();
		flyway.migrate();
		assertThat(flyway.migrate().migrationsExecuted).isZero();
		try (var connection = DriverManager.getConnection(postgres.getJdbcUrl(), postgres.getUsername(),
				postgres.getPassword())) {
			var db = DSL.using(connection, SQLDialect.POSTGRES);
			assertThat(db.fetch(
					"select m.name from sys_menu m join sys_menu_route r on m.id=r.menu_id where r.route_path in ('/pipeline/flows','/dataset/definitions')")
				.getValues("name", String.class)).containsExactlyInAnyOrder("Pipeline Builder", "数据集");
			assertThat(db.fetch("""
					select o.permission_code from sys_menu_operation o join sys_menu_route r on r.menu_id=o.menu_id
					where r.route_path in ('/pipeline/flows','/dataset/definitions')
					""").getValues("permission_code", String.class)).containsExactlyInAnyOrder("pipeline:flow:create",
					"pipeline:flow:update", "pipeline:flow:delete", "pipeline:flow:execute", "pipeline:flow:publish",
					"dataset:definition:create", "dataset:definition:publish", "dataset:definition:execute",
					"dataset:definition:export", "dataset:definition:delete");
			var events = new ArrayList<ChangeAuditLogDTO>();
			var repository = new JooqFlowRepository(Optional.of(db),
					new ResourceAuditService(event -> events.add((ChangeAuditLogDTO) event)));
			var actor = new AuthenticatedIdentity("issuer", "owner", "负责人");
			var other = new AuthenticatedIdentity("other", "owner", "另一用户");
			var node = new FlowNodeDTO("source", "SOURCE", 10, 20, List.of(), "erp", "orders", "ERP / public.orders",
					List.of("id"), null, null, null, null, null, null, null, "订单", null, null, null, null);
			var draft = new SaveFlowDTO("订单管道", "历史快照", 0, List.of(node));
			var id = repository.insert(actor, draft);
			var initial = repository.draft(actor, id).audit();
			assertThat(initial.creatorId()).isEqualTo(actor.subject());
			assertThat(initial.creator()).isEqualTo("负责人");
			assertThat(initial.createTime()).isNotNull();
			assertThat(repository.list(actor, "快照", 1, 1).total()).isOne();
			assertThat(repository.list(other, "", 1, 20).total()).isZero();
			assertThatThrownBy(() -> repository.draft(other, id)).isInstanceOf(BusinessException.class);
			var input = new FlowInputDTO("erp", "orders", 8, "a".repeat(64));
			repository.publish(actor, id, 0, List.of(input));
			assertThatThrownBy(() -> repository.update(actor, id, draft)).hasMessageContaining("已变更");
			var renamed = new AuthenticatedIdentity("issuer", "owner", "改名后");
			repository.update(renamed, id, new SaveFlowDTO("新草稿", "用途", 1, List.of()));
			assertThat(repository.draft(actor, id).name()).isEqualTo("新草稿");
			var modified = repository.draft(actor, id).audit();
			assertThat(modified.creator()).isEqualTo("负责人");
			assertThat(modified.createTime()).isEqualTo(initial.createTime());
			assertThat(modified.updater()).isEqualTo("改名后");
			assertThat(modified.updateTime()).isAfterOrEqualTo(modified.createTime());
			assertThat(repository.published(actor, id, 1).flow().audit().creator()).isEqualTo("负责人");
			assertThat(repository.published(actor, id, 1).flow().nodes()).containsExactly(node);
			assertThat(repository.published(actor, id, 1).inputs()).containsExactly(input);
			assertThatThrownBy(() -> repository.published(other, id, 1)).hasMessageContaining("不存在");
			String original = UUID.randomUUID().toString();
			repository.insertRun(actor, original, id, 1, Instant.now(), 0, "REJECTED",
					List.of(new FlowFaultDTO("gate", "必填检查未通过")));
			assertThat(repository.issues(other, id, 1, 10).total()).isZero();
			var issue = repository.issues(actor, id, 1, 10).items().getFirst();
			assertThat(issue.reason()).isEqualTo("必填检查未通过");
			assertThat(issue.audit().creator()).isEqualTo("负责人");
			assertThat(issue.runId()).isEqualTo(original);
			repository.insertRun(actor, UUID.randomUUID().toString(), id, 1, Instant.now(), 2, "SUCCEEDED", List.of());
			assertThat(repository.issues(actor, id, 1, 10).items()).containsExactly(issue);
			assertThatThrownBy(() -> repository.remove(other, id, 2)).isInstanceOf(BusinessException.class);
			repository.remove(actor, id, 2);
			assertThat(events).extracting(ChangeAuditLogDTO::operation)
				.containsExactly("CREATE", "PUBLISH", "UPDATE", "DELETE");
			assertThat(repository.list(actor, "", 1, 1).total()).isZero();
			assertThat(repository.published(actor, id, 1).flow().name()).isEqualTo("订单管道");
		}
	}

}
