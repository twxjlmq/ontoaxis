"""检查声明依赖、源码分层和框架装配边界，不替代真实代理及数据库测试。"""
import json
import runpy
import re
import xml.etree.ElementTree as ET
from functools import cache
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
BACKEND = ROOT / "backend"
NS = {"m": "http://maven.apache.org/POM/4.0.0"}

if not __debug__:
    raise SystemExit("边界检查依赖断言，请关闭 Python 优化模式。")


@cache
def read_text(path):
    return path.read_text(encoding="utf-8")


def maven_modules(folder):
    """按聚合顺序读取一次 POM，嵌套模块保留实际源码根目录。"""
    pom = ET.parse(folder / "pom.xml")
    if pom.findtext("m:packaging", namespaces=NS) != "pom":
        yield folder, pom
    for node in pom.findall("m:modules/m:module", NS):
        yield from maven_modules(folder / node.text)


modules = dict(maven_modules(BACKEND))
order = {pom.findtext("m:artifactId", namespaces=NS): index for index, pom in enumerate(modules.values())}
assert len(order) == len(modules), "后端模块 artifactId 重复"
for path, pom in modules.items():
    name = pom.findtext("m:artifactId", namespaces=NS)
    for dependency in pom.findall("m:dependencies/m:dependency", NS):
        if dependency.findtext("m:groupId", namespaces=NS) != "io.ontoaxis":
            continue
        artifact = dependency.findtext("m:artifactId", namespaces=NS)
        assert artifact in order and order[artifact] < order[name], (name, artifact)
        assert name != "ont-core", "core不能反向依赖技术或业务模块"
        if name == "ont-llm":
            assert artifact in {"ont-core", "ont-web"}, (name, artifact)
        if name == "ont-mcp":
            assert artifact in {"ont-core", "ont-access"}, (name, artifact)
        if artifact == "ont-mcp":
            assert name in {"ont-aip", "ontoaxis-app"}, f"具体 MCP 工具归属 AIP，安全链由 app 装配: {name}"
        if name in {"ont-web", "ont-basic-service"}:
            assert artifact == "ont-core", (name, artifact)

# 统一收集手写源码，遗漏聚合声明的模块不能跳过检查。
production = {}
for src in sorted(BACKEND.rglob("src")):
    module = src.parent
    for source in src.rglob("*.java"):
        text = read_text(source)
        assert not re.search(r"@since\s+[^\s*]*-SNAPSHOT", text), f"@since 不应含 -SNAPSHOT: {source}"
        if not source.is_relative_to(src / "main/java"):
            continue
        assert module in modules, f"生产源码未归属已声明的 Maven 模块: {source}"
        production[source] = module
        if re.search(r"\bimplements\s+(?:io\.ontoaxis\.mcp\.)?McpToolProvider\b", text):
            assert module.name == "ont-aip", f"具体 MCP 工具提供者须放在 AIP: {source}"
        if module.name not in {"ont-llm", "app"}:
            assert "io.ontoaxis.llm.integration." not in text, f"请通过模型服务接口调用: {source}"
        if module.name in {"ont-core", "ont-basic-service"}:
            assert not re.search(r"(?m)^\s*import\s+(?:static\s+)?(?:io\.ontoaxis\.web|jakarta\.servlet|org\.springframework\.web)\.", text), (
                f"非Web层不得依赖HTTP设施: {source}"
            )
print("PASS: 手写Java源码的@since不含-SNAPSHOT构建后缀")

