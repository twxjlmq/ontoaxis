package io.ontoaxis.basic.controller;

import jakarta.validation.Valid;

import io.ontoaxis.basic.dto.NotificationDTO;
import io.ontoaxis.basic.dto.NotificationPreferencesDTO;
import io.ontoaxis.basic.service.NotificationService;
import io.ontoaxis.basic.vo.NotificationPreferencesVO;
import io.ontoaxis.basic.vo.NotificationVO;
import io.ontoaxis.core.pagination.AccessPage;
import io.ontoaxis.core.pagination.PageRequest;
import io.ontoaxis.core.security.identity.CurrentIdentityProvider;
import io.ontoaxis.web.web.BaseResponse;
import io.ontoaxis.web.web.DataResponse;
import io.ontoaxis.web.web.PageResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 个人站内消息入口，接收主体只从当前认证上下文取得。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Tag(name = "notification", description = "个人站内消息")
@RestController
@RequestMapping("/api/system/notification")
@PreAuthorize("isAuthenticated()")
public class NotificationController {

	private final NotificationService notificationService;

	private final CurrentIdentityProvider currentIdentityProvider;

	/**
	 * @param notificationService 站内消息服务
	 * @param currentIdentityProvider 当前可信身份
	 */
	public NotificationController(NotificationService notificationService,
			CurrentIdentityProvider currentIdentityProvider) {
		this.notificationService = notificationService;
		this.currentIdentityProvider = currentIdentityProvider;
	}

	/**
	 * @param unreadOnly 是否仅查询未读
	 * @param pageRequest 分页参数
	 * @return 本人可见消息摘要
	 */
	@GetMapping("/list")
	@Operation(operationId = "listNotifications", summary = "分页读取本人的站内消息")
	public PageResponse<NotificationVO> list(
			@Parameter(description = "只显示未读消息") @RequestParam(defaultValue = "false") boolean unreadOnly,
			@Valid @ModelAttribute PageRequest pageRequest) {
		AccessPage<NotificationDTO> page = this.notificationService.findNotifications(
				this.currentIdentityProvider.getCurrentIdentity(), unreadOnly, pageRequest.getPage(),
				pageRequest.getPageSize());
		return PageResponse.success(page.items().stream().map(item -> NotificationVO.fromDTO(item, false)).toList(),
				page.total(), pageRequest);
	}

	/**
	 * @return 本人可见未读消息数
	 */
	@GetMapping("/unread-count")
	@Operation(operationId = "countUnreadNotifications", summary = "查询本人未读消息数量")
	public DataResponse<Long> unreadCount() {
		long unread = this.notificationService.countUnread(this.currentIdentityProvider.getCurrentIdentity());
		return DataResponse.success(unread);
	}

	/**
	 * @param id 消息标识
	 * @return 本次检查后仍可见的正文
	 */
	@PostMapping("/{id}/read")
	@Operation(operationId = "readNotification", summary = "打开本人消息并标为已读")
	public DataResponse<NotificationVO> read(
			@Parameter(description = "消息标识", required = true) @PathVariable("id") String id) {
		NotificationDTO notification = this.notificationService
			.readNotification(this.currentIdentityProvider.getCurrentIdentity(), id);
		NotificationVO response = NotificationVO.fromDTO(notification, true);
		return DataResponse.success(response);
	}

	/**
	 * @return 本人可见消息已全部标为已读
	 */
	@PostMapping("/read-all")
	@Operation(operationId = "readAllNotifications", summary = "将本人可见消息全部标为已读")
	public BaseResponse readAll() {
		this.notificationService.readAll(this.currentIdentityProvider.getCurrentIdentity());
		return BaseResponse.success();
	}

	/**
	 * @return 当前身份的接收偏好
	 */
	@GetMapping("/preferences")
	@Operation(operationId = "notificationPreferences", summary = "读取本人站内消息偏好")
	public DataResponse<NotificationPreferencesVO> preferences() {
		NotificationPreferencesDTO value = this.notificationService
			.preferences(this.currentIdentityProvider.getCurrentIdentity());
		return DataResponse.success(new NotificationPreferencesVO(value.roles(), value.tokens(), value.automation()));
	}

	/**
	 * @param request 完整接收偏好
	 * @return 偏好更新结果
	 */
	@PostMapping("/preferences")
	@Operation(operationId = "saveNotificationPreferences", summary = "更新本人站内消息偏好")
	public BaseResponse updatePreferences(@Valid @RequestBody NotificationPreferencesVO request) {
		this.notificationService.updatePreferences(this.currentIdentityProvider.getCurrentIdentity(),
				new NotificationPreferencesDTO(request.roles(), request.tokens(), request.automation()));
		return BaseResponse.success();
	}

}
