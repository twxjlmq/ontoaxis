package io.ontoaxis.core.repository;

import java.util.UUID;

import io.ontoaxis.core.exception.BusinessException;

/**
 * 在仓储边界校验并转换 UUID 标识。
 *
 * @author 乌草坡
 * @since 0.4.0
 */
public final class UuidIdentifier {

	private UuidIdentifier() {
	}

	/**
	 * 将公开字符串在数据库边界转换为严格UUID。
	 * @param id 规范字符串主键
	 * @return UUID主键
	 */
	public static UUID parse(String id) {
		try {
			if (id == null || id.isBlank())
				throw new IllegalArgumentException();
			UUID identifier = UUID.fromString(id);
			if (!identifier.toString().equalsIgnoreCase(id))
				throw new IllegalArgumentException();
			return identifier;
		}
		catch (IllegalArgumentException exception) {
			throw new BusinessException(400, "INVALID_ID", "标识必须为UUID");
		}
	}

	/**
	 * @param id 规范 UUID 字符串
	 * @return 统一格式的字符串标识
	 */
	public static String normalize(String id) {
		return parse(id).toString();
	}

}
