"""检查工程声明依赖及基础配置职责，不代替完整源码级 ArchUnit/import 门禁。"""
from pathlib import Path
import json
import re
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[1]
NS = {"m": "http://maven.apache.org/POM/4.0.0"}
parent = ET.parse(ROOT / "backend/pom.xml")
modules = []
def collect_modules(path):
    pom = ET.parse(path / "pom.xml")
    name = pom.findtext("m:artifactId", namespaces=NS)
    if pom.findtext("m:packaging", namespaces=NS) != "pom":
        modules.append(path)
    for node in pom.findall("m:modules/m:module", NS):
        collect_modules(path / node.text)
collect_modules(ROOT / "backend")
order = {ET.parse(path / "pom.xml").findtext("m:artifactId", namespaces=NS): i for i,path in enumerate(modules)}
for path in modules:
    pom=ET.parse(path / "pom.xml")
    name=pom.findtext("m:artifactId", namespaces=NS)
    for dependency in pom.findall("m:dependencies/m:dependency",NS):
        if dependency.findtext("m:groupId",namespaces=NS)=="io.ontoaxis":
            artifact=dependency.findtext("m:artifactId",namespaces=NS)
            assert artifact in order and order[artifact]<order[name], (name,artifact)
            if name=="ont-core": raise AssertionError("core不能反向依赖技术或业务模块")
            if name in {"ont-web","ont-basic-service"}: assert artifact=="ont-core",(name,artifact)
for folder in [ROOT/"backend/ont-core/src/main/java",ROOT/"backend/ont-basic/ont-basic-service/src/main/java"]:
    for source in folder.rglob("*.java"):
        text=source.read_text(encoding="utf-8")
        assert not re.search(r"^import (?:io\.ontoaxis\.web|jakarta\.servlet|org\.springframework\.web)\.",text,re.M),f"非Web层不得依赖HTTP设施: {source}"

platforms = {"contract", "web", "ui", "renderer"}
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
print("PASS: 递归后端模块依赖方向、core/web 边界及 15 个前端包声明边界")

# 手写生产类型按职责分离配置装配与业务；本检查不代替完整 Java AST/ArchUnit。
for source in (ROOT / "backend").glob("**/src/main/java/**/*.java"):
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
for source in (ROOT / "backend").glob("**/src/**/*.java"):
    text = source.read_text(encoding="utf-8")
    assert not re.search(r"@since\s+[^\s*]*-SNAPSHOT", text), (
        f"Javadoc @since应只写具体版本号，不含-SNAPSHOT: {source}"
    )
print("PASS: 手写Java源码的@since不含-SNAPSHOT构建后缀")

# 业务功能不能绕开platform统一请求出口；此检查只覆盖显式调用/导入，不代替完整AST分析。
for package in (ROOT / "frontend/packages").iterdir():
    manifest = json.loads((package / "package.json").read_text(encoding="utf-8"))
    if package.name == "web":
        continue
    assert "axios" not in manifest.get("dependencies", {}), f"仅web可以直接依赖Axios: {package}"
    for source in (package / "src").rglob("*"):
        if source.suffix not in {".ts", ".vue"}:
            continue
        text = source.read_text(encoding="utf-8")
        assert not re.search(r"from\s+['\"]axios(?:/[^'\"]*)?['\"]|import\(['\"]axios['\"]\)|\bfetch\s*\(", text), (
            f"业务功能必须通过web请求封装: {source}"
        )
print("PASS: 业务包未直接依赖Axios或调用fetch")

# 授权配置数据与访问执行严格分离；两模块只能经中立契约由app装配。
for module, forbidden in (("ont-access", "basic-service"), ("ont-basic/ont-basic-service", "access")):
    pom = ET.parse(ROOT / "backend" / module / "pom.xml")
    for dependency in pom.findall("m:dependencies/m:dependency", NS):
        assert dependency.findtext("m:artifactId", namespaces=NS) != "ont-" + forbidden, (
            f"{module}不得直接依赖ont-{forbidden}，应使用platform中立契约"
        )
    for source in (ROOT / "backend" / module / "src/main/java").rglob("*.java"):
        text = source.read_text(encoding="utf-8")
        assert not re.search(r"(?m)^import (?:static )?io\.ontoaxis\." + forbidden + r"\.", text), (
            f"授权数据与执行模块不得互相导入: {source}"
        )
