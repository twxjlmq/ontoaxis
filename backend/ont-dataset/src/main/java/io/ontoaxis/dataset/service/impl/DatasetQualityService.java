package io.ontoaxis.dataset.service.impl;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.util.SafeLogger;
import io.ontoaxis.dataset.dto.DatasetQualityDTO;
import io.ontoaxis.dataset.dto.DatasetQualityReportDTO;
import io.ontoaxis.dataset.dto.DatasetQualityRuleDTO;
import io.ontoaxis.dataset.repository.DatasetRepository;
import io.ontoaxis.dataset.repository.impl.JooqDatasetQualityRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 按发布版本管理行数检查。读取开始前固定规则，外部读取结束后再锁清单计算基线并提交报告。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Service
public class DatasetQualityService {

	private static final SafeLogger LOG = SafeLogger.getLogger(DatasetQualityService.class);

	private final DatasetRepository datasetRepository;

	private final JooqDatasetQualityRepository jooqDatasetQualityRepository;

	public DatasetQualityService(DatasetRepository datasetRepository,
			JooqDatasetQualityRepository jooqDatasetQualityRepository) {
		this.datasetRepository = datasetRepository;
		this.jooqDatasetQualityRepository = jooqDatasetQualityRepository;
	}

	/** 读取固定版本的当前规则与最近报告。 */
	@Transactional(readOnly = true)
	public DatasetQualityDTO detail(AuthenticatedIdentity actor, String id, long revision) {
		var rule = this.jooqDatasetQualityRepository.rule(actor, id, revision);
		return new DatasetQualityDTO(rule, this.jooqDatasetQualityRepository.reports(id, revision));
	}

	/** 在清单锁内校验规则版本，避免首次配置相互覆盖。 */
	@Transactional
	public DatasetQualityDTO save(AuthenticatedIdentity actor, String id, DatasetQualityRuleDTO rule) {
		if (rule.revision() < 1 || rule.version() < 0 || rule.minimumRows() < 0
				|| (rule.maximumRows() != 0 && rule.maximumRows() < rule.minimumRows()) || rule.changePercent() < 0
				|| rule.changePercent() > 100)
			throw new BusinessException(422, "INVALID_QUALITY_RULE", "行数须为非负整数，上限为零或不低于下限，变动幅度须在 0 到 100 之间");
		this.datasetRepository.lockActive(actor, id);
		var current = this.jooqDatasetQualityRepository.rule(actor, id, rule.revision());
		if (rule.version() != current.version())
			throw new BusinessException(409, "STALE_QUALITY_RULE", "检查规则已变更，请刷新后重试");
		this.jooqDatasetQualityRepository.save(actor, id, rule);
		LOG.info("保存数据集质量规则 datasetId={} revision={} ruleVersion={}", id, rule.revision(), rule.version() + 1);
		return new DatasetQualityDTO(new DatasetQualityRuleDTO(rule.revision(), rule.version() + 1, rule.minimumRows(),
				rule.maximumRows(), rule.changePercent()),
				this.jooqDatasetQualityRepository.reports(id, rule.revision()));
	}

	/** 只保留检查所需的范围和规则，不记录筛选值。 */
	record Check(String id, String run, Instant started, boolean full, DatasetQualityRuleDTO rule) {
	}

	/** 读取开始后配置变化仅影响下一次运行。 */
	Check snapshot(AuthenticatedIdentity actor, String id, long revision, String run, Instant started, boolean full) {
		return new Check(id, run, started, full, this.jooqDatasetQualityRepository.rule(actor, id, revision));
	}

	/** 仅在实际批次终止时进入本地短事务；失败和截断不能替换上次成功基线。 */
	@Transactional
	public void complete(AuthenticatedIdentity actor, Check check, int count, boolean truncated, int issues,
			String errorCode) {
		this.datasetRepository.lockActive(actor, check.id());
		var rule = check.rule();
		Optional<Integer> baseline = check.full() && errorCode.isEmpty() && !truncated && rule.changePercent() > 0
				? this.jooqDatasetQualityRepository.baseline(check.id(), rule.revision()) : Optional.empty();
		var report = evaluate(check, count, truncated, issues, errorCode, baseline);
		this.jooqDatasetQualityRepository.complete(check.id(), report, check.full(), truncated, errorCode, issues);
		if ("PASSED".equals(report.status()))
			LOG.debug("数据集质量检查通过 datasetId={} runId={} count={}", check.id(), check.run(), count);
		else
			LOG.warn("数据集质量检查异常 datasetId={} runId={} ruleVersion={} status={} reason={}", check.id(), check.run(),
					rule.version(), report.status(), report.reason());
	}

	/** 保留原有读取阻断策略；额外的行数阈值只产生警告。 */
	static DatasetQualityReportDTO evaluate(Check check, int count, boolean truncated, int issues, String errorCode,
			Optional<Integer> baseline) {
		var rule = check.rule();
		String status;
		String reason;
		if (!errorCode.isEmpty()) {
			status = "FAILED";
			reason = switch (errorCode) {
				case "MISSING_VALUE" -> "必填字段缺失";
				case "DUPLICATE_VALUE" -> "唯一字段出现重复值";
				case "QUALITY_LIMIT" -> "超过唯一性校验容量";
				case "QUERY_TIMEOUT" -> "批量读取超时";
				case "OUTPUT_CHANGED" -> "输出结构已变更";
				default -> "批量读取失败，请查看读取记录";
			};
		}
		else if (truncated) {
			status = "FAILED";
			reason = "超过读取上限，结果已截断";
		}
		else {
			List<String> warnings = new ArrayList<>();
			if (issues > 0)
				warnings.add("存在 " + issues + " 项质量提示");
			if (check.full()) {
				if (count < rule.minimumRows())
					warnings.add("行数低于下限 " + rule.minimumRows());
				if (rule.maximumRows() > 0 && count > rule.maximumRows())
					warnings.add("行数高于上限 " + rule.maximumRows());
				if (rule.changePercent() > 0 && baseline.isPresent()) {
					long previous = baseline.get();
					if (Math.abs(count - previous) * 100 > previous * rule.changePercent())
						warnings.add("相较上次通过的 " + previous + " 行，变动超过 " + rule.changePercent() + "%");
				}
			}
			status = warnings.isEmpty() ? "PASSED" : "WARNING";
			reason = warnings.isEmpty() ? (check.full() ? "检查通过" : "部分读取通过，未检查全量行数") : String.join("；", warnings);
		}
		return new DatasetQualityReportDTO(check.run(), rule.revision(), rule.version(), count, status, reason,
				check.started());
	}

}
