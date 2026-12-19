import type { components } from '@ontoaxis/contract/management'
import {
    requestJson,
    HttpError,
    record,
    parseRecordAudit,
    list,
    string,
    integer,
    boolean,
    failureMessage,
} from '@ontoaxis/web'

type Schemas = components['schemas']
export type Source = Schemas['DataSourceVO']
export type SourceType = Schemas['DataSourceTypeVO']
export type Connection = Schemas['DatabaseConnectionVO']
export type RemoteAuth = Schemas['RemoteAuthVO']
export type AuthType = RemoteAuth['type']
export const authLabels: Record<AuthType, string> = {
    NONE: '无需授权',
    FEISHU: '飞书云文档 · 登录授权',
    BASIC: 'Basic · 用户名和密码',
    BEARER: 'Bearer Token',
    API_KEY: 'API Key',
    OAUTH2: 'OAuth 2.0 · 客户端凭据',
    CUSTOM: '自定义请求头',
}
function parseAuthType(value: unknown): AuthType {
    const type = string(value)
    if (!Object.hasOwn(authLabels, type)) throw new Error('未知授权方式')
    return type as AuthType
}
export type Resource = Schemas['ResourceConnectionVO']
type Binding = { connection: Connection } | { resource: Resource }
const resources = new Map([
    [
        'document',
        {
            icon: 'lucide:file-text',
            hint: '选择已上传的文件',
            success: '已验证文档完整性',
        },
    ],
    [
        'online-document',
        {
            icon: 'lucide:link',
            hint: 'HTTPS 文档直链',
            success: '已读取在线文档',
        },
    ],
    [
        'rest-api',
        {
            icon: 'lucide:plug',
            hint: 'GET / POST · JSON',
            success: '已验证 JSON 响应',
        },
    ],
])
export const resourceInfo = (connector: string) => resources.get(connector)
export type Metadata = Schemas['SourceMetadataVO']
const base = '/api/dataconnection/data-source'

function parseSource(value: unknown): Source {
    const row = record(value)
    return {
        id: string(row.id),
        name: string(row.name),
        catalog: string(row.catalog),
        address: string(row.address),
        documentId: string(row.documentId),
        authType: parseAuthType(row.authType),
        dynamic: boolean(row.dynamic),
        parameters: Object.fromEntries(
            Object.entries(record(row.parameters)).map(([key, value]) => [
                key,
                string(value),
            ])
        ),
        connector: string(row.connector),
        owner: string(row.owner),
        purpose: string(row.purpose),
        enabled: boolean(row.enabled),
        audit: parseRecordAudit(row.audit),
        version: integer(row.version),
    }
}
export async function fetchSourcePage(
    query: string,
    page: number,
    signal: AbortSignal,
    databaseOnly = false
) {
    const params = new URLSearchParams({
        query,
        page: String(page),
        pageSize: '20',
    })
    if (databaseOnly) params.set('databaseOnly', 'true')
    const response = await requestJson(base + '/list?' + params, undefined, {
        signal,
    })
    const data = record(response)
    return { items: list(data.items, parseSource), total: integer(data.total) }
}
export async function fetchSources(
    query: string,
    page: number,
    signal: AbortSignal
) {
    const [result, profiles] = await Promise.all([
        fetchSourcePage(query, page, signal),
        requestJson(base + '/types', undefined, { signal }),
    ])
    const types: SourceType[] = list(profiles, (value) => {
        const type = record(value)
        return {
            connector: string(type.connector),
            name: string(type.name),
            category: string(type.category),
            defaultPort: integer(type.defaultPort),
            databaseLabel: string(type.databaseLabel),
            parameters: list(type.parameters, (item) => {
                const parameter = record(item)
                return {
                    key: string(parameter.key),
                    title: string(parameter.title),
                    example: string(parameter.example),
                    choices: list(parameter.choices, string),
                }
            }),
        }
    })
    return { ...result, types }
}
export async function fetchEditUsername(row: Source, signal: AbortSignal) {
    const params = new URLSearchParams({
        version: String(row.version),
        connector: row.connector,
    })
    const response = await requestJson(
        base + '/' + encodeURIComponent(row.id) + '/username?' + params,
        undefined,
        { signal }
    )
    return string(response)
}

