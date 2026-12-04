CREATE TABLE public.system_menu (
 id varchar(36) PRIMARY KEY,
 parent_id varchar(36) REFERENCES public.system_menu(id),
 kind varchar(16) NOT NULL CHECK (kind IN ('DIRECTORY','ENTRY')),
 name varchar(80) NOT NULL,
 icon varchar(40) NOT NULL,
 sort_order integer NOT NULL,
 enabled boolean NOT NULL,
 entry_code varchar(120),
 version integer NOT NULL DEFAULT 0 CHECK (version >= 0),
 CONSTRAINT system_menu_kind_entry CHECK ((kind='DIRECTORY' AND entry_code IS NULL) OR (kind='ENTRY' AND entry_code IS NOT NULL)),
 CONSTRAINT system_menu_not_self CHECK (parent_id IS NULL OR parent_id <> id)
);
CREATE INDEX system_menu_parent_idx ON public.system_menu(parent_id);
CREATE TABLE public.system_menu_write_lock (id smallint PRIMARY KEY CHECK (id=1));
INSERT INTO public.system_menu_write_lock VALUES (1);
CREATE TABLE public.system_menu_audit_event (
 id varchar(36) PRIMARY KEY,
 menu_id varchar(36) NOT NULL,
 operation varchar(16) NOT NULL,
 actor varchar(1000) NOT NULL,
 previous_state text,
 resulting_state text,
 occurred_at timestamp with time zone NOT NULL DEFAULT CURRENT_TIMESTAMP
);
COMMENT ON TABLE public.system_menu IS '全局菜单展示配置，不代表功能授权';
COMMENT ON TABLE public.system_menu_write_lock IS '菜单写入串行化状态行，防止并发形成环或突破数量限制';
COMMENT ON COLUMN public.system_menu_write_lock.id IS '固定锁行标识，值恒为一';
COMMENT ON TABLE public.system_menu_audit_event IS '菜单配置成功变更审计，与菜单变更同事务提交';
INSERT INTO public.system_menu VALUES
 ('system',NULL,'DIRECTORY','系统管理','Setting',100,true,NULL,0),
 ('access-roles','system','ENTRY','角色授权','User',10,true,'access.roles',0),
 ('system-menus','system','ENTRY','菜单管理','Setting',20,true,'system.menus',0);
COMMENT ON COLUMN public.system_menu.id IS '菜单稳定标识';
COMMENT ON COLUMN public.system_menu.parent_id IS '父目录标识，根节点为空';
COMMENT ON COLUMN public.system_menu.kind IS '菜单类型稳定编码：DIRECTORY目录或ENTRY受控入口';
COMMENT ON COLUMN public.system_menu.name IS '菜单展示名称';
COMMENT ON COLUMN public.system_menu.icon IS '受支持的图标编码';
COMMENT ON COLUMN public.system_menu.sort_order IS '同级菜单排序，按标识稳定打破同序';
COMMENT ON COLUMN public.system_menu.enabled IS '是否启用导航展示，不影响功能权限';
COMMENT ON COLUMN public.system_menu.entry_code IS '受控入口编码，目录必须为空';
COMMENT ON COLUMN public.system_menu.version IS '乐观锁版本，每次编辑递增';
COMMENT ON COLUMN public.system_menu_audit_event.id IS '审计事件稳定标识';
COMMENT ON COLUMN public.system_menu_audit_event.menu_id IS '被变更菜单标识，删除后仍保留';
COMMENT ON COLUMN public.system_menu_audit_event.operation IS '操作稳定编码CREATE、UPDATE或DELETE';
COMMENT ON COLUMN public.system_menu_audit_event.actor IS '服务端认证主体名称';
COMMENT ON COLUMN public.system_menu_audit_event.previous_state IS '变更前菜单快照，新增时为空';
COMMENT ON COLUMN public.system_menu_audit_event.resulting_state IS '变更后菜单快照，删除时为空';
COMMENT ON COLUMN public.system_menu_audit_event.occurred_at IS '成功变更发生时间，采用带时区时间点';
