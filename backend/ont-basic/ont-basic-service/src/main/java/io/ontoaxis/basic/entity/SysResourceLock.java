package io.ontoaxis.basic.entity;

import io.ontoaxis.core.entity.AbstractCreateTime;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

/**
 * 映射按业务资源区分的锁记录；继承的id对应lock_key，事务与资源粒度由具体用例负责。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Entity
@Table(name = "sys_resource_lock", comment = "系统资源行锁记录表")
@jakarta.persistence.AttributeOverride(name = "id", column = @jakarta.persistence.Column(name = "lock_key",
		length = 128, nullable = false, comment = "资源锁键，如menu:tree；相同键串行，不同键独立"))
public class SysResourceLock extends AbstractCreateTime {

}