access_root = ROOT / "backend/ont-access/src/main"
assert not list((access_root / "resources/db/migration").glob("*.sql")), "access不拥有业务授权表迁移"
for source in (access_root / "java").rglob("*.java"):
    text = source.read_text(encoding="utf-8")
    assert "io.ontoaxis.access.jooq" not in text, f"access不得保留业务表访问: {source}"
    assert not re.search(r"(?m)^package io\.ontoaxis\.access\.repository(?:\.|;)", text), (
        f"角色授权仓储须归system，不能归access: {source}"
    )
assert not (ROOT / "frontend/packages/access/src/role").exists(), "角色配置页面应归basic"
assert (ROOT / "frontend/packages/basic/src/role/index.vue").exists(), "basic须提供角色配置页面"
print("PASS: basic拥有授权数据，access执行访问控制，双方无直接依赖")

# 最终SecurityFilterChain Bean由app装配，基础模块只提供通用安全设施。
for module in (path for path in (ROOT / "backend").rglob("*") if (path / "pom.xml").is_file()):
    if not module.is_dir() or module.name == "app":
        continue
    for source in (module / "src/main/java").rglob("*.java"):
        text = source.read_text(encoding="utf-8")
        assert not re.search(r"@Bean\s*(?:@[\w.]+(?:\([^)]*\))?\s*)*(?:(?:public|protected|private)\s+)?SecurityFilterChain\s+\w+\s*\(", text), (
            f"应用最终安全链须归app.config: {source}"
        )
        if module.name == "ont-web":
            assert "io.ontoaxis.app." not in text, f"platform不能反向引用app: {source}"
            assert not re.search(r'"/api/(?:access|system)(?:/|\")', text), (
                f"platform不能定义业务资源路径策略: {source}"
            )
print("PASS: 最终安全链归app，platform无反向引用或业务路径策略")

# 功能门禁由方法拦截承担，业务服务不得重新引入主动调用；不替代完整代理测试。
for source in (ROOT / "backend").glob("**/src/main/java/**/service/**/*.java"):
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

# 权限判断不得承担事务/全局锁编排；具体业务用例拥有其并发控制。
authorization_sources = [
    ROOT / "backend/ont-access/src/main/java/io/ontoaxis/access/service/impl/DefaultAuthorizationService.java",
    ROOT / "backend/ont-core/src/main/java/io/ontoaxis/core/security/authorization/AuthorizationDataProvider.java",
]
authorization_sources += list((ROOT / "backend/ont-access/src/main/java/io/ontoaxis/access/security/permission").glob("*.java"))
for source in authorization_sources:
    content = source.read_text(encoding="utf-8")
    assert not re.search(r"TransactionSynchronizationManager|TransactionTemplate|Propagation\.MANDATORY|@Transactional|ReentrantLock|Redisson|pg_advisory|acquire\w*Lock\s*\(|\bsynchronized\s*\(", content), (
        f"授权层仅做权限判定/提供数据，不得编排事务或全局锁: {source}"
    )
assert not (ROOT / "backend/ont-core/src/main/java/io/ontoaxis/core/persistence/jooq/AuthorizationTransactionSupport.java").exists(), (
    "不得恢复给全部权限写入套用的全局事务锁设施"
)
print("PASS: 授权数据/权限层无事务判断或全局锁编排")

# 公共jOOQ仓储基类按仓储职责命名，避免旧包及新旧兼容壳并存。
assert (ROOT / "backend/ont-core/src/main/java/io/ontoaxis/core/repository/jooq/AbstractJooqRepository.java").exists(), "公共jOOQ仓储基类应归platform.repository.jooq"
assert not (ROOT / "backend/ont-core/src/main/java/io/ontoaxis/core/persistence/jooq/AbstractJooqRepository.java").exists(), "不得保留旧persistence.jooq仓储基类"
print("PASS: 公共jOOQ仓储基类统一归repository.jooq")

