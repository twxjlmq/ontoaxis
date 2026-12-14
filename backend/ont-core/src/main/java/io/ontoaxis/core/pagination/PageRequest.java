package io.ontoaxis.core.pagination;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

import io.ontoaxis.core.exception.BusinessException;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 统一绑定分页查询参数，默认值与输入边界只在此定义。
 * <p>
 * 通过Controller的Valid/ModelAttribute绑定；Service仍需对直接调用执行边界校验。
 * </p>
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "统一绑定分页查询参数，默认值与输入边界只在此定义。")
public class PageRequest {

	/** 默认页码，从一开始。 */
	public static final int DEFAULT_PAGE = 1;

	/** 默认每页条数。 */
	public static final int DEFAULT_PAGE_SIZE = 20;

	/** 最大允许页码，限制偏移范围。 */
	public static final int MAX_PAGE = 100000;

	/** 最大每页条数。 */
	public static final int MAX_PAGE_SIZE = 100;

	/** 请求页码。 */
	@Min(1)
	@Max(MAX_PAGE)
	@Schema(description = "页码，从1开始", defaultValue = "1")
	private int page = DEFAULT_PAGE;

	/** 请求每页条数。 */
	@Min(1)
	@Max(MAX_PAGE_SIZE)
	@Schema(description = "每页条数", defaultValue = "20")
	private int pageSize = DEFAULT_PAGE_SIZE;

	/**
	 * 读取当前页码。
	 * @return 从1开始的页码
	 */
	public int getPage() {
		return this.page;
	}

	/**
	 * 绑定页码，由框架执行Bean Validation。
	 * @param page 请求页码
	 */
	public void setPage(int page) {
		this.page = page;
	}

	/**
	 * 读取每页条数。
	 * @return 每页条数
	 */
	public int getPageSize() {
		return this.pageSize;
	}

	/**
	 * 绑定每页条数，由框架执行Bean Validation。
	 * @param pageSize 请求条数
	 */
	public void setPageSize(int pageSize) {
		this.pageSize = pageSize;
	}

	/**
	 * 校验角色和身份搜索的直接服务调用，与请求绑定共用分页上限。
	 * @param query 搜索关键词，可为空字符串
	 * @param page 页码，从一开始
	 * @param pageSize 每页条数
	 */
	public static void validateSearch(String query, int page, int pageSize) {
		if (query == null || query.length() > 128 || page < 1 || page > MAX_PAGE || pageSize < 1
				|| pageSize > MAX_PAGE_SIZE) {
			throw new BusinessException(400, "INVALID_INPUT", "分页或搜索条件不合法");
		}
	}

}
