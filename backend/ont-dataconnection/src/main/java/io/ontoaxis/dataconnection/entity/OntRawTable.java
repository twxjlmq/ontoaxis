package io.ontoaxis.dataconnection.entity;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;

import jakarta.persistence.Access;
import jakarta.persistence.AccessType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import io.ontoaxis.core.Auditable;
import io.ontoaxis.core.dto.RecordAuditDTO;
import io.ontoaxis.core.entity.AbstractRecordEntity;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.dataconnection.dto.RawTableDTO;
import io.ontoaxis.dataconnection.dto.SourceMetadataDTO;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * 数据源的逻辑表登记，按最近一次成功同步的顺序保留字段。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Entity
@Table(name = "ont_raw_table", comment = "原始表结构")
@Access(AccessType.FIELD)
public class OntRawTable extends AbstractRecordEntity implements Auditable {

	@Column(name = "source_id", length = 50, nullable = false)
	private String sourceId;

	@Column(name = "schema_name", length = 256, nullable = false)
	private String schemaName;

	@Column(name = "table_name", length = 256, nullable = false)
	private String tableName;

	@Column(name = "field_count", nullable = false)
	private int fieldCount;

	@JdbcTypeCode(SqlTypes.JSON)
	@Column(nullable = false)
	private List<SourceMetadataDTO> fields;

	@Column(nullable = false, length = 64)
	private String fingerprint;

	@Column(name = "synced_at", nullable = false)
	private Instant syncedAt;

	@Version
	private long version;

	protected OntRawTable() {
	}

	/** 表身份由数据源和完整路径确定，同步时保持不变。 */
	public OntRawTable(String sourceId, String schemaName, String tableName) {
		setId(UUID.randomUUID().toString());
		this.sourceId = sourceId;
		this.schemaName = schemaName;
		this.tableName = tableName;
	}

	/** 空结构可能是权限丢失，不能覆盖上次成功的字段。 */
	public void replace(List<SourceMetadataDTO> columns) {
		if (columns.isEmpty())
			throw new BusinessException(422, "EMPTY_TABLE_STRUCTURE", "没有可访问的字段，请检查源表及账号权限");
		this.fields = List.copyOf(columns);
		this.fieldCount = columns.size();
		this.fingerprint = fingerprint(this.fields);
		this.syncedAt = Instant.now();
	}

	/**
	 * 按源库顺序计算结构指纹。PostgreSQL JSONB 字符串不含 NUL，故可用零字节区分名称、类型和相邻字段。
	 * @param columns 已校验的有序字段
	 * @return SHA-256 小写十六进制摘要
	 */
	private static String fingerprint(List<SourceMetadataDTO> columns) {
		try {
			MessageDigest digest = MessageDigest.getInstance("SHA-256");
			for (SourceMetadataDTO column : columns) {
				digest.update(column.name().getBytes(StandardCharsets.UTF_8));
				digest.update((byte) 0);
				digest.update(column.type().getBytes(StandardCharsets.UTF_8));
				digest.update((byte) 0);
			}
			return HexFormat.of().formatHex(digest.digest());
		}
		catch (NoSuchAlgorithmException ex) {
			throw new IllegalStateException("运行环境缺少 SHA-256", ex);
		}
	}

	/**
	 * @return 本地保存的字段，禁止通过返回值修改登记
	 */
	public List<SourceMetadataDTO> columns() {
		return List.copyOf(this.fields);
	}

	/**
	 * @return 不含字段正文的列表摘要
	 */
	public RawTableDTO summary() {
		return new RawTableDTO(getId(), this.schemaName, this.tableName, this.fieldCount, this.syncedAt, this.version,
				this.fingerprint, RecordAuditDTO.from(this));
	}

}
