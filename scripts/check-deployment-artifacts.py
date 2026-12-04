"""验证独立发布产物，不检查第三方依赖 JAR 中的内置资源。"""
from io import BytesIO
from pathlib import Path
from zipfile import ZipFile
import re

ROOT = Path(__file__).resolve().parents[1]
DIST = ROOT / "frontend/apps/ontoaxis-web/dist"
APP = ROOT / "backend/app/target/ontoaxis-app.jar"
assert (DIST / "index.html").is_file(), "请先独立构建前端"
assert APP.is_file(), "请先独立构建后端"

assets = re.findall(r'(?:src|href)="(/assets/[^"?#]+)', (DIST / "index.html").read_text(encoding="utf-8"))
assert assets, "前端入口缺少构建资源引用"
for asset in assets:
    assert (DIST / asset.lstrip("/")).is_file(), f"前端资源缺失: {asset}"

with ZipFile(APP) as app:
    forbidden = ("BOOT-INF/classes/static/", "BOOT-INF/classes/public/", "BOOT-INF/classes/META-INF/resources/")
    assert not any(name.startswith(forbidden) for name in app.namelist()), "后端主模块仍包含浏览器静态资源"
    for name in app.namelist():
        if name.startswith("BOOT-INF/lib/ont-") and name.endswith(".jar"):
            with ZipFile(BytesIO(app.read(name))) as module:
                assert not any(item.startswith(("static/", "public/", "META-INF/resources/")) for item in module.namelist()), (
                    f"后端业务模块仍包含浏览器静态资源: {name}"
                )
print("PASS: 前端 dist 资源完整，后端及业务模块未内嵌浏览器静态资源")
