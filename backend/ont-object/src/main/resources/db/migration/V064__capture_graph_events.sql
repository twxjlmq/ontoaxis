CREATE FUNCTION ont_capture_object_events() RETURNS trigger LANGUAGE plpgsql AS $$
DECLARE
    owner_row record;
    scope_row ont_graph_projection%ROWTYPE;
    added bigint;
BEGIN
    -- 同次变更按固定顺序串行分配负责人范围内的序号，避免并发事务先分配序号、后提交造成漏读。
    FOR owner_row IN
        SELECT DISTINCT t.issuer,t.subject FROM new_rows n JOIN ont_object_type t ON t.id=n.type_id
        ORDER BY t.issuer,t.subject
    LOOP
        INSERT INTO ont_graph_projection(issuer,subject,creator_id,creator,updater_id,updater)
        VALUES(owner_row.issuer,owner_row.subject,owner_row.subject,'系统',owner_row.subject,'系统')
        ON CONFLICT (issuer,subject) DO NOTHING;
        SELECT * INTO STRICT scope_row FROM ont_graph_projection
        WHERE issuer=owner_row.issuer AND subject=owner_row.subject FOR UPDATE;
        INSERT INTO ont_graph_event(scope_id,position_no,entity_id,type_id,version,creator_id,creator)
        SELECT scope_row.id,scope_row.head + row_number() OVER(ORDER BY n.id),n.id,n.type_id,n.version,n.updater_id,n.updater
        FROM new_rows n JOIN ont_object_type t ON t.id=n.type_id
        WHERE t.issuer=owner_row.issuer AND t.subject=owner_row.subject
          AND NOT EXISTS (SELECT 1 FROM ont_graph_event e WHERE e.scope_id=scope_row.id
              AND e.type_id=n.type_id AND e.entity_id=n.id AND e.version=n.version);
        GET DIAGNOSTICS added=ROW_COUNT;
        UPDATE ont_graph_projection SET head=head+added,updater_id=owner_row.subject,updater='系统',update_time=now()
        WHERE id=scope_row.id AND added>0;
    END LOOP;
    RETURN NULL;
END;
$$;

CREATE TRIGGER ont_capture_object_events_insert AFTER INSERT ON ont_object_instance
    REFERENCING NEW TABLE AS new_rows FOR EACH STATEMENT EXECUTE FUNCTION ont_capture_object_events();
CREATE TRIGGER ont_capture_object_events_update AFTER UPDATE ON ont_object_instance
    REFERENCING NEW TABLE AS new_rows FOR EACH STATEMENT EXECUTE FUNCTION ont_capture_object_events();

CREATE FUNCTION ont_capture_link_events() RETURNS trigger LANGUAGE plpgsql AS $$
DECLARE
    owner_row record;
    scope_row ont_graph_projection%ROWTYPE;
    added bigint;
BEGIN
    -- 同次变更按固定顺序串行分配负责人范围内的序号，避免并发事务先分配序号、后提交造成漏读。
    FOR owner_row IN
        SELECT DISTINCT t.issuer,t.subject FROM new_rows n JOIN ont_link_type t ON t.id=n.type_id
        ORDER BY t.issuer,t.subject
    LOOP
        INSERT INTO ont_graph_projection(issuer,subject,creator_id,creator,updater_id,updater)
        VALUES(owner_row.issuer,owner_row.subject,owner_row.subject,'系统',owner_row.subject,'系统')
        ON CONFLICT (issuer,subject) DO NOTHING;
        SELECT * INTO STRICT scope_row FROM ont_graph_projection
        WHERE issuer=owner_row.issuer AND subject=owner_row.subject FOR UPDATE;
        INSERT INTO ont_graph_event(scope_id,position_no,entity_id,type_id,version,source_id,target_id,valid_from,valid_to,creator_id,creator)
        SELECT scope_row.id,scope_row.head + row_number() OVER(ORDER BY n.id),n.id,n.type_id,n.version,n.source_id,n.target_id,n.valid_from,n.valid_to,n.updater_id,n.updater
        FROM new_rows n JOIN ont_link_type t ON t.id=n.type_id
        WHERE t.issuer=owner_row.issuer AND t.subject=owner_row.subject
          AND NOT EXISTS (SELECT 1 FROM ont_graph_event e WHERE e.scope_id=scope_row.id
              AND e.type_id=n.type_id AND e.entity_id=n.id AND e.version=n.version);
        GET DIAGNOSTICS added=ROW_COUNT;
        UPDATE ont_graph_projection SET head=head+added,updater_id=owner_row.subject,updater='系统',update_time=now()
        WHERE id=scope_row.id AND added>0;
    END LOOP;
    RETURN NULL;
END;
$$;

CREATE TRIGGER ont_capture_link_events_insert AFTER INSERT ON ont_link_instance
    REFERENCING NEW TABLE AS new_rows FOR EACH STATEMENT EXECUTE FUNCTION ont_capture_link_events();
CREATE TRIGGER ont_capture_link_events_update AFTER UPDATE ON ont_link_instance
    REFERENCING NEW TABLE AS new_rows FOR EACH STATEMENT EXECUTE FUNCTION ont_capture_link_events();

-- 旧库升级时从当前对象状态建立起始基线。此时关联表由同批迁移首次建立，尚无关联。
INSERT INTO ont_graph_projection(issuer,subject,head,creator_id,creator,updater_id,updater)
SELECT t.issuer,t.subject,count(*),t.subject,'系统',t.subject,'系统'
FROM ont_object_instance i JOIN ont_object_type t ON t.id=i.type_id GROUP BY t.issuer,t.subject;

INSERT INTO ont_graph_event(scope_id,position_no,entity_id,type_id,version,creator_id,creator)
SELECT p.id,row_number() OVER(PARTITION BY p.id ORDER BY i.id),i.id,i.type_id,i.version,i.updater_id,i.updater
FROM ont_object_instance i JOIN ont_object_type t ON t.id=i.type_id
JOIN ont_graph_projection p ON p.issuer=t.issuer AND p.subject=t.subject;
