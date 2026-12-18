package io.ontoaxis.object.vo;

import java.util.List;
import io.ontoaxis.object.dto.ObjectDetailDTO;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 对象属性、映射来源和最近一百次变更。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "对象属性、映射来源和最近一百次变更")
public record ObjectDetailVO(
		@Schema(description = "对象实例", requiredMode = Schema.RequiredMode.REQUIRED) ObjectInstanceVO instance,
		@Schema(description = "实例写入时的映射",
				requiredMode = Schema.RequiredMode.REQUIRED) ObjectTypeDefinitionVO definition,
		@Schema(description = "数据集标识", requiredMode = Schema.RequiredMode.REQUIRED) String datasetId,
		@Schema(description = "数据集版本", requiredMode = Schema.RequiredMode.REQUIRED) long revision,
		@Schema(description = "数据集读取运行", requiredMode = Schema.RequiredMode.REQUIRED) String readId,
		@Schema(description = "变更记录", requiredMode = Schema.RequiredMode.REQUIRED) List<ObjectEventVO> events) {

	/**
	 * 转换为对外视图。
	 * @param value 服务返回的业务数据
	 * @return 对外展示的视图
	 */
	public static ObjectDetailVO from(ObjectDetailDTO value) {
		return new ObjectDetailVO(ObjectInstanceVO.from(value.instance()),
				ObjectTypeDefinitionVO.from(value.definition()), value.datasetId(), value.revision(), value.readId(),
				value.events().stream().map(ObjectEventVO::from).toList());
	}

}
