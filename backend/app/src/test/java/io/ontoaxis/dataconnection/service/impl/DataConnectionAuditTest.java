package io.ontoaxis.dataconnection.service.impl;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Map;
import java.util.Optional;

import io.ontoaxis.core.audit.RecordAuditUtils;
import io.ontoaxis.core.audit.ResourceAuditService;
import io.ontoaxis.core.dto.ChangeAuditLogDTO;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.dataconnection.dto.ApiEndpointRulesDTO;
import io.ontoaxis.dataconnection.dto.SaveApiEndpointDTO;
import io.ontoaxis.dataconnection.entity.OntApiEndpoint;
import io.ontoaxis.dataconnection.entity.OntSourceFolder;
import io.ontoaxis.dataconnection.entity.OntSourceSyncPlan;
import io.ontoaxis.dataconnection.repository.ApiEndpointRepository;
import io.ontoaxis.dataconnection.repository.SourceFolderRepository;
import io.ontoaxis.dataconnection.repository.impl.JpaSourceWriteRepository;
import io.ontoaxis.dataconnection.vo.ApiEndpointVO;
import io.ontoaxis.dataconnection.vo.SourceFolderVO;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 核对资源变更、配置修改及后台调度分别使用其实际身份。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
class DataConnectionAuditTest {

	private final AuthenticatedIdentity actor = new AuthenticatedIdentity("issuer", "subject", "owner", "原姓名");

	private final AuthenticatedIdentity renamed = new AuthenticatedIdentity("issuer", "subject", "owner", "新姓名");

	/** 原姓名保留，后续操作以新的可信身份记录，拒绝的写入不发布变更。 */
	@Test
	void recordsFolderChangesWithTrustedIdentity() {
		var events = new ArrayList<ChangeAuditLogDTO>();
		var audit = new ResourceAuditService(event -> events.add((ChangeAuditLogDTO) event));
		var repository = mock(SourceFolderRepository.class);
		var folders = new ArrayList<OntSourceFolder>();
		when(repository.findByIssuerAndSubjectOrderByNameAscIdAsc(actor.issuer(), actor.subject())).thenReturn(folders);
		when(repository.saveAndFlush(any())).thenAnswer(call -> {
			OntSourceFolder folder = call.getArgument(0);
			if (folders.isEmpty())
				folders.add(folder);
			return folder;
		});
		var service = new SourceFolderService(Optional.of(repository), Optional.empty(), Optional.empty(),
				new JpaSourceWriteRepository(audit));
		var created = service.create(actor, null, "文件");
		assertThat(created.audit().creatorId()).isEqualTo(actor.subject());
		var changed = SourceFolderVO.fromDTO(service.update(renamed, created.id(), created.version(), null, "合同"));
		assertThat(changed.audit().creator()).isEqualTo("原姓名");
		service.update(renamed, created.id(), changed.version(), null, "合同");
		assertThat(changed.audit().updater()).isEqualTo("新姓名");
		assertThat(changed.audit().updaterId()).isEqualTo(actor.subject());
		assertThatThrownBy(() -> service.update(renamed, created.id(), created.version() + 1, null, "过期"))
			.isInstanceOf(BusinessException.class);
		assertThat(events).extracting(ChangeAuditLogDTO::operation).containsExactly("CREATE", "UPDATE");
		assertThat(events.getLast().actor()).isEqualTo(renamed);
		assertThat(events.getLast().resourceId()).isEqualTo(created.id());
		assertThat(events.getLast().summary()).doesNotContain("合同");
	}

	/** 同步快照不会把配置修改人替换为同步执行者。 */
	@Test
	void keepsConfigurationEditorSeparateFromSnapshotActor() {
		var endpoint = new OntApiEndpoint("source");
		endpoint.apply(actor, new SaveApiEndpointDTO("订单", "GET", "orders",
				new ApiEndpointRulesDTO(Map.of(), "", "", Map.of()), true, 1, null));
		var events = new ArrayList<ChangeAuditLogDTO>();
		var writes = new JpaSourceWriteRepository(
				new ResourceAuditService(event -> events.add((ChangeAuditLogDTO) event)));
		var endpoints = mock(ApiEndpointRepository.class);
		when(endpoints.saveAndFlush(endpoint)).thenReturn(endpoint);
		writes.saveSnapshot(endpoints, renamed, endpoint, false);
		var item = ApiEndpointVO.fromDTO(endpoint.view());
		assertThat(item.updater()).isEqualTo("原姓名");
		assertThat(item.audit().creator()).isEqualTo("原姓名");
		assertThat(item.audit().updater()).isEqualTo("新姓名");
		writes.saveSnapshot(endpoints, null, endpoint, false);
		assertThat(endpoint.view().audit().updaterId()).isNull();
		assertThat(endpoint.view().audit().updater()).isNull();
		assertThat(events).extracting(ChangeAuditLogDTO::operation).containsExactly("SYNC");
	}

	/** 调度领取动作没有用户，不使用上次保存计划的用户。 */
	@Test
	void automaticClaimDoesNotBorrowOwner() {
		var plan = new OntSourceSyncPlan(actor, "source", null);
		RecordAuditUtils.created(plan, actor);
		plan.configure(1, 0, 5, true);
		plan.advance(Instant.now());
		var audit = plan.summary(true, 1, 0).audit();
		assertThat(audit.creator()).isEqualTo("原姓名");
		assertThat(audit.updater()).isNull();
		assertThat(audit.updaterId()).isNull();
	}

}
