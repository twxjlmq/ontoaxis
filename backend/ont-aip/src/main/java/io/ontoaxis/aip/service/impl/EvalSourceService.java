package io.ontoaxis.aip.service.impl;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Pattern;

import io.ontoaxis.aip.dto.EvalSourceDTO;
import io.ontoaxis.aip.dto.EvalSourceRowDTO;
import io.ontoaxis.aip.security.AgentAccess;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.repository.UuidIdentifier;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.util.SafeLogger;
import io.ontoaxis.object.dto.ObjectInstanceDTO;
import io.ontoaxis.object.dto.ObjectQueryDTO;
import io.ontoaxis.object.dto.SavedObjectSetDTO;
import io.ontoaxis.object.service.ObjectInstanceReader;
import io.ontoaxis.object.service.SavedObjectSetReader;
import tools.jackson.databind.SerializationFeature;
import tools.jackson.databind.json.JsonMapper;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 按集合原有筛选、静态成员限制和排序取样。预览不返回属性值，保存及每次执行前重新核验样本。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Service
public class EvalSourceService {

	private static final SafeLogger LOG = SafeLogger.getLogger(EvalSourceService.class);

	private static final Pattern INPUT = Pattern.compile("[A-Za-z_][A-Za-z0-9_]{0,63}");

	private static final Pattern PROPERTY = Pattern.compile("[A-Za-z][A-Za-z0-9_]{0,63}");

	private static final JsonMapper JSON = JsonMapper.builder()
		.enable(SerializationFeature.ORDER_MAP_ENTRIES_BY_KEYS)
		.build();

	private final AgentAccess access;

	private final SavedObjectSetReader sets;

	private final ObjectInstanceReader objects;

	/**
	 * @param access 当前主体权限
	 * @param sets 已保存集合的固定版本
	 * @param objects 仅返回可见属性的对象查询
	 */
	public EvalSourceService(AgentAccess access, SavedObjectSetReader sets,
			@org.springframework.beans.factory.annotation.Qualifier("objectExplorerService") ObjectInstanceReader objects) {
		this.access = access;
		this.sets = sets;
		this.objects = objects;
	}

	/**
	 * @param actor 当前主体
	 * @param setId 集合标识
	 * @param setVersion 固定版本
	 * @param bindings 输入到可见属性的映射
	 * @param expectedProperty 预期输出属性，留空保留手工期望
	 * @param limit 样本上限
	 * @return 仅包含固定映射和样本指纹的用例来源
	 */
	@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
	public List<EvalSourceDTO> preview(AuthenticatedIdentity actor, String setId, long setVersion,
			Map<String, String> bindings, String expectedProperty, int limit) {
		SavedObjectSetDTO set = checked(actor, setId, setVersion, bindings, expectedProperty, limit);
		List<ObjectInstanceDTO> items = samples(actor, set, limit);
		List<EvalSourceDTO> result = new ArrayList<>();
		for (int index = 0; index < items.size(); index++)
			result.add(mapEvaluationRow(actor, set, bindings, expectedProperty, index + 1, items.get(index)).source());
		LOG.debug("预览评估样本 setId={} version={} rows={}", set.summary().id(), setVersion, result.size());
		return List.copyOf(result);
	}

	/**
	 * @param actor 本次保存或执行的发起人
	 * @param source 预览或持久化的单个来源
	 * @return 当前样本与确认时一致的输入和预期值，仅供内存中执行
	 * @throws BusinessException 集合不可读、样本过期或映射无效
	 */
	@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
	public EvalSourceRowDTO resolve(AuthenticatedIdentity actor, EvalSourceDTO source) {
		SavedObjectSetDTO set = checked(actor, source.setId(), source.setVersion(), source.bindings(),
				source.expectedProperty(), source.row());
		List<ObjectInstanceDTO> rows = samples(actor, set, source.row());
		if (rows.size() < source.row())
			throw stale(source);
		EvalSourceRowDTO result = mapEvaluationRow(actor, set, source.bindings(), source.expectedProperty(),
				source.row(), rows.get(source.row() - 1));
		if (!result.source().fingerprint().equals(source.fingerprint()))
			throw stale(source);
		LOG.trace("复核评估样本 setId={} version={} row={}", source.setId(), source.setVersion(), source.row());
		return result;
	}

