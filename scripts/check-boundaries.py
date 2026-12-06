"""检查工程声明依赖及基础配置职责，不代替完整源码级 ArchUnit/import 门禁。"""
from pathlib import Path
import json
import re
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[1]
NS = {"m": "http://maven.apache.org/POM/4.0.0"}
parent = ET.parse(ROOT / "backend/pom.xml")
modules = [n.text for n in parent.findall("m:modules/m:module", NS)]
order = {name: i for i, name in enumerate(modules)}
assert len(modules) == 14, "后端模块数量与基线不符"
for name in modules:
    pom = ET.parse(ROOT / "backend" / name / "pom.xml")
    for dependency in pom.findall("m:dependencies/m:dependency", NS):
        group = dependency.findtext("m:groupId", namespaces=NS)
        artifact = dependency.findtext("m:artifactId", namespaces=NS)
        if name == "ont-core":
            raise AssertionError("core 必须只依赖 JDK")
        if group == "io.ontoaxis":
            assert artifact in order and order[artifact] < order[name], (name, artifact)
            if name == "ont-platform":
                assert artifact == "ont-core", "platform 不得依赖业务模块"

platforms = {"contract", "platform", "ui", "renderer"}
packages = list((ROOT / "frontend/packages").iterdir())
assert len(packages) == 15, "前端包数量与基线不符"
assert platforms.issubset({package.name for package in packages}), "前端基础包目录不完整"
for package in packages:
    data = json.loads((package / "package.json").read_text(encoding="utf-8"))
    assert data["private"] is True
    assert data["name"] == f"@ontoaxis/{package.name}", f"包名与目录不一致: {package}"
    for section in ("dependencies", "devDependencies", "peerDependencies"):
        for dependency in data.get(section, {}):
            if dependency.startswith("@ontoaxis/"):
                assert dependency.removeprefix("@ontoaxis/") in platforms, (package.name, dependency)
print("PASS: 14 个后端模块依赖方向、纯 Java core/platform 边界及 15 个前端包声明边界")

# 手写生产类型按职责分离配置装配与业务；本检查不代替完整 Java AST/ArchUnit。
for source in (ROOT / "backend").glob("*/src/main/java/**/*.java"):
    text = source.read_text(encoding="utf-8")
    if re.search(r"(?m)^@(?:org\.springframework\.context\.annotation\.)?Configuration(?:\(|\s|$)", text):
        package = re.search(r"(?m)^package\s+([\w.]+);", text)
        assert package and "config" in package.group(1).split("."), (
            f"生产配置类应位于所属模块 config 包或其子包: {source}"
        )
    if re.search(r"(?m)^@(?:org\.springframework\.web\.bind\.annotation\.RestController|org\.springframework\.stereotype\.Controller|RestController|Controller)(?:\(|\s|$)", text):
        package = re.search(r"(?m)^package\s+([\w.]+);", text)
        assert package and "controller" in package.group(1).split("."), (
            f"生产控制器应位于所属模块 controller 包或其子包: {source}"
        )
    if re.search(r"(?m)^@(Service|Repository|RestController|Controller)(?:\(|\s|$)", text):
        assert not re.search(
            r"(?m)^\s*@(EnableConfigurationProperties|ConfigurationPropertiesScan|Import|ComponentScan|Bean)(?:\(|\s|$)",
            text,
        ), f"业务类型不应承担配置注册或装配: {source}"
print("PASS: 生产业务类型未混入配置注册/扫描/Bean 装配注解")
print("PASS: 生产 @Configuration 类位于 config 包或其子包")
print("PASS: 生产 Controller 类位于 controller 包或其子包")

# 前后端产物独立：Maven 不得重新耦合前端构建或静态资源产物。
pom_text = (ROOT / "backend/pom.xml").read_text(encoding="utf-8")
workshop_text = (ROOT / "backend/ont-workshop/pom.xml").read_text(encoding="utf-8")
assert "build-web" not in pom_text and "skip.web.build" not in pom_text
assert "generated-resources" not in workshop_text and "skip.web.build" not in workshop_text
print("PASS: 后端构建未耦合前端打包或 Workshop 静态资源")

# 手写源码的类型引入版本不包含Maven快照构建标记，构建配置本身不受此规则影响。
for source in (ROOT / "backend").glob("*/src/**/*.java"):
    text = source.read_text(encoding="utf-8")
    assert not re.search(r"@since\s+[^\s*]*-SNAPSHOT", text), (
        f"Javadoc @since应只写具体版本号，不含-SNAPSHOT: {source}"
    )
