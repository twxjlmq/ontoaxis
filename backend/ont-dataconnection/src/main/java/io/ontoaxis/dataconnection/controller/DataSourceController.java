package io.ontoaxis.dataconnection.controller;

import jakarta.servlet.http.HttpSession;
import io.ontoaxis.dataconnection.vo.SourceSampleVO;
import io.ontoaxis.dataconnection.service.impl.SourceActivityService;
import io.ontoaxis.dataconnection.service.impl.SourceInspectionService;
import io.ontoaxis.dataconnection.vo.SourceActivityVO;
import io.ontoaxis.core.pagination.AccessPage;
import io.ontoaxis.core.pagination.PageRequest;
import io.ontoaxis.core.security.identity.CurrentIdentityProvider;
import io.ontoaxis.core.security.permission.RequiresPermission;
import io.ontoaxis.web.web.PageResponse;
import io.ontoaxis.web.web.DataResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import java.util.List;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.dataconnection.service.impl.ResourceConnectionService;
import io.ontoaxis.dataconnection.vo.ResourceConnectionVO;
import io.ontoaxis.dataconnection.vo.CatalogVO;
import io.ontoaxis.dataconnection.vo.DataSourceTypeVO;
import io.ontoaxis.dataconnection.vo.ConnectionParameterVO;
import io.ontoaxis.dataconnection.vo.DatabaseConnectionVO;
import io.ontoaxis.dataconnection.dto.DataSourceDTO;
import io.ontoaxis.dataconnection.vo.DataSourceVO;
import io.ontoaxis.dataconnection.vo.SourceMetadataVO;
import io.ontoaxis.dataconnection.vo.CreateDataSourceVO;
import io.ontoaxis.dataconnection.vo.UpdateDataSourceVO;
import io.ontoaxis.dataconnection.vo.SwitchDataSourceVO;
import io.ontoaxis.dataconnection.service.impl.DataSourceService;
import io.ontoaxis.dataconnection.config.TrinoProperties;
import io.ontoaxis.dataconnection.integration.DatabaseConnector;
import io.ontoaxis.dataconnection.service.impl.DynamicCatalogService;
import io.ontoaxis.web.web.ListResponse;

/** 接入数据库、文档和接口，读取远程元数据前核对来源状态与归属。 */
@RestController
@Tag(name = "dataSource", description = "数据源管理")
@RequestMapping("/api/dataconnection/data-source")
public class DataSourceController {

	private final CurrentIdentityProvider identities;

	private final DataSourceService sources;

	private final TrinoProperties properties;

	private final DynamicCatalogService dynamicCatalogService;

	private final ResourceConnectionService resources;

	private final SourceActivityService history;

	private final SourceInspectionService inspections;

	private final FeishuLoginSession feishuLoginSession;

	public DataSourceController(CurrentIdentityProvider identities, DataSourceService sources,
			TrinoProperties properties, DynamicCatalogService dynamicCatalogService,
			ResourceConnectionService resources, SourceActivityService history, SourceInspectionService inspections,
			FeishuLoginSession feishuLoginSession) {
		this.feishuLoginSession = feishuLoginSession;
		this.history = history;
		this.inspections = inspections;
		this.resources = resources;
		this.identities = identities;
		this.sources = sources;
		this.properties = properties;
		this.dynamicCatalogService = dynamicCatalogService;
	}

	/** 返回由部署方批准的连接，不返回认证内容。 */
	@GetMapping("/catalogs")
	@Operation(operationId = "dataSourceCatalogs", summary = "查看可选连接")
	@RequiresPermission(value = "dataconnection:data-source:read", label = "查看数据源")
	public ListResponse<CatalogVO> catalogs() {
		return ListResponse.success(approvedCatalogs());
	}

	/**
	 * @return 按目录排序的连接摘要，不含密钥。
	 */
	private List<CatalogVO> approvedCatalogs() {
		return this.properties.catalogs()
			.entrySet()
			.stream()
			.sorted(java.util.Map.Entry.comparingByKey())
			.map(entry -> {
				var catalog = entry.getValue();
				return new CatalogVO(entry.getKey(), catalog.connector(), catalog.address(), catalog.credentialRef());
			})
			.toList();
	}

