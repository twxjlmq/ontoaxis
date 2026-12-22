import type { components } from '@ontoaxis/contract/management'
import {
    record,
    parseRecordAudit,
    string,
    nullableString,
    list,
    integer,
    boolean,
    requestJson,
    HttpError,
    failureMessage,
} from '@ontoaxis/web'

type Schemas = components['schemas']
export type Flow = Schemas['FlowDetailVO']
export type Summary = Schemas['FlowSummaryVO']
export type Rule = Schemas['FlowNodeVO']
export type Preview = Schemas['FlowPreviewVO']
export type Field = Schemas['FlowFieldVO']
export type Issue = Schemas['FlowIssueVO']
const api = '/api/pipeline/flow'
// 多来源部署和预览可能依次校验多个输入，等待上限与数据集执行保持一致。
const queryTimeout = 100_000
const path = (id: string) => api + '/' + encodeURIComponent(id)
const optional = (x: unknown) => (x == null ? undefined : string(x))

function summary(value: unknown): Summary {
    const row = record(value)
    return {
        id: string(row.id),
        name: string(row.name),
        description: string(row.description),
        audit: parseRecordAudit(row.audit),
        version: integer(row.version),
        publishedVersion: integer(row.publishedVersion),
    }
}

export function modelError(error: unknown) {
    if (error instanceof HttpError) {
        if (error.status === 403) return '请检查数据访问权限和模型使用权限。'
        if (error.status === 409)
            return '提供商或管道已变更，请重新打开并选择模型。'
        if (error.status === 422)
            return '请检查模型是否可用，以及输入字段和内容长度是否符合要求。'
        if (error.status === 429) return '模型调用繁忙，请稍后再试。'
        if (error.status === 502)
            return '模型或数据源调用失败，请检查来源，并在系统管理中测试提供商连接。'
    }
    return flowError(error)
}

// 读取配置所需的上游结构，不触发真实数据查询或模型推理。
export async function upstreamFields(
    nodes: Rule[],
    input: string,
    signal: AbortSignal
) {
    return (await previewRules(nodes, input, false, signal)).fields
}

function position(value: unknown) {
    if (typeof value !== 'number' || !Number.isFinite(value))
        throw new Error('Invalid coordinate')
    return Math.round(value)
}

function parseExpression(
    value: unknown,
    depth = 1
): Schemas['FlowExpressionVO'] {
    if (depth > 10) throw new Error('表达式嵌套超过 10 层')
    const item = record(value)
    return {
        op: string(item.op),
        value: optional(item.value),
        args:
            item.args == null
                ? undefined
                : list(item.args, (arg) => parseExpression(arg, depth + 1)),
    }
}

export async function fetchModels(signal: AbortSignal) {
    const response = await requestJson(
        '/api/system/llm-provider/models',
        undefined,
        {
            signal,
        }
    )
    return list(response, (value) => {
        const row = record(value)
        return {
            id: string(row.id),
            name: string(row.name),
            models: list(row.models, string),
            version: integer(row.version),
        } satisfies Schemas['ModelChoiceVO']
    })
}

