CREATE TABLE public.ont_menu_write_lock (id smallint PRIMARY KEY CHECK (id=1));

COMMENT ON TABLE public.ont_menu_write_lock IS '菜单写入串行化状态行，防止并发形成环或突破数量限制';

COMMENT ON COLUMN public.ont_menu_write_lock.id IS '固定锁行标识，值恒为一';
