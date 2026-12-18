package io.ontoaxis.dataconnection.dto;

import java.util.UUID;

/** 预留已提交的容量与存储键，仅供写入与失败补偿。 */
public record SourceFileReservationDTO(String id, UUID key, long version) {
}
