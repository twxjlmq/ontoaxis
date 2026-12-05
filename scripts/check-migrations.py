"""核对初始建表脚本职责与模块汇总后的Flyway版本；不替代真实PG执行验证。"""
from pathlib import Path
import re

ROOT = Path(__file__).resolve().parents[1]
versions = {}
files = sorted((ROOT / "backend").glob("*/src/main/resources/db/migration/*.sql"))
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
    tables = re.findall(r"CREATE\s+TABLE\s+public\.(ont_[a-z0-9_]+)\s*\(", sql, re.I)
    if tables:
        assert len(tables) == 1, f"初始建表脚本必须一表一文件: {path}"
        table = tables[0]
        assert match[2] == f"create_{table}", f"建表文件名应明确对应表: {path}"
        assert not re.search(r"\bINSERT\s+INTO\b", sql, re.I), f"初始化数据应独立: {path}"
        assert re.search(rf"COMMENT\s+ON\s+TABLE\s+public\.{table}\s+IS", sql, re.I), f"缺少表描述: {path}"
    elif match[2].startswith("initialize_"):
        assert re.search(r"\bINSERT\s+INTO\b", sql, re.I), f"初始化脚本没有数据: {path}"
print(f"PASS: {len(files)}个脚本版本全局唯一，初始建表按表命名且初始化数据独立")