# 调用者授权留在HTTP等入口及access，不混入各业务模块的Service。
for module in (path for path in (ROOT / "backend").rglob("*") if (path / "pom.xml").is_file()):
    if not module.is_dir() or module.name in {"ont-access", "ont-web", "ont-core", "app"}:
        continue
    for source in (module / "src/main/java").glob("**/service/**/*.java"):
        content = source.read_text(encoding="utf-8")
        assert not re.search(r"@RequiresPermission\b|import .*\.(?:RequiresPermission|AuthorizationService|PermissionEvaluator|CurrentIdentityProvider|CheckedEntryContext|SecurityContextHolder|HttpSession);", content), (
            f"业务Service不得声明权限或读取调用者安全上下文: {source}"
        )
        assert not re.search(r"String\s+\w*PERMISSION\s*=", content), (
            f"权限编码应归模块capability元数据，不归业务Service接口: {source}"
        )
print("PASS: 业务Service无入口权限注解或调用者授权上下文依赖")

# system 服务包按业务分层，数据对象与 HTTP 形状分离。
system_java = ROOT / "backend/ont-basic/ont-basic-service/src/main/java/io/ontoaxis/basic"
for module in (path for path in (ROOT / "backend").rglob("*") if (path / "pom.xml").is_file()):
    for service in module.glob("src/main/java/**/service"):
        for source in service.rglob("*.java"):
            relative = source.relative_to(service)
            assert relative.parts[:-1] in ((), ("impl",)), f"Service只保留service/service.impl两层: {source}"
            if len(relative.parts) == 1 and source.name != "package-info.java":
                assert re.search(r"public\s+interface\s+", source.read_text(encoding="utf-8")), f"service根包只放接口: {source}"
for folder, suffix in (("dto", "DTO"), ("vo", "VO"), ("model", "Model")):
    for source in (system_java / folder).rglob("*.java"):
        if source.name == "package-info.java":
            continue
        assert source.stem.endswith(suffix), f"{folder}类型必须使用{suffix}后缀: {source}"
for folder in ("service", "repository", "integration"):
    for source in (system_java / folder).rglob("*.java"):
        content = source.read_text(encoding="utf-8")
        assert "import io.ontoaxis.basic.vo." not in content, f"内部业务层不能依赖HTTP VO: {source}"
for source in (system_java / "service").rglob("*.java"):
    content = source.read_text(encoding="utf-8")
    assert not re.search(r"public\s+record\s+", content), f"服务包不得混放传输/模型record: {source}"
for source in (ROOT / "backend/ont-basic/ont-basic-web/src/main/java/io/ontoaxis/basic/controller").glob("*.java"):
    content = source.read_text(encoding="utf-8")
    assert not re.search(r"public\s+record\s+", content), f"请求对象应独立归属vo包: {source}"
    assert not re.search(r"@RequestBody\s+\w+(?:DTO|Model)\b", content), f"HTTP请求须使用VO: {source}"
    assert not re.search(r"ResponseEntity<[^\n{;]*\b\w+Model\b", content), f"Controller不可直接返回Model: {source}"
assert not list((system_java / "repository").glob("Jooq*.java")), "jOOQ实现统一归repository.impl"
print("PASS: system服务职责分包，DTO/VO/Model命名及依赖方向符合约束")

# 基础数据使用JPA实体与DTO，不重复维护Model映射。
assert not (system_java / "model").exists(), "basic不保留model包"
for source in (system_java / "entity").glob("*.java"):
    content=source.read_text(encoding="utf-8")
    assert source.stem.startswith("Sys"), f"基础实体使用Sys前缀: {source}"
    assert re.search(r'@Table\(name = "sys_[^"]+", comment = "[^"]+"\)',content), f"基础表须sys_前缀和描述: {source}"
    assert "schema =" not in content, f"基础实体使用默认schema: {source}"
    for column in re.findall(r"@Column\([^\n]*\)",content):
        assert "comment =" in column, f"实体字段缺少描述: {source} / {column}"

    assert re.search(r"@Entity(?:\s|\()",content), f"基础实体必须声明@Entity: {source}"
    assert not re.search(r"@Entity\s*\(",content) or "实体名称例外：" in content, f"基础实体默认使用类名，无特殊需要不指定name: {source}"
for source in (system_java / "dto").glob("*.java"):
    assert "jakarta.persistence.Entity" not in source.read_text(encoding="utf-8"), f"DTO不是数据库实体: {source}"
print("PASS: 基础数据归entity/DTO，实体默认名称与类名一致")

