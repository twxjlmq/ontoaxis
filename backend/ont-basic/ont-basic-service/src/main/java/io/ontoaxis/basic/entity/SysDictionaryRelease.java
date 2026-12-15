package io.ontoaxis.basic.entity;

import jakarta.persistence.Access;
import jakarta.persistence.AccessType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

import io.ontoaxis.basic.dto.DictionaryDTO;
import io.ontoaxis.core.entity.AbstractRecordEntity;
import org.hibernate.annotations.Immutable;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * 不可变计算字典版本。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Entity
@Access(AccessType.FIELD)
@Immutable
@Table(name = "sys_dictionary_release", comment = "不可变计算字典版本")
public class SysDictionaryRelease extends AbstractRecordEntity {

	@Column(name = "dictionary_id", length = 50, nullable = false, comment = "来源字典标识")
	private String dictionaryId;

	@Column(name = "revision", nullable = false, comment = "发布时的字典版本")
	private Integer revision;

	@JdbcTypeCode(SqlTypes.JSON)
	@Column(name = "snapshot", nullable = false, comment = "发布时的类型和全部选项快照")
	private DictionaryDTO snapshot;

	/**
	 * @return 来源字典标识
	 */
	public String getDictionaryId() {
		return this.dictionaryId;
	}

	/**
	 * @param dictionaryId 来源字典标识
	 */
	public void setDictionaryId(String dictionaryId) {
		this.dictionaryId = dictionaryId;
	}

	/**
	 * @return 发布时的字典版本
	 */
	public Integer getRevision() {
		return this.revision;
	}

	/**
	 * @param revision 发布时的字典版本
	 */
	public void setRevision(Integer revision) {
		this.revision = revision;
	}

	/**
	 * @return 发布时的类型和全部选项快照
	 */
	public DictionaryDTO getSnapshot() {
		return this.snapshot;
	}

	/**
	 * @param snapshot 发布时的类型和全部选项快照
	 */
	public void setSnapshot(DictionaryDTO snapshot) {
		this.snapshot = snapshot;
	}

}