# 业务日志在进入 SLF4J 前过滤，避免通过其他日志入口或动态模板绕过。
safe_logger = BACKEND / "ont-core/src/main/java/io/ontoaxis/core/util/SafeLogger.java"
direct_logging = re.compile(
    r"\borg\.slf4j\.(?:Logger(?:Factory)?\b|[*])|org\.apache\.(?:logging\.log4j|commons\.logging)\."
    r"|\bjava\.util\.logging\.Logger\b|@(?:lombok\.extern\.\w+\.)?(?:Slf4j|Log4j2?|CommonsLog)\b"
    r"|\bSystem\.(?:out|err|getLogger)\b|\.printStackTrace\s*\("
)
for source in production:
    if source == safe_logger:
        continue
    text = read_text(source)
    assert not direct_logging.search(text), f"生产日志须通过 SafeLogger 过滤: {source}"
    for field in re.findall(r"\bSafeLogger\s+(\w+)\s*=", text):
        calls = rf'\b{field}\.(?:(?:trace|debug|info|warn|error)\s*\(|log\s*\([^,]+,)\s*'
        for call in re.finditer(calls, text):
            assert re.match(r'"(?:[^"\\]|\\.)*"(?:\s*\+\s*"(?:[^"\\]|\\.)*")*\s*[,)]', text[call.end():]), (
                f"日志模板须为固定字符串，动态值通过命名占位符提交: {source}"
            )
print("PASS: 后端生产日志统一使用 SafeLogger 和固定模板")


shared_packages = {"contract", "web", "ui", "renderer"}
packages = {package: json.loads(read_text(package / "package.json"))
            for package in (ROOT / "frontend/packages").iterdir()}
assert len(packages) == 15, "前端包数量与基线不符"
assert shared_packages.issubset({package.name for package in packages}), "前端基础包目录不完整"
for package, data in packages.items():
    assert data["private"] is True
    assert data["name"] == f"@ontoaxis/{package.name}", f"包名与目录不一致: {package}"
    for section in ("dependencies", "devDependencies", "peerDependencies"):
        for dependency in data.get(section, {}):
            if dependency.startswith("@ontoaxis/"):
                assert dependency.removeprefix("@ontoaxis/") in shared_packages, (package.name, dependency)
print("PASS: 递归后端模块依赖方向、core/web 边界及 15 个前端包声明边界")

# 手写生产类型按职责分离配置装配与业务；本检查不代替完整 Java AST/ArchUnit。
for source in production:
    text = read_text(source)
    if re.search(r"(?m)^@(?:org\.springframework\.(?:context\.annotation|boot\.autoconfigure)\.)?(?:Auto)?Configuration(?:\(|\s|$)", text):
        package = re.search(r"(?m)^package\s+([\w.]+);", text)
        assert package and "config" in package.group(1).split("."), (
            f"生产配置类应位于所属模块 config 包或其子包: {source}"
        )
    if re.search(r"(?m)^@(?:org\.springframework\.web\.bind\.annotation\.RestController|org\.springframework\.stereotype\.Controller|RestController|Controller)(?:\(|\s|$)", text):
        package = re.search(r"(?m)^package\s+([\w.]+);", text)
        assert package and "controller" in package.group(1).split("."), (
            f"生产控制器应位于所属模块 controller 包或其子包: {source}"
        )
    if re.search(r"(?m)^@(?:[\w.]+\.)?(Service|Repository|RestController|Controller)(?:\(|\s|$)", text):
        assert not re.search(
            r"(?m)^\s*@(?:[\w.]+\.)?(EnableConfigurationProperties|ConfigurationPropertiesScan|Import|ComponentScan|Bean)(?:\(|\s|$)",
            text,
        ), f"业务类型不应承担配置注册或装配: {source}"
print("PASS: 生产业务类型未混入配置注册/扫描/Bean 装配注解")
print("PASS: 生产 @Configuration 类位于 config 包或其子包")
print("PASS: 生产 Controller 类位于 controller 包或其子包")

# 前后端产物独立：Maven 不得重新耦合前端构建或静态资源产物。
pom_text = read_text(ROOT / "backend/pom.xml")
workshop_text = read_text(ROOT / "backend/ont-workshop/pom.xml")
assert "build-web" not in pom_text and "skip.web.build" not in pom_text
assert "generated-resources" not in workshop_text and "skip.web.build" not in workshop_text
print("PASS: 后端构建未耦合前端打包或 Workshop 静态资源")

