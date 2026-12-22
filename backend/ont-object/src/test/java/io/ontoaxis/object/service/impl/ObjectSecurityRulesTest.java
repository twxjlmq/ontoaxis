package io.ontoaxis.object.service.impl;

import java.util.List;
import java.util.Map;
import java.util.Set;

import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.security.authorization.AuthorizationDataProvider;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.security.identity.IdentityPlatformDirectory;
import io.ontoaxis.object.dto.ObjectPropertyDTO;
import io.ontoaxis.object.dto.ObjectTypeSummaryDTO;
import io.ontoaxis.object.vo.ObjectSecurityRuleVO;
import io.ontoaxis.object.repository.impl.JooqObjectTypeRepository;
import io.ontoaxis.object.repository.impl.JooqObjectSecurityRepository;
import io.ontoaxis.core.security.identity.RoleAdmissionLookup;
import io.ontoaxis.core.dto.EffectiveAuthorizationDTO;
import tools.jackson.databind.json.JsonMapper;
import io.ontoaxis.object.dto.ObjectSecurityConditionDTO;
import io.ontoaxis.object.dto.ObjectSecurityDTO;
import io.ontoaxis.object.dto.ObjectSecurityGroupDTO;
import io.ontoaxis.object.dto.ObjectSecurityMaskDTO;
import io.ontoaxis.object.dto.ObjectSecurityRuleDTO;
import io.ontoaxis.object.dto.ObjectTypeDefinitionDTO;
import io.ontoaxis.object.security.ObjectApplicationScope;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 分别检查明文字段、遮盖字段、动态归属和限制条件。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
class ObjectSecurityRulesTest {

	private final AuthenticatedIdentity actor = new AuthenticatedIdentity("issuer", "alice", "Alice");

	private final IdentityPlatformDirectory directory = mock(IdentityPlatformDirectory.class);

	private final AuthorizationDataProvider provider = mock(AuthorizationDataProvider.class);

	private final ObjectSecurityRules compiler = new ObjectSecurityRules(actor, directory, provider);

	private final ObjectTypeDefinitionDTO type = new ObjectTypeDefinitionDTO("Customer", "客户", "", "name",
			List.of("level"), "", 0,
			List.of(property("name", "STRING"), property("owner", "STRING"), property("dept", "STRING"),
					property("phone", "STRING"), property("level", "INTEGER"), property("at", "DATETIME")),
			"ACTIVE", "NORMAL", "", "", "", "", "", "");

	@Test
	void perRowRoleAndDepartments() {
		when(provider.effectiveRoleIds(actor)).thenReturn(Set.of("22166488-9700-4d6b-b6a1-9be92d590bc4"));
		when(directory.issuer()).thenReturn("issuer");
		when(directory.findUserDepartmentIds("alice")).thenReturn(Set.of("a"));
		when(directory.findDepartmentAndDescendantIds(Set.of("a"))).thenReturn(Set.of("a", "b"));
		var own = rule("USER", "alice", new ObjectSecurityConditionDTO("owner", "EQ", "USER", List.of()), true);
		var peers = rule("ROLE", "22166488-9700-4d6b-b6a1-9be92d590bc4",
				new ObjectSecurityConditionDTO("dept", "IN", "DESCENDANTS", List.of()), false);
		var policy = policy(own, peers);
		ObjectSecurityRules.validate(policy, type);
		var plan = compiler.compile(policy, type, Map.of());
		assertThat(plan.searchable()).containsExactly("name");
		assertThat(plan.readable()).containsExactlyInAnyOrder("name", "phone");
		var row = Map.of("name", "A", "owner", "other", "dept", "b", "phone", "13812345678");
		assertThat(plan.project(row)).containsExactlyInAnyOrderEntriesOf(Map.of("name", "A", "phone", "138****5678"));
		assertThat(plan.project(row, List.of(1))).isEqualTo(plan.project(row));
		assertThat(plan.project(Map.of("owner", "alice", "dept", "a", "phone", "13812345678"))).containsEntry("phone",
				"13812345678");
		assertThat(plan.project(Map.of("name", "A", "dept", "z"))).isEmpty();
		verify(provider).effectiveRoleIds(actor);
	}

