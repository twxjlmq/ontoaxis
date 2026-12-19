package io.ontoaxis.wiki.service.impl;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.HashSet;
import java.util.UUID;

import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.wiki.dto.WikiDefinitionDTO;
import io.ontoaxis.wiki.dto.WikiReferenceDTO;
import io.ontoaxis.wiki.enums.WikiCategory;
import io.ontoaxis.wiki.enums.WikiKind;

/**
 * 管理端及服务调用共用的知识内容和资源引用约束。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
final class WikiValidation {

	private WikiValidation() {
	}

	/**
	 * @param definition 待保存的内容
	 */
	static void definition(WikiDefinitionDTO definition) {
		if (definition.title().isBlank() || definition.topic().isBlank())
			throw invalid("请填写词条标题和目录主题");
		text(definition.title(), 120);
		text(definition.topic(), 100);
		text(definition.body(), 50000);
		text(definition.scope(), 1000);
		text(definition.source(), 2000);
		try {
			WikiCategory.valueOf(definition.category());
		}
		catch (IllegalArgumentException exception) {
			throw new BusinessException(422, "WIKI_INVALID", "知识类别无效", exception);
		}
		LocalDate from = date(definition.validFrom());
		LocalDate until = date(definition.validUntil());
		if (from != null && until != null && from.isAfter(until))
			throw invalid("生效日期不能晚于到期日期");
		if (definition.aliases().size() > 20 || definition.references().size() > 20)
			throw invalid("别名或引用最多 20 项");
		for (String alias : definition.aliases()) {
			text(alias, 80);
			if (alias.isBlank())
				throw invalid("请移除空白别名");
		}
		if (new HashSet<>(definition.references()).size() != definition.references().size())
			throw invalid("请移除重复引用");
		definition.references().forEach(WikiValidation::reference);
	}

	/**
	 * @param reference 资源引用，属性编码只对属性引用有效
	 */
	static void reference(WikiReferenceDTO reference) {
		text(reference.property(), 128);
		try {
			WikiKind kind = WikiKind.valueOf(reference.kind());
			if (!UUID.fromString(reference.refId()).toString().equals(reference.refId()))
				throw invalid("请使用规范的资源标识");
			if (kind == WikiKind.PROPERTY ? reference.property().isBlank() : !reference.property().isEmpty())
				throw invalid("请检查引用类型和属性编码");
		}
		catch (IllegalArgumentException exception) {
			throw new BusinessException(422, "WIKI_INVALID", "请检查引用类型和资源标识", exception);
		}
	}

	/**
	 * @param value 用户输入的日期
	 * @return 公历有效日期，无限制返回空值
	 */
	private static LocalDate date(String value) {
		if (value.isEmpty())
			return null;
		try {
			LocalDate result = LocalDate.parse(value);
			if (result.getYear() < 1 || value.length() != 10)
				throw invalid("请填写有效的公历日期");
			return result;
		}
		catch (DateTimeParseException exception) {
			throw new BusinessException(422, "WIKI_INVALID", "日期应为 yyyy-MM-dd", exception);
		}
	}

	/**
	 * @param value 待检文本
	 * @param length 允许的最大长度
	 */
	static void text(String value, int length) {
		if (value == null || value.length() > length || value.indexOf(0) >= 0)
			throw invalid("请检查知识参数长度及特殊字符");
	}

	/**
	 * @param message 错误说明
	 * @return 内容校验异常
	 */
	static BusinessException invalid(String message) {
		return new BusinessException(422, "WIKI_INVALID", message);
	}

}
