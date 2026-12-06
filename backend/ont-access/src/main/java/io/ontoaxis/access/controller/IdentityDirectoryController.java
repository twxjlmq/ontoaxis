package io.ontoaxis.access.controller;

import jakarta.validation.Valid;

import io.ontoaxis.access.service.AccessPage;
import io.ontoaxis.access.service.IdentityDirectoryService;
import io.ontoaxis.access.service.IdentityView;
import io.ontoaxis.platform.web.PageRequest;
import io.ontoaxis.platform.web.PageResponse;

import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 适配已登记外部身份目录的查询的HTTP请求，响应禁止缓存。
 * <p>
 * 业务鉴权与事务由{@link IdentityDirectoryService}负责，本控制器仅处理该资源的协议适配。
 * </p>
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@RestController
@RequestMapping("/api/access/identity")
public class IdentityDirectoryController {

	private final IdentityDirectoryService identityDirectoryService;

	/**
	 * 创建已登记外部身份目录的查询控制器。
	 * @param identityDirectoryService 对应的业务服务
	 */
	public IdentityDirectoryController(IdentityDirectoryService identityDirectoryService) {
		this.identityDirectoryService = identityDirectoryService;
	}

	/**
	 * 执行身份目录查询用例。
	 * @param q 主体标识或用户名搜索词
	 * @param pageRequest 统一分页参数及默认值
	 * @return 用例执行结果
	 */
	@GetMapping("/list")
	public ResponseEntity<PageResponse<IdentityView>> list(@RequestParam(defaultValue = "") String q,
			@Valid @ModelAttribute PageRequest pageRequest) {
		AccessPage<IdentityView> result = this.identityDirectoryService.findIdentities(q, pageRequest.getPage(),
				pageRequest.getPageSize());
		return ResponseEntity.ok()
			.cacheControl(CacheControl.noStore())
			.body(PageResponse.success(result.items(), result.total(), pageRequest));
	}

}