	@Test
	void machineMustMatchBoundIdentity() {
		var rule = rule("APPLICATION", "partner",
				new ObjectSecurityConditionDTO("level", "GE", "CONSTANT", List.of("10")), false);
		var policy = policy(rule);
		ObjectSecurityRules.validate(policy, type);
		assertThat(compiler.compile(policy, type, Map.of()).rules()).isEmpty();
		var accounts = Map.of("partner", "alice", "different", "alice");
		assertThat(compiler.compile(policy, type, accounts).rules()).isEmpty();
		var users = rule("USER", "alice", new ObjectSecurityConditionDTO("owner", "EQ", "USER", List.of()), true);
		assertThat(ObjectApplicationScope
			.call("different", Set.of(), () -> compiler.compile(policy(rule, users), type, accounts))
			.rules()).isEmpty();
		var plan = ObjectApplicationScope.call("partner", Set.of(),
				() -> compiler.compile(policy(rule, users), type, accounts));
		assertThat(plan.rules()).containsExactly(rule);
		assertThat(ObjectApplicationScope.current()).isNull();
		assertThat(plan.matches(Map.of("level", "9"))).isEmpty();
		assertThat(plan.matches(Map.of("level", "10"))).containsExactly(0);
		assertThat(plan.matches(Map.of())).isEmpty();
	}

	@Test
	void localTimeMatchesTheSameUtcInstant() {
		var rule = rule("USER", "alice",
				new ObjectSecurityConditionDTO("at", "GE", "CONSTANT", List.of("2026-01-01T12:30")), false);
		var plan = compiler.compile(policy(rule), type, Map.of());
		assertThat(plan.matches(Map.of("at", "2026-01-01T12:30:00Z"))).containsExactly(0);
		assertThat(plan.matches(Map.of("at", "2026-01-01T12:29:59"))).isEmpty();
	}

	@Test
	void timestampBoundaryPreservesNanoseconds() {
		var rule = rule("USER", "alice",
				new ObjectSecurityConditionDTO("at", "GT", "CONSTANT", List.of("2026-01-01T12:30:00.000000001Z")),
				false);
		var plan = compiler.compile(policy(rule), type, Map.of());
		assertThat(plan.matches(Map.of("at", "2026-01-01T12:30:00.000000001"))).isEmpty();
		assertThat(plan.matches(Map.of("at", "2026-01-01T12:30:00.000000002Z"))).containsExactly(0);
	}

	@Test
	void invalidConditionMustNotBroadenRows() {
		var item = new ObjectSecurityConditionDTO("name", "NE", "DEPARTMENTS", List.of());
		assertThatThrownBy(() -> ObjectSecurityRules.validate(policy(rule("USER", "alice", item, true)), type))
			.isInstanceOf(BusinessException.class);
		assertThatThrownBy(() -> ObjectSecurityRules.validate(
				policy(rule("USER", "alice", new ObjectSecurityConditionDTO("unknown", "EQ", "USER", List.of()), true)),
				type))
			.isInstanceOf(BusinessException.class);
		assertThat(compiler.compile(policy(), type, Map.of()).readable()).isEmpty();
	}

	@Test
	void templatesNeverExposeShortValues() {
		assertThat(mask("CUSTOM", 1, 1).mask("𠮷小明")).isEqualTo("𠮷*明");
		assertThat(mask("CUSTOM", 2, 2).mask("1234")).isEqualTo("******");
		assertThat(mask("EMAIL", 0, 0).mask("alice@example.com")).isEqualTo("a****@example.com");
		assertThat(mask("EMAIL", 0, 0).mask("a@b")).isEqualTo("******");
		assertThat(mask("NAME", 0, 0).mask("李雷")).isEqualTo("李*");
		assertThat(mask("ID_CARD", 0, 0).mask("123456789012345678")).isEqualTo("123456********5678");
		assertThat(mask("CARD", 0, 0).mask("123456789")).isEqualTo("*****6789");
		assertThat(mask("FULL", 0, 0).mask("sensitive")).isEqualTo("******");
	}

	@Test
	void oldJsonAndUnspecifiedOperationsRemainReadOnly() {
		var json = new JsonMapper();
		String old = """
				{"name":"旧规则","subjectKind":"USER","subject":"alice","subjectName":"Alice",
				 "match":"ALL","groups":[],"plain":["name"],"masked":[]}
				""";
		var dto = json.readValue(old, ObjectSecurityRuleDTO.class);
		assertThat(json.readValue(old, ObjectSecurityRuleVO.class).toDTO()).isEqualTo(dto);
		var plan = compiler.compile(policy(dto), type, Map.of());
		assertThat(plan.operations()).isEmpty();
		assertThat(plan.editable()).isEmpty();
		assertThatThrownBy(() -> plan.requireWrite("DELETE", Map.of("name", "A"), null, Set.of()))
			.isInstanceOfSatisfying(BusinessException.class, ex -> assertThat(ex.status()).isEqualTo(403));
	}

	@Test
	void primaryKeyIsWritableOnlyOnCreation() {
		for (String operation : List.of("EDIT", "CREATE")) {
			var grant = new ObjectSecurityRuleDTO("主键", "USER", "alice", "Alice", "ALL", List.of(), List.of("level"),
					List.of(), List.of(operation), List.of("level"));
			if ("EDIT".equals(operation))
				assertThatThrownBy(() -> ObjectSecurityRules.validate(policy(grant), type))
					.isInstanceOf(BusinessException.class)
					.hasMessageContaining("主键");
			else
				ObjectSecurityRules.validate(policy(grant), type);
		}
	}

