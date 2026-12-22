package io.ontoaxis.object.service.impl;

import java.util.Collections;
import java.util.List;

import jakarta.validation.Validation;

import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.dataset.service.DatasetService;
import io.ontoaxis.object.dto.ObjectPropertyDTO;
import io.ontoaxis.object.dto.ObjectTypeDefinitionDTO;
import io.ontoaxis.object.dto.ObjectTypeSummaryDTO;
import io.ontoaxis.object.repository.impl.JooqObjectTypeRepository;
import io.ontoaxis.object.service.PublishedAppReferences;
import io.ontoaxis.object.vo.ObjectTypeDefinitionVO;
import io.ontoaxis.object.vo.ObjectTypeWriteVO;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 验证类型兼容性、严格输入边界和当前生效引用管理。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
class ObjectTypeServiceTest {

	private static final AuthenticatedIdentity ACTOR = new AuthenticatedIdentity("issuer", "owner", "负责人");

	private static final ObjectPropertyDTO KEY = property("orderId", "STRING", "id", true, List.of());

	private static final ObjectPropertyDTO STATE = property("status", "ENUM", "state", false, List.of("NEW", "DONE"));

	private static final ObjectTypeDefinitionDTO ORDER = order(List.of(KEY, STATE));

	private static ObjectPropertyDTO property(String code, String type, String field, boolean required,
			List<String> options) {
		return new ObjectPropertyDTO(code, code, type, required, options, "", 0, 0, "", "", "TEXT", true, "DATASET",
				field, "");
	}

	private static ObjectTypeDefinitionDTO order(List<ObjectPropertyDTO> properties) {
		return new ObjectTypeDefinitionDTO("Order", "订单", "", "orderId", List.of("orderId"), "orders", 1, properties,
				"ACTIVE", "NORMAL", "订单", "lucide:box", "#112233", "", "", "");
	}

	/** 允许新增可选属性及扩展枚举集合，保留既有属性和身份含义。 */
	@Test
	void allowsAdditiveChanges() {
		var expanded = property("status", "ENUM", "state", false, List.of("NEW", "DONE", "PAID"));
		var optional = property("remark", "STRING", "comment", false, List.of());
		ObjectTypeCompatibilityUtils.check(ORDER, order(List.of(expanded, KEY, optional)));
	}

	/** 拒绝业务键重映射、移除属性、收缩枚举以及新增必填属性。 */
	@Test
	void preservesExistingContracts() {
		var changedKey = property("orderId", "STRING", "another", true, List.of());
		var narrowed = property("status", "ENUM", "state", false, List.of("NEW"));
		var added = property("remark", "STRING", "comment", true, List.of());
		for (var properties : List.of(List.of(changedKey, STATE), List.of(KEY), List.of(KEY, narrowed),
				List.of(KEY, STATE, added))) {
			assertThatThrownBy(() -> ObjectTypeCompatibilityUtils.check(ORDER, order(properties)))
				.isInstanceOf(BusinessException.class);
		}
	}

	/** 即便全局读者关闭未知字段检查，也不得忽略属性和定义上的外来约束。 */
	@Test
	void rejectsUnknownSchemaKeywords() {
		var mapper = JsonMapper.builder().disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES).build();
		var request = new ObjectTypeWriteVO(0, ObjectTypeDefinitionVO.from(ORDER));
		String json = mapper.writeValueAsString(request);
		assertThat(mapper.readValue(json, ObjectTypeWriteVO.class)).isEqualTo(request);
		for (String key : List.of("version", "titleProperty", "precision")) {
			String invalid = json.replace("\"" + key + "\":", "\"extra\":false,\"" + key + "\":");
			assertThatThrownBy(() -> mapper.readValue(invalid, ObjectTypeWriteVO.class))
				.isInstanceOf(RuntimeException.class);
		}
	}

	/** 真实请求应拒绝未知属性类型和过量属性，避免枚举或列表悄然被截断。 */
	@Test
	void validatesPropertyConstraints() {
		try (var factory = Validation.buildDefaultValidatorFactory()) {
			var validator = factory.getValidator();
			assertThat(validator.validate(new ObjectTypeWriteVO(0, ObjectTypeDefinitionVO.from(ORDER)))).isEmpty();
			var unknown = property("value", "SCRIPT", "source", false, List.of());
			for (var properties : List.of(List.of(unknown), Collections.nCopies(101, KEY))) {
				var request = new ObjectTypeWriteVO(0, ObjectTypeDefinitionVO.from(order(properties)));
				assertThat(validator.validate(request)).isNotEmpty();
			}
		}
	}

	/** 属性编码不区分大小写，重名时不会写库。 */
	@Test
	void rejectsDuplicatePropertyBeforeInserting() {
		var repository = mock(JooqObjectTypeRepository.class);
		var types = new ObjectTypeService(repository, mock(ObjectMappingService.class),
				mock(ObjectTypePublicationService.class), mock(DatasetService.class),
				mock(PublishedAppReferences.class));
		var alias = property("OrderID", "INTEGER", "other", false, List.of());
		assertThatThrownBy(() -> types.create(ACTOR, 0, order(List.of(KEY, alias)))).hasMessageContaining("重复");
		verifyNoInteractions(repository);
	}

	/** 保存类型的同时登记固定数据集版本。 */
	@Test
	void retainsSavedVersion() {
		var repository = mock(JooqObjectTypeRepository.class);
		var datasets = mock(DatasetService.class);
		var publications = new ObjectTypePublicationService(repository, datasets);
		var summary = new ObjectTypeSummaryDTO("type", "Order", "订单", "", "负责人", 2, 2, "ACTIVE", "NORMAL", "", "", null,
				false);
		var original = new ObjectTypeSummaryDTO("type", "Order", "订单", "", "负责人", 1, 1, "ACTIVE", "NORMAL", "", "",
				null, false);
		when(repository.loadTypeSummary(ACTOR, "type")).thenReturn(original, summary);
		publications.save(ACTOR, "type", 1, ORDER, "{}");
		verify(datasets).retain(ACTOR, "orders", 1, "type", "Order", 2);
		verify(repository).replaceReferences(ACTOR, "type", 2, ORDER);
	}

	/** 引用方未解除映射时拒绝删除，数据集保护仍然保留。 */
	@Test
	void protectsReferencedTypes() {
		var repository = mock(JooqObjectTypeRepository.class);
		var datasets = mock(DatasetService.class);
		var types = new ObjectTypeService(repository, mock(ObjectMappingService.class),
				mock(ObjectTypePublicationService.class), datasets, mock(PublishedAppReferences.class));
		when(repository.references(ACTOR, "type")).thenReturn(List.of("Shipment.order"));
		assertThatThrownBy(() -> types.delete(ACTOR, "type", 5)).hasMessageContaining("Shipment.order");
		verifyNoInteractions(datasets);
	}

}
