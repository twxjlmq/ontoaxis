package io.ontoaxis.dataconnection.dto;

/**
 * 受控来源绑定和发起读取前的快照版本，首次同步时快照版本为 -1。
 *
 * @param source 来源绑定
 * @param revision 同步前快照版本，首次为 -1
 * @author 乌草坡
 * @since 0.1.0
 */
public record OnlineDocumentRequestDTO(ResourceBindingDTO source, long revision) {
}