	@Test
	void previewCannotGainPlaintextByChangingDepartment() {
		var change = new ObjectSecurityRuleDTO("调整部门", "USER", "alice", "Alice", "ALL", List.of(), List.of("dept"),
				List.of("phone"), List.of("EDIT"), List.of("dept"));
		var hr = rule("USER", "alice", new ObjectSecurityConditionDTO("dept", "EQ", "CONSTANT", List.of("hr")), true);
		var plan = compiler.compile(policy(change, hr), type, Map.of());
		var before = Map.of("dept", "sales", "phone", "13812345678");
		var after = Map.of("dept", "hr", "phone", "13812345678");
		plan.requireWrite("EDIT", before, after, Set.of("dept"));
		assertThat(plan.project(after)).containsEntry("phone", "13812345678");
		assertThat(plan.projectChange(before, after)).containsEntry("dept", "hr").doesNotContainValue("13812345678");
	}

	@Test
	void editCannotMoveBetweenSeparatelyAuthorizedRows() {
		var source = write("甲", "a", List.of("EDIT", "CREATE", "DELETE"), List.of("dept", "name"));
		var target = write("乙", "b", List.of("EDIT"), List.of("dept", "name"));
		var policy = policy(source, target);
		ObjectSecurityRules.validate(policy, type);
		var plan = compiler.compile(policy, type, Map.of());
		var a = Map.of("dept", "a", "name", "A");
		var b = Map.of("dept", "b", "name", "A");
		plan.requireWrite("CREATE", null, a, a.keySet());
		plan.requireWrite("DELETE", a, null, Set.of());
		plan.requireWrite("EDIT", a, Map.of("dept", "a", "name", "B"), Set.of("name"));
		assertThatThrownBy(() -> plan.requireWrite("CREATE", null, b, b.keySet()))
			.isInstanceOf(BusinessException.class);
		assertThatThrownBy(() -> plan.requireWrite("DELETE", b, null, Set.of())).isInstanceOf(BusinessException.class);
		assertThatThrownBy(() -> plan.requireWrite("EDIT", a, b, Set.of("dept"))).isInstanceOf(BusinessException.class);
		assertThatThrownBy(() -> plan.requireWrite("EDIT", a, null, Set.of())).isInstanceOf(BusinessException.class);
	}

	@Test
	void combinesOnlyGrantsForTheSameOperationAndRow() {
		var policy = policy(write("编辑名称", "a", List.of("EDIT"), List.of("name")),
				write("编辑归属", "a", List.of("EDIT"), List.of("owner")),
				write("关联", "a", List.of("LINK"), List.of("dept")), write("解除", "a", List.of("UNLINK"), List.of()));
		ObjectSecurityRules.validate(policy, type);
		var plan = compiler.compile(policy, type, Map.of());
		var row = Map.of("dept", "a", "name", "A", "owner", "Alice");
		assertThat(plan.operations()).containsExactlyInAnyOrder("EDIT", "LINK", "UNLINK");
		assertThat(plan.editable()).containsExactlyInAnyOrder("name", "owner", "dept");
		plan.requireWrite("EDIT", row, row, Set.of("name", "owner"));
		plan.requireWrite("LINK", row, row, Set.of("dept"));
		plan.requireWrite("UNLINK", row, row, Set.of());
		assertThatThrownBy(() -> plan.requireWrite("UNLINK", row, row, Set.of("dept")))
			.isInstanceOf(BusinessException.class);
		assertThatThrownBy(() -> plan.requireWrite("EDIT", row, row, Set.of("dept")))
			.isInstanceOf(BusinessException.class);
		assertThatThrownBy(() -> plan.requireWrite("LINK", row, Map.of("dept", "b"), Set.of()))
			.isInstanceOf(BusinessException.class);
		assertThatThrownBy(() -> plan.requireWrite("DELETE", row, null, Set.of()))
			.isInstanceOf(BusinessException.class);
	}

	@Test
	void applicationCanOnlyRead() {
		var rule = write("伙伴", "a", List.of("EDIT"), List.of("name"));
		var app = new ObjectSecurityRuleDTO(rule.name(), "APPLICATION", "partner", "", rule.match(), rule.groups(),
				rule.plain(), rule.masked(), rule.operations(), rule.editable());
		assertThatThrownBy(() -> ObjectSecurityRules.validate(policy(app), type))
			.isInstanceOfSatisfying(BusinessException.class, ex -> assertThat(ex.status()).isEqualTo(422));
	}