	/**
	 * @return 动态接入支持的类型和表单提示。
	 */
	@GetMapping("/types")
	@Operation(operationId = "dataSourceTypes", summary = "查询接入类型和默认端口")
	@RequiresPermission(value = "dataconnection:data-source:read", label = "查看数据源")
	public ListResponse<DataSourceTypeVO> types() {
		var types = new java.util.ArrayList<>(java.util.Arrays.stream(DatabaseConnector.values())
			.map(type -> new DataSourceTypeVO(type.code(), type.label,
					type == DatabaseConnector.CLICKHOUSE ? "分析数据库" : "关系数据库", type.port, type.databaseLabel,
					type.parameters.stream()
						.map(p -> new ConnectionParameterVO(p.key, p.title, p.example, p.choices))
						.toList()))
			.toList());
		types.add(new DataSourceTypeVO("document", "本地文档", "文档", 0, "", List.of()));
		types.add(new DataSourceTypeVO("online-document", "在线文档", "文档", 0, "", List.of()));
		types.add(new DataSourceTypeVO("rest-api", "REST API", "接口", 0, "", List.of()));
		return ListResponse.success(types);
	}

	@PostMapping("/resource/test")
	@Operation(operationId = "testResourceConnection", summary = "新增前测试文档或接口")
	@RequiresPermission(value = "dataconnection:data-source:create", label = "新增数据源")
	public DataResponse<Boolean> testResource(HttpSession session, @Valid @RequestBody ResourceConnectionVO resource) {
		resources.test(identities.getCurrentIdentity(), resource.connector(), resource.target().strip(),
				feishuLoginSession.credentials(identities.getCurrentIdentity(), session, null, 0, resource, false));
		return DataResponse.success(true);
	}

	@PostMapping("/{id}/resource/test")
	@Operation(operationId = "testEditedResource", summary = "编辑时测试文档或接口")
	@RequiresPermission(value = "dataconnection:data-source:update", label = "修改或启停数据源")
	public DataResponse<Boolean> testEditedResource(HttpSession session,
			@Parameter(description = "数据源标识") @PathVariable String id,
			@Parameter(description = "当前版本") @RequestParam long version,
			@Valid @RequestBody ResourceConnectionVO resource) {
		resources.testEdit(identities.getCurrentIdentity(), id, version, resource.connector(),
				resource.target().strip(),
				feishuLoginSession.credentials(identities.getCurrentIdentity(), session, id, version, resource, false));
		return DataResponse.success(true);
	}

	@PostMapping("/{id}/resource/check")
	@Operation(operationId = "checkSavedResource", summary = "测试已保存文档或接口")
	@RequiresPermission(value = "dataconnection:data-source:read", label = "查看数据源")
	public DataResponse<Boolean> checkResource(@Parameter(description = "数据源标识") @PathVariable String id) {
		inspections.check(identities.getCurrentIdentity(), id, false);
		return DataResponse.success(true);
	}

	/**
	 * 仅返回可见模式数量，远程请求不占用数据库事务。
	 * @param request 待登记的连接
	 * @return 可见模式数量，零也表示连接成功
	 */
	@PostMapping("/test")
	@Operation(operationId = "testDataSourceConnection", summary = "登记前测试连接")
	@RequiresPermission(value = "dataconnection:data-source:create", label = "新增数据源")
	public DataResponse<Integer> test(@Valid @RequestBody DatabaseConnectionVO request) {
		return DataResponse.success(dynamicCatalogService.test(request.toDTO()));
	}

	/** 在负责人范围内重新取得当前来源信息。 */
	@GetMapping("/{id}/detail")
	@Operation(operationId = "sourceDetail", summary = "查询数据源详情")
	@RequiresPermission(value = "dataconnection:data-source:read", label = "查看数据源")
	public DataResponse<DataSourceVO> detail(@Parameter(description = "数据源标识") @PathVariable String id) {
		DataSourceDTO dataSource = sources.detail(identities.getCurrentIdentity(), id);
		DataSourceVO response = DataSourceVO.fromDTO(dataSource);
		return DataResponse.success(response);
	}

	/** 只对当前已保存连接产生健康检查记录。 */
	@PostMapping("/{id}/check")
	@Operation(operationId = "checkSavedDatabase", summary = "检查已保存数据库连接")
	@RequiresPermission(value = "dataconnection:data-source:read", label = "查看数据源")
	public DataResponse<Integer> check(@Parameter(description = "数据源标识") @PathVariable String id) {
		return DataResponse.success(inspections.check(identities.getCurrentIdentity(), id, true));
	}