# 所有后端模块的数据对象包统一扁平化，避免业务分类产生多余层级。
flat_data_count = 0
for module in (path for path in (ROOT / "backend").rglob("*") if (path / "pom.xml").is_file()):
    if not module.is_dir():
        continue
    for source in (module / "src/main/java").rglob("*.java"):
        content = source.read_text(encoding="utf-8")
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
platform_java = ROOT / "backend/ont-core/src/main/java/io/ontoaxis/core"
for source in (platform_java / "security/authorization").glob("*.java"):
    content = source.read_text(encoding="utf-8")
    assert re.search(r"public\s+interface\s+\w+(?:Service|Provider)\b", content), f"平台authorization只放服务或只读提供契约: {source}"
assert not (platform_java / "security/policy/EntryPolicy.java").exists(), "不能恢复全局业务操作枚举"
assert not (platform_java / "security/policy/EntryPolicyFactsResolver.java").exists(), "不能恢复逐操作事实解析SPI"
for source in (ROOT / "backend").glob("**/src/main/java/**/*.java"):
    content = source.read_text(encoding="utf-8")
    assert not re.search(r"\bEntryPolicy(?:Dispatcher|Evaluator|FactsResolver)?\b|policy\s*=\s*EntryPolicy", content), f"不能恢复操作策略注册体系: {source}"
assert (platform_java / "dto/PermissionResourceDTO.java").exists(), "共享资源事实应为扁平DTO"
assert (platform_java / "security/authorization/PermissionResourceDataProvider.java").exists(), "资源拥有模块通过只读契约提供数据"
annotation = (platform_java / "security/permission/RequiresPermission.java").read_text(encoding="utf-8")
assert set(re.findall(r"String\s+(\w+)\(\)", annotation)) == {"value", "label", "resourceId", "dataProvider"}, "权限注解仅保留四个必要参数"
assert "resourceTypes()" in (platform_java / "security/authorization/PermissionResourceDataProvider.java").read_text(encoding="utf-8"), "提供者声明自动匹配资源范围"
access_permission = ROOT / "backend/ont-access/src/main/java/io/ontoaxis/access/security/permission"
checker = (access_permission / "ResourcePermissionChecker.java").read_text(encoding="utf-8")
assert "resolveCurrentScope(permission.value())" in checker and "scope.allows(" in checker, "统一入口须接入真实角色数据范围"
assert "io.ontoaxis.basic." not in checker and "org.jooq" not in checker, "access不能直接查询业务表"
for source in (system_java / "integration/authorization").glob("*PermissionDataProvider.java"):
    content = source.read_text(encoding="utf-8")
    assert not re.search(r"AuthorizationService|CurrentIdentityProvider|SecurityContextHolder|@RequiresPermission", content), f"资源来源只返回事实、不自行鉴权: {source}"
assert not (system_java / "config/SystemEntryFactsConfiguration.java").exists(), "不能恢复全量策略装配要求"
assert (platform_java / "util/InternalRoutePathUtils.java").exists(), "路径工具保持归platform.web"
print("PASS: 统一注解绑定只读资源事实及数据范围，无操作枚举或注册策略")

# CRUD 通知与辅助审计分离：业务写用例不直接依赖审计持久化。
for source in system_java.glob("service/impl/*.java"):
    content = source.read_text(encoding="utf-8")
    if "import io.ontoaxis.core.audit.ChangeAuditLogService;" in content:
        assert "@TransactionalEventListener" in content or "implements ChangeAuditLogService" in content, f"普通业务服务不得直接调用辅助审计: {source}"
crud_base = (platform_java / "repository/jpa/DefaultJpaRepository.java").read_text(encoding="utf-8")
assert "Auditable" not in crud_base and "ChangeAuditLogService" not in crud_base, "CRUD 父类不负责审计选择或持久化"
assert "TransactionSynchronizationManager" not in crud_base, "业务模板不检查事务存在性"
audit = (system_java / "event/SystemAuditEvents.java").read_text(encoding="utf-8")
assert "Auditable.class.isAssignableFrom(entityType)" in audit, "审计数据由业务模块检查实体标识"
assert not (system_java / "event/SystemChangeAuditEvent.java").exists(), "基础模块复用现有审计DTO"
print("PASS: 实体变更和业务审计分离")

# 变更投递复用 Spring，不自建分发器或事务同步。
assert not (platform_java / "repository/jpa/JpaOperations.java").exists(), "通用仓储直接委托原生JPA，不继承额外操作层"
assert "ApplicationEventPublisher" in crud_base and ".publishEvent(" in crud_base, "仓储使用Spring原生事件发布"
for event_type in ("SaveEntityEvent", "UpdateEntityEvent", "DeleteEntityEvent"):
    assert f"new {event_type}(" in crud_base, "JPA仓储发布独立实体事件类型"