export async function updateSource(
    row: Source,
    name: string,
    purpose: string,
    binding?: Binding
) {
    const body: Schemas['UpdateDataSourceVO'] = {
        name,
        purpose,
        ...binding,
        version: row.version,
    }
    const response = await requestJson(
        base + '/' + encodeURIComponent(row.id) + '/update',
        body,
        { timeoutMs: 50000 }
    )
    return parseSource(response)
}

export async function createSource(
    name: string,
    purpose: string,
    binding: Binding
) {
    const body: Schemas['CreateDataSourceVO'] = { name, purpose, ...binding }
    const response = await requestJson(base + '/create', body, {
        timeoutMs: 50000,
    })
    return parseSource(response)
}
export async function testConnection(
    connection: Connection,
    signal: AbortSignal,
    row?: Source | null
) {
    const path = row
        ? '/' + encodeURIComponent(row.id) + '/test?version=' + row.version
        : '/test'
    const response = await requestJson(base + path, connection, {
        signal,
        timeoutMs: 50000,
    })
    return integer(response)
}
export async function testResource(
    signal: AbortSignal,
    row: Source | null,
    resource?: Resource
) {
    const path =
        (row ? '/' + encodeURIComponent(row.id) : '') +
        '/resource/' +
        (resource ? 'test' + (row ? '?version=' + row.version : '') : 'check')
    const result = await requestJson(base + path, resource ?? {}, {
        signal,
        timeoutMs: 20000,
    })
    if (result !== true) throw new Error('来源测试失败')
}
export async function switchSource(row: Source) {
    const body: Schemas['SwitchDataSourceVO'] = {
        enabled: !row.enabled,
        version: row.version,
    }
    const response = await requestJson(
        base + '/' + encodeURIComponent(row.id) + '/switch',
        body
    )
    return parseSource(response)
}
export async function fetchMetadata(
    id: string,
    signal: AbortSignal,
    schema = '',
    table = ''
): Promise<Metadata[]> {
    const params = new URLSearchParams({ schema, table })
    const data = await requestJson(
        base + '/' + encodeURIComponent(id) + '/metadata?' + params,
        undefined,
        { signal }
    )
    return parseTableMetadata(data)
}

function parseTableMetadata(data: unknown) {
    return list(data, (value) => {
        const row = record(value)
        return { name: string(row.name), type: string(row.type) }
    })
}

export type RawTable = Schemas['RawTableVO']
export type TableSource = Pick<
    Source,
    'id' | 'name' | 'connector' | 'enabled' | 'version'
>
function rawPath(source: TableSource) {
    return base + '/' + encodeURIComponent(source.id) + '/raw-tables'
}
export function parseRawTable(value: unknown): RawTable {
    const row = record(value)
    const fingerprint = string(row.fingerprint)
    if (!/^[0-9a-f]{64}$/.test(fingerprint))
        throw new Error('原始表结构指纹格式错误')
    return {
        id: string(row.id),
        schemaName: string(row.schemaName),
        tableName: string(row.tableName),
        fieldCount: integer(row.fieldCount),
        fingerprint,
        syncedAt: string(row.syncedAt),
        audit: parseRecordAudit(row.audit),
        version: integer(row.version),
    }
}
export async function fetchRawTables(
    source: Source,
    query: string,
    page: number,
    signal: AbortSignal
) {
    const params = new URLSearchParams({
        query,
        page: String(page),
        pageSize: '20',
    })
    const response = await requestJson(
        rawPath(source) + '/list?' + params,
        undefined,
        {
            signal,
        }
    )
    const result = record(response)
    return {
        items: list(result.items, (value) => ({
            ...parseRawTable(value),
            source,
        })),
        total: integer(result.total),
    }
}
export async function fetchRawFields(
    source: TableSource,
    row: RawTable,
    signal: AbortSignal
) {
    const response = await requestJson(
        rawPath(source) + '/' + encodeURIComponent(row.id) + '/fields',
        undefined,
        { signal }
    )
    return parseTableMetadata(response)
}
export async function pullRawTable(
    source: TableSource,
    schemaName: string,
    tableName: string,
    previous?: RawTable
) {
    const body: Schemas['RawTablePullVO'] = {
        schemaName,
        tableName,
        sourceVersion: source.version,
        ...(previous ? { id: previous.id, version: previous.version } : {}),
    }
    const response = await requestJson(rawPath(source) + '/pull', body, {
        timeoutMs: 35000,
    })
    return parseRawTable(response)
}
export async function deleteRawTable(source: TableSource, row: RawTable) {
    await requestJson(
        rawPath(source) + '/' + encodeURIComponent(row.id) + '/delete',
        { version: row.version } satisfies Schemas['DeleteRawTableVO']
    )
}
export function rawError(reason: unknown, registering = false) {
    if (reason instanceof HttpError) {
        if (reason.status === 409)
            return registering
                ? '表已登记或来源已变化，请刷新后从原始表列表同步结构。'
                : '来源或结构已变化，请刷新列表。已发布的管道引用的原始表无法删除。'
        if (reason.status === 422)
            return '没有可拉取的字段，请检查源表和访问权限。'
        if (reason.status === 404) return '数据源或表已不存在，请刷新后重试。'
    }
    return failureMessage(reason)
}

