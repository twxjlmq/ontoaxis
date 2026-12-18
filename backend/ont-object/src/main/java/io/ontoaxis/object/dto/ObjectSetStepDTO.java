package io.ontoaxis.object.dto;

import java.util.List;
import io.ontoaxis.object.enums.ObjectSetOperator;

/**
 * 集合计算的一步，组合完成后可继续在结果内筛选。
 *
 * @param operator 组合方式
 * @param search 搜索关键字
 * @param filters 属性筛选
 * @param ids 可选实例范围，空集合表示无对象，未指定时不限实例
 * @author 乌草坡
 * @since 0.1.0
 */
public record ObjectSetStepDTO(ObjectSetOperator operator, String search, List<ObjectFilterDTO> filters,
		List<String> ids) {
}