assert "DataChangeMetadataDTO" not in crud_base, "通用仓储不依赖模块审计元数据"
assert not re.search(r"\b(BATCH_LIMIT|READ_LIMIT|unavailable)\b", crud_base), "通用仓储不定义固定限额或业务数据库缺失策略"
for source in (platform_java / "event").glob("*.java"):
    content = source.read_text(encoding="utf-8")
    assert "TransactionSynchronizationManager" not in content and "registerSynchronization" not in content, f"事件时机交给 Spring: {source}"
for name in ("DefaultDataChangePublisher", "DataChangePublisher", "DataChangeConsumer"):
    assert not (platform_java / "event" / (name + ".java")).exists(), "不恢复自定义事件发布分发体系"
for name in ("AbstractDataChangeListener", "LoggingDataChangeListener"):
    assert not (platform_java / "event" / (name + ".java")).exists(), "监听器直接使用 Spring 注解，由具体模块按需注册"
print("PASS: 变更通知使用 Spring 原生事件，无手工事务同步或消费者分发")

# 授权由 Spring 原生方法安全执行；上下文适配不混入权限判断。
assert not (access_permission / "PermissionAdvisor.java").exists(), "不保留自定义权限执行Advisor"
manager = (access_permission / "RequiresPermissionAuthorizationManager.java").read_text(encoding="utf-8")
assert "implements AuthorizationManager<MethodInvocation>" in manager, "使用原生方法授权接口"
assert "invocation.proceed(" not in manager and "return null" not in manager, "Manager只作明确决策，不执行方法或弃权"
scope = (access_permission / "CheckedEntryContextInterceptor.java").read_text(encoding="utf-8")
assert not re.search(r"PermissionEvaluator|AuthorizationService|ResourcePermissionChecker|SecurityContextHolder|checkPermission|resolveCurrentScope", scope), "入口作用域不重复鉴权"
configuration = (ROOT / "backend/ont-access/src/main/java/io/ontoaxis/access/config/PermissionInterceptionConfiguration.java").read_text(encoding="utf-8")
assert "AuthorizationManagerBeforeMethodInterceptor" in configuration and "AnnotationMatchingPointcut" in configuration, "原生拦截器匹配RequiresPermission入口"
checker = (access_permission / "ResourcePermissionChecker.java").read_text(encoding="utf-8")
assert "ObjectProvider" not in checker and "ObjectProvider" not in manager, "固定授权依赖直接构造注入"
assert not (access_permission.parent / "AuthorizationContextFilter.java").exists(), "认证由Spring Security负责"
authorization = (access_permission.parent.parent / "service/impl/DefaultAuthorizationService.java").read_text(encoding="utf-8")
assert "RequestAttributes.SCOPE_REQUEST" in authorization and "ThreadLocal" not in authorization, "请求授权使用Spring MVC请求属性"
print("PASS: 原生AuthorizationManager执行授权，入口上下文单独管理且无权限逻辑")

# 固定系统数据使用JPA，SQL密集模块继续保留jOOQ设施。
assert (ROOT / "backend/ont-core/src/main/java/io/ontoaxis/core/repository/jpa/DefaultJpaRepository.java").exists(), "JPA技术共性应归platform.repository.jpa"
for source in system_java.rglob("*.java"):
    text = source.read_text(encoding="utf-8")
    assert "org.jooq" not in text and "io.ontoaxis.basic.jooq" not in text, f"系统基础数据不再引用jOOQ表或DSL: {source}"
assert "jooq-codegen" not in (ROOT / "backend/ont-basic/ont-basic-service/pom.xml").read_text(encoding="utf-8"), "system不再依赖生成表源码"
assert not list((system_java / "repository/impl").glob("Jooq*.java")), "不能保留两套system写入仓储"
for source in (system_java / "service").rglob("*.java"):
    text = source.read_text(encoding="utf-8")
    assert not re.search(r"import (?:jakarta.persistence|org.hibernate|org.springframework.data.jpa)\.", text), f"Service不能耦合JPA实体管理设施: {source}"