export function connectionError(reason: unknown, connector = '') {
    if (reason instanceof HttpError && resourceInfo(connector)) {
        if (reason.status === 415)
            return '内容格式不符，请确认接口返回 JSON 对象或数组，或提供文档直链。'
        if (reason.status === 422)
            return connector === 'document'
                ? '请检查原件内容。'
                : '请使用获准主机的 HTTPS 直链，地址不能带账号、查询参数或片段。'
        if (reason.status === 503 || reason.status === 502)
            return connector === 'document'
                ? '无法读取文档，请检查文件存储。'
                : '读取失败，请检查地址是否能直接访问、响应是否超时或超过 4 MiB。'
        if (reason.status === 424)
            return '远程授权失败，请核对凭据、令牌地址和访问范围。'
        if (reason.status === 400)
            return '请检查来源地址、授权字段及自定义请求头。'
    }
    if (reason instanceof HttpError) {
        switch (reason.status) {
            case 422:
                return '请检查主机地址和端口是否在允许的网络范围内。'
            case 400:
                return '请检查连接类型、地址、数据库名、账号密码及连接参数。'
            case 502:
                return 'Trino 拒绝访问，请检查认证和目录权限。'
            case 503:
                return '连接失败，请检查数据库地址、账号密码和 Trino 服务。'
            case 409:
                return '数据源已变更、停用或移除，请刷新列表后重试。'
            case 404:
                return '数据源或所选对象已不可用，请重新选择。'
            case 413:
                return '元数据数量超出限制，请缩小数据源范围。'
            case 429:
                return '同时查询的连接过多，请稍后重试。'
        }
    }
    return failureMessage(reason)
}

export type HistoryCategory = 'CHANGE' | 'TABLE' | 'HEALTH'
export type Activity = Schemas['SourceActivityVO']
export type Sample = Schemas['SourceSampleVO']
export const sourceDate = new Intl.DateTimeFormat('zh-CN', {
    dateStyle: 'medium',
    timeStyle: 'medium',
})
function sourcePath(row: Pick<Source, 'id'>) {
    return base + '/' + encodeURIComponent(row.id)
}
export async function loadDetail(row: Pick<Source, 'id'>, signal: AbortSignal) {
    const response = await requestJson(sourcePath(row) + '/detail', undefined, {
        signal,
    })
    return parseSource(response)
}
export async function loadActivity(
    row: Source,
    category: HistoryCategory,
    page: number,
    signal: AbortSignal,
    size = 20
) {
    const params = new URLSearchParams({
        category,
        page: String(page),
        pageSize: String(size),
    })
    const response = await requestJson(
        sourcePath(row) + '/history?' + params,
        undefined,
        {
            signal,
        }
    )
    const result = record(response)
    const items: Activity[] = list(result.items, (value) => {
        const item = record(value)
        return {
            id: string(item.id),
            action: string(item.action),
            actor: string(item.actor),
            audit: parseRecordAudit(item.audit),
            detail: string(item.detail),
            success: boolean(item.success),
            elapsedMs: integer(item.elapsedMs),
            sourceVersion: integer(item.sourceVersion),
            occurredAt: string(item.occurredAt),
        }
    })
    return { items, total: integer(result.total) }
}
export async function checkSaved(row: Source, signal: AbortSignal) {
    const resource = resourceInfo(row.connector)
    if (resource) {
        await testResource(signal, row)
        return resource.success
    }
    const response = await requestJson(
        sourcePath(row) + '/check',
        {},
        { signal, timeoutMs: 35000 }
    )
    const count = integer(response)
    return '可访问 ' + count + ' 个库或模式'
}
export async function registeredNames(
    row: TableSource,
    schema: string,
    signal: AbortSignal
) {
    return new Set(
        list(
            await requestJson(
                rawPath(row) + '/names?' + new URLSearchParams({ schema }),
                undefined,
                { signal }
            ),
            string
        )
    )
}
export async function sampleData(
    row: TableSource,
    schema: string,
    table: string,
    signal: AbortSignal
): Promise<Sample> {
    const response = await requestJson(
        sourcePath(row) + '/sample?' + new URLSearchParams({ schema, table }),
        undefined,
        { signal }
    )
    const result = record(response)
    const columns = list(result.columns, string)
    const rows = list(result.rows, (row) => list(row, string))
    const nullCounts = list(result.nullCounts, integer)
    const keyCandidates = list(result.keyCandidates, string)
    if (
        rows.some((row) => row.length !== columns.length) ||
        nullCounts.length !== columns.length ||
        nullCounts.some((count) => count < 0 || count > rows.length) ||
        keyCandidates.some((name) => !columns.includes(name))
    )
        throw new Error('样例统计与字段结构不一致')
    return { columns, rows, nullCounts, keyCandidates }
}

