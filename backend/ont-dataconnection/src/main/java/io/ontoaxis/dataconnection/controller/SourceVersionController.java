package io.ontoaxis.dataconnection.controller;

import jakarta.validation.Valid;
import io.ontoaxis.core.pagination.PageRequest;
import io.ontoaxis.core.security.identity.CurrentIdentityProvider;
import io.ontoaxis.core.security.permission.RequiresPermission;
import io.ontoaxis.dataconnection.dto.OnlineDocumentContentDTO;
import io.ontoaxis.dataconnection.dto.SourceVersionDTO;
import io.ontoaxis.dataconnection.service.impl.SourceVersionService;
import io.ontoaxis.dataconnection.vo.OnlineDocumentContentVO;
import io.ontoaxis.dataconnection.vo.RestoreSourceVersionVO;
import io.ontoaxis.dataconnection.vo.SourceVersionVO;
import io.ontoaxis.web.web.DataResponse;
import io.ontoaxis.web.web.PageResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 在线文档和 API 接口的历史结果，所有操作均要求来源执行权限。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@RestController
@Tag(name = "sourceVersion", description = "来源内容版本")
@RequestMapping("/api/dataconnection/data-source/{sourceId}/versions")
public class SourceVersionController {

	private final CurrentIdentityProvider currentIdentityProvider;

	private final SourceVersionService sourceVersionService;

	/**
	 * @param currentIdentityProvider 登录身份
	 * @param sourceVersionService 内容版本管理
	 */
	public SourceVersionController(CurrentIdentityProvider currentIdentityProvider,
			SourceVersionService sourceVersionService) {
		this.currentIdentityProvider = currentIdentityProvider;
		this.sourceVersionService = sourceVersionService;
	}

	/**
	 * @param sourceId 来源标识
	 * @param sourceVersion 来源配置版本
	 * @param endpointId 接口标识，在线文档省略
	 * @param endpointVersion 接口配置版本，文档为零
	 * @param page 分页参数
	 * @return 当前配置下的版本摘要
	 */
	@GetMapping("/list")
	@Operation(operationId = "listSourceVersions", summary = "分页查看历史内容版本")
	@RequiresPermission(value = "dataconnection:data-source:execute", label = "预览与同步来源数据")
	public PageResponse<SourceVersionVO> list(@Parameter(description = "来源标识") @PathVariable String sourceId,
			@Parameter(description = "来源配置版本") @RequestParam long sourceVersion,
			@Parameter(description = "接口标识") @RequestParam(required = false) String endpointId,
			@Parameter(description = "接口配置版本") @RequestParam(defaultValue = "0") long endpointVersion,
			@Valid @ModelAttribute PageRequest page) {
		PageRequest.validateSearch("", page.getPage(), page.getPageSize());
		var result = sourceVersionService.list(currentIdentityProvider.getCurrentIdentity(), sourceId, sourceVersion,
				endpointId, endpointVersion, page.getPage(), page.getPageSize());
		return PageResponse.success(result.items().stream().map(SourceVersionVO::fromDTO).toList(), result.total(),
				page);
	}

	/**
	 * @param sourceId 来源标识
	 * @param sourceVersion 来源配置版本
	 * @param endpointId 接口标识，在线文档省略
	 * @param endpointVersion 接口配置版本，文档为零
	 * @param versionId 内容版本标识
	 * @return 指定版本的正文
	 */
	@GetMapping("/{versionId}")
	@Operation(operationId = "readSourceVersion", summary = "读取历史版本内容")
	@RequiresPermission(value = "dataconnection:data-source:execute", label = "预览与同步来源数据")
	public DataResponse<OnlineDocumentContentVO> detail(@Parameter(description = "来源标识") @PathVariable String sourceId,
			@Parameter(description = "来源配置版本") @RequestParam long sourceVersion,
			@Parameter(description = "接口标识") @RequestParam(required = false) String endpointId,
			@Parameter(description = "接口配置版本") @RequestParam(defaultValue = "0") long endpointVersion,
			@Parameter(description = "内容版本标识") @PathVariable String versionId) {
		OnlineDocumentContentDTO onlineDocumentContent = sourceVersionService.detail(
				currentIdentityProvider.getCurrentIdentity(), sourceId, sourceVersion, endpointId, endpointVersion,
				versionId);
		OnlineDocumentContentVO response = OnlineDocumentContentVO.fromDTO(onlineDocumentContent);
		return DataResponse.success(response);
	}

	/**
	 * @param sourceId 来源标识
	 * @param versionId 要恢复的版本标识
	 * @param body 来源及当前快照的版本条件
	 * @return 恢复生成的版本，旧版本按保留策略保留
	 */
	@PostMapping("/{versionId}/restore")
	@Operation(operationId = "restoreSourceVersion", summary = "将历史版本恢复为当前快照")
	@RequiresPermission(value = "dataconnection:data-source:execute", label = "预览与同步来源数据")
	public DataResponse<SourceVersionVO> restore(@Parameter(description = "来源标识") @PathVariable String sourceId,
			@Parameter(description = "内容版本标识") @PathVariable String versionId,
			@Valid @RequestBody RestoreSourceVersionVO body) {
		SourceVersionDTO sourceVersionResult = sourceVersionService.restore(
				currentIdentityProvider.getCurrentIdentity(), sourceId, body.sourceVersion(), body.endpointId(),
				body.endpointVersion(), versionId, body.currentId());
		SourceVersionVO response = SourceVersionVO.fromDTO(sourceVersionResult);
		return DataResponse.success(response);
	}

}