# 业务功能不能绕开 web 统一请求出口；此检查只覆盖显式调用/导入，不代替完整AST分析。
for package, manifest in packages.items():
    if package.name == "web":
        continue
    assert "axios" not in manifest.get("dependencies", {}), f"仅web可以直接依赖Axios: {package}"
    for source in (package / "src").rglob("*"):
        if source.suffix not in {".ts", ".vue"}:
            continue
        text = read_text(source)
        assert not re.search(r"from\s+['\"]axios(?:/[^'\"]*)?['\"]|import\(['\"]axios['\"]\)|\bfetch\s*\(", text), (
            f"业务功能必须通过web请求封装: {source}"
        )
print("PASS: 业务包未直接依赖Axios或调用fetch")

# Maven 坐标与 Java 包名不同，分别按真实名称检查。
for module, forbidden_artifact, forbidden_package in (
    ("ont-access", "ont-basic-service", "basic"),
    ("ont-basic/ont-basic-service", "ont-access", "access"),
):
    folder = BACKEND / module
    for dependency in modules[folder].findall("m:dependencies/m:dependency", NS):
        assert dependency.findtext("m:artifactId", namespaces=NS) != forbidden_artifact, (
            f"{module}不得直接依赖{forbidden_artifact}，应使用core中立契约"
        )
    for source, owner in production.items():
        if owner == folder:
            assert not re.search(rf"(?m)^\s*import\s+(?:static\s+)?io\.ontoaxis\.{forbidden_package}\.", read_text(source)), (
                f"授权数据与执行模块不得互相导入: {source}"
            )
access_root = BACKEND / "ont-access/src/main"
# ADR-0040：仅凭据属于 access，角色、权限和业务身份始终归 basic。
for migration in (access_root / "resources/db/migration").glob("*.sql"):
    assert migration.name.partition("__")[2] in {"create_ont_access_credential.sql", "add_machine_mcp_permissions.sql", "create_ont_mcp_call.sql"}, f"未批准的凭据迁移: {migration}"
    assert not re.search(r"\bsys_\w+", read_text(migration), re.I), f"access不得访问业务授权表: {migration}"
for source, module in production.items():
    if module.name != "ont-access":
        continue
    text = read_text(source)
    assert "io.ontoaxis.access.jooq" not in text, f"access不得保留业务表访问: {source}"
    if re.search(r"(?m)^package io\.ontoaxis\.access\.repository(?:\.|;)", text):
        assert (source.name == "AccessCredentialRepository.java" and "OntAccessCredential" in text) or (source.name == "McpCallRepository.java" and "OntMcpCall" in text), (
            f"仅凭据仓储可归access，角色授权仓储须归basic: {source}"
        )
    assert not re.search(r"\bsys_\w+", text, re.I), f"access不得访问业务授权表: {source}"
assert not (ROOT / "frontend/packages/access/src/role").exists(), "角色配置页面应归basic"
assert (ROOT / "frontend/packages/basic/src/role/index.vue").exists(), "basic须提供角色配置页面"
print("PASS: basic拥有授权数据，access执行访问控制，双方无直接依赖")

# 最终SecurityFilterChain Bean由app装配，基础模块只提供通用安全设施。
for source, module in production.items():
    if module.name == "app":
        continue
    text = read_text(source)
    assert not re.search(r"@Bean\s*(?:@[\w.]+(?:\([^)]*\))?\s*)*(?:(?:public|protected|private)\s+)?SecurityFilterChain\s+\w+\s*\(", text), (
        f"应用最终安全链须归app.config: {source}"
    )
    if module.name == "ont-web":
        assert "io.ontoaxis.app." not in text, f"web不能反向引用app: {source}"
        assert not re.search(r'"/api/(?:access|system)(?:/|\")', text), (
            f"web不能定义业务资源路径策略: {source}"
        )
print("PASS: 最终安全链归app，web无反向引用或业务路径策略")

# 管理表格统一由UI组件承载，业务只组合公开列与行操作。
for group in ("apps", "packages"):
    for source in (ROOT / "frontend" / group).glob("*/src/**/*.vue"):
        if source.is_relative_to(ROOT / "frontend/packages/ui"):
            continue
        text = read_text(source)
        assert not re.search(r"<(?:el-table|ElTable)(?=[\s>])", text), (
            f"业务列表须复用@ontoaxis/ui的OntDataTable: {source}"
        )
