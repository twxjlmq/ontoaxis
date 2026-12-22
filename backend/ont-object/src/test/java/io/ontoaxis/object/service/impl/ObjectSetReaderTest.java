package io.ontoaxis.object.service.impl;

import java.util.List;
import java.util.Map;

import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.object.dto.ObjectFilterDTO;
import io.ontoaxis.object.dto.ObjectPropertyDTO;
import io.ontoaxis.object.dto.ObjectQueryDTO;
import io.ontoaxis.object.dto.ObjectTypeDefinitionDTO;
import io.ontoaxis.object.dto.ObjectTypeSummaryDTO;
import io.ontoaxis.object.enums.ObjectAggregateOperator;
import io.ontoaxis.object.repository.impl.JooqObjectInstanceRepository;
import io.ontoaxis.object.repository.impl.JooqObjectTypeRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 对象集合读取沿用对象浏览器的身份、字段和类型检查。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
class ObjectSetReaderTest {

	private final AuthenticatedIdentity actor = new AuthenticatedIdentity("issuer", "owner", "负责人");

	private final JooqObjectTypeRepository types = mock(JooqObjectTypeRepository.class);

	private final JooqObjectInstanceRepository instances = mock(JooqObjectInstanceRepository.class);

	private final ObjectSecurityService security = mock(ObjectSecurityService.class);

	private final io.ontoaxis.object.dto.ObjectSecurityPlanDTO plan = mock(
			io.ontoaxis.object.dto.ObjectSecurityPlanDTO.class);

	private final ObjectExplorerService explorer = new ObjectExplorerService(types, instances, security);

	/** 隐藏属性、隐藏类型和类型不兼容的条件均不得参与计数。 */
	@Test
	void rejectsHiddenFieldsAndTypeChangesAtSampling() {
		var field = visibleType();
		var filters = List.of(new ObjectFilterDTO(field.code(), "GTE", "12"));
		explorer.validateFilters(actor, "order", filters);
		assertThatThrownBy(() -> explorer.count(actor, "order", List.of(new ObjectFilterDTO("secret", "NE", "1"))))
			.isInstanceOf(BusinessException.class);
		assertThatThrownBy(() -> explorer.count(actor, "order", List.of(new ObjectFilterDTO("price", "LTE", "abc"))))
			.isInstanceOf(BusinessException.class);
		when(types.loadTypeSummary(actor, "order")).thenReturn(type("HIDDEN"));
		assertThatThrownBy(() -> explorer.count(actor, "order", filters)).isInstanceOf(BusinessException.class);
		verifyNoInteractions(instances);
	}

	/**
	 * 验证聚合字段时不读业务行，执行时重新检查可见性。
	 */
	@Test
	void validatesObjectSetDimensionsBeforeReadingInstances() {
		visibleType();
		this.explorer.validateAggregation(this.actor, "order", List.of("price"), ObjectAggregateOperator.COUNT, "");
		assertThatThrownBy(() -> this.explorer.validateAggregation(this.actor, "order", List.of("secret"),
				ObjectAggregateOperator.COUNT, ""))
			.isInstanceOf(BusinessException.class);
		assertThatThrownBy(() -> this.explorer.validateAggregation(this.actor, "order", List.of("price"),
				ObjectAggregateOperator.SUM, "secret"))
			.isInstanceOf(BusinessException.class);
		when(this.types.loadTypeSummary(this.actor, "order")).thenReturn(type("HIDDEN"));
		var query = new ObjectQueryDTO("", List.of(), "", false, 1, 1);
		assertThatThrownBy(() -> this.explorer.aggregate(this.actor, "order", query, List.of("price"),
				ObjectAggregateOperator.COUNT, ""))
			.isInstanceOf(BusinessException.class);
		verifyNoInteractions(this.instances);
	}

	/** 仅传递可见属性和标准化比较值，计数使用长整型且不分页读取明细。 */
	@ParameterizedTest
	@ValueSource(strings = { "GTE", "LTE", "NE" })
	void normalizesNumericFiltersBeforeCounting(String operator) {
		var price = visibleType();
		var normalized = new ObjectQueryDTO("", List.of(new ObjectFilterDTO("price", operator, "3")), "", false, 1, 1);
		when(instances.count("order", normalized, Map.of("price", price), plan)).thenReturn(3_000_000_000L);
		var filters = List.of(new ObjectFilterDTO("price", operator, "003"));
		assertThat(explorer.count(actor, "order", filters)).isEqualTo(3_000_000_000L);
	}

	/**
	 * @return 价格可见、内部属性隐藏的对象定义中的价格属性
	 */
	private ObjectPropertyDTO visibleType() {
		var type = type("NORMAL");
		var price = new ObjectPropertyDTO("price", "价格", "INTEGER", true, List.of(), "", 0, 0, "", "", "NORMAL", false,
				"DATASET", "price", "");
		var secret = new ObjectPropertyDTO("secret", "内部值", "INTEGER", true, List.of(), "", 0, 0, "", "", "HIDDEN",
				false, "DATASET", "secret", "");
		when(security.plan(actor, "order")).thenReturn(plan);
		when(types.loadTypeSummary(actor, "order")).thenReturn(type);
		when(types.definition(type, 0)).thenReturn(new ObjectTypeDefinitionDTO("order", "订单", "", "price",
				List.of("price"), "source", 1, List.of(price, secret), "ACTIVE", "NORMAL", "", "", "", "", "", ""));
		return price;
	}

	/**
	 * @return 指定可见性的对象类型
	 */
	private ObjectTypeSummaryDTO type(String visibility) {
		return new ObjectTypeSummaryDTO("order", "order", "订单", "", "owner", 1, 1, "ACTIVE", visibility, "", "", null,
				false);
	}

}
