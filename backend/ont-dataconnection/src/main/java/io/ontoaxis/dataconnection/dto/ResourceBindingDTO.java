package io.ontoaxis.dataconnection.dto;

import io.ontoaxis.dataconnection.entity.RemoteAuthType;

/**
 * 内部文档或接口绑定，认证密文仅供重新试连使用。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public record ResourceBindingDTO(String id, String connector, String target, RemoteAuthType authType,
		String encryptedAuth, Long version) {
	@Override
	public String toString() {
		return "ResourceBindingDTO[" + id + "]";
	}
}