print("PASS: 业务列表复用UI公共表格，未直接创建ElTable")

# 权限判断不得承担事务/全局锁编排；具体业务用例拥有其并发控制。
authorization_sources = [
    ROOT / "backend/ont-access/src/main/java/io/ontoaxis/access/service/impl/DefaultAuthorizationService.java",
    ROOT / "backend/ont-core/src/main/java/io/ontoaxis/core/security/authorization/AuthorizationDataProvider.java",
]
authorization_sources += list((ROOT / "backend/ont-access/src/main/java/io/ontoaxis/access/security/permission").glob("*.java"))
for source in authorization_sources:
    content = read_text(source)
    assert not re.search(r"TransactionSynchronizationManager|TransactionTemplate|Propagation\.MANDATORY|@Transactional|ReentrantLock|Redisson|pg_advisory|acquire\w*Lock\s*\(|\bsynchronized\s*\(", content), (
        f"授权层仅做权限判定/提供数据，不得编排事务或全局锁: {source}"
    )
assert not (ROOT / "backend/ont-core/src/main/java/io/ontoaxis/core/persistence/jooq/AuthorizationTransactionSupport.java").exists(), (
    "不得恢复给全部权限写入套用的全局事务锁设施"
)
print("PASS: 授权数据/权限层无事务判断或全局锁编排")

# 公共jOOQ仓储基类按仓储职责命名，避免旧包及新旧兼容壳并存。
assert (ROOT / "backend/ont-core/src/main/java/io/ontoaxis/core/repository/jooq/AbstractJooqRepository.java").exists(), "公共jOOQ仓储基类应归core.repository.jooq"
assert not (ROOT / "backend/ont-core/src/main/java/io/ontoaxis/core/persistence/jooq/AbstractJooqRepository.java").exists(), "不得保留旧persistence.jooq仓储基类"
print("PASS: 公共jOOQ仓储基类统一归repository.jooq")

# 服务分包、功能权限和依赖方向共用同一轮检查。
basic_java = ROOT / "backend/ont-basic/ont-basic-service/src/main/java/io/ontoaxis/basic"
for source, module in production.items():
    parts = source.relative_to(module / "src/main/java").parts
    if "service" not in parts:
        continue
    content = read_text(source)
    subpackage = parts[parts.index("service") + 1:-1]
    assert subpackage in ((), ("impl",)), f"Service只保留service/service.impl两层: {source}"
    if not subpackage and source.name != "package-info.java":
        assert re.search(r"public\s+interface\s+", content), f"service根包只放接口: {source}"
    assert not re.search(r"\.(?:requirePermission(?:ForWrite)?|checkPermission)\s*\(", content), (
        f"功能权限应通过RequiresPermission拦截，不在业务服务主动调用: {source}"
    )
    if module.name == "ont-basic-service":
        assert not re.search(r"public\s+record\s+", content), f"服务包不得混放传输/模型record: {source}"
        assert not re.search(r"\b(?:jakarta\.persistence|org\.hibernate|org\.springframework\.data\.jpa)\.", content), (
            f"Service不能耦合JPA实体管理设施: {source}"
        )
        assert not re.search(r"ApplicationEventPublisher|publishEvent|notifyChange|AbstractChangeRepository", content), (
            f"业务Service不承担实体通知: {source}"
        )
        if "import io.ontoaxis.core.audit.ChangeAuditLogService;" in content:
            assert "@TransactionalEventListener" in content or "implements ChangeAuditLogService" in content, (
                f"普通业务服务不得直接调用辅助审计: {source}"
            )
    if module.name in {"ont-access", "ont-web", "ont-core", "app"}:
        continue
    assert not re.search(r"@(?:RequiresPermission|PermissionDependencies)\b|import .*\.(?:RequiresPermission|PermissionDependencies|AuthorizationService|PermissionEvaluator|CurrentIdentityProvider|AuthorizationMetadataContext|SecurityContextHolder|HttpSession);", content), (
        f"业务Service不得声明权限或读取调用者安全上下文: {source}"
    )
    assert not re.search(r"String\s+\w*PERMISSION\s*=", content), (
        f"权限编码应归模块capability元数据，不归业务Service接口: {source}"
    )
