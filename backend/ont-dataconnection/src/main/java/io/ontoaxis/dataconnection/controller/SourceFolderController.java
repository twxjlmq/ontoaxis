package io.ontoaxis.dataconnection.controller;

import jakarta.validation.Valid;

import io.ontoaxis.core.security.identity.CurrentIdentityProvider;
import io.ontoaxis.core.security.permission.RequiresPermission;
import io.ontoaxis.dataconnection.dto.SourceFolderDTO;
import io.ontoaxis.dataconnection.service.impl.SourceFolderService;
import io.ontoaxis.dataconnection.vo.CreateSourceFolderVO;
import io.ontoaxis.dataconnection.vo.DeleteSourceFolderVO;
import io.ontoaxis.dataconnection.vo.SourceFolderVO;
import io.ontoaxis.dataconnection.vo.UpdateSourceFolderVO;
import io.ontoaxis.web.web.BaseResponse;
import io.ontoaxis.web.web.DataResponse;
import io.ontoaxis.web.web.ListResponse;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 个人文件目录管理入口。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@RestController
@Tag(name = "sourceFolder", description = "文件目录")
@RequestMapping("/api/dataconnection/file-folder")
public class SourceFolderController {

	private final CurrentIdentityProvider identities;

	private final SourceFolderService folders;

	public SourceFolderController(CurrentIdentityProvider identities, SourceFolderService folders) {
		this.identities = identities;
		this.folders = folders;
	}

	/** 查询本人文件目录。 */
	@GetMapping("/list")
	@Operation(operationId = "sourceFolderList", summary = "查询本人文件目录")
	@RequiresPermission(value = "dataconnection:file:read", label = "查看接入文件")
	public ListResponse<SourceFolderVO> list() {
		return ListResponse.success(
				this.folders.list(this.identities.getCurrentIdentity()).stream().map(SourceFolderVO::fromDTO).toList());
	}

	/** 新建文件目录。 */
	@PostMapping("/create")
	@Operation(operationId = "sourceFolderCreate", summary = "新建文件目录")
	@RequiresPermission(value = "dataconnection:file:create", label = "上传文件或新建目录")
	public DataResponse<SourceFolderVO> create(@Valid @RequestBody CreateSourceFolderVO body) {
		SourceFolderDTO sourceFolder = this.folders.create(this.identities.getCurrentIdentity(), body.parentId(),
				body.name());
		SourceFolderVO response = SourceFolderVO.fromDTO(sourceFolder);
		return DataResponse.success(response);
	}

	/** 重命名或移动目录。 */
	@PostMapping("/{id}/update")
	@Operation(operationId = "sourceFolderUpdate", summary = "重命名或移动目录")
	@RequiresPermission(value = "dataconnection:file:update", label = "重命名或移动文件及目录")
	public DataResponse<SourceFolderVO> update(@Parameter(description = "目录标识") @PathVariable String id,
			@Valid @RequestBody UpdateSourceFolderVO body) {
		SourceFolderDTO sourceFolder = this.folders.update(this.identities.getCurrentIdentity(), id, body.version(),
				body.parentId(), body.name());
		SourceFolderVO response = SourceFolderVO.fromDTO(sourceFolder);
		return DataResponse.success(response);
	}

	/** 删除空目录。 */
	@PostMapping("/{id}/delete")
	@Operation(operationId = "sourceFolderDelete", summary = "删除空目录")
	@RequiresPermission(value = "dataconnection:file:delete", label = "删除文件或空目录")
	public BaseResponse delete(@Parameter(description = "目录标识") @PathVariable String id,
			@Valid @RequestBody DeleteSourceFolderVO body) {
		this.folders.delete(this.identities.getCurrentIdentity(), id, body.version());
		return BaseResponse.success();
	}

}
