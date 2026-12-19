package io.ontoaxis.logic.service.impl;

import java.util.Set;
import java.util.List;
import java.util.UUID;

import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.pagination.AccessPage;
import io.ontoaxis.core.pagination.PageRequest;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.util.SafeLogger;
import io.ontoaxis.logic.dto.LogicAssertionDTO;
import io.ontoaxis.logic.dto.LogicDefinitionDTO;
import io.ontoaxis.logic.dto.LogicDetailDTO;
import io.ontoaxis.logic.dto.LogicSummaryDTO;
import io.ontoaxis.logic.repository.impl.JooqLogicCatalogRepository;
import io.ontoaxis.logic.security.LogicExecutionAccess;
import io.ontoaxis.logic.service.LogicCatalogReader;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 管理函数工作定义和发布历史。草稿允许未完成的计算块，只有通过校验与全部测试的版本才能发布。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Service
public class LogicCatalogService implements LogicCatalogReader {

	private static final SafeLogger LOG = SafeLogger.getLogger(LogicCatalogService.class);

	private final JooqLogicCatalogRepository jooqLogicCatalogRepository;

	private final LogicEngine logicEngine;

	private final LogicExecutionAccess access;

	/**
	 * @param jooqLogicCatalogRepository 函数目录与版本仓储
	 * @param logicEngine 发布前的类型检查及测试引擎
	 * @param access 集合发布验证所需的读取权限
	 */
	public LogicCatalogService(JooqLogicCatalogRepository jooqLogicCatalogRepository, LogicEngine logicEngine,
			LogicExecutionAccess access) {
		this.access = access;
		this.jooqLogicCatalogRepository = jooqLogicCatalogRepository;
		this.logicEngine = logicEngine;
	}

	/**
	 * @param actor 当前负责人
	 * @param query 搜索关键字
	 * @param page 页码
	 * @param size 每页条数
	 * @return 函数摘要及总数
	 */
	@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
	public AccessPage<LogicSummaryDTO> list(AuthenticatedIdentity actor, String query, int page, int size) {
		PageRequest.validateSearch(query, page, size);
		if (query.indexOf(0) >= 0) {
			throw new BusinessException(400, "LOGIC_INVALID", "搜索关键字不能包含空字符");
		}
		return this.jooqLogicCatalogRepository.list(actor, query.strip(), page, size);
	}

	/**
	 * @param actor 当前负责人
	 * @param id 函数标识
	 * @return 当前可访问的函数摘要
	 */
	@Override
	public LogicSummaryDTO summary(AuthenticatedIdentity actor, String id) {
		return this.jooqLogicCatalogRepository.summary(actor, id);
	}

	/**
	 * @param actor 当前负责人
	 * @param id 函数标识
	 * @param release 指定的发布序号，零为当前工作定义
	 * @return 函数详情
	 */
	@Override
	public LogicDetailDTO detail(AuthenticatedIdentity actor, String id, long release) {
		if (release < 0) {
			throw new BusinessException(422, "LOGIC_VERSION", "发布序号不能为负数");
		}
		LogicDetailDTO result = this.jooqLogicCatalogRepository.detail(actor, id, release);
		LOG.trace("读取函数 functionId={} release={} version={}", result.summary().id(), release,
				result.summary().version());
		return result;
	}

	/**
	 * @param actor 当前负责人
	 * @param id 函数标识
	 * @param version 预期的工作定义版本
	 * @return 与预期版本一致的当前定义
	 */
	public LogicDetailDTO current(AuthenticatedIdentity actor, String id, long version) {
		LogicDetailDTO result = this.detail(actor, id, 0);
		this.checkVersion(result.summary(), version);
		return result;
	}

