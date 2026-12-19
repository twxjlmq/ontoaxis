package io.ontoaxis.wiki.util;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

import io.ontoaxis.wiki.dto.WikiPassageDTO;

/**
 * 对已授权正文按页和段落切分。无模型的助手可按问题在本地选取片段。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public final class WikiPassages {

	private static final int SIZE = 1500;

	private static final int OVERLAP = 128;

	private static final Pattern ORIGINAL = Pattern.compile("【PDF 原件 [^\\r\\n】]++】\\h*+(?:\\R|$)?");

	private static final Pattern MARKER = Pattern
		.compile("(?m)" + ORIGINAL.pattern() + "|^【PDF 第 ([1-9]\\d{0,7}) 页】\\h*+(?:\\R|$)");

	private static final Pattern WORDS = Pattern.compile("[\\p{L}\\p{N}_]+");

	/**
	 * 仅移除文件引用标记。保留页码，避免先截断正文而把标识符的前半段外发。
	 * @param body 已复核授权的原始正文
	 * @return 可用于推理、摘录或外部客户端的正文
	 */
	public static String withoutOriginal(String body) {
		return ORIGINAL.matcher(body).replaceAll("");
	}

	private WikiPassages() {
	}

	/**
	 * 整篇正文按页独立切分，不将 PDF 文件标识符发给模型。
	 * @param body 已确认版本的正文
	 * @return 按文档顺序排列的非空片段
	 */
	public static List<WikiPassageDTO> split(String body) {
		var pages = MARKER.matcher(body);
		int start = 0;
		int page = 0;
		int offset = 0;
		List<WikiPassageDTO> passages = new ArrayList<>();
		while (pages.find()) {
			append(body.substring(start, pages.start()), offset, page, passages);
			offset += body.codePointCount(start, pages.end());
			page = pages.group(1) == null ? 0 : Integer.parseInt(pages.group(1));
			start = pages.end();
		}
		append(body.substring(start), offset, page, passages);
		return List.copyOf(passages);
	}

	/**
	 * @param content 当前页内容
	 * @param offset 当前页在原文中的起点
	 * @param page 页码
	 * @param passages 顺序收集的片段
	 */
	private static void append(String content, int offset, int page, List<WikiPassageDTO> passages) {
		int[] points = content.codePoints().toArray();
		for (int start = 0; start < points.length;) {
			int end = Math.min(start + SIZE, points.length);
			if (end < points.length) {
				for (int i = end; i > start + SIZE * 3 / 4; i--) {
					if ("。！？\n.!?".indexOf(points[i - 1]) >= 0) {
						end = i;
						break;
					}
				}
			}
			String text = new String(points, start, end - start);
			if (!text.isBlank())
				passages.add(new WikiPassageDTO(offset + start, offset + end, page, text));
			if (end == points.length)
				break;
			start = end - OVERLAP;
		}
	}

	/**
	 * 未建立分块索引的 PDF 按关键词取最相关页，保持与数据库相同的 Unicode 码点偏移。
	 * @param body 已复核的发布正文
	 * @param term 关键词
	 * @return 最长 180 字的页内命中摘录
	 */
	public static WikiPassageDTO excerpt(String body, String term) {
		var pieces = select(body, term, 1);
		if (pieces.isEmpty())
			return new WikiPassageDTO(0, 0, 0, "");
		var piece = pieces.getFirst();
		String text = piece.text();
		int length = text.codePointCount(0, text.length());
		var matcher = Pattern.compile(term, Pattern.LITERAL | Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE)
			.matcher(text);
		int hit = matcher.find() ? text.codePointCount(0, matcher.start()) : 0;
		int start = Math.max(0, Math.min(hit - 24, length - 180));
		int end = Math.min(start + 180, length);
		return new WikiPassageDTO(piece.start() + start, piece.start() + end, piece.page(),
				text.substring(text.offsetByCodePoints(0, start), text.offsetByCodePoints(0, end)));
	}

	/**
	 * 按整句、独立词和中文双字匹配率重排。分数相同保留原顺序，空问题直接取开头。
	 * @param body 已授权的正文
	 * @param question 当前问题，不会传给外部模型
	 * @param k 最多返回的片段数
	 * @return 相关片段及其在原文中的位置
	 */
	public static List<WikiPassageDTO> select(String body, String question, int k) {
		if (k <= 0)
			return List.of();
		var pieces = split(body);
		if (question == null || question.isBlank())
			return pieces.stream().limit(k).toList();
		var query = question.strip().toLowerCase(Locale.ROOT);
		var terms = WORDS.matcher(query).results().map(result -> result.group()).flatMap(token -> {
			if (token.codePointCount(0, token.length()) <= 2 || token.codePoints()
				.noneMatch(cp -> Character.UnicodeScript.of(cp) == Character.UnicodeScript.HAN))
				return java.util.stream.Stream.of(token);
			var chars = token.codePoints().toArray();
			return java.util.stream.IntStream.range(0, chars.length - 1).mapToObj(i -> new String(chars, i, 2));
		}).distinct().limit(128).toList();
		var scores = new java.util.HashMap<Integer, Long>();
		for (var piece : pieces) {
			var text = piece.text().toLowerCase(Locale.ROOT);
			scores.put(piece.start(),
					(text.contains(query) ? terms.size() + 1L : 0L) + terms.stream().filter(text::contains).count());
		}
		return pieces.stream()
			.sorted(Comparator.comparingLong((WikiPassageDTO part) -> scores.get(part.start())).reversed())
			.limit(k)
			.toList();
	}

}
