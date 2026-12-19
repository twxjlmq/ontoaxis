import type { components } from '@ontoaxis/contract/management'
import {
    integer,
    list,
    record,
    requestJson,
    string,
    parseRecordAudit,
} from '@ontoaxis/web'
import { statuses } from '../types/rules'

type Schema = components['schemas']
export type Action = Schema['ActionTypeVO']
export type Definition = Schema['ActionDefinitionVO']
export type Request = Schema['ActionRequestVO']
export type Result = Schema['ActionResultVO']
export type Run = Schema['ActionRunVO']
export const path = '/object/actions'
const base = '/api/object/action'
const endpoint = (id: string) => base + '/' + encodeURIComponent(id)
export const effects: Record<Definition['effect'], string> = {
    CREATE: '创建对象',
    EDIT: '修改对象',
    DELETE: '删除对象',
    LINK: '建立关联',
    UNLINK: '解除关联',
}
export const outcomes: Record<Run['status'], string> = {
    SUCCEEDED: '已执行',
    FAILED: '执行失败',
    PENDING: '等待审批或执行',
    REJECTED: '审批拒绝',
}
function choice<T extends string>(
    allowed: Record<T, string>,
    value: unknown
): T {
    if (typeof value !== 'string' || !Object.hasOwn(allowed, value))
        throw new Error('Invalid action state')
    return value as T
}
function values(value: unknown) {
    return Object.fromEntries(
        Object.entries(record(value)).map(([k, v]) => [k, string(v)])
    )
}
function audit(value: unknown) {
    const a = parseRecordAudit(value)
    if (!a) throw new Error('Missing action audit')
    return a
}
function parseAction(value: unknown): Action {
    const r = record(value),
        d = record(r.definition)
    return {
        id: string(r.id),
        version: integer(r.version),
        typeName: string(r.typeName),
        targetTypeId:
            r.targetTypeId == null ? undefined : string(r.targetTypeId),
        forwardName: r.forwardName == null ? undefined : string(r.forwardName),
        audit: audit(r.audit),
        definition: {
            name: string(d.name),
            code: string(d.code),
            description: string(d.description),
            status: choice(statuses, d.status),
            typeId: string(d.typeId),
            effect: choice(effects, d.effect),
            linkTypeId: string(d.linkTypeId),
            parameters: list(d.parameters, string),
            required: list(d.required, string),
            defaults: values(d.defaults),
            conditionField: string(d.conditionField),
            conditionValue: string(d.conditionValue),
            reviewer: string(d.reviewer),
        },
    }
}
export function parseResult(value: unknown): Result {
    const r = record(value)
    return {
        objectId: string(r.objectId),
        objectVersion: integer(r.objectVersion),
        linkId: string(r.linkId),
        before: values(r.before),
        after: values(r.after),
    }
}
export function parseRun(value: unknown): Run {
    const r = record(value)
    return {
        id: string(r.id),
        actionId: string(r.actionId),
        name: string(r.name),
        version: integer(r.version),
        status: choice(outcomes, r.status),
        message: string(r.message),
        result: r.result == null ? undefined : parseResult(r.result),
        audit: audit(r.audit),
    }
}
async function paged<T>(
    route: string,
    params: Record<string, string>,
    page: number,
    signal: AbortSignal,
    parse: (v: unknown) => T
) {
    const search = new URLSearchParams({
        ...params,
        page: String(page),
        pageSize: '20',
    })
    const response = await requestJson(base + route + '?' + search, undefined, {
        signal,
    })
    const r = record(response)
    return { items: list(r.items, parse), total: integer(r.total) }
}
export function fetchActions(
    q: string,
    page: number,
    signal: AbortSignal,
    typeId = ''
) {
    return paged(
        '/list',
        { q, ...(typeId ? { typeId } : {}) },
        page,
        signal,
        parseAction
    )
}
export async function fetchAction(
    id: string,
    release: number,
    signal: AbortSignal
) {
    const response = await requestJson(
        endpoint(id) + '/detail?release=' + release,
        undefined,
        { signal }
    )
    return parseAction(response)
}
/** 调用方只能使用可提交的动作，管理接口仅供模型维护。 */
export function fetchAvailableActions(
    q: string,
    page: number,
    signal: AbortSignal,
    typeId = ''
) {
    return paged(
        '/available',
        { q, ...(typeId ? { typeId } : {}) },
        page,
        signal,
        parseAction
    )
}
export async function fetchAvailableAction(
    id: string,
    release: number,
    signal: AbortSignal
) {
    const response = await requestJson(
        endpoint(id) + '/available?release=' + release,
        undefined,
        { signal }
    )
    return parseAction(response)
}
export async function saveAction(
    id: string,
    body: Schema['ActionTypeWriteVO']
) {
    const response = await requestJson(
        id ? endpoint(id) + '/update' : base + '/create',
        body
    )
    return parseAction(response)
}
export function deleteAction(action: Action) {
    return requestJson(endpoint(action.id) + '/delete', {
        version: action.version,
    })
}
export async function preview(id: string, body: Request) {
    const response = await requestJson(endpoint(id) + '/preview', body)
    return parseResult(response)
}
export async function execute(id: string, body: Request) {
    return parseRun(await requestJson(endpoint(id) + '/execute', body))
}
export function fetchRuns(
    filters: { actionId?: string; objectId?: string },
    page: number,
    signal: AbortSignal
) {
    return paged('/runs', filters, page, signal, parseRun)
}
export async function fetchRun(id: string) {
    const response = await requestJson(base + '/runs/' + encodeURIComponent(id))
    return parseRun(response)
}
export async function fetchReviewers(q: string, signal: AbortSignal) {
    const response = await requestJson(
        '/api/automation/action-review/reviewers?' + new URLSearchParams({ q }),
        undefined,
        { signal }
    )
    return list(response, (v) => {
        const r = record(v)
        return { subject: string(r.subject), name: string(r.name) }
    })
}
