package io.ontoaxis.dataconnection.controller;

import java.io.IOException;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;

import io.ontoaxis.core.pagination.PageRequest;
import io.ontoaxis.core.security.identity.CurrentIdentityProvider;
import io.ontoaxis.core.security.permission.RequiresPermission;
import io.ontoaxis.dataconnection.config.SourceFilePolicy;
import io.ontoaxis.dataconnection.service.impl.SourceFileMetadataService;
import io.ontoaxis.dataconnection.service.impl.SourceFileService;
import io.ontoaxis.dataconnection.vo.DeleteSourceFileVO;
import io.ontoaxis.dataconnection.vo.DeleteSourceFilesVO;
import io.ontoaxis.dataconnection.vo.MoveSourceFilesVO;
import io.ontoaxis.dataconnection.vo.RenameSourceFileVO;
import io.ontoaxis.dataconnection.vo.SourceFileQuotaVO;
import io.ontoaxis.dataconnection.vo.SourceFileVO;
import io.ontoaxis.dataconnection.vo.SourceFileVersionVO;
import io.ontoaxis.web.web.BaseResponse;
import io.ontoaxis.web.web.DataResponse;
import io.ontoaxis.web.web.PageResponse;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;

import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 数据接入原件的同源管理入口，主体仅取自受信会话。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@RestController
@Tag(name = "sourceFile", description = "文件管理")
@RequestMapping("/api/dataconnection/file")
public class SourceFileController {

	private final CurrentIdentityProvider identities;

	private final SourceFilePolicy policy;

	private final SourceFileMetadataService metadata;

	private final SourceFileService files;

	public SourceFileController(CurrentIdentityProvider identities, SourceFilePolicy policy,
			SourceFileMetadataService metadata, SourceFileService files) {
		this.identities = identities;
		this.policy = policy;
		this.metadata = metadata;
		this.files = files;
	}

	/** 查看本人文件列表。 */
	@GetMapping("/list")
	@Operation(operationId = "sourceFileList", summary = "按名称查询本人接入原件")
	@RequiresPermission(value = "dataconnection:file:read", label = "查看接入文件")
	public PageResponse<SourceFileVO> list(
			@Parameter(description = "文件名") @RequestParam(defaultValue = "") String query,
			@Parameter(description = "目录标识，省略时为根目录") @RequestParam(required = false) String folderId,
			@Parameter(description = "是否检索全部目录") @RequestParam(defaultValue = "false") boolean allFolders,
			@Parameter(description = "仅列出可读取的 PDF 原件") @RequestParam(defaultValue = "false") boolean pdfOnly,
			@Valid @ModelAttribute PageRequest page) {
		PageRequest.validateSearch(query, page.getPage(), page.getPageSize());
		var data = this.metadata.list(this.identities.getCurrentIdentity(), query, folderId, allFolders, pdfOnly,
				page.getPage(), page.getPageSize());
		return PageResponse.success(data.items().stream().map(SourceFileVO::fromDTO).toList(), data.total(), page);
	}

	/** 查看可用容量。 */
	@GetMapping("/quota")
	@Operation(operationId = "sourceFileQuota", summary = "查询本人文件配额")
	@RequiresPermission(value = "dataconnection:file:read", label = "查看接入文件")
	public DataResponse<SourceFileQuotaVO> quota() {
		return DataResponse.success(new SourceFileQuotaVO(this.policy.available(), this.policy.limit(),
				this.policy.quota(), this.metadata.occupied(this.identities.getCurrentIdentity())));
	}