print("PASS: 服务分包、业务授权入口及安全上下文依赖")

for folder, suffix in (("dto", "DTO"), ("vo", "VO"), ("model", "Model")):
    for source in (basic_java / folder).rglob("*.java"):
        if source.name == "package-info.java":
            continue
        assert source.stem.endswith(suffix), f"{folder}类型必须使用{suffix}后缀: {source}"
for folder in ("service", "repository", "integration"):
    for source in (basic_java / folder).rglob("*.java"):
        content = read_text(source)
        assert "import io.ontoaxis.basic.vo." not in content, f"内部业务层不能依赖HTTP VO: {source}"
for source in (ROOT / "backend/ont-basic/ont-basic-web/src/main/java/io/ontoaxis/basic/controller").glob("*.java"):
    content = read_text(source)
    assert not re.search(r"public\s+record\s+", content), f"请求对象应独立归属vo包: {source}"
    assert not re.search(r"@RequestBody\s+\w+(?:DTO|Model)\b", content), f"HTTP请求须使用VO: {source}"
    assert not re.search(r"ResponseEntity<[^\n{;]*\b\w+Model\b", content), f"Controller不可直接返回Model: {source}"
assert not list((basic_java / "repository").glob("Jooq*.java")), "jOOQ实现统一归repository.impl"
print("PASS: basic服务职责分包，DTO/VO/Model命名及依赖方向符合约束")

# 基础数据使用JPA实体与DTO，不重复维护Model映射。
assert not (basic_java / "model").exists(), "basic不保留model包"
for source in (basic_java / "entity").glob("*.java"):
    content=read_text(source)
    assert source.stem.startswith("Sys"), f"基础实体使用Sys前缀: {source}"
    assert re.search(r'@Table\(name = "sys_[^"]+", comment = "[^"]+"\)',content), f"基础表须sys_前缀和描述: {source}"
    assert "schema =" not in content, f"基础实体使用默认schema: {source}"
    for column in re.findall(r"@Column\([^\n]*\)",content):
        assert "comment =" in column, f"实体字段缺少描述: {source} / {column}"

    assert re.search(r"@Entity(?:\s|\()",content), f"基础实体必须声明@Entity: {source}"
    assert not re.search(r"@Entity\s*\(",content) or "实体名称例外：" in content, f"基础实体默认使用类名，无特殊需要不指定name: {source}"
for source in (basic_java / "dto").glob("*.java"):
    assert "jakarta.persistence.Entity" not in read_text(source), f"DTO不是数据库实体: {source}"
print("PASS: 基础数据归entity/DTO，实体默认名称与类名一致")

# 所有后端模块的数据对象包统一扁平化，避免业务分类产生多余层级。
flat_data_count = 0
for source in production:
    content = read_text(source)
    match = re.search(r"^package (io\.ontoaxis\.\w+)\.(entity|model|dto|vo)([^;]*);", content, re.MULTILINE)
    if not match:
        continue
    assert not match.group(3), f"数据对象包不得再按业务细分子包: {source}"
    if source.name != "package-info.java":
        suffix = {"entity": "", "model": "Model", "dto": "DTO", "vo": "VO"}[match.group(2)]
        is_model_marker = match.group(2) == "model" and bool(re.search(r"public\s+interface\s+\w+\s*\{\s*\}", content))
        assert source.stem.endswith(suffix) or is_model_marker, f"数据对象须采用{suffix}后缀（无方法标识接口除外）: {source}"
    flat_data_count += 1
print(f"PASS: 全部后端模块的数据对象统一扁平包结构，已检查{flat_data_count}个类型")


