CREATE TABLE sys_menu (
    update_time timestamp,
    updater_id varchar(50),
    updater varchar(25),
    creator_id varchar(50),
    creator varchar(25),
    create_time timestamp NOT NULL DEFAULT localtimestamp,
 id varchar(50) PRIMARY KEY,
 parent_id varchar(50) REFERENCES sys_menu(id),
 menu_type varchar(16) NOT NULL CHECK (menu_type IN ('APPLICATION','DIRECTORY','PAGE')),
 name varchar(80) NOT NULL,
 icon varchar(40) NOT NULL,
 sort_order integer NOT NULL,
 enabled boolean NOT NULL,
 entry_code varchar(120),
 version integer NOT NULL DEFAULT 0 CHECK (version >= 0),
 CONSTRAINT sys_menu_type_entry CHECK ((menu_type IN ('APPLICATION','DIRECTORY') AND entry_code IS NULL) OR (menu_type='PAGE' AND entry_code IS NOT NULL)),
 CONSTRAINT sys_menu_not_self CHECK (parent_id IS NULL OR parent_id <> id)
);

CREATE INDEX sys_menu_parent_idx ON sys_menu(parent_id);

COMMENT ON TABLE sys_menu IS '全局菜单展示配置，不代表功能授权';

COMMENT ON COLUMN sys_menu.id IS '菜单稳定标识';

COMMENT ON COLUMN sys_menu.parent_id IS '父目录标识，根节点为空';

COMMENT ON COLUMN sys_menu.menu_type IS '菜单类型稳定编码：APPLICATION应用、DIRECTORY目录、PAGE页面；按钮独立配置';

COMMENT ON COLUMN sys_menu.name IS '菜单展示名称';

COMMENT ON COLUMN sys_menu.icon IS '受支持的图标编码';

COMMENT ON COLUMN sys_menu.sort_order IS '同级菜单排序，按标识稳定打破同序';

COMMENT ON COLUMN sys_menu.enabled IS '是否启用导航展示，不影响功能权限';

COMMENT ON COLUMN sys_menu.entry_code IS '受控入口编码，目录必须为空';

COMMENT ON COLUMN sys_menu.version IS '乐观锁版本，每次编辑递增';

COMMENT ON COLUMN sys_menu.create_time IS '创建时间';

COMMENT ON COLUMN sys_menu.creator IS '创建人';

COMMENT ON COLUMN sys_menu.creator_id IS '创建人ID';

COMMENT ON COLUMN sys_menu.updater IS '更新人';

COMMENT ON COLUMN sys_menu.updater_id IS '更新人ID';

COMMENT ON COLUMN sys_menu.update_time IS '更新时间';
