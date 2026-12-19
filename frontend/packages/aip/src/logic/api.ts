import type { components } from '@ontoaxis/contract/management'
import {
    boolean,
    integer,
    list,
    parseRecordAudit,
    record,
    requestJson,
    string,
} from '@ontoaxis/web'
type Schema = components['schemas']
export type Summary = Schema['AiLogicSummaryVO']
export type Detail = Schema['AiLogicDetailVO']
export type Definition = Schema['AiLogicDefinitionVO']
export type Block = Schema['AiLogicBlockVO']
export type Result = Schema['AiLogicResultVO']
export type Edit = Schema['AiLogicEditVO']
export type Execution = Schema['AiLogicRunVO']
export const path = '/aip/logic'
const base = '/api/aip/logic'
export const url = (id: string) => base + '/' + encodeURIComponent(id)
export const kinds = {
    LLM: '使用模型',
    AGENT: '助手函数',
    WIKI: '检索知识',
    FUNCTION: '执行函数',
    VARIABLE: '创建变量',
    CONDITION: '条件选择',
    ACTION: '应用动作',
    OBJECT_READ: '读取对象属性',
}
export const outputs = {
    STRING: '文本',
    NUMBER: '数值',
    BOOLEAN: '布尔值',
    JSON: 'JSON',
    EDITS: '本体编辑',
}
export const effects: Record<string, string> = {
    CREATE: '创建对象',
    EDIT: '修改对象',
    DELETE: '删除对象',
    LINK: '建立关联',
    UNLINK: '解除关联',
}
function fields(values: unknown) {
    return Object.fromEntries(
        Object.entries(record(values)).map(([key, v]) => [key, string(v)])
    )
}
function edit(value: unknown): Edit {
    const r = record(value)
    const effect = string(r.effect)
    if (!Object.hasOwn(effects, effect))
        throw new Error('Unknown ontology edit')
    return {
        effect: effect as keyof typeof effects,
        block: string(r.block),
        actionId: string(r.actionId),
        actionName: string(r.actionName),
        objectId: string(r.objectId),
        targetId: string(r.targetId),
        linkId: string(r.linkId),
        before: fields(r.before),
        after: fields(r.after),
    }
}
function summary(value: unknown): Summary {
    const r = record(value),
        audit = parseRecordAudit(r.audit)
    if (!audit) throw new Error('Missing audit')
    return {
        id: string(r.id),
        name: string(r.name),
        description: string(r.description),
        note: string(r.note),
        version: integer(r.version),
        release: integer(r.release),
        published: boolean(r.published),
        audit,
    }
}
function block(value: unknown): Block {
    const r = record(value),
        kind = string(r.kind)
    if (!Object.hasOwn(kinds, kind)) throw new Error('Unknown block')
    return {
        name: string(r.name),
        kind: kind as keyof typeof kinds,
        resourceId: string(r.resourceId),
        model: string(r.model),
        prompt: string(r.prompt),
        version: integer(r.version),
        bindings: fields(r.bindings),
        ...(r.sets == null
            ? {}
            : {
                  sets: Object.fromEntries(
                      Object.entries(record(r.sets)).map(([name, value]) => {
                          const set = record(value)
                          return [
                              name,
                              {
                                  id: string(set.id),
                                  version: integer(set.version),
                              },
                          ]
                      })
                  ),
              }),
    }
}
function detail(value: unknown): Detail {
    const data = record(value),
        d = record(data.definition),
        type = string(d.outputType)
    if (!Object.hasOwn(outputs, type)) throw new Error('Unknown output')
    return {
        summary: summary(data.summary),
        definition: {
            name: string(d.name),
            description: string(d.description),
            inputs: list(d.inputs, string),
            blocks: list(d.blocks, block),
            output: string(d.output),
            outputType: type as keyof typeof outputs,
        },
    }
}
export async function listFunctions(
    keyword: string,
    page: number,
    signal: AbortSignal,
    id = '',
    publishedOnly = false
) {
    const params = new URLSearchParams({ page: String(page), pageSize: '20' })
    if (publishedOnly) params.set('publishedOnly', 'true')
    if (!id) params.set('keyword', keyword)
    const endpoint = id ? url(id) + '/versions' : base + '/list'
    const response = await requestJson(endpoint + '?' + params, undefined, {
        signal,
    })
    const data = record(response)
    return { items: list(data.items, summary), total: integer(data.total) }
}
export async function readFunction(
    id: string,
    version: number,
    signal: AbortSignal
) {
    const response = await requestJson(
        url(id) + '/detail?version=' + version,
        undefined,
        {
            signal,
        }
    )
    const data = detail(response)
    if (data.summary.id !== id || (version && data.summary.version !== version))
        throw new Error('Version mismatch')
    return data
}
export async function createFunction(name: string, description: string) {
    const definition: Definition = {
        name,
        description,
        inputs: [],
        blocks: [],
        output: '',
        outputType: 'STRING',
    }
    const response = await requestJson(base + '/create', {
        definition,
        note: '',
    } satisfies Schema['AiLogicCreateVO'])
    return detail(response)
}
export async function saveFunction(
    row: Summary,
    definition: Definition,
    note: string
) {
    const response = await requestJson(url(row.id) + '/update', {
        version: row.version,
        definition,
        note,
    } satisfies Schema['AiLogicUpdateVO'])
    return detail(response)
}
export async function publishFunction(row: Summary) {
    const response = await requestJson(url(row.id) + '/publish', {
        version: row.version,
    } satisfies Schema['AiLogicVersionVO'])
    return detail(response)
}
export function deleteFunction(row: Summary) {
    return requestJson(url(row.id) + '/delete', {
        version: row.version,
    } satisfies Schema['AiLogicVersionVO'])
}
export async function execute(
    id: string,
    body: Execution,
    signal: AbortSignal
): Promise<Result> {
    const response = await requestJson(url(id) + '/run', body, {
        signal,
        timeoutMs: 240000,
    })
    const r = record(response)
    return {
        requestId: string(r.requestId ?? body.requestId),
        value: string(r.value),
        edits: list(r.edits ?? [], edit),
        commitToken: string(r.commitToken ?? ''),
        steps: list(r.steps, (v) => {
            const s = record(v),
                kind = string(s.kind)
            if (!Object.hasOwn(kinds, kind)) throw new Error('Unknown step')
            return {
                name: string(s.name),
                kind: kind as keyof typeof kinds,
                value: string(s.value),
                elapsedMs: integer(s.elapsedMs),
            }
        }),
    }
}

export async function commitEdits(id: string, body: Schema['AiLogicCommitVO']) {
    return list(await requestJson(url(id) + '/commit', body), edit)
}

export type RunSummary = Schema['AiLogicRunSummaryVO']
export async function runHistory(
    id: string,
    page: number,
    signal: AbortSignal
) {
    const response = await requestJson(
        url(id) + '/runs?page=' + page + '&pageSize=20',
        undefined,
        { signal }
    )
    const data = record(response)
    return {
        total: integer(data.total),
        items: list(data.items, (raw): RunSummary => {
            const r = record(raw),
                audit = parseRecordAudit(r.audit)
            if (!audit) throw new Error('Missing audit')
            return {
                audit,
                requestId: string(r.requestId),
                release: integer(r.release),
                elapsedMs: integer(r.elapsedMs),
                errorCode: string(r.errorCode),
                status: string(r.status),
            }
        }),
    }
}