# 统一注解、可信资源事实与角色范围，不恢复逐业务操作枚举/注册策略。
core_java = ROOT / "backend/ont-core/src/main/java/io/ontoaxis/core"
for source in (core_java / "security/authorization").glob("*.java"):
    content = read_text(source)
    assert re.search(r"public\s+interface\s+\w+(?:Service|Provider)\b", content), f"平台authorization只放服务或只读提供契约: {source}"
assert not (core_java / "security/policy/EntryPolicy.java").exists(), "不能恢复全局业务操作枚举"
assert not (core_java / "security/policy/EntryPolicyFactsResolver.java").exists(), "不能恢复逐操作事实解析SPI"
for source in production:
    content = read_text(source)
    assert not re.search(r"\bEntryPolicy(?:Dispatcher|Evaluator|FactsResolver)?\b|policy\s*=\s*EntryPolicy", content), f"不能恢复操作策略注册体系: {source}"
assert (core_java / "dto/PermissionResourceDTO.java").exists(), "共享资源事实应为扁平DTO"
assert (core_java / "security/authorization/PermissionResourceDataProvider.java").exists(), "资源拥有模块通过只读契约提供数据"
annotation = read_text(core_java / "security/permission/RequiresPermission.java")
assert set(re.findall(r"^\s*[\w.]+(?:\[\])?\s+(\w+)\(\)", annotation, re.M)) == {"value", "label", "resourceId", "dataProvider"}, "权限注解仅保留四个必要参数"
assert "resourceTypes()" in read_text(core_java / "security/authorization/PermissionResourceDataProvider.java"), "提供者声明自动匹配资源范围"
access_permission = ROOT / "backend/ont-access/src/main/java/io/ontoaxis/access/security/permission"
checker = read_text(access_permission / "ResourcePermissionChecker.java")
assert "getCurrentUserDataScope(permission.value())" in checker and "scope.hasDataPermission(" in checker, "统一入口须接入真实角色数据范围"
assert "io.ontoaxis.basic." not in checker and "org.jooq" not in checker, "access不能直接查询业务表"
for source in (basic_java / "integration/authorization").glob("*PermissionDataProvider.java"):
    content = read_text(source)
    assert not re.search(r"AuthorizationService|CurrentIdentityProvider|SecurityContextHolder|@RequiresPermission", content), f"资源来源只返回事实、不自行鉴权: {source}"
assert not (basic_java / "config/SystemEntryFactsConfiguration.java").exists(), "不能恢复全量策略装配要求"
assert (core_java / "util/InternalRoutePathUtils.java").exists(), "路径工具保持归core.util"
print("PASS: 统一注解绑定只读资源事实及数据范围，无操作枚举或注册策略")

# CRUD 通知与辅助审计分离：业务写用例不直接依赖审计持久化。
crud_base = read_text(core_java / "repository/jpa/DefaultJpaRepository.java")
assert "Auditable" not in crud_base and "ChangeAuditLogService" not in crud_base, "CRUD 父类不负责审计选择或持久化"
assert "TransactionSynchronizationManager" not in crud_base, "业务模板不检查事务存在性"
audit = read_text(basic_java / "event/SystemAuditEvents.java")
assert "Auditable.class.isAssignableFrom(entityType)" in audit, "审计数据由业务模块检查实体标识"
assert not (basic_java / "event/SystemChangeAuditEvent.java").exists(), "基础模块复用现有审计DTO"
print("PASS: 实体变更和业务审计分离")

# 变更投递复用 Spring，不自建分发器或事务同步。
assert not (core_java / "repository/jpa/JpaOperations.java").exists(), "通用仓储直接委托原生JPA，不继承额外操作层"
assert "ApplicationEventPublisher" in crud_base and ".publishEvent(" in crud_base, "仓储使用Spring原生事件发布"
for event_type in ("SaveEntityEvent", "UpdateEntityEvent", "DeleteEntityEvent"):
    assert f"new {event_type}(" in crud_base, "JPA仓储发布独立实体事件类型"