print("PASS: JPA管理固定系统数据，jOOQ设施保留且写入职责不混用")

for source in (system_java / "config").rglob("*.java"):
    assert not re.search(r"new\s+Jpa\w+Repository\(", source.read_text(encoding="utf-8")), f"JPA仓储应由Spring统一注册注入以获得异常转换，不在服务装配中私建: {source}"
print("PASS: JPA仓储由Spring统一管理和注入")

# 通用CRUD真正由仓储执行，业务服务不保留通知职责。
assert not (platform_java / "service/impl/AbstractCrudService.java").exists(), "不保留Service通知父类"
assert not (system_java / "service/RoleChangeService.java").exists(), "不通过通知Service绕回业务层"
for source in (system_java / "service").rglob("*.java"):
    text=source.read_text(encoding="utf-8")
    assert not re.search(r"ApplicationEventPublisher|publishEvent|notifyChange|AbstractChangeRepository",text), f"业务Service不承担实体通知: {source}"
assert not (platform_java / "repository/jpa/AbstractJpaCrudRepository.java").exists(), "不保留重复的JPA CRUD继承层"
generic_crud=crud_base
assert "implements BaseRepository<T>" in generic_crud, "通用实现必须接入BaseRepository"
base_contract=(platform_java / "repository/BaseRepository.java").read_text(encoding="utf-8")
assert "extends JpaRepository<T, String>" in base_contract, "BaseRepository继承原生JPA契约"
assert "extends SimpleJpaRepository<T, String>" in generic_crud, "写入扩展直接继承Spring Data JPA"
assert "super.save(entity)" in generic_crud and "super.delete(entity)" in generic_crud, "实际写入由JPA父类执行"
assert not re.search(r"\b(findAll|findAllById|count|existsById)\s*\(", generic_crud), "原生查询直接继承，不重写"

service_base=(platform_java / "service/impl/AbstractService.java").read_text(encoding="utf-8")
assert "implements BaseService<T>" in service_base, "基础Service实现统一业务接口"
assert not re.search(r"ApplicationEventPublisher|notifyChange|SecurityContextHolder", service_base), "基础Service不通知也不鉴权"
assert "SecurityContextHolder" not in generic_crud and "TransactionSynchronizationManager" not in generic_crud, "通用仓储不猜测身份或检查事务"
jpa_configuration = (system_java / "config/BasicJpaRepositoryConfiguration.java").read_text(encoding="utf-8")
assert "repositoryBaseClass = DefaultJpaRepository.class" in jpa_configuration, "由Spring Data工厂应用统一仓储基类"
assert "enableDefaultTransactions = false" in jpa_configuration, "事务入口仍由业务Service声明"
for name in ("Role", "Menu", "OperationType"):
    repository = (system_java / f"repository/{name}Repository.java").read_text(encoding="utf-8")
    assert f"extends BaseRepository<Sys{name}>" in repository, f"{name}使用Spring Data仓储代理"
    assert f"{name}RepositoryOperations" in repository, f"{name}专属操作作为仓储片段接入"
    assert not (system_java / f"repository/impl/Jpa{name}Repository.java").exists(), f"{name}不维护整套CRUD实现"
for source in (ROOT / "backend").glob("**/src/main/java/**/*.java"):
    assert "new DefaultJpaRepository<>(" not in source.read_text(encoding="utf-8"), f"通用仓储由Spring Data工厂创建: {source}"
print("PASS: core通用实体与Repository由实际仓储接入，Service不再发布变更")

# 事务由公开 Service 方法拥有，数据提供者/仓储不得自行开启事务。
for source in (ROOT / "backend").glob("**/src/main/java/**/*.java"):
    text = source.read_text(encoding="utf-8")
    # 去掉注释，避免将 Javadoc 中的注解示例当作实际声明。
    code = re.sub(r"/\*.*?\*/|//[^\n]*", "", text, flags=re.S)
    if re.search(r"@(?:org\.springframework\.transaction\.annotation\.)?Transactional\b", code):
        package = re.search(r"(?m)^package\s+([\w.]+);", code)
        assert package and "service" in package.group(1).split("."), f"事务只允许声明在Service实现方法: {source}"
        assert not re.search(r"(?m)^@(?:org\.springframework\.transaction\.annotation\.)?Transactional\b", code), f"禁止类级事务: {source}"
print("PASS: 生产事务声明仅归属Service方法")
