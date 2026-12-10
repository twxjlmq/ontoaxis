package io.ontoaxis.core.service;

import io.ontoaxis.core.entity.BaseEntity;
import io.ontoaxis.core.entity.CapableManageEntities;

/**
 * 基础服务类
 *
 * @author 乌草坡
 * @since 0.4.0
 */
public interface BaseService<T extends BaseEntity> extends CapableManageEntities<T> {

}
