package io.ontoaxis.dataset.dto;

import java.util.List;

/**
 * 部署输入不接受 SQL 和输出类型，均从服务端已部署管道取得。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public record DatasetPublishDTO(String name, String category, String grain, String description, String flowId,
		long release, long version, List<DatasetFieldDTO> fields) {
}
