package io.ontoaxis.app;

import java.util.List;

import jakarta.validation.Validation;

import io.ontoaxis.core.enums.MenuType;
import io.ontoaxis.basic.dto.MenuOperationDTO;
import io.ontoaxis.basic.dto.IdentityDTO;
import io.ontoaxis.basic.dto.MenuDTO;
import io.ontoaxis.basic.dto.OperationTypeDTO;
import io.ontoaxis.basic.dto.RoleDTO;
import io.ontoaxis.basic.vo.IdentityVO;
import io.ontoaxis.basic.vo.MenuOperationVO;
import io.ontoaxis.basic.vo.MenuVO;
import io.ontoaxis.basic.vo.OperationTypeVO;
import io.ontoaxis.basic.vo.RoleVO;
import io.ontoaxis.basic.vo.SaveMenuVO;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 验证服务包整理后 HTTP 字段与嵌套输入校验保持，并阻止传输层混入服务端元数据。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
class SystemDataContractTest {

	private final JsonMapper jsonMapper = JsonMapper.builder().build();

	/** 展示对象隔离持久化类型，序列化字段和原有契约保持一致。 */
	@Test
	void preservesResponseJsonWhenMappingModelsToViews() {
		var role = new RoleDTO("role", "reader", "读取者", true, false, 3, null);
		var identity = new IdentityDTO("issuer", "subject", "username", "姓名", null);
		var menu = new MenuDTO("menu", null, MenuType.APPLICATION, "系统", "Menu", 1, true, null, null, List.of(), null);
		var type = new OperationTypeDTO("type", "read", "读取", "说明", true, true, 1, null);
		assertThat(this.jsonMapper.writeValueAsString(RoleVO.fromDTO(role)))
			.isEqualTo(this.jsonMapper.writeValueAsString(role));
		assertThat(this.jsonMapper.writeValueAsString(IdentityVO.fromDTO(identity)))
			.isEqualTo(this.jsonMapper.writeValueAsString(identity));
		assertThat(this.jsonMapper.writeValueAsString(MenuVO.fromDTO(menu)))
			.isEqualTo(this.jsonMapper.writeValueAsString(menu));
		assertThat(this.jsonMapper.writeValueAsString(OperationTypeVO.fromDTO(type)))
			.isEqualTo(this.jsonMapper.writeValueAsString(type));
	}

	/** VO 转 DTO 保留操作字段；客户端只能提供业务配置。 */
	@Test
	void convertsNestedMenuOperationsWithoutLosingFields() {
		var operation = new MenuOperationVO("type-id", "删除", "system:menu:delete", true, 2);
		var request = new SaveMenuVO("parent", "PAGE", "菜单", "Menu", 1, true, "/system/menus", "system:menu:read",
				List.of(operation));
		var dto = request.toDTO();
		assertThat(this.jsonMapper.writeValueAsString(dto)).isEqualTo(this.jsonMapper.writeValueAsString(request));
		assertThat(dto.operations())
			.containsExactly(new MenuOperationDTO("type-id", "删除", "system:menu:delete", true, 2));
		assertThat(SaveMenuVO.class.getRecordComponents()).extracting(component -> component.getName())
			.doesNotContain("actor", "expectedTargetVersion", "authorized", "entryCode");
	}

	/** 提取请求类型后仍执行嵌套 Bean Validation。 */
	@Test
	void validatesNestedHttpOperationAfterRequestExtraction() {
		var request = new SaveMenuVO("parent", "PAGE", "菜单", "Menu", 1, true, "/system/menus", "system:menu:read",
				List.of(new MenuOperationVO("type", "", "", true, -1)));
		try (var validatorFactory = Validation.buildDefaultValidatorFactory()) {
			assertThat(validatorFactory.getValidator().validate(request))
				.extracting(violation -> violation.getPropertyPath().toString())
				.contains("operations[0].name", "operations[0].permissionCode", "operations[0].sortOrder");
		}
	}

}
