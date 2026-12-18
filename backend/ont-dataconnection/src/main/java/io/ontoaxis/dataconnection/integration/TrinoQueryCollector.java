package io.ontoaxis.dataconnection.integration;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Consumer;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.dataconnection.dto.QueryResultDTO;
import tools.jackson.databind.JsonNode;

/**
 * 只累计有界查询的结果，保留真实空值和高精度数值文本，超出上限时拒绝整次读取。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
final class TrinoQueryCollector {

	private final List<List<String>> rows = new ArrayList<>();

	private final int limit;

	private final int batchSize;

	private final Consumer<List<List<String>>> consumer;

	private int count;

	private final int maxCharacters;

	private long characters;

	private int width;

	TrinoQueryCollector(int limit, int batchSize, int maxCharacters, Consumer<List<List<String>>> consumer) {
		this.maxCharacters = maxCharacters;
		this.limit = limit;
		this.batchSize = batchSize;
		this.consumer = consumer;
	}

	/** 最后一行仅判断截断，禁止把超过预算的响应冒充完整输出。 */
	void append(JsonNode data) {
		if (!data.isArray())
			throw invalid();
		for (JsonNode row : data) {
			if (!row.isArray() || row.isEmpty() || row.size() > 512 || count > limit)
				throw invalid();
			if (width == 0)
				width = row.size();
			if (row.size() != width)
				throw invalid();
			if (++count > limit)
				continue;
			var cells = new ArrayList<String>(width);
			for (JsonNode cell : row) {
				String text = cell.isNull() ? null : cell.isString() ? cell.asString() : cell.toString();
				if (text != null && (characters += text.length()) > this.maxCharacters)
					throw invalid();
				cells.add(text);
			}
			rows.add(Collections.unmodifiableList(cells));
			if (consumer != null && rows.size() == batchSize)
				flush();
		}
	}

	private void flush() {
		if (Thread.currentThread().isInterrupted())
			throw new BusinessException(409, "QUERY_CANCELLED", "读取已取消");
		try {
			consumer.accept(List.copyOf(rows));
		}
		catch (BusinessException failure) {
			throw failure;
		}
		catch (RuntimeException failure) {
			// 中间批次仍在 Trino 轮询内，区分消费失败和来源连接失败，末批也采用相同语义。
			throw new BusinessException(500, "BATCH_DELIVERY_FAILED", "处理查询结果批次失败", failure);
		}
		rows.clear();
		characters = 0;
	}

	private BusinessException invalid() {
		return new BusinessException(413, "QUERY_RESULT_LIMIT", "查询结果超限或结构异常，请缩小读取范围");
	}

	int size() {
		return count;
	}

	/**
	 * @return 是否逐批交付给同步消费者
	 */
	boolean batched() {
		return this.consumer != null;
	}

	QueryResultDTO result() {
		if (consumer != null && !rows.isEmpty())
			flush();
		return new QueryResultDTO(List.copyOf(rows), count > limit);
	}

}