	/** 流式接收有明确长度的原件，避免未授权请求进入 multipart 临时区。 */
	@PostMapping(value = "/upload", consumes = MediaType.APPLICATION_OCTET_STREAM_VALUE)
	@Operation(operationId = "sourceFileUpload", summary = "上传 UTF-8 文本、CSV、Markdown 或 PDF 原件",
			requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(required = true,
					content = @Content(mediaType = "application/octet-stream",
							schema = @Schema(type = "string", format = "binary"))))
	@RequiresPermission(value = "dataconnection:file:create", label = "上传文件或新建目录")
	public DataResponse<SourceFileVO> upload(@Parameter(description = "原始文件名") @RequestParam String name,
			@Parameter(description = "指定目录，普通上传省略时为根目录") @RequestParam(required = false) String folderId,
			@Parameter(description = "使用已有文档来源的默认目录") @RequestParam(required = false) String documentSourceId,
			@Parameter(description = "新建文档来源时的同名默认目录") @RequestParam(required = false) String documentSourceName,
			HttpServletRequest request) throws IOException {
		var data = this.files.upload(this.identities.getCurrentIdentity(), name, folderId,
				request.getContentLengthLong(), request.getInputStream(), documentSourceId, documentSourceName);
		return DataResponse.success(SourceFileVO.fromDTO(data));
	}

	/** 只下载通过摘要复验的本人原件。 */
	@GetMapping("/{id}/download")
	@Operation(operationId = "sourceFileDownload", summary = "下载接入文件")
	@ApiResponse(responseCode = "200", description = "原始文件字节",
			content = @Content(mediaType = "application/octet-stream",
					schema = @Schema(type = "string", format = "binary")))
	@RequiresPermission(value = "dataconnection:file:export", label = "下载接入文件")
	public void download(@Parameter(description = "文件标识") @PathVariable String id, HttpServletResponse response)
			throws IOException {
		try (var stream = this.files.download(this.identities.getCurrentIdentity(), id)) {
			response.setContentType(MediaType.APPLICATION_OCTET_STREAM_VALUE);
			response.setHeader("Content-Disposition", "attachment; filename=source");
			response.setHeader("X-Content-Type-Options", "nosniff");
			response.setHeader("Cache-Control", "no-store");
			stream.transferTo(response.getOutputStream());
		}
	}

	/** 按版本释放未绑定原件。 */
	@PostMapping("/{id}/delete")
	@Operation(operationId = "sourceFileDelete", summary = "删除未绑定的接入文件")
	@RequiresPermission(value = "dataconnection:file:delete", label = "删除文件或空目录")
	public BaseResponse delete(@Parameter(description = "文件标识") @PathVariable String id,
			@Valid @RequestBody DeleteSourceFileVO body) {
		this.files.delete(this.identities.getCurrentIdentity(), id, body.version());
		return BaseResponse.success();
	}

	/** 重命名文件。 */
	@PostMapping("/{id}/rename")
	@Operation(operationId = "sourceFileRename", summary = "重命名文件")
	@RequiresPermission(value = "dataconnection:file:update", label = "重命名或移动文件及目录")
	public BaseResponse rename(@Parameter(description = "文件标识") @PathVariable String id,
			@Valid @RequestBody RenameSourceFileVO body) {
		this.metadata.rename(this.identities.getCurrentIdentity(), id, body.version(), body.name());
		return BaseResponse.success();
	}

	/** 移动文件。 */
	@PostMapping("/move")
	@Operation(operationId = "sourceFileMove", summary = "移动文件")
	@RequiresPermission(value = "dataconnection:file:update", label = "重命名或移动文件及目录")
	public BaseResponse move(@Valid @RequestBody MoveSourceFilesVO body) {
		this.metadata.move(this.identities.getCurrentIdentity(),
				body.files().stream().map(SourceFileVersionVO::toDTO).toList(), body.folderId());
		return BaseResponse.success();
	}

	/** 批量删除未绑定文件。 */
	@PostMapping("/batch-delete")
	@Operation(operationId = "sourceFileBatchDelete", summary = "批量删除未绑定文件")
	@RequiresPermission(value = "dataconnection:file:delete", label = "删除文件或空目录")
	public BaseResponse deleteBatch(@Valid @RequestBody DeleteSourceFilesVO body) {
		this.files.deleteBatch(this.identities.getCurrentIdentity(),
				body.files().stream().map(SourceFileVersionVO::toDTO).toList());
		return BaseResponse.success();
	}

}