assert "DataChangeMetadataDTO" not in crud_base, "通用仓储不依赖模块审计元数据"
assert not re.search(r"\b(BATCH_LIMIT|READ_LIMIT|unavailable)\b", crud_base), "通用仓储不定义固定限额或业务数据库缺失策略"
for source in (core_java / "event").glob("*.java"):
    content = read_text(source)
    assert "TransactionSynchronizationManager" not in content and "registerSynchronization" not in content, f"事件时机交给 Spring: {source}"
for name in ("DefaultDataChangePublisher", "DataChangePublisher", "DataChangeConsumer"):
    assert not (core_java / "event" / (name + ".java")).exists(), "不恢复自定义事件发布分发体系"
for name in ("AbstractDataChangeListener", "LoggingDataChangeListener"):
    assert not (core_java / "event" / (name + ".java")).exists(), "监听器直接使用 Spring 注解，由具体模块按需注册"
print("PASS: 变更通知使用 Spring 原生事件，无手工事务同步或消费者分发")

# 授权由 Spring 原生方法安全执行；上下文适配不混入权限判断。
assert not (access_permission / "PermissionAdvisor.java").exists(), "不保留自定义权限执行Advisor"
manager = read_text(access_permission / "RequiresPermissionAuthorizationManager.java")
assert "implements AuthorizationManager<MethodInvocation>" in manager, "使用原生方法授权接口"
assert "invocation.proceed(" not in manager and "return null" not in manager, "Manager只作明确决策，不执行方法或弃权"
scope = read_text(access_permission / "AuthorizationMetadataContextInterceptor.java")
assert not re.search(r"PermissionEvaluator|AuthorizationService|ResourcePermissionChecker|SecurityContextHolder|checkPermission|getCurrentUserDataScope", scope), "入口作用域不重复鉴权"
configuration = read_text(ROOT / "backend/ont-access/src/main/java/io/ontoaxis/access/config/PermissionInterceptionConfiguration.java")
assert "EnableTransactionManagement" not in configuration, "权限配置不强制启用事务代理，交由 Spring Boot 按条件装配"
assert "AuthorizationManagerBeforeMethodInterceptor" in configuration and "AnnotationMatchingPointcut" in configuration, "原生拦截器匹配RequiresPermission入口"
assert "ObjectProvider" not in checker and "ObjectProvider" not in manager, "固定授权依赖直接构造注入"
assert not (access_permission.parent / "AuthorizationContextFilter.java").exists(), "认证由Spring Security负责"
authorization = read_text(access_permission.parent.parent / "service/impl/DefaultAuthorizationService.java")
assert "RequestAttributes.SCOPE_REQUEST" in authorization and "ThreadLocal" not in authorization, "请求授权使用Spring MVC请求属性"
print("PASS: 原生AuthorizationManager执行授权，入口上下文单独管理且无权限逻辑")

# 固定系统数据使用JPA，SQL密集模块继续保留jOOQ设施。
assert (ROOT / "backend/ont-core/src/main/java/io/ontoaxis/core/repository/jpa/DefaultJpaRepository.java").exists(), "JPA技术共性应归core.repository.jpa"
for source in basic_java.rglob("*.java"):
    text = read_text(source)
    assert "org.jooq" not in text and "io.ontoaxis.basic.jooq" not in text, f"系统基础数据不再引用jOOQ表或DSL: {source}"
assert "jooq-codegen" not in read_text(ROOT / "backend/ont-basic/ont-basic-service/pom.xml"), "basic 不依赖生成表源码"
assert not list((basic_java / "repository/impl").glob("Jooq*.java")), "不能保留两套 basic 写入仓储"
print("PASS: JPA管理固定系统数据，jOOQ设施保留且写入职责不混用")

for source in (basic_java / "config").rglob("*.java"):
    assert not re.search(r"new\s+Jpa\w+Repository\(", read_text(source)), f"JPA仓储应由Spring统一注册注入以获得异常转换，不在服务装配中私建: {source}"
for source in (basic_java / "repository/impl").glob("*.java"):
    content = read_text(source)
    assert "SharedEntityManagerCreator" not in content, f"直接注入 Spring Data 的共享 EntityManager: {source}"
    assert not re.search(r"@Autowired\s+private\s+[^;(]+;", content), f"仓储使用构造器注入: {source}"
