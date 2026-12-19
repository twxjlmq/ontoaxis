package io.ontoaxis.object.service.impl;

import java.util.Map;
import java.util.UUID;

import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.object.dto.ActionRequestDTO;
import io.ontoaxis.object.dto.ActionResultDTO;
import io.ontoaxis.object.dto.ObjectInstanceDTO;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 验证试算别名在多次重放中的稳定性和对象、关联的版本语义。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
class OntologyScenarioTest {

	private final OntologyScenario scenario = new OntologyScenario();

	private final String source = UUID.randomUUID().toString();

	private final String target = UUID.randomUUID().toString();

	private final String link = UUID.randomUUID().toString();

	private final Map<String, String> properties = Map.of("notes", "@1");

	/**
	 * 试算更换技术标识且不改变业务属性中的同名文本。
	 */
	@Test
	void aliasesAreStable() {
		var create = request("", "", "");
		var temporary = scenario.resolve(create, true);
		assertThat(temporary.requestId()).isNotEqualTo(create.requestId());
		var preview = scenario.record("CREATE", temporary, created(source));
		assertThat(preview.objectId()).isEqualTo("@1");
		assertThat(preview.after()).isEqualTo(properties);
		var second = new OntologyScenario();
		assertThat(second.record("CREATE", second.resolve(create, true), created(target))).isEqualTo(preview);
		var object = new ObjectInstanceDTO(source, "key", "title", properties, 1, "", 1, false, null);
		assertThat(scenario.preview(object).id()).isEqualTo("@1");
		assertThat(scenario.results()).containsExactly(created(source));
	}

	/**
	 * 编辑后再次引用创建步骤，取场景最新版本。显式传入的对象和版本不自动升级。
	 */
	@Test
	void editsFollowPriorVersions() {
		scenario.record("CREATE", request("", "", ""), created(source));
		var edit = scenario.resolve(request("@1", "", ""), false);
		assertThat(edit.objectId()).isEqualTo(source);
		assertThat(edit.objectVersion()).isEqualTo(1);
		var edited = new ActionResultDTO(source, 2, "", properties, Map.of("notes", "updated"));
		assertThat(scenario.record("EDIT", edit, edited).objectId()).isEqualTo("@1");
		assertThat(scenario.resolve(request("@1", "", ""), false).objectVersion()).isEqualTo(2);
		assertThat(scenario.resolve(request("@2", "", ""), false).objectVersion()).isEqualTo(2);
		var explicit = new ActionRequestDTO(edit.requestId(), 1, source, 1, "", 0, "", 0, properties);
		assertThat(scenario.resolve(explicit, false)).isEqualTo(explicit);
	}

	/**
	 * 反向外键更新目标对象，解除关联后禁止再次引用该关联。
	 */
	@Test
	void reverseForeignKeyAndUnlink() {
		scenario.record("CREATE", request("", "", ""), created(source));
		scenario.record("CREATE", request("", "", ""), created(target));
		var createLink = scenario.resolve(request("@1", "@2", ""), false);
		var linked = new ActionResultDTO(source, 1, link, Map.of(), Map.of("owner", "customer"));
		assertThat(scenario.record("LINK", createLink, linked).linkId()).isEqualTo("@3");
		var reference = request("@3", "@2", "@3");
		var unlink = scenario.resolve(reference, false);
		assertThat(unlink.objectId()).isEqualTo(source);
		assertThat(unlink.objectVersion()).isEqualTo(1);
		assertThat(unlink.targetId()).isEqualTo(target);
		assertThat(unlink.targetVersion()).isEqualTo(2);
		assertThat(unlink.linkId()).isEqualTo(link);
		assertThat(unlink.linkVersion()).isEqualTo(1);
		var unlinked = new ActionResultDTO(source, 1, link, linked.after(), Map.of());
		assertThat(scenario.record("UNLINK", unlink, unlinked).linkId()).isEqualTo("@3");
		assertThatThrownBy(() -> scenario.resolve(reference, false)).isInstanceOf(BusinessException.class);
	}

	/**
	 * 非法索引、缺失的关联、手工指定的引用版本均不能越过步骤边界。
	 */
	@Test
	void invalidReferences() {
		assertThatThrownBy(() -> scenario.objectId("invalid")).isInstanceOfSatisfying(BusinessException.class,
				error -> assertThat(error.code()).isEqualTo("ONTOLOGY_REFERENCE_INVALID"));
		scenario.record("CREATE", request("", "", ""), created(source));
		for (var invalid : new String[] { "@0", "@01", "@2", "@20000000000", "@a" })
			assertThatThrownBy(() -> scenario.objectId(invalid)).isInstanceOf(BusinessException.class);
		assertThatThrownBy(() -> scenario.resolve(request("@1", "", "@1"), true)).isInstanceOf(BusinessException.class);
		var explicitVersion = new ActionRequestDTO("", 1, "@1", 1, "", 0, "", 0, properties);
		assertThatThrownBy(() -> scenario.resolve(explicitVersion, true)).isInstanceOf(BusinessException.class);
		assertThat(scenario.resolve(explicitVersion, true, 1).objectId()).isEqualTo(source);
		var stale = new ActionRequestDTO("", 1, "@1", 2, "", 0, "", 0, properties);
		assertThatThrownBy(() -> scenario.resolve(stale, true, 1)).isInstanceOf(BusinessException.class);
		assertThatThrownBy(() -> scenario.resolve(explicitVersion, false, 1)).isInstanceOf(BusinessException.class);
		assertThatThrownBy(() -> scenario.resolve(explicitVersion, true, 2)).isInstanceOf(BusinessException.class);
	}

	/**
	 * @param id 对象标识
	 * @return 创建成功的对象结果
	 */
	private ActionResultDTO created(String id) {
		return new ActionResultDTO(id, 1, "", Map.of(), properties);
	}

	/**
	 * @param source 来源步骤引用或空串
	 * @param target 目标步骤引用或空串
	 * @param link 关联步骤引用或空串
	 * @return 未解析步骤引用的场景请求
	 */
	private ActionRequestDTO request(String source, String target, String link) {
		return new ActionRequestDTO(UUID.randomUUID().toString(), 1, source, 0, target, 0, link, 0, properties);
	}

}