function parseRule(value: unknown): Rule {
    const row = record(value)
    const kind = string(row.kind)
    const label = optional(row.label)
    // 旧版来源节点把表名保存在 label 中；读取时拆为独立表名，未自定义时继续作为节点默认标题。
    const legacyTableLabel =
        kind === 'SOURCE' && row.tableLabel == null ? label : undefined
    const llm = row.llm == null ? undefined : record(row.llm)
    return {
        id: string(row.id),
        kind,
        llm: llm && {
            providerId: string(llm.providerId),
            version: integer(llm.version),
            model: string(llm.model),
            prompt: string(llm.prompt),
        },
        inputs: list(row.inputs, string),
        x: position(row.x),
        y: position(row.y),
        label: legacyTableLabel === undefined ? label : undefined,
        tableLabel: optional(row.tableLabel) ?? legacyTableLabel,
        sourceId: optional(row.sourceId),
        tableId: optional(row.tableId),
        fields: list(row.fields ?? [], string),
        keys: list(row.keys ?? [], string),
        field: optional(row.field),
        target: optional(row.target),
        operator: optional(row.operator),
        value: optional(row.value),
        other: optional(row.other),
        rightFields:
            row.rightFields == null ? undefined : list(row.rightFields, string),
        steps:
            row.steps == null
                ? undefined
                : list(row.steps, (value) => {
                      const step = record(value)
                      return {
                          kind: string(step.kind),
                          field: optional(step.field),
                          target: optional(step.target),
                          operator: optional(step.operator),
                          fields:
                              step.fields == null
                                  ? undefined
                                  : list(step.fields, string),
                          expression:
                              step.expression == null
                                  ? undefined
                                  : parseExpression(step.expression),
                      }
                  }),
        parameters:
            row.parameters == null
                ? undefined
                : list(row.parameters, (value) => {
                      const param = record(value)
                      return {
                          name: string(param.name),
                          type: string(param.type),
                          value: string(param.value),
                      }
                  }),
        mapping: list(row.mapping ?? [], (item) => {
            const pair = record(item)
            return { from: string(pair.from), to: string(pair.to) }
        }),
    }
}

function detail(value: unknown): Flow {
    return { ...summary(value), nodes: list(record(value).nodes, parseRule) }
}

function field(value: unknown): Field {
    const row = record(value)
    return {
        name: string(row.name),
        type: string(row.type),
        origin: string(row.origin),
    }
}

function preview(value: unknown): Preview {
    const row = record(value)
    return {
        fields: list(row.fields, field),
        rows: list(row.rows, (r) => list(r, nullableString)),
        beforeFields: list(row.beforeFields, field),
        beforeRows: list(row.beforeRows, (r) => list(r, nullableString)),
        hits: integer(row.hits),
        sql: string(row.sql),
        truncated: boolean(row.truncated),
        readAt: string(row.readAt),
        issues: list(row.issues, string),
    }
}

function issue(value: unknown): Issue {
    const row = record(value)
    return {
        id: string(row.id),
        release: integer(row.release),
        nodeId: string(row.nodeId),
        reason: string(row.reason),
        runId: string(row.runId),
        createdAt: string(row.createdAt),
        audit: parseRecordAudit(row.audit),
    }
}

async function fetchPage<T>(
    url: string,
    page: number,
    query: string,
    signal: AbortSignal,
    parse: (x: unknown) => T
) {
    const params = new URLSearchParams({
        page: String(page),
        pageSize: '20',
        query,
    })
    const response = await requestJson(url + '?' + params, undefined, {
        signal,
    })
    const row = record(response)
    return { items: list(row.items, parse), total: integer(row.total) }
}

export function fetchFlows(query: string, page: number, signal: AbortSignal) {
    return fetchPage(api + '/list', page, query, signal, summary)
}

export async function fetchFlow(
    id: string,
    signal: AbortSignal,
    release?: number
) {
    const response = await requestJson(
        path(id) + '/detail' + (release ? '?release=' + release : ''),
        undefined,
        { signal }
    )
    return detail(response)
}

export async function saveFlow({
    id,
    name,
    description,
    nodes,
    version,
}: Flow) {
    const body: Schemas['SaveFlowVO'] = {
        name: name.trim(),
        description,
        nodes,
        version,
    }
    const response = await requestJson(
        id ? path(id) + '/update' : api + '/create',
        body
    )
    return detail(response)
}

type Output = Pick<
    Schemas['DatasetSummaryVO'],
    'id' | 'name' | 'currentVersion' | 'outputId'
>

function output(value: unknown): Output {
    const row = record(value)
    return {
        id: string(row.id),
        name: string(row.name),
        currentVersion: integer(row.currentVersion),
        outputId: string(row.outputId),
    }
}

