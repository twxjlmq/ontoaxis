"""核对初始建表脚本职责与模块汇总后的Flyway版本；不替代真实PG执行验证。"""
from pathlib import Path
import re

if not __debug__:
    raise SystemExit("迁移检查依赖断言，请关闭 Python 优化模式。")

ROOT = Path(__file__).resolve().parents[1]
versions = {}
files = sorted((ROOT / "backend").glob("**/src/main/resources/db/migration/*.sql"))
assert files, "未发现数据库迁移脚本"
for path in files:
    match = re.fullmatch(r"V(\d+(?:[._]\d+)*)__([a-z0-9_]+)\.sql", path.name)
    assert match, f"迁移文件命名无效: {path}"
    version = tuple(int(part) for part in re.split(r"[._]", match[1]))
    while len(version) > 1 and version[-1] == 0:
        version = version[:-1]
    assert version not in versions, f"全局Flyway版本重复: {path} / {versions.get(version)}"
    versions[version] = path
    sql = path.read_text(encoding="utf-8")
    tables = re.findall(r"CREATE\s+TABLE\s+(?:public\.)?((?:sys|ont)_[a-z0-9_]+)\s*\(", sql, re.I)
    if tables:
        assert len(tables) == 1, f"初始建表脚本必须一表一文件: {path}"
        assert match[2] == f"create_{tables[0]}", f"建表文件名应明确对应表: {path}"
        assert not re.search(r"\bINSERT\s+INTO\b", sql, re.I), f"初始化数据应独立: {path}"
        table = tables[0]
        assert re.search(rf"COMMENT\s+ON\s+TABLE\s+(?:public\.)?{table}\s+IS", sql, re.I), f"缺少表描述: {path}"
        body = re.search(rf"CREATE\s+TABLE\s+(?:public\.)?{table}\s*\((.*?)\)\s*;", sql, re.S | re.I)[1]
        for column in re.findall(r"^\s*([a-z_][a-z0-9_]*)\s+(?:varchar|text|smallint|bigint|integer|boolean|timestamp|timestamptz|uuid|jsonb|bytea)\b", body, re.M | re.I):
            assert re.search(rf"COMMENT\s+ON\s+COLUMN\s+(?:public\.)?{table}\.{column}\s+IS", sql, re.I), f"缺少字段描述: {path} / {column}"
    elif match[2].startswith("initialize_"):
        assert re.search(r"\bINSERT\s+INTO\b", sql, re.I), f"初始化脚本没有数据: {path}"
# 按所有模块汇总后的主版本检查，子版本不占用下一个主版本号。
for expected, actual in enumerate(sorted({version[0] for version in versions}), start=1):
    assert actual == expected, f"Flyway 版本不连续，V{actual:03d} 前缺少 V{expected:03d}"
print(f"PASS: {len(files)} 个迁移版本全局唯一且主版本连续，建表命名、注释和初始化数据检查通过")