	/** 按类型读取已持久化的活动记录。 */
	@GetMapping("/{id}/history")
	@Operation(operationId = "sourceHistory", summary = "按类别查询数据源日志")
	@RequiresPermission(value = "dataconnection:data-source:read", label = "查看数据源")
	public PageResponse<SourceActivityVO> history(@Parameter(description = "数据源标识") @PathVariable String id,
			@Parameter(description = "日志类别 CHANGE、HEALTH、TABLE") @RequestParam String category,
			@Valid @ModelAttribute PageRequest page) {
		PageRequest.validateSearch("", page.getPage(), page.getPageSize());
		var result = history.list(identities.getCurrentIdentity(), id, category, page.getPage(), page.getPageSize());
		return PageResponse.success(result.items().stream().map(SourceActivityVO::fromDTO).toList(), result.total(),
				page);
	}

	/**
	 * 按名称、地址及目录搜索。
	 * @param query 搜索关键字
	 * @param databaseOnly 是否仅查询数据库，默认查询所有来源类型
	 * @param page 分页条件
	 * @return 当前负责人可见的数据源分页
	 */
	@GetMapping("/list")
	@Operation(operationId = "dataSourceList", summary = "查询本人负责的数据源")
	@RequiresPermission(value = "dataconnection:data-source:read", label = "查看数据源")
	public PageResponse<DataSourceVO> list(
			@Parameter(description = "名称、地址或目录") @RequestParam(defaultValue = "") String query,
			@Parameter(description = "仅查询数据库来源") @RequestParam(defaultValue = "false") boolean databaseOnly,
			@Valid @ModelAttribute PageRequest page) {

		AccessPage<DataSourceDTO> data = this.sources.list(this.identities.getCurrentIdentity(), query, databaseOnly,
				page.getPage(), page.getPageSize());
		return PageResponse.success(data.items().stream().map(DataSourceVO::fromDTO).toList(), data.total(), page);
	}

	/** 仅允许编辑者读取本人负责的动态数据库账号，不返回密码或凭据头。 */
	@GetMapping("/{id}/username")
	@Operation(operationId = "dataSourceEditUsername", summary = "读取编辑用数据库账号")
	@RequiresPermission(value = "dataconnection:data-source:update", label = "修改或启停数据源")
	public DataResponse<String> editUsername(@Parameter(description = "数据源标识") @PathVariable String id,
			@Parameter(description = "预期版本") @RequestParam long version,
			@Parameter(description = "数据库类型") @RequestParam String connector) {
		String username = this.dynamicCatalogService.editUsername(this.identities.getCurrentIdentity(), id, version,
				connector);
		return DataResponse.success(username);
	}

	/** 列出可访问的库即完成真实连通性检查。 */
	@GetMapping("/{id}/metadata")
	@Operation(operationId = "dataSourceMetadata", summary = "读取可见库、表或字段")
	@RequiresPermission(value = "dataconnection:data-source:read", label = "查看数据源")
	public ListResponse<SourceMetadataVO> metadata(@Parameter(description = "数据源标识") @PathVariable String id,
			@Parameter(description = "库或模式") @RequestParam(defaultValue = "") String schema,
			@Parameter(description = "表名") @RequestParam(defaultValue = "") String table) {
		var rows = dynamicCatalogService.metadata(identities.getCurrentIdentity(), id, schema, table);
		return ListResponse.success(rows.stream().map(row -> new SourceMetadataVO(row.name(), row.type())).toList());
	}

	/** 业务样例需单独授权，SQL 及字段列表由服务端生成。 */
	@GetMapping("/{id}/sample")
	@Operation(operationId = "sourceSample", summary = "预览来源数据样例")
	@RequiresPermission(value = "dataconnection:data-source:execute", label = "预览与同步来源数据")
	public DataResponse<SourceSampleVO> sample(@Parameter(description = "数据源标识") @PathVariable String id,
			@Parameter(description = "库或模式") @RequestParam String schema,
			@Parameter(description = "表名") @RequestParam String table) {
		var result = dynamicCatalogService.sample(identities.getCurrentIdentity(), id, schema, table);
		return DataResponse
			.success(new SourceSampleVO(result.columns(), result.rows(), result.nullCounts(), result.keyCandidates()));
	}