print("PASS: JPA仓储由Spring统一管理和注入")

# 通用CRUD真正由仓储执行，业务服务不保留通知职责。
assert not (core_java / "service/impl/AbstractCrudService.java").exists(), "不保留Service通知父类"
assert not (basic_java / "service/RoleChangeService.java").exists(), "不通过通知Service绕回业务层"
assert not (core_java / "repository/jpa/AbstractJpaCrudRepository.java").exists(), "不保留重复的JPA CRUD继承层"
assert "implements BaseRepository<T>" in crud_base, "通用实现必须接入BaseRepository"
base_contract = read_text(core_java / "repository/BaseRepository.java")
assert "extends JpaRepository<T, String>" in base_contract, "BaseRepository继承原生JPA契约"
assert "extends SimpleJpaRepository<T, String>" in crud_base, "写入扩展直接继承Spring Data JPA"
assert "super.save(entity)" in crud_base and "super.delete(entity)" in crud_base, "实际写入由JPA父类执行"
assert not re.search(r"\b(findAll|findAllById|count|existsById)\s*\(", crud_base), "原生查询直接继承，不重写"

service_base = read_text(core_java / "service/impl/AbstractService.java")
assert "implements BaseService<T>" in service_base, "基础Service实现统一业务接口"
assert not re.search(r"ApplicationEventPublisher|notifyChange|SecurityContextHolder", service_base), "基础Service不通知也不鉴权"
assert "SecurityContextHolder" not in crud_base and "TransactionSynchronizationManager" not in crud_base, "通用仓储不猜测身份或检查事务"
jpa_configuration = read_text(basic_java / "config/BasicJpaRepositoryConfiguration.java")
assert "repositoryBaseClass = DefaultJpaRepository.class" in jpa_configuration, "由Spring Data工厂应用统一仓储基类"
assert "enableDefaultTransactions = false" in jpa_configuration, "事务入口仍由业务Service声明"
for name in ("Role", "Menu", "OperationType"):
    repository = read_text(basic_java / f"repository/{name}Repository.java")
    assert f"extends BaseRepository<Sys{name}>" in repository, f"{name}使用Spring Data仓储代理"
    assert f"{name}RepositoryOperations" in repository, f"{name}专属操作作为仓储片段接入"
    assert not (basic_java / f"repository/impl/Jpa{name}Repository.java").exists(), f"{name}不维护整套CRUD实现"
for source in production:
    assert not re.search(r"\bnew\s+(?:[\w.]+\.)?(?:Simple|Default)JpaRepository\s*[<(]", read_text(source)), f"通用仓储由Spring Data工厂创建: {source}"
print("PASS: core通用实体与Repository由实际仓储接入，Service不再发布变更")

# 在代码上匹配，避免把 Javadoc 中的事务示例视为声明。
transaction = re.compile(r"@(?:org\.springframework\.transaction\.annotation\.)?Transactional\b")
public_method = re.compile(r"(?:\([^)]*\))?\s*(?:@[\w.]+(?:\([^)]*\))?\s*)*public\s+[^;{}()]+\(")
for source in production:
    code = re.sub(r"/\*.*?\*/|//[^\n]*", "", read_text(source), flags=re.S)
    for declaration in transaction.finditer(code):
        assert source.parent.parts[-2:] == ("service", "impl"), f"事务只允许声明在Service实现方法: {source}"
        assert public_method.match(code, declaration.end()), f"事务必须声明在公开方法上: {source}"
print("PASS: 生产事务声明仅归属公开Service实现方法")

# 从同一入口检查新表分类、Flyway 最终列以及持久化实体基类。
runpy.run_path(str(ROOT / "scripts/check-migrations.py"))
for service in BACKEND.glob("**/src/main/java/**/service/**/*.java"):
    assert "ResourceAuditService" not in read_text(service), f"业务服务不得绕过仓储发布审计事件: {service}"
print("PASS: 普通资源操作审计从持久化边界发布")