	/**
	 * @param actor 当前负责人
	 * @param id 现有函数标识，新建时为空
	 * @param version 预期版本，新建时为零
	 * @param definition 要保存的工作定义
	 * @return 保存后的详情
	 */
	@Transactional
	public LogicDetailDTO save(AuthenticatedIdentity actor, String id, long version, LogicDefinitionDTO definition) {
		if (id == null ? version != 0 : version <= 0) {
			throw new BusinessException(422, "LOGIC_VERSION", "新建时版本须为零，修改时须指定当前版本");
		}
		if (id != null) {
			LogicDetailDTO existing = this.current(actor, id, version);
			if (existing.summary().release() > 0 && !existing.summary().code().equals(definition.code())) {
				throw new BusinessException(409, "LOGIC_PUBLISHED", "发布后不能修改函数 API 名称");
			}
			if (existing.definition().equals(definition)) {
				LOG.debug("函数定义未变更 functionId={} version={}", id, version);
				return existing;
			}
		}
		String key = id == null ? UUID.randomUUID().toString() : id;
		this.jooqLogicCatalogRepository.write(actor, key, version, definition);
		LOG.info("保存函数 functionId={} version={} blocks={} tests={}", key, version + 1, definition.blocks().size(),
				definition.tests().size());
		return this.detail(actor, key, 0);
	}

	/**
	 * 校验期间不锁定函数，最后按预期版本原子发布。
	 * @param actor 当前负责人
	 * @param id 函数标识
	 * @param version 已保存的工作定义版本
	 * @return 发布后的最新工作定义
	 */
	@Transactional
	public LogicDetailDTO publish(AuthenticatedIdentity actor, String id, long version) {
		LogicDetailDTO draft = this.current(actor, id, version);
		if (!draft.summary().changed()) {
			throw new BusinessException(409, "LOGIC_UNCHANGED", "没有可发布的变更");
		}
		LogicDefinitionDTO definition = draft.definition();
		LOG.debug("校验函数发布条件 functionId={} version={} tests={}", id, version, definition.tests().size());
		if (definition.inputs().stream().anyMatch(input -> "OBJECT_SET".equals(input.type())))
			this.access.policy(this.access.grant(actor), definition);
		this.logicEngine.validate(actor, definition);
		if (!definition.tests().isEmpty()) {
			List<LogicAssertionDTO> results = this.logicEngine.test(actor, definition);
			if (results.size() != definition.tests().size() || !results.stream().allMatch(LogicAssertionDTO::passed)) {
				LOG.warn("函数测试未通过，取消发布 functionId={} version={}", id, version);
				throw new BusinessException(422, "LOGIC_TEST_FAILED", "函数测试未全部通过，请检查测试结果");
			}
		}
		this.jooqLogicCatalogRepository.publish(actor, id, version);
		LogicDetailDTO result = this.detail(actor, id, 0);
		LOG.info("发布函数 functionId={} version={} release={}", id, result.summary().version(),
				result.summary().release());
		return result;
	}

	/**
	 * 删除从未发布过的工作定义，保护已发布版本的调用方。
	 * @param actor 当前负责人
	 * @param id 函数标识
	 * @param version 预期版本
	 */
	@Transactional
	public void delete(AuthenticatedIdentity actor, String id, long version) {
		LogicSummaryDTO summary = this.summary(actor, id);
		this.checkVersion(summary, version);
		if (summary.release() != 0) {
			throw new BusinessException(409, "LOGIC_PUBLISHED", "已发布的函数不能删除");
		}
		this.jooqLogicCatalogRepository.delete(actor, id, version);
		LOG.info("删除未发布函数 functionId={} version={}", id, version);
	}

	/**
	 * @param summary 当前工作定义摘要
	 * @param version 调用方期望的草稿版本
	 */
	private void checkVersion(LogicSummaryDTO summary, long version) {
		if (summary.version() != version) {
			LOG.warn("函数版本冲突 functionId={} expected={} actual={}", summary.id(), version, summary.version());
			throw new BusinessException(409, "LOGIC_CONFLICT", "函数版本已变更，请刷新重试");
		}
	}

	@Override
	@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
	public AccessPage<LogicSummaryDTO> publishedScalars(AuthenticatedIdentity actor, String query, Set<String> versions,
			int page, int size) {
		PageRequest.validateSearch(query, page, size);
		return this.jooqLogicCatalogRepository.publishedScalars(actor, query.strip(), versions, page, size);
	}

}
