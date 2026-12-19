package io.ontoaxis.workshop.controller;

import io.ontoaxis.core.security.identity.CurrentIdentityProvider;
import io.ontoaxis.core.security.permission.RequiresPermission;
import io.ontoaxis.web.web.DataResponse;
import io.ontoaxis.workshop.service.impl.WorkshopFunctionService;
import io.ontoaxis.workshop.vo.WorkshopFunctionRequestVO;
import io.ontoaxis.workshop.vo.WorkshopFunctionResultVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Workshop 函数组件的受控运行入口。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@RestController
@RequestMapping("/api/workshop/app")
@Tag(name = "WorkshopFunction", description = "Workshop 函数组件")
public class WorkshopFunctionController {

	private final CurrentIdentityProvider currentIdentityProvider;

	private final WorkshopFunctionService workshopFunctionService;

	/**
	 * @param currentIdentityProvider 当前可信身份
	 * @param workshopFunctionService 组件运行服务
	 */
	public WorkshopFunctionController(CurrentIdentityProvider currentIdentityProvider,
			WorkshopFunctionService workshopFunctionService) {
		this.currentIdentityProvider = currentIdentityProvider;
		this.workshopFunctionService = workshopFunctionService;
	}

	/**
	 * @param id 应用标识
	 * @param body 应用版本、组件与图层位置及对象选择
	 * @return 组件可见的输出值及类型
	 */
	@PostMapping("/{id}/function")
	@RequiresPermission(value = "workshop:app:run", label = "运行应用")
	@Operation(operationId = "workshopFunctionExecute", summary = "运行应用的函数组件")
	public DataResponse<WorkshopFunctionResultVO> execute(@Parameter(description = "应用标识") @PathVariable String id,
			@Valid @RequestBody WorkshopFunctionRequestVO body) {
		var result = this.workshopFunctionService.execute(this.currentIdentityProvider.getCurrentIdentity(), id,
				body.release(), body.version(), body.widgetId(), body.objectId(), body.layer(), body.queries());
		return DataResponse.success(new WorkshopFunctionResultVO(result.value(), result.type()));
	}

}
