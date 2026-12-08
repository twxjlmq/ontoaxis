package io.ontoaxis.platform.web;

import java.util.Arrays;

/**
 * 校验站内绝对路由的输入形状，不包含前端页面实现清单。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public abstract class InternalRoutePathUtils {

	private InternalRoutePathUtils() {
	}

	/**
	 * 判断站内路径是否安全。
	 * @param route 可空路由
	 * @return 是否合法站内路径，不含协议、参数、片段或跳转段
	 */
	public static boolean isValid(String route) {
		if (route == null || route.length() > 256 || !route.matches("/[A-Za-z0-9_./-]*") || route.contains("//")
				|| (route.length() > 1 && route.endsWith("/"))) {
			return false;
		}
		return Arrays.stream(route.split("/")).noneMatch(segment -> segment.equals(".") || segment.equals(".."));
	}

}
