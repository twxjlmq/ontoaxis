package io.ontoaxis.dataconnection.service.impl;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Optional;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.dataconnection.dto.ResourceBindingDTO;
import io.ontoaxis.dataconnection.repository.DataSourceRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 飞书单次刷新令牌的领取与交还。两次短事务之间完成网络请求，不占用数据库连接。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Service
public class FeishuRotationService {

	private final Optional<DataSourceRepository> dataSourceRepository;

	/**
	 * @param dataSourceRepository 来源存储，未配置数据库时为空
	 */
	public FeishuRotationService(Optional<DataSourceRepository> dataSourceRepository) {
		this.dataSourceRepository = dataSourceRepository;
	}

	/**
	 * @return 已装配的来源仓储
	 */
	private DataSourceRepository repository() {
		return dataSourceRepository.orElseThrow(() -> new BusinessException(503, "SOURCE_STORAGE", "来源存储未启用"));
	}

	/**
	 * @param source 读取前核对过的来源
	 * @return 供提交时校验的领取截止时间
	 */
	@Transactional
	public Instant claimRefresh(ResourceBindingDTO source) {
		var now = Instant.now().truncatedTo(ChronoUnit.MICROS);
		var until = now.plusSeconds(30);
		if (repository().claimRefresh(source.id(), source.version(), source.encryptedAuth(), now, until) != 1)
			throw new BusinessException(409, "FEISHU_BUSY", "授权正在刷新或已变更，请稍后重试");
		return until;
	}

	/**
	 * @param source 原来源
	 * @param until 领取时的截止时间
	 * @param cipher 更新后的密文
	 */
	@Transactional
	public void replaceCredential(ResourceBindingDTO source, Instant until, String cipher) {
		if (repository().finishRefresh(source.id(), source.encryptedAuth(), until, cipher) != 1)
			throw new BusinessException(409, "FEISHU_CHANGED", "飞书授权已变化，请刷新");
	}

}