	@Test
	void datasetPropertiesCannotBeMadeEditable() {
		var mapped = new ObjectPropertyDTO("owner", "来源", "STRING", false, List.of(), "", 0, 0, "", "", "TEXT", false,
				"DATASET", "owner", "");
		var model = new ObjectTypeDefinitionDTO("Customer", "客户", "", "name", List.of("name"), "", 0,
				List.of(property("name", "STRING"), mapped, property("dept", "STRING"), property("phone", "STRING")),
				"ACTIVE", "NORMAL", "", "", "", "", "", "");
		var rule = write("修改", "a", List.of("EDIT"), List.of("owner"));
		assertThatThrownBy(() -> ObjectSecurityRules.validate(policy(rule), model))
			.isInstanceOfSatisfying(BusinessException.class, ex -> assertThat(ex.status()).isEqualTo(422));
	}

	@Test
	void cannotAuthorizeMaskedFieldsOrUnknownOperations() {
		for (var rule : List.of(write("非法", "a", List.of("EDIT"), List.of("phone")),
				write("非法", "a", List.of("READ"), List.of()), write("非法", "a", List.of("DELETE"), List.of("name")),
				write("非法", "a", List.of("EDIT", "EDIT"), List.of()), write("非法", "a", List.of(), List.of("owner"))))
			assertThatThrownBy(() -> ObjectSecurityRules.validate(policy(rule), type))
				.isInstanceOfSatisfying(BusinessException.class, ex -> assertThat(ex.status()).isEqualTo(422));
	}

	@Test
	void previewDistinguishesPotentialFromSampleGrants() {
		var types = mock(JooqObjectTypeRepository.class);
		var storage = mock(JooqObjectSecurityRepository.class);
		var service = new ObjectSecurityService(types, storage, directory, provider, mock(RoleAdmissionLookup.class));
		var summary = new ObjectTypeSummaryDTO("type", "code", "客户", "", "alice", 1, 1, "ACTIVE", "NORMAL", "", "",
				null, false);
		when(types.loadTypeSummary(actor, "type")).thenReturn(summary);
		when(types.definition(summary, 0)).thenReturn(type);
		when(storage.sample("type", "sample")).thenReturn(Map.of("dept", "a"));
		var grant = new EffectiveAuthorizationDTO(actor, Set.of(), Set.of("object:instance:read"), Map.of(), Map.of());
		var policy = policy(write("编辑", "a", List.of("EDIT"), List.of("name")),
				write("新建", "b", List.of("CREATE"), List.of("owner")));
		var general = service.preview(grant, "type", policy, "USER", "", "");
		assertThat(general.operations()).containsExactlyInAnyOrder("EDIT", "CREATE");
		assertThat(general.editable()).containsExactlyInAnyOrder("name", "owner");
		assertThat(general.reason()).contains("可能范围");
		var sample = service.preview(grant, "type", policy, "USER", "", "sample");
		assertThat(sample.operations()).containsExactly("EDIT");
		assertThat(sample.editable()).containsExactly("name");
		var legacy = service.plan(actor, "type");
		assertThat(legacy.operations()).isEmpty();
		assertThat(legacy.editable()).isEmpty();
		legacy.requireWrite("DELETE", Map.of(), null, Set.of());
	}

	private ObjectSecurityRuleDTO write(String name, String dept, List<String> operations, List<String> editable) {
		var condition = new ObjectSecurityConditionDTO("dept", "EQ", "CONSTANT", List.of(dept));
		return new ObjectSecurityRuleDTO(name, "USER", "alice", "Alice", "ALL",
				List.of(new ObjectSecurityGroupDTO("ALL", List.of(condition))), List.of("name", "dept", "owner"),
				List.of("phone"), operations, editable);
	}

	private ObjectSecurityRuleDTO rule(String kind, String id, ObjectSecurityConditionDTO condition, boolean plain) {
		return new ObjectSecurityRuleDTO(id, kind, id, "", "ALL",
				List.of(new ObjectSecurityGroupDTO("ALL", List.of(condition))),
				plain ? List.of("name", "phone") : List.of("name"), plain ? List.of() : List.of("phone"));
	}

	private ObjectSecurityDTO policy(ObjectSecurityRuleDTO... rules) {
		return new ObjectSecurityDTO(0, 1, true, List.of(rules), List.of(mask("PHONE", 0, 0)), null);
	}

	private ObjectSecurityMaskDTO mask(String kind, int left, int right) {
		return new ObjectSecurityMaskDTO("phone", kind, left, right, "*");
	}

	private ObjectPropertyDTO property(String code, String kind) {
		return new ObjectPropertyDTO(code, code, kind, false, List.of(), "", 0, 0, "", "", "TEXT", false, "ACTION", "",
				"");
	}

}