print("PASS: 手写Java源码的@since不含-SNAPSHOT构建后缀")

# 业务功能不能绕开platform统一请求出口；此检查只覆盖显式调用/导入，不代替完整AST分析。
for package in (ROOT / "frontend/packages").iterdir():
    manifest = json.loads((package / "package.json").read_text(encoding="utf-8"))
    if package.name == "platform":
        continue
    assert "axios" not in manifest.get("dependencies", {}), f"仅platform可以直接依赖Axios: {package}"
    for source in (package / "src").rglob("*"):
        if source.suffix not in {".ts", ".vue"}:
            continue
        text = source.read_text(encoding="utf-8")
        assert not re.search(r"from\s+['\"]axios(?:/[^'\"]*)?['\"]|import\(['\"]axios['\"]\)|\bfetch\s*\(", text), (
            f"业务功能必须通过platform请求封装: {source}"
        )
print("PASS: 业务包未直接依赖Axios或调用fetch")

# access的契约与实现分包；Controller/业务协作不能越过装配层依赖仓储实现。
access_sources = ROOT / "backend/ont-access/src/main/java/io/ontoaxis/access"
for source in access_sources.rglob("*.java"):
    text = source.read_text(encoding="utf-8")
    package = re.search(r"(?m)^package\s+([\w.]+);", text).group(1)
    if source.stem.startswith("Jooq"):
        assert package == "io.ontoaxis.access.repository.impl", f"Jooq实现须位于repository.impl: {source}"
    if source.stem.startswith("Default") and "implements " in text:
        assert package == "io.ontoaxis.access.service.impl", f"服务实现须位于service.impl: {source}"
    if ".config" not in package and ".repository.impl" not in package:
        assert not re.search(r"(?m)^import io\.ontoaxis\.access\.repository\.impl\.", text), (
            f"非装配层必须使用仓储契约: {source}"
        )
    if ".controller" in package:
        assert not re.search(r"(?m)^import io\.ontoaxis\.access\.service\.impl\.", text), (
            f"Controller必须使用服务契约: {source}"
        )
print("PASS: access仓储/服务实现位于impl，Controller及业务层依赖契约")

# 最终SecurityFilterChain Bean由app装配，基础模块只提供通用安全设施。
for module in (ROOT / "backend").iterdir():
    if not module.is_dir() or module.name == "app":
        continue
    for source in (module / "src/main/java").rglob("*.java"):
        text = source.read_text(encoding="utf-8")
        assert not re.search(r"@Bean\s*(?:@[\w.]+(?:\([^)]*\))?\s*)*(?:(?:public|protected|private)\s+)?SecurityFilterChain\s+\w+\s*\(", text), (
            f"应用最终安全链须归app.config: {source}"
        )
        if module.name == "ont-platform":
            assert "io.ontoaxis.app." not in text, f"platform不能反向引用app: {source}"
            assert not re.search(r'"/api/(?:access|system)(?:/|\")', text), (
                f"platform不能定义业务资源路径策略: {source}"
            )
print("PASS: 最终安全链归app，platform无反向引用或业务路径策略")

# 功能门禁由方法拦截承担，业务服务不得重新引入主动调用；不替代完整代理测试。
for source in (ROOT / "backend").glob("*/src/main/java/**/service/**/*.java"):
    if source.stem == "DefaultAuthorizationService":
        continue
    text = source.read_text(encoding="utf-8")
    assert not re.search(r"\.requirePermission(?:ForWrite)?\s*\(", text), (
        f"功能权限应通过RequiresPermission拦截，不在业务服务主动调用: {source}"
    )
print("PASS: 业务服务未主动调用功能权限门禁")


# 管理表格统一由UI组件承载，业务只组合公开列与行操作。
for group in ("apps", "packages"):
    for source in (ROOT / "frontend" / group).glob("*/src/**/*.vue"):
        if source.is_relative_to(ROOT / "frontend/packages/ui"):
            continue
        text = source.read_text(encoding="utf-8")
        assert not re.search(r"<(?:el-table|ElTable)(?=[\s>])", text), (
            f"业务列表须复用@ontoaxis/ui的OntDataTable: {source}"
        )
print("PASS: 业务列表复用UI公共表格，未直接创建ElTable")
