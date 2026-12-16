package io.ontoaxis.basic.vo;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import io.ontoaxis.basic.dto.DictionaryDTO;
import io.ontoaxis.core.exception.BusinessException;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 可供级联选择的节点。
 *
 * @param id 标识
 * @param code 编码
 * @param name 名称
 * @param children 直接下级
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "可选字典树节点")
public record DictionaryTreeVO(@Schema(description = "标识", requiredMode = Schema.RequiredMode.REQUIRED) String id,
		@Schema(description = "编码", requiredMode = Schema.RequiredMode.REQUIRED) String code,
		@Schema(description = "名称", requiredMode = Schema.RequiredMode.REQUIRED) String name,
		@Schema(description = "直接下级", requiredMode = Schema.RequiredMode.REQUIRED) List<DictionaryTreeVO> children) {

	/**
	 * @param rows 不含根字典的全部可选节点，已按同级顺序排列
	 * @return 一级选项及其后代
	 */
	public static List<DictionaryTreeVO> tree(List<DictionaryDTO> rows) {
		Map<String, DictionaryTreeVO> nodes = new HashMap<>();
		for (DictionaryDTO row : rows) {
			nodes.put(row.id(), new DictionaryTreeVO(row.id(), row.code(), row.name(), new ArrayList<>()));
		}
		List<DictionaryTreeVO> roots = new ArrayList<>();
		for (DictionaryDTO row : rows) {
			DictionaryTreeVO parent = nodes.get(row.parentId());
			(parent == null ? roots : parent.children()).add(nodes.get(row.id()));
		}
		// 在序列化之前限制嵌套深度，过深的字典仍可逐级查询。
		List<DictionaryTreeVO> level = roots;
		for (int depth = 1; !level.isEmpty(); depth++) {
			if (depth > 128)
				throw new BusinessException(400, "DICTIONARY_DEPTH", "层级过深，请按上级分页查询");
			level = level.stream().flatMap(node -> node.children().stream()).toList();
		}
		return roots;
	}
}
