package io.ontoaxis.platform.enums;

import java.util.Arrays;
import java.util.List;
import java.util.Objects;

import io.ontoaxis.core.SupportLabelValue;
import io.ontoaxis.core.SupportLabelValueDescription;
import io.ontoaxis.platform.vo.ValueLabelDescriptionVO;
import io.ontoaxis.platform.vo.ValueLabelVO;

/**
 * 提供通用枚举操作，集中承载枚举解析、查找及选项转换等相关能力。
 * <p>
 * 当前提供实现展示契约的枚举到选项列表的转换，保留声明顺序和值类型，返回不可修改的列表。 后续枚举查找能力在本类扩展，不包含菜单等具体业务规则，也不重复维护枚举元数据。
 * </p>
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public abstract class EnumUtils {

	private EnumUtils() {
	}

	/**
	 * 转换为值与名称选项。
	 * @param enumType 实现值与名称契约的枚举类型，不能为空
	 * @param <T> 选项值类型
	 * @param <E> 枚举类型
	 * @return 按枚举声明顺序排列的不可修改列表
	 */
	public static <T, E extends Enum<E> & SupportLabelValue<T>> List<ValueLabelVO<T>> toValueLabelList(
			Class<E> enumType) {
		Objects.requireNonNull(enumType, "枚举类型不能为空");
		return Arrays.stream(enumType.getEnumConstants())
			.map(value -> new ValueLabelVO<T>(value.getValue(), value.getLabel()))
			.toList();
	}

	/**
	 * 转换为值、名称和说明选项。
	 * @param enumType 实现值、名称和说明契约的枚举类型，不能为空
	 * @param <T> 选项值类型
	 * @param <E> 枚举类型
	 * @return 按枚举声明顺序排列的不可修改列表
	 */
	public static <T, E extends Enum<E> & SupportLabelValueDescription<T>> List<ValueLabelDescriptionVO<T>> toValueLabelDescriptionList(
			Class<E> enumType) {
		Objects.requireNonNull(enumType, "枚举类型不能为空");
		return Arrays.stream(enumType.getEnumConstants())
			.map(value -> new ValueLabelDescriptionVO<T>(value.getValue(), value.getLabel(), value.getDescription()))
			.toList();
	}

}
