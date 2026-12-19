package io.ontoaxis.dataconnection.controller;

import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.security.identity.CurrentIdentityProvider;
import io.ontoaxis.core.security.permission.RequiresPermission;
import io.ontoaxis.core.util.SafeLogger;
import io.ontoaxis.dataconnection.service.impl.DataSourceService;
import io.ontoaxis.dataconnection.vo.FeishuLoginVO;
import io.ontoaxis.dataconnection.vo.StartFeishuLoginVO;
import io.ontoaxis.web.web.DataResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * 飞书云文档的会话授权入口，与本系统登录分离。回调只完成草稿，来源写入仍由新增或编辑入口授权。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@RestController
@RequestMapping("/api/dataconnection/data-source")
@Tag(name = "feishuLogin", description = "飞书云文档授权")
public class FeishuLoginController {

	private static final SafeLogger LOG = SafeLogger.getLogger(FeishuLoginController.class);

	private final FeishuLoginSession feishuLoginSession;

	private final CurrentIdentityProvider currentIdentityProvider;

	private final DataSourceService dataSourceService;

	/**
	 * @param feishuLoginSession 当前登录尝试的生命周期
	 * @param currentIdentityProvider 当前身份
	 * @param dataSourceService 归属与来源版本复核
	 */
	public FeishuLoginController(FeishuLoginSession feishuLoginSession, CurrentIdentityProvider currentIdentityProvider,
			DataSourceService dataSourceService) {
		this.feishuLoginSession = feishuLoginSession;
		this.currentIdentityProvider = currentIdentityProvider;
		this.dataSourceService = dataSourceService;
	}

	/**
	 * @param session 本次会话
	 * @param input 新建来源的绑定链接
	 * @return 授权入口
	 */
	@PostMapping("/feishu/start")
	@RequiresPermission(value = "dataconnection:data-source:create", label = "新增数据源")
	@Operation(operationId = "startFeishuLogin", summary = "新增前登录飞书")
	public DataResponse<FeishuLoginVO> start(HttpSession session, @Valid @RequestBody StartFeishuLoginVO input) {
		if (input.version() != 0)
			throw new BusinessException(400, "INVALID_VERSION", "新建来源的版本必须为零");
		FeishuLoginVO login = this.feishuLoginSession.start(this.currentIdentityProvider.getCurrentIdentity(), session,
				null, input);
		return DataResponse.success(login);
	}

	/**
	 * @param session 本次会话
	 * @param id 要编辑的来源
	 * @param input 修改后的链接和版本
	 * @return 授权入口
	 */
	@PostMapping("/{id}/feishu/start")
	@RequiresPermission(value = "dataconnection:data-source:update", label = "修改或启停数据源")
	@Operation(operationId = "editFeishuLogin", summary = "为在线文档重新登录飞书")
	public DataResponse<FeishuLoginVO> edit(HttpSession session,
			@Parameter(description = "来源标识") @PathVariable String id, @Valid @RequestBody StartFeishuLoginVO input) {
		var actor = currentIdentityProvider.getCurrentIdentity();
		if (!"online-document".equals(dataSourceService.resource(actor, id, input.version()).connector()))
			throw new BusinessException(400, "INVALID_SOURCE_TYPE", "仅在线文档支持飞书授权");
		return DataResponse.success(feishuLoginSession.start(actor, session, id, input));
	}

	/**
	 * @param session 本次会话
	 * @param loginId 登录尝试标识
	 * @return 当前草稿是否已完成
	 */
	@GetMapping("/feishu/status")
	@RequiresPermission(value = "dataconnection:data-source:read", label = "查看数据源")
	@Operation(operationId = "feishuLoginStatus", summary = "查询飞书授权状态")
	public DataResponse<Boolean> status(HttpSession session,
			@Parameter(description = "当前登录标识") @RequestParam String loginId) {
		boolean ready = this.feishuLoginSession.ready(this.currentIdentityProvider.getCurrentIdentity(), session,
				loginId);
		return DataResponse.success(ready);
	}

	/**
	 * 回调后跳转到不带授权码的结果页，禁止缓存和传递来源地址。
	 * @param session 原会话
	 * @param state 由平台回送的一次性状态
	 * @param code 授权码，用户拒绝时为空
	 * @return 固定结果页地址
	 */
	@GetMapping("/feishu/callback")
	@RequiresPermission(value = "dataconnection:data-source:read", label = "查看数据源")
	@Operation(operationId = "finishFeishuLogin", summary = "处理飞书授权回调")
	public ResponseEntity<Void> callback(HttpSession session,
			@Parameter(description = "一次性状态") @RequestParam(required = false) String state,
			@Parameter(description = "授权码") @RequestParam(required = false) String code) {
		boolean ok = false;
		try {
			ok = feishuLoginSession.complete(currentIdentityProvider.getCurrentIdentity(), session, state, code);
		}
		catch (BusinessException ex) {
			LOG.warn("飞书回调未完成 stage=callback code={}", ex.code(), ex);
		}
		return ResponseEntity.status(303)
			.header("Cache-Control", "no-store")
			.header("Referrer-Policy", "no-referrer")
			.header("Location", "/api/dataconnection/data-source/feishu/result?success=" + ok)
			.build();
	}

	/**
	 * @param success 回调完成标记，仅影响说明文字
	 * @return 不能用于绑定凭据的纯文本提示
	 */
	@GetMapping(value = "/feishu/result", produces = "text/plain;charset=UTF-8")
	@RequiresPermission(value = "dataconnection:data-source:read", label = "查看数据源")
	@Operation(operationId = "feishuLoginResult", summary = "显示飞书授权完成提示")
	public ResponseEntity<String> result(@Parameter(description = "回调是否成功") @RequestParam boolean success) {
		return ResponseEntity.ok()
			.header("Cache-Control", "no-store")
			.body(success ? "飞书授权已完成，请关闭此窗口并返回数据源表单。" : "授权未完成，请返回数据源表单重新登录飞书。");
	}

}
