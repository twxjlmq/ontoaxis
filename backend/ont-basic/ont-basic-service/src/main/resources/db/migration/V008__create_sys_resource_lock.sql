CREATE TABLE sys_resource_lock (
    lock_key varchar(128) PRIMARY KEY CHECK (length(trim(lock_key)) > 0),
    create_time timestamp NOT NULL DEFAULT localtimestamp
);
COMMENT ON TABLE sys_resource_lock IS '统一存放业务资源锁记录，按lock_key获取行锁，不是全系统共享一把锁';
COMMENT ON COLUMN sys_resource_lock.lock_key IS '资源锁键，如menu:tree；相同资源串行，不同资源互不阻塞';
COMMENT ON COLUMN sys_resource_lock.create_time IS '锁记录创建时间';
