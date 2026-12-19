package io.ontoaxis.aip.controller;

import jakarta.validation.Valid;

import io.ontoaxis.aip.dto.AgentDetailDTO;
import io.ontoaxis.aip.service.impl.AgentService;

import io.ontoaxis.aip.vo.AgentSaveVO;
import io.ontoaxis.aip.vo.AgentDetailVO;
import io.ontoaxis.aip.vo.AgentSummaryVO;
import io.ontoaxis.aip.vo.ChatVersionVO;
import io.ontoaxis.core.pagination.PageRequest;
import io.ontoaxis.core.security.identity.CurrentIdentityProvider;
import io.ontoaxis.core.security.permission.PermissionDependencies;
import io.ontoaxis.core.security.permission.RequiresPermission;
import io.ontoaxis.web.web.BaseResponse;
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
 * 本人的助手目录、工作配置和发布历史。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@RestController
@RequestMapping("/api/aip/agent")
@Tag(name = "Agent", description = "Chatbot Studio 助手")
public class AgentController {

	private final CurrentIdentityProvider currentIdentityProvider;

	private final AgentService agentService;

	/**
	 * @param currentIdentityProvider 当前可信身份
	 * @param agentService 助手管理
	 */
	public AgentController(CurrentIdentityProvider currentIdentityProvider, AgentService agentService) {
		this.currentIdentityProvider = currentIdentityProvider;
		this.agentService = agentService;
	}

	/**
	 * @param q 搜索关键字
	 * @param recent 仅最近打开
	 * @param published 仅读取最新发布版
	 * @param page 分页参数
	 * @return 搜索本人助手结果
	 */
	@GetMapping("/list")
	@Operation(operationId = "aipAgentList", summary = "搜索本人助手")
	@RequiresPermission(value = "aip:agent:read", label = "查看助手")
	public PageResponse<AgentSummaryVO> list(
			@Parameter(description = "搜索关键字") @RequestParam(defaultValue = "") String q,
			@Parameter(description = "仅最近打开") @RequestParam(defaultValue = "false") boolean recent,
			@Parameter(description = "仅读取最新发布版") @RequestParam(defaultValue = "false") boolean published,
			@Valid @ModelAttribute PageRequest page) {
		var actor = this.currentIdentityProvider.getCurrentIdentity();
		var result = this.agentService.list(actor, q, recent, published, page.getPage(), page.getPageSize());
		return PageResponse.success(result.items().stream().map(AgentSummaryVO::from).toList(), result.total(), page);
	}

	/**
	 * @param id 助手标识
	 * @param page 分页参数
	 * @return 查看保存历史结果
	 */
	@GetMapping("/{id}/versions")
	@Operation(operationId = "aipAgentVersions", summary = "查看保存历史")
	@RequiresPermission(value = "aip:agent:read", label = "查看助手")
	public PageResponse<AgentSummaryVO> versions(@Parameter(description = "助手标识") @PathVariable String id,
			@Valid @ModelAttribute PageRequest page) {
		var actor = this.currentIdentityProvider.getCurrentIdentity();
		var result = this.agentService.versions(actor, id, page.getPage(), page.getPageSize());
		return PageResponse.success(result.items().stream().map(AgentSummaryVO::from).toList(), result.total(), page);
	}

	/**
	 * @param id 助手标识
	 * @param release 发布版本
	 * @param version 修订版本
	 * @return 查看助手配置结果
	 */
	@GetMapping("/{id}/detail")
	@Operation(operationId = "aipAgentDetail", summary = "查看助手配置")
	@RequiresPermission(value = "aip:agent:read", label = "查看助手")
	public DataResponse<AgentDetailVO> detail(@Parameter(description = "助手标识") @PathVariable String id,
			@Parameter(description = "发布版本，未指定传零") @RequestParam(defaultValue = "0") long release,
			@Parameter(description = "修订版本，未指定传零") @RequestParam(defaultValue = "0") long version) {
		var actor = this.currentIdentityProvider.getCurrentIdentity();
		AgentDetailDTO agentDetail = this.agentService.inspect(actor, id, release, version);
		AgentDetailVO response = AgentDetailVO.from(agentDetail);
		return DataResponse.success(response);
	}

