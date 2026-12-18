package io.ontoaxis.dataconnection.dto;

import java.util.List;

/**
 * 已校验的原始表输入。relation 只由接入层根据真实目录和已登记路径生成。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public record RawInputDTO(String sourceId, String tableId, long sourceVersion, String fingerprint, String relation,
		List<SourceMetadataDTO> fields) {
}
