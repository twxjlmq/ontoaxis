package io.ontoaxis.dataconnection.entity;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 在线文档及 API 使用的授权方式。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(enumAsRef = true, description = "远程来源授权方式")
public enum RemoteAuthType {

	NONE, BASIC, BEARER, API_KEY, OAUTH2, CUSTOM, FEISHU

}