export type SyncPlan = Schemas['SourceSyncPlanVO']
const planPath = (id: string) =>
    base + '/' + encodeURIComponent(id) + '/sync-plan'
export async function getSyncPlan(
    id: string,
    endpointId: string | undefined,
    endpointVersion: number,
    signal: AbortSignal
): Promise<SyncPlan> {
    const suffix = endpointId
        ? '?' +
          new URLSearchParams({
              endpointId,
              endpointVersion: String(endpointVersion),
          })
        : ''
    const response = await requestJson(planPath(id) + suffix, undefined, {
        signal,
    })
    const row = record(response)
    return {
        available: boolean(row.available),
        audit: parseRecordAudit(row.audit),
        enabled: boolean(row.enabled),
        intervalMinutes: integer(row.intervalMinutes),
        nextRun: string(row.nextRun),
        lastRun: string(row.lastRun),
        outcome: string(row.outcome),
        version: integer(row.version),
    }
}
export async function saveSyncPlan(
    id: string,
    body: Schemas['SaveSourceSyncPlanVO']
) {
    return requestJson(planPath(id), body)
}

export async function startFeishuLogin(
    source: Source | null,
    target: string,
    signal: AbortSignal
): Promise<Schemas['FeishuLoginVO']> {
    const path =
        base +
        (source ? '/' + encodeURIComponent(source.id) : '') +
        '/feishu/start'
    const input: Schemas['StartFeishuLoginVO'] = {
        target,
        version: source?.version ?? 0,
    }
    const row = record(await requestJson(path, input, { signal }))
    const url = new URL(string(row.authorizationUrl))
    if (
        url.origin !== 'https://accounts.feishu.cn' ||
        url.pathname !== '/open-apis/authen/v1/authorize' ||
        url.username ||
        url.password
    )
        throw new Error('授权地址无效')
    return { authorizationUrl: url.href, loginId: string(row.loginId) }
}
export async function feishuLoginReady(loginId: string, signal: AbortSignal) {
    const response = await requestJson(
        base + '/feishu/status?' + new URLSearchParams({ loginId }),
        undefined,
        { signal }
    )
    return boolean(response)
}
export function feishuError(error: unknown) {
    if (error instanceof HttpError) {
        if (error.status === 503)
            return '飞书授权不可用，请检查应用配置和回调地址。'
        if (error.status === 422)
            return '请检查飞书 /docx/ 链接，以及服务器是否允许访问 open.feishu.cn。'
        if (error.status === 424)
            return '授权未完成，请确认已允许文档只读和离线访问后重新登录。'
        if (error.status === 409) return '登录已失效或来源已变更，请重新登录。'
    }
    return failureMessage(error)
}