	/**
	 * @param id 助手标识
	 * @return 记录最近打开结果
	 */
	@PostMapping("/{id}/open")
	@Operation(operationId = "aipAgentOpen", summary = "记录最近打开")
	@RequiresPermission(value = "aip:agent:read", label = "查看助手")
	public BaseResponse open(@Parameter(description = "助手标识") @PathVariable String id) {
		var actor = this.currentIdentityProvider.getCurrentIdentity();
		this.agentService.open(actor, id);
		return BaseResponse.success();
	}

	/**
	 * @param body 保存内容
	 * @return 新建助手结果
	 */
	@PostMapping("/create")
	@Operation(operationId = "aipAgentCreate", summary = "新建助手")
	@RequiresPermission(value = "aip:agent:create", label = "新建助手")
	@PermissionDependencies({ "aip:agent:read" })
	public DataResponse<AgentDetailVO> create(@Valid @RequestBody AgentSaveVO body) {
		var actor = this.currentIdentityProvider.getCurrentIdentity();
		AgentDetailDTO agentDetail = this.agentService.save(actor, null, body.version(), body.definition().toDTO(),
				body.note());
		AgentDetailVO response = AgentDetailVO.from(agentDetail);
		return DataResponse.success(response);
	}

	/**
	 * @param id 助手标识
	 * @param body 保存内容
	 * @return 编辑助手结果
	 */
	@PostMapping("/{id}/update")
	@Operation(operationId = "aipAgentUpdate", summary = "编辑助手")
	@RequiresPermission(value = "aip:agent:update", label = "编辑助手")
	@PermissionDependencies({ "aip:agent:read" })
	public DataResponse<AgentDetailVO> update(@Parameter(description = "助手标识") @PathVariable String id,
			@Valid @RequestBody AgentSaveVO body) {
		var actor = this.currentIdentityProvider.getCurrentIdentity();
		AgentDetailDTO agentDetail = this.agentService.save(actor, id, body.version(), body.definition().toDTO(),
				body.note());
		AgentDetailVO response = AgentDetailVO.from(agentDetail);
		return DataResponse.success(response);
	}

	/**
	 * @param id 助手标识
	 * @param body 预期工作版本
	 * @return 发布助手结果
	 */
	@PostMapping("/{id}/publish")
	@Operation(operationId = "aipAgentPublish", summary = "发布助手")
	@RequiresPermission(value = "aip:agent:publish", label = "发布助手")
	@PermissionDependencies({ "aip:agent:read", "system:llm-provider:execute" })
	public DataResponse<AgentDetailVO> publish(@Parameter(description = "助手标识") @PathVariable String id,
			@Valid @RequestBody ChatVersionVO body) {
		var actor = this.currentIdentityProvider.getCurrentIdentity();
		AgentDetailDTO agentDetail = this.agentService.publish(actor, id, body.version());
		AgentDetailVO response = AgentDetailVO.from(agentDetail);
		return DataResponse.success(response);
	}

	/**
	 * @param id 助手标识
	 * @param body 预期工作版本
	 * @return 删除助手结果
	 */
	@PostMapping("/{id}/delete")
	@Operation(operationId = "aipAgentDelete", summary = "删除助手")
	@RequiresPermission(value = "aip:agent:delete", label = "删除助手")
	@PermissionDependencies({ "aip:agent:read" })
	public BaseResponse delete(@Parameter(description = "助手标识") @PathVariable String id,
			@Valid @RequestBody ChatVersionVO body) {
		var actor = this.currentIdentityProvider.getCurrentIdentity();
		this.agentService.delete(actor, id, body.version());
		return BaseResponse.success();
	}

}
