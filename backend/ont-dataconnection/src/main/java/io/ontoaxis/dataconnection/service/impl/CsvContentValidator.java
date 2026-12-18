package io.ontoaxis.dataconnection.service.impl;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;
import io.ontoaxis.core.exception.BusinessException;

/** UTF-8、逗号分隔、双引号转义的 CSV 校验，不把整行或原件读入内存。 */
final class CsvContentValidator {

	private CsvContentValidator() {
	}

	/** 限制字段数和记录长度，支持引号内换行与 UTF-8 BOM。 */
	static void validate(InputStream content) throws IOException {
		try (var reader = new BufferedReader(new InputStreamReader(content, StandardCharsets.UTF_8.newDecoder()))) {
			int columns = 1, expected = 0, length = 0, record = 1;
			boolean quoted = false, closed = false, start = true, cr = false, nonblank = false;
			int c = reader.read();
			if (c == 0xfeff)
				c = reader.read();
			for (; c != -1; c = reader.read()) {
				if (cr && c == '\n') {
					cr = false;
					continue;
				}
				cr = false;
				if (++length > 1048576 || Character.isISOControl(c) && c != '\n' && c != '\r' && c != '\t')
					throw invalid(record);
				if (!Character.isWhitespace(c) && c != ',' && c != '"')
					nonblank = true;
				if (quoted) {
					if (c == '"') {
						quoted = false;
						closed = true;
					}
					continue;
				}
				if (c == '\n' || c == '\r') {
					if (length > 1) {
						if (expected != 0 && columns != expected)
							throw invalid(record);
						expected = columns;
						record++;
					}
					columns = 1;
					length = 0;
					start = true;
					closed = false;
					cr = c == '\r';
				}
				else if (c == ',') {
					if (++columns > 2048)
						throw invalid(record);
					start = true;
					closed = false;
				}
				else if (c == '"' && (start || closed)) {
					quoted = true;
					start = false;
					closed = false;
				}
				else {
					if (c == '"' || closed)
						throw invalid(record);
					start = false;
				}
			}
			if (!nonblank || quoted || length > 0 && expected != 0 && columns != expected)
				throw invalid(record);
		}
		catch (CharacterCodingException ex) {
			throw new BusinessException(422, "INVALID_ENCODING", "请选择 UTF-8 编码的 CSV 文件");
		}
	}

	private static BusinessException invalid(int record) {
		return new BusinessException(422, "INVALID_CSV", "CSV 记录格式不正确，记录号 " + record);
	}

}