export async function checkDeployment(
    { id, version }: Flow,
    signal: AbortSignal
) {
    const body: Schemas['FlowVersionVO'] = { version }
    const outputs = await requestJson(path(id) + '/validate-deployment', body, {
        signal,
        timeoutMs: queryTimeout,
    })
    return list(outputs, (item) => {
        const target = record(item)
        return {
            nodeId: string(target.nodeId),
            name: string(target.name),
            fields: list(target.fields, field),
        }
    })
}

export async function deployFlow({ id, version }: Flow) {
    const body: Schemas['DatasetDeployVO'] = { flowId: id, version }
    const outputs = await requestJson('/api/dataset/definition/deploy', body, {
        timeoutMs: queryTimeout,
    })
    return list(outputs, output)
}

export async function fetchOutputs(id: string, signal: AbortSignal) {
    const url =
        '/api/dataset/definition/outputs?' + new URLSearchParams({ flowId: id })
    return list(await requestJson(url, undefined, { signal }), output)
}

export function deleteFlow({ id, version }: Summary) {
    return requestJson(path(id) + '/delete', {
        version,
    } satisfies Schemas['FlowVersionVO'])
}

export async function previewRules(
    nodes: Rule[],
    nodeId: string | undefined,
    execute: boolean,
    signal: AbortSignal
) {
    const body: Schemas['FlowPreviewRequestVO'] = { nodes, nodeId }
    const response = await requestJson(
        api + (execute ? '/preview' : '/compile'),
        body,
        {
            signal,
            timeoutMs: queryTimeout,
        }
    )
    return preview(response)
}

export async function previewRelease(
    id: string,
    release: number,
    signal: AbortSignal,
    outputId: string
) {
    const params = new URLSearchParams({ release: String(release), outputId })
    const response = await requestJson(
        path(id) + '/preview?' + params,
        {},
        { signal, timeoutMs: queryTimeout }
    )
    return preview(response)
}

export function fetchIssues(id: string, page: number, signal: AbortSignal) {
    return fetchPage(path(id) + '/issues', page, '', signal, issue)
}

type RawTable = Pick<
    Schemas['RawTableSummaryVO'],
    | 'id'
    | 'tableName'
    | 'schemaName'
    | 'sourceId'
    | 'sourceName'
    | 'sourceEnabled'
>
export function fetchTables(query: string, page: number, signal: AbortSignal) {
    return fetchPage(
        '/api/dataconnection/raw-table/list',
        page,
        query,
        signal,
        (value): RawTable => {
            const row = record(value)
            return {
                id: string(row.id),
                tableName: string(row.tableName),
                schemaName: string(row.schemaName),
                sourceId: string(row.sourceId),
                sourceName: string(row.sourceName),
                sourceEnabled: boolean(row.sourceEnabled),
            }
        }
    )
}

export async function fetchFields(
    source: string,
    table: string,
    signal: AbortSignal
) {
    const url =
        '/api/dataconnection/data-source/' +
        encodeURIComponent(source) +
        '/raw-tables/' +
        encodeURIComponent(table) +
        '/fields'
    const response = await requestJson(url, undefined, { signal })
    return list(response, (value) => {
        const row = record(value)
        return { name: string(row.name), type: string(row.type) }
    })
}

export function flowError(error: unknown) {
    if (error instanceof HttpError) {
        if (error.status === 422 || error.status === 400)
            return '规则校验失败，请检查输入连接、字段类型与参数。'
        if (error.status === 409)
            return '管道或输出已变更，请重新打开后检查名称和字段。'
        if (error.status === 404) return '管道或输入已失效，请刷新后重试。'
        if (error.status >= 500)
            return '暂时无法连接服务或数据源，请检查来源后重试。'
    }
    return failureMessage(error)
}

export const dateTime = new Intl.DateTimeFormat('zh-CN', {
    timeZone: 'Asia/Shanghai',
    dateStyle: 'medium',
    timeStyle: 'medium',
})