	/** 不接受最新版本别名或无限制查询，空输入的函数仍需映射预期输出。 */
	private SavedObjectSetDTO checked(AuthenticatedIdentity actor, String setId, long version,
			Map<String, String> bindings, String expected, int count) {
		this.access.require(actor, "object:set:read", "object:type:read", "object:instance:read");
		if (version < 1 || count < 1 || count > 8 || bindings == null || bindings.size() > 12 || expected == null
				|| bindings.isEmpty() && expected.isEmpty()
				|| !expected.isEmpty() && !PROPERTY.matcher(expected).matches()
				|| bindings.entrySet()
					.stream()
					.anyMatch(entry -> !INPUT.matcher(entry.getKey()).matches()
							|| !PROPERTY.matcher(entry.getValue()).matches()))
			throw new BusinessException(422, "EVAL_SOURCE_INVALID", "请选择固定集合版本并核对属性映射和样本数量");
		String id = UuidIdentifier.normalize(setId);
		SavedObjectSetDTO set = this.sets.detail(actor, id, version);
		if (!id.equals(set.summary().id()) || version != set.summary().version())
			throw new BusinessException(409, "EVAL_SOURCE_VERSION", "对象集合版本不可用，请重新选择");
		return set;
	}

	/** 仅限制分页，完整保留原集合表达式和排序。 */
	private List<ObjectInstanceDTO> samples(AuthenticatedIdentity actor, SavedObjectSetDTO set, int count) {
		ObjectQueryDTO query = set.query();
		ObjectQueryDTO limited = new ObjectQueryDTO(query.search(), query.filters(), query.sort(), query.descending(),
				1, count, query.expression(), query.keyword());
		return this.objects.query(actor, set.summary().typeId(), limited).items();
	}

	/** 指纹包含执行人、对象身份和版本、映射及实际取值。固定排序抵抗 JSON 对象键顺序变化。 */
	private EvalSourceRowDTO mapEvaluationRow(AuthenticatedIdentity actor, SavedObjectSetDTO set,
			Map<String, String> bindings, String expectedProperty, int row, ObjectInstanceDTO item) {
		Map<String, String> inputs = new TreeMap<>();
		bindings.forEach((key, property) -> inputs.put(key, readPropertyValue(item, property, row, 2000)));
		String expected = expectedProperty.isEmpty() ? "" : readPropertyValue(item, expectedProperty, row, 1000);
		List<Object> fingerprintInputs = List.of(actor.issuer(), actor.subject(), set.summary().id(),
				set.summary().version(), set.summary().typeId(), row, item.id(), item.version(), item.release(),
				bindings, inputs, expectedProperty, expected);
		byte[] data = JSON.writeValueAsBytes(fingerprintInputs);
		try {
			String fingerprint = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(data));
			EvalSourceDTO source = new EvalSourceDTO(set.summary().id(), set.summary().version(), bindings,
					expectedProperty, row, fingerprint);
			return new EvalSourceRowDTO(source, inputs, expected);
		}
		catch (NoSuchAlgorithmException failure) {
			throw new IllegalStateException("缺少 SHA-256 支持", failure);
		}
	}

	/** 隐藏属性和空值均不回退至对象标题、主键或其他属性。 */
	private static String readPropertyValue(ObjectInstanceDTO item, String property, int row, int max) {
		String text = item.properties().get(property);
		if (text == null || text.isBlank() || text.length() > max || text.indexOf(0) >= 0)
			throw new BusinessException(422, "EVAL_SOURCE_PROPERTY", "第 " + row + " 条样本缺少可读属性值或内容过长，请重新映射");
		return text;
	}

	private static BusinessException stale(EvalSourceDTO source) {
		LOG.warn("评估样本已变化 setId={} version={} row={}", source.setId(), source.setVersion(), source.row());
		return new BusinessException(409, "EVAL_SOURCE_CHANGED", "对象集合样本已变化，请重新生成用例并确认");
	}

}
