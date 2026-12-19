package io.ontoaxis.aip.controller;

import java.util.List;

import jakarta.validation.Valid;

import io.ontoaxis.aip.service.impl.EvalSourceService;
import io.ontoaxis.aip.vo.EvalSourcePreviewVO;
import io.ontoaxis.aip.vo.EvalSourceVO;
import io.ontoaxis.core.security.identity.CurrentIdentityProvider;
import io.ontoaxis.core.security.permission.PermissionDependencies;
import io.ontoaxis.core.security.permission.RequiresPermission;
import io.ontoaxis.web.web.DataResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 在复核对象读取范围后，仅向评估编辑器返回来源配置。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@RestController
@RequestMapping("/api/aip/evals/source")
@Tag(name = "EvalSource", description = "评估用例对象集合来源")
public class EvalSourceController {

	private final CurrentIdentityProvider identity;

	private final EvalSourceService service;

	/**
	 * @param identity 当前登录身份
	 * @param service 样本预览
	 */
	public EvalSourceController(CurrentIdentityProvider identity, EvalSourceService service) {
		this.identity = identity;
		this.service = service;
	}

	/**
	 * @param body 集合、映射和数量
	 * @return 按顺序排列且不包含原始数据的样本配置
	 */
	@PostMapping("/preview")
	@Operation(operationId = "aipEvalSourcePreview", summary = "预览对象集合评估样本")
	@RequiresPermission(value = "object:set:read", label = "查看对象集合")
	@PermissionDependencies({ "object:type:read", "object:instance:read" })
	public DataResponse<List<EvalSourceVO>> preview(@Valid @RequestBody EvalSourcePreviewVO body) {
		return DataResponse.success(
				this.service
					.preview(this.identity.getCurrentIdentity(), body.setId(), body.setVersion(), body.bindings(),
							body.expectedProperty(), body.limit())
					.stream()
					.map(EvalSourceVO::from)
					.toList());
	}

}
