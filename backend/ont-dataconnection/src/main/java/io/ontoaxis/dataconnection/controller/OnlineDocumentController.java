package io.ontoaxis.dataconnection.controller;

import jakarta.validation.Valid;

import io.ontoaxis.core.pagination.AccessPage;
import io.ontoaxis.core.pagination.PageRequest;
import io.ontoaxis.core.security.identity.CurrentIdentityProvider;
import io.ontoaxis.core.security.permission.RequiresPermission;
import io.ontoaxis.dataconnection.dto.OnlineDocumentContentDTO;
import io.ontoaxis.dataconnection.dto.OnlineDocumentRecordDTO;
import io.ontoaxis.dataconnection.service.impl.OnlineDocumentService;
import io.ontoaxis.dataconnection.service.impl.OnlineDocumentSyncService;
import io.ontoaxis.dataconnection.vo.OnlineDocumentContentVO;
import io.ontoaxis.dataconnection.vo.OnlineDocumentRecordVO;
import io.ontoaxis.web.web.DataResponse;
import io.ontoaxis.web.web.PageResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 在线文档实时预览、同步、快照及记录。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@RestController
@Tag(name = "onlineDocument", description = "在线文档预览与同步")
@RequestMapping("/api/dataconnection/data-source/{sourceId}/online-document")
public class OnlineDocumentController {

	private final CurrentIdentityProvider currentIdentityProvider;

	private final OnlineDocumentService onlineDocumentService;

	private final OnlineDocumentSyncService onlineDocumentSyncService;

	/**
	 * 组合当前登录身份和文档读写服务。
	 * @param currentIdentityProvider 当前登录身份
	 * @param onlineDocumentService 快照及记录服务
	 * @param onlineDocumentSyncService 在线读取与同步服务
	 */
	public OnlineDocumentController(CurrentIdentityProvider currentIdentityProvider,
			OnlineDocumentService onlineDocumentService, OnlineDocumentSyncService onlineDocumentSyncService) {
		this.currentIdentityProvider = currentIdentityProvider;
		this.onlineDocumentService = onlineDocumentService;
		this.onlineDocumentSyncService = onlineDocumentSyncService;
	}

	/**
	 * 实时查看受控来源，不写入快照。
	 * @param sourceId 在线文档来源标识
	 * @param version 来源配置版本
	 * @return 本次预览内容
	 */
	@GetMapping("/preview")
	@Operation(operationId = "onlineDocumentPreview", summary = "实时预览在线文档")
	@RequiresPermission(value = "dataconnection:data-source:execute", label = "预览与同步来源数据")
	public DataResponse<OnlineDocumentContentVO> preview(
			@Parameter(description = "数据源标识") @PathVariable String sourceId,
			@Parameter(description = "来源配置版本") @RequestParam long version) {
		OnlineDocumentContentDTO result = this.onlineDocumentSyncService
			.preview(this.currentIdentityProvider.getCurrentIdentity(), sourceId, version);
		return DataResponse.success(OnlineDocumentContentVO.fromDTO(result));
	}

	/**
	 * 读取本地最新快照，远端不可用时也能查看。
	 * @param sourceId 在线文档来源标识
	 * @param version 来源配置版本
	 * @return 已持久化的文档内容
	 */
	@GetMapping("/snapshot")
	@Operation(operationId = "onlineDocumentSnapshot", summary = "查看当前配置最后成功同步的在线文档")
	@RequiresPermission(value = "dataconnection:data-source:execute", label = "预览与同步来源数据")
	public DataResponse<OnlineDocumentContentVO> snapshot(
			@Parameter(description = "数据源标识") @PathVariable String sourceId,
			@Parameter(description = "来源配置版本") @RequestParam long version) {
		OnlineDocumentContentDTO result = this.onlineDocumentService
			.snapshot(this.currentIdentityProvider.getCurrentIdentity(), sourceId, version);
		return DataResponse.success(OnlineDocumentContentVO.fromDTO(result));
	}

	/**
	 * 当前登录负责人手动触发。
	 * @param sourceId 在线文档来源标识
	 * @param version 来源配置版本
	 * @return 同步结果
	 */
	@PostMapping("/sync")
	@Operation(operationId = "onlineDocumentSync", summary = "立即同步在线文档")
	@RequiresPermission(value = "dataconnection:data-source:execute", label = "预览与同步来源数据")
	public DataResponse<OnlineDocumentRecordVO> sync(@Parameter(description = "数据源标识") @PathVariable String sourceId,
			@Parameter(description = "来源配置版本") @RequestParam long version) {
		OnlineDocumentRecordDTO result = this.onlineDocumentSyncService
			.sync(this.currentIdentityProvider.getCurrentIdentity(), sourceId, version, false);
		return DataResponse.success(OnlineDocumentRecordVO.fromDTO(result));
	}

	/**
	 * 查看个人来源下的同步历史，不返回正文。
	 * @param sourceId 在线文档来源标识
	 * @param page 分页条件
	 * @return 同步历史分页
	 */
	@GetMapping("/history")
	@Operation(operationId = "onlineDocumentHistory", summary = "分页查看在线文档同步记录")
	@RequiresPermission(value = "dataconnection:data-source:read", label = "查看数据源")
	public PageResponse<OnlineDocumentRecordVO> history(@Parameter(description = "数据源标识") @PathVariable String sourceId,
			@Valid @ModelAttribute PageRequest page) {
		PageRequest.validateSearch("", page.getPage(), page.getPageSize());
		AccessPage<OnlineDocumentRecordDTO> result = this.onlineDocumentService
			.history(this.currentIdentityProvider.getCurrentIdentity(), sourceId, page.getPage(), page.getPageSize());
		return PageResponse.success(result.items().stream().map(OnlineDocumentRecordVO::fromDTO).toList(),
				result.total(), page);
	}

}
