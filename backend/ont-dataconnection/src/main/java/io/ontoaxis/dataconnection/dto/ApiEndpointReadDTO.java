package io.ontoaxis.dataconnection.dto;

/**
 * 只读事务确认的接口及来源。
 *
 * @param source 当前来源
 * @param endpoint 已校验的接口
 * @param revision 读取时的乐观锁版本
 * @author 乌草坡
 * @since 0.1.0
 */
public record ApiEndpointReadDTO(ResourceBindingDTO source, ApiEndpointDTO endpoint, long revision) {

}
