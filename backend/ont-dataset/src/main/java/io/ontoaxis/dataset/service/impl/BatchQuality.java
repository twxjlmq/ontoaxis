package io.ontoaxis.dataset.service.impl;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.dataset.dto.DatasetFieldDTO;

/**
 * 按读取请求隔离跨批次约束。只为标记为唯一的字段保留值摘要，不持有交付过的行。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
final class BatchQuality implements Consumer<List<List<String>>> {

	private final List<DatasetFieldDTO> fields;

	private final List<Set<String>> keys;

	private final Consumer<List<List<String>>> receiver;

	private volatile int count;

	private final int maxUniqueValues;

	private long digests;

	BatchQuality(List<DatasetFieldDTO> fields, int maxUniqueValues, Consumer<List<List<String>>> receiver) {
		this.maxUniqueValues = maxUniqueValues;
		this.fields = fields;
		this.keys = fields.stream().<Set<String>>map(f -> f.unique() ? new HashSet<>() : Set.of()).toList();
		this.receiver = receiver;
	}

	static String digest(String value) {
		try {
			return HexFormat.of()
				.formatHex(MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8)));
		}
		catch (NoSuchAlgorithmException missing) {
			throw new IllegalStateException(missing);
		}
	}

	@Override
	public void accept(List<List<String>> rows) {
		for (var row : rows) {
			if (row.size() != fields.size())
				throw new BusinessException(409, "OUTPUT_CHANGED", "输出列与已部署结构不一致");
			for (int i = 0; i < row.size(); i++) {
				var field = fields.get(i);
				String value = row.get(i);
				if (value == null && field.required())
					throw new BusinessException(422, "MISSING_VALUE", "批次存在必填字段缺失");
				if (value != null && field.unique()) {
					if (++this.digests > this.maxUniqueValues)
						throw new BusinessException(413, "QUALITY_LIMIT",
								"唯一性校验超过 " + this.maxUniqueValues + " 个值，请缩小读取范围");
					if (!keys.get(i).add(digest(value)))
						throw new BusinessException(422, "DUPLICATE_VALUE", "读取范围内存在重复键");
				}
			}
		}
		if (Thread.currentThread().isInterrupted())
			throw new BusinessException(409, "QUERY_CANCELLED", "读取已取消");
		receiver.accept(rows);
		this.count += rows.size();
	}

	int count() {
		return count;
	}

}
