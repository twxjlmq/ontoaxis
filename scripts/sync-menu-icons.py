"""从锁定的Lucide本地数据同步后端菜单图标白名单；--check只核对，不修改。"""
from pathlib import Path
import argparse
import json

ROOT = Path(__file__).resolve().parents[1]
parser = argparse.ArgumentParser(description=__doc__)
parser.add_argument("--check", action="store_true")
args = parser.parse_args()
source = ROOT / "frontend/packages/ui/node_modules/@iconify-json/lucide/icons.json"
data = json.loads(source.read_text(encoding="utf-8"))
names = sorted("lucide:" + name for name in data["icons"] if len("lucide:" + name) <= 40)
assert names and all(name.startswith("lucide:") for name in names)
content = "\n".join(names) + "\n"
target = ROOT / "backend/ont-basic/ont-basic-service/src/main/resources/icons/lucide-menu-icons.txt"
if args.check:
    assert target.read_text(encoding="utf-8") == content, "图标目录不同步，请执行python scripts/sync-menu-icons.py"
else:
    target.parent.mkdir(parents=True, exist_ok=True)
    target.write_text(content, encoding="utf-8", newline="\n")
print(f"PASS: {len(names)}个Lucide菜单图标与后端白名单一致")