	/** 登记者作为负责人。 */
	@PostMapping("/create")
	@Operation(operationId = "dataSourceCreate", summary = "登记数据源")
	@RequiresPermission(value = "dataconnection:data-source:create", label = "新增数据源")
	public DataResponse<DataSourceVO> create(HttpSession session, @Valid @RequestBody CreateDataSourceVO request) {
		if ((request.resource() == null) == (request.connection() == null))
			throw invalidConnection();
		if (request.resource() != null) {
			return saveResource(session, null, 0, request.name(), request.purpose(), request.resource());
		}
		DataSourceDTO dataSource = dynamicCatalogService.create(identities.getCurrentIdentity(), request.name(),
				request.purpose(), request.connection().toDTO());
		DataSourceVO response = DataSourceVO.fromDTO(dataSource);
		return DataResponse.success(response);
	}

	/**
	 * 由修改权限控制，试连结果不改变当前绑定。
	 * @param id 数据源标识
	 * @param version 当前版本
	 * @param request 拟替换的连接
	 * @return 可见模式数量
	 */
	@PostMapping("/{id}/test")
	@Operation(operationId = "testEditedDataSource", summary = "测试编辑中的数据库连接")
	@RequiresPermission(value = "dataconnection:data-source:update", label = "修改或启停数据源")
	public DataResponse<Integer> testUpdate(@Parameter(description = "数据源标识") @PathVariable String id,
			@Parameter(description = "预期版本") @RequestParam long version,
			@Valid @RequestBody DatabaseConnectionVO request) {
		int schemaCount = this.dynamicCatalogService.testUpdate(this.identities.getCurrentIdentity(), id, version,
				request.toDTO());
		return DataResponse.success(schemaCount);
	}

	/** 修改名称、用途和可选的连接信息。 */
	@PostMapping("/{id}/update")
	@Operation(operationId = "dataSourceUpdate", summary = "编辑数据源")
	@RequiresPermission(value = "dataconnection:data-source:update", label = "修改或启停数据源")
	public DataResponse<DataSourceVO> update(HttpSession session,
			@Parameter(description = "数据源标识") @PathVariable String id, @Valid @RequestBody UpdateDataSourceVO request) {
		if (request.resource() != null) {
			if (request.connection() != null)
				throw invalidConnection();
			return saveResource(session, id, request.version(), request.name(), request.purpose(), request.resource());
		}
		DataSourceDTO dataSource = dynamicCatalogService.update(identities.getCurrentIdentity(), id, request.name(),
				request.purpose(), request.version(),
				request.connection() == null ? null : request.connection().toDTO());
		DataSourceVO response = DataSourceVO.fromDTO(dataSource);
		return DataResponse.success(response);
	}

	/**
	 * 复用已登录的会话草稿，绑定提交后再清理该次授权。
	 * @param session 当前浏览器会话
	 * @param id 来源标识，新建为空
	 * @param version 当前来源版本
	 * @param name 来源名称
	 * @param purpose 用途
	 * @param resource 提交的资源绑定
	 * @return 保存后的来源
	 */
	private DataResponse<DataSourceVO> saveResource(HttpSession session, String id, long version, String name,
			String purpose, ResourceConnectionVO resource) {
		var actor = identities.getCurrentIdentity();
		var auth = feishuLoginSession.credentials(actor, session, id, version, resource, true);
		boolean saved = false;
		try {
			var source = resources.save(actor, id, version, name, purpose, resource.connector(),
					resource.target().strip(), auth, Boolean.TRUE.equals(resource.baseOnly()));
			saved = true;
			return DataResponse.success(DataSourceVO.fromDTO(source));
		}
		finally {
			if (resource.auth() != null && resource.auth().loginId() != null)
				feishuLoginSession.finishSave(session, resource.auth().loginId(), saved);
		}
	}

	private BusinessException invalidConnection() {
		return new BusinessException(400, "INVALID_CONNECTION", "请提供一种连接配置");
	}

	/** 按版本启停，停用后不再提供元数据。 */
	@PostMapping("/{id}/switch")
	@Operation(operationId = "dataSourceSwitch", summary = "启用或停用数据源")
	@RequiresPermission(value = "dataconnection:data-source:update", label = "修改或启停数据源")
	public DataResponse<DataSourceVO> switchEnabled(@Parameter(description = "数据源标识") @PathVariable String id,
			@Valid @RequestBody SwitchDataSourceVO request) {
		DataSourceDTO dataSource = this.sources.switchEnabled(this.identities.getCurrentIdentity(), id,
				request.enabled(), request.version());
		DataSourceVO response = DataSourceVO.fromDTO(dataSource);
		return DataResponse.success(response);
	}

}