# 从版本顺序重放结构声明，防止新业务表、后续重命名或删列绕过检查。
# 检查范围是本项目的显式 Flyway DDL。数据库元数据与真实写入另由 PostgreSQL 集成测试验证。
creation = {"creator_id", "creator", "create_time"}
mutation = creation | {"updater_id", "updater", "update_time"}
managed = {
    "ont_aip_mcp_confirmation",
    "ont_object_security", "ont_aip_execution_span", "ont_workshop_lineage_branch",
    "ont_aip_agent_eval", "ont_aip_logic_eval", "ont_aip_logic_run", "ont_aip_eval_suite",
    "sys_role", "sys_permission", "sys_identity", "sys_menu", "sys_operation_type", "sys_dictionary",
    "sys_parameter", "sys_role_data_scope", "sys_role_data_scope_target", "ont_access_credential",
    "ont_source_folder", "ont_source_file", "ont_data_source", "ont_api_endpoint", "ont_online_document",
    "ont_source_sync_plan", "ont_raw_table", "ont_pipeline_flow", "ont_dataset_manifest",
    "ont_dataset_mapping", "ont_dataset_quality_rule", "ont_object_type", "ont_llm_provider",
    "ont_object_sync_run", "ont_object_instance", "ont_object_schedule",
    "ont_link_type", "ont_link_instance", "ont_link_sync_run", "ont_graph_projection",
    "ont_action_type", "ont_action_run", "ont_action_review", "ont_logic_function",
    "ont_automation_rule", "ont_automation_run", "ont_automation_step", "ont_automation_approval", "ont_workshop_app", "ont_wiki_entry",
    "ont_automation_membership", "ont_aip_agent", "ont_aip_agent_run", "ont_aip_logic", "ont_aip_chat", "ont_aip_confirmation", "ont_object_set",
}
immutable = {
    "ont_mcp_call",
    "ont_workshop_lineage_view",
    "ont_wiki_chunk",
    "ont_aip_agent_eval_run", "ont_aip_logic_eval_run", "ont_aip_eval_suite_run",
    "sys_role_group", "ont_task", "ont_source_activity", "ont_source_version", "ont_online_document_record",
    "ont_raw_table_reference", "ont_pipeline_release", "ont_pipeline_run", "ont_dataset_definition",
    "ont_dataset_run", "ont_object_type_release", "ont_object_type_reference",
    "ont_object_event", "ont_object_sync_stage",
    "ont_link_type_release", "ont_link_sync_stage", "ont_graph_event", "ont_graph_view",
    "ont_action_type_release", "ont_logic_release", "ont_logic_run",
    "ont_automation_release", "ont_workshop_release", "ont_wiki_release", "ont_aip_agent_revision", "ont_aip_logic_revision", "ont_aip_message", "ont_wiki_source", "ont_object_set_version",
}
# 复合关联追随父资源，事件、系统设施按事实检查，不虚构独立操作人。
special = {
    "sys_menu_operation": {"menu_id"},
    "sys_menu_route": {"menu_id"},
    "sys_role_permission": {"role_id"},
    "sys_subject_role": {"creator_id", "creator", "granted_at"},
    "sys_change_audit_log": {"actor_issuer", "actor_subject", "occurred_at", "operation"},
    "sys_initialization_state": {"create_time", "completed_at"},
    "sys_resource_lock": {"create_time"},
    "sys_notification": {"create_time", "source_id", "sent_at", "read_at"},
    "ont_pipeline_issue": {"run_id"},
}
tables = {}
for version, path in sorted(versions.items()):
    sql = re.sub(r"--[^\n]*", "", path.read_text(encoding="utf-8")).lower()
    for statement in sql.split(";"):
        match = re.match(r"\s*(create|alter|drop)\s+table\s+(?:if (?:not )?exists\s+)?(?:public\.)?(\w+)\s*(.*)", statement, re.S)
        if not match:
            continue
        op, name, body = match.groups()
        if op == "create":
            tables[name] = set(re.findall(r"(?:^|,)\s*(\w+)\s+\w+", body.lstrip("(")))
        elif op == "drop":
            tables.pop(name, None)
        elif rename := re.match(r"rename\s+to\s+(\w+)", body):
            tables[rename[1]] = tables.pop(name)
        elif name in tables:
            fields = tables[name]
            for old, new in re.findall(r"rename\s+column\s+(\w+)\s+to\s+(\w+)", body):
                fields.discard(old)
                fields.add(new)
            fields.update(re.findall(r"add\s+column\s+(?:if not exists\s+)?(\w+)", body))
            fields.difference_update(re.findall(r"drop\s+column\s+(?:if exists\s+)?(\w+)", body))

known = managed | immutable | special.keys()
assert not (managed & immutable or (managed | immutable) & special.keys()), "同一张表不能重复声明审计分类"
assert not tables.keys() - known, f"新增表必须声明审计分类: {sorted(tables.keys() - known)}"
assert not known - tables.keys(), f"审计分类与实际表名不符: {sorted(known - tables.keys())}"
for name, fields in tables.items():
    expected = mutation if name in managed else creation if name in immutable else special[name]
    assert expected <= fields, f"{name} 缺少记录字段: {sorted(expected - fields)}"

for entity in (ROOT / "backend").glob("**/src/main/java/**/entity/*.java"):
    java = entity.read_text(encoding="utf-8")
    if table := re.search(r'@Table\(\s*name\s*=\s*"(\w+)"', java):
        name = table[1]
        if name in managed | immutable:
            parent = "AbstractRecordEntity" if name in managed else "AbstractRecordCreatorEntity"
            assert re.search(rf"\bextends\s+(?:[\w.]+\.)?{parent}\b", java), f"{entity} 应复用 {parent}"
print(f"PASS: {len(tables)} 张有效表的审计分类、字段和 JPA 记录基类")
