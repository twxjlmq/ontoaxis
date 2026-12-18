import type { components } from '@ontoaxis/contract/management'
import {
    requestJson,
    list,
    integer,
    boolean,
    record,
    string,
    parseRecordAudit,
    failureMessage,
    HttpError,
} from '@ontoaxis/web'

type Schema = components['schemas']
export type Summary = Schema['AutomationSummaryVO']
type RawDefinition = Schema['AutomationDefinitionVO']
export type Detail = Omit<Schema['AutomationDetailVO'], 'definition'> & {
    definition: Definition
}
export type Definition = RawDefinition &
    Required<Pick<RawDefinition, 'cooldownSeconds' | 'steps'>>
export type Schedule = Schema['AutomationScheduleVO']
export type Step = Schema['AutomationStepVO']
export type Preview = Schema['AutomationPreviewVO']
export type Run = Schema['AutomationRunVO']
export const path = '/automation/rules'
const base = '/api/automation/rule'
const endpoint = (id: string) => base + '/' + encodeURIComponent(id)

export const sources = {
    OBJECT: '对象类型',
    DATASET: '数据集',
    OBJECT_SET: '对象集合',
    TIME: '定时触发',
}
export const frequencies = {
    INTERVAL: '固定间隔',
    DAILY: '每天',
    WEEKLY: '每周',
}
export const missedModes = {
    LATEST: '补执行最近一次',
    SKIP: '跳过错过的时间点',
}
export const effectNames = {
    FUNCTION: '运行 Logic 函数',
    ACTION: '提交动作',
    NOTIFY: '发送站内通知',
    APPROVAL: '请求审批',
}
export const effectIcons = {
    FUNCTION: 'lucide:square-function',
    ACTION: 'lucide:zap',
    NOTIFY: 'lucide:bell',
    APPROVAL: 'lucide:user-check',
}
export const events = {
    ANY: '任何对象变更',
    CREATE: '创建对象',
    UPDATE: '更新对象',
    DELETE: '删除对象',
    MISSING: '标记待删除',
    RESTORE: '恢复对象',
    PUBLISH: '发布数据集版本',
    TIME: '定时触发',
    OBJECT_SET: '评估对象集合',
}
export const comparisons = {
    EQ: '等于',
    NE: '不等于',
    GT: '大于',
    GTE: '大于或等于',
    LT: '小于',
    LTE: '小于或等于',
}
export const operators = { ALWAYS: '不附加条件', ...comparisons }
export const modes = { EVERY: '每次满足条件', ENTER: '从不满足变为满足' }
export const states = {
    QUEUED: '已排队',
    RUNNING: '执行中',
    SUCCEEDED: '成功',
    SKIPPED: '已跳过',
    PENDING: '等待审批',
    RETRY: '等待重试',
    DEAD: '死信',
}
export const steps = {
    NONE: '未配置',
    READY: '待执行',
    SUCCEEDED: '成功',
    FAILED: '失败',
    PENDING: '等待审批',
    SENT: '已发送',
    SKIPPED: '已跳过',
    REJECTED: '已拒绝',
}
export const actions = {
    CREATE: '创建对象',
    EDIT: '修改对象',
    DELETE: '删除对象',
}
export function message(e: unknown) {
    if (e instanceof HttpError) {
        if (e.status === 409) return '版本或运行状态已变化，请重新打开后核对。'
        if (e.status === 422)
            return '请核对触发条件、对象属性、版本与必填参数。'
        if (e.status === 404) return '未找到可访问的资源或对应版本。'
    }
    return failureMessage(e)
}
function choice<T extends string>(
    options: Record<T, string>,
    value: unknown
): T {
    const key = string(value)
    if (!Object.hasOwn(options, key)) throw new Error('Invalid option')
    return key as T
}
function audit(v: unknown) {
    const parsed = parseRecordAudit(v)
    if (!parsed) throw new Error('Missing audit')
    return parsed
}
function summary(v: unknown): Summary {
    const r = record(v)
    return {
        id: string(r.id),
        name: string(r.name),
        description: string(r.description),
        owner: string(r.owner),
        version: integer(r.version),
        release: integer(r.release),
        changed: boolean(r.changed),
        enabled: boolean(r.enabled),
        audit: audit(r.audit),
    }
}
function bindings(value: unknown) {
    return Object.fromEntries(
        Object.entries(record(value)).map(([key, v]) => [key, string(v)])
    )
}
function schedule(value: unknown): Schedule | undefined {
    if (value == null) return undefined
    const r = record(value)
    return {
        frequency: choice(frequencies, r.frequency),
        minutes: integer(r.minutes),
        time: string(r.time),
        weekday: integer(r.weekday),
        zone: string(r.zone),
        missed: choice(missedModes, r.missed),
        thresholdOperator: choice(comparisons, r.thresholdOperator),
        threshold: integer(r.threshold),
    }
}
function effect(value: unknown): Step {
    const r = record(value)
    return {
        key: string(r.key),
        name: string(r.name),
        kind: choice(effectNames, r.kind),
        refId: string(r.refId),
        version: integer(r.version),
        bindings: bindings(r.bindings),
        requireTrue: boolean(r.requireTrue),
        text: string(r.text),
        reviewers: list(r.reviewers, string),
        condition: string(r.condition),
        expected: string(r.expected),
    }
}
function detail(v: unknown): Detail {
    const row = record(v),
        d = record(row.definition)
    return {
        summary: summary(row.summary),
        definition: {
            name: string(d.name),
            description: string(d.description),
            triggerType: choice(sources, d.triggerType),
            sourceId: string(d.sourceId),
            eventKind: choice(events, d.eventKind),
            matchMode: choice(modes, d.matchMode),
            field: string(d.field),
            operator: choice(operators, d.operator),
            expected: string(d.expected),
            functionId: string(d.functionId),
            functionRelease: integer(d.functionRelease),
            inputs: bindings(d.inputs),
            requireTrue: boolean(d.requireTrue),
            actionId: string(d.actionId),
            actionVersion: integer(d.actionVersion),
            parameters: bindings(d.parameters),
            notification: string(d.notification),
            schedule: schedule(d.schedule),
            cooldownSeconds: integer(d.cooldownSeconds ?? 0),
            steps: list(d.steps ?? [], effect),
        },
    }
}
function run(v: unknown): Run {
    const r = record(v)
    return {
        id: string(r.id),
        ruleId: string(r.ruleId),
        release: integer(r.release),
        eventId: string(r.eventId),
        eventVersion: integer(r.eventVersion),
        kind: choice(events, r.kind),
        status: choice(states, r.status),
        message: string(r.message),
        attempts: integer(r.attempts),
        functionStatus: choice(steps, r.functionStatus),
        actionStatus: choice(steps, r.actionStatus),
        notificationStatus: choice(steps, r.notificationStatus),
        steps: list(r.steps ?? [], (value) => {
            const item = record(value)
            return {
                position: integer(item.position),
                name: string(item.name),
                kind: choice(effectNames, item.kind),
                status: choice(steps, item.status),
                message: string(item.message),
            }
        }),
        audit: audit(r.audit),
    }
}
async function paged<T>(
    url: string,
    filters: Record<string, string>,
    page: number,
    signal: AbortSignal,
    parse: (v: unknown) => T
) {
    const params = new URLSearchParams({
        ...filters,
        page: String(page),
        pageSize: '20',
    })
    const r = record(
        await requestJson(url + '?' + params, undefined, { signal })
    )
    return { items: list(r.items, parse), total: integer(r.total) }
}
export function fetchRules(
    query: string,
    status: string,
    page: number,
    signal: AbortSignal
) {
    return paged(
        base + '/list',
        { query, ...(status ? { status } : {}) },
        page,
        signal,
        summary
    )
}
export function fetchRuns(
    id: string,
    status: string,
    page: number,
    signal: AbortSignal
) {
    return paged(endpoint(id) + '/runs', { status }, page, signal, run)
}
export async function fetchRule(
    id: string,
    release: number,
    signal: AbortSignal
) {
    return detail(
        await requestJson(
            endpoint(id) + '/detail?release=' + release,
            undefined,
            { signal }
        )
    )
}
export async function saveRule(definition: Definition, row?: Summary) {
    return detail(
        await requestJson(
            row ? endpoint(row.id) + '/update' : base + '/create',
            {
                version: row?.version ?? 0,
                definition,
            } satisfies Schema['AutomationWriteVO']
        )
    )
}
export async function setEnabled(row: Summary, enable: boolean) {
    return detail(
        await requestJson(
            endpoint(row.id) + (enable ? '/publish' : '/disable'),
            { version: row.version } satisfies Schema['AutomationVersionVO']
        )
    )
}
export function deleteRule(row: Summary) {
    return requestJson(endpoint(row.id) + '/delete', {
        version: row.version,
    } satisfies Schema['AutomationVersionVO'])
}
export async function retryRun(row: Run) {
    return run(
        await requestJson(
            endpoint(row.ruleId) +
                '/runs/' +
                encodeURIComponent(row.id) +
                '/retry',
            {}
        )
    )
}
export async function previewRule(row: Summary): Promise<Preview> {
    const r = record(
        await requestJson(endpoint(row.id) + '/preview', {
            version: row.version,
        } satisfies Schema['AutomationVersionVO'])
    )
    return {
        matched: boolean(r.matched),
        message: string(r.message),
        kind: string(r.kind),
        eventId: string(r.eventId),
        eventVersion: integer(r.eventVersion),
        result: string(r.result),
    }
}

const catalogs = {
    OBJECT: '/api/object/type',
    DATASET: '/api/dataset/definition',
    FUNCTION: '/api/logic/function',
    ACTION: '/api/object/action',
}
export type Catalog = keyof typeof catalogs
export function fetchOptions(
    kind: Catalog,
    query: string,
    page: number,
    signal: AbortSignal
) {
    return paged(
        catalogs[kind] + '/list',
        kind === 'ACTION' ? { q: query } : { query },
        page,
        signal,
        (v) => {
            const r = record(v)
            if (kind === 'ACTION') {
                const d = record(r.definition)
                return {
                    id: string(r.id),
                    name: string(d.name),
                    version: integer(r.version),
                    disabled:
                        !Object.hasOwn(actions, string(d.effect)) ||
                        d.status === 'DEPRECATED',
                    label:
                        string(d.name) +
                        ' · ' +
                        string(r.typeName) +
                        ' · V' +
                        integer(r.version),
                }
            }
            const version = integer(
                kind === 'OBJECT'
                    ? r.publishedVersion
                    : kind === 'DATASET'
                      ? r.currentVersion
                      : r.release
            )
            return {
                id: string(r.id),
                name: string(r.name),
                version,
                disabled: !version || r.visibility === 'HIDDEN',
                label:
                    string(r.name) +
                    (kind === 'DATASET' ? '' : ' · ' + string(r.code)) +
                    (version ? ' · V' + version : ' · 未发布'),
            }
        }
    )
}
export type Option = Awaited<ReturnType<typeof fetchOptions>>['items'][number]
async function read(
    kind: Catalog,
    id: string,
    version: number,
    signal: AbortSignal
) {
    const versionKey = kind === 'DATASET' ? 'revision' : 'release'
    return record(
        await requestJson(
            catalogs[kind] +
                '/' +
                encodeURIComponent(id) +
                '/detail?' +
                versionKey +
                '=' +
                version,
            undefined,
            { signal }
        )
    )
}
export async function fetchSource(
    kind: 'OBJECT' | 'DATASET',
    id: string,
    signal: AbortSignal
) {
    const r = await read(kind, id, 0, signal)
    if (kind === 'DATASET')
        return { name: string(record(r.summary).name), fields: [] }
    const row = record(r.summary)
    const release = integer(row.publishedVersion)
    if (!release) throw new Error('Object type not published')
    const visible = new Set(
        list(record(r.definition).properties, record)
            .filter((p) => p.display !== 'HIDDEN')
            .map((p) => string(p.code))
    )
    const latest = await read(kind, id, release, signal)
    return {
        name: string(record(latest.summary).name),
        fields: list(record(latest.definition).properties, record)
            .filter(
                (p) => p.display !== 'HIDDEN' && visible.has(string(p.code))
            )
            .map((v) => {
                const p = record(v)
                return {
                    code: string(p.code),
                    name: string(p.name),
                    type: string(p.type),
                    options: list(p.options ?? [], string),
                }
            }),
    }
}
export async function fetchFunction(
    id: string,
    version: number,
    signal: AbortSignal
) {
    const [r, current] = await Promise.all([
        read('FUNCTION', id, version, signal),
        read('FUNCTION', id, 0, signal),
    ])
    const d = record(r.definition)

    return {
        latest: integer(record(current.summary).release),
        name: string(d.name),
        output: string(d.outputType),
        inputs: list(d.inputs, (v) => {
            const p = record(v)
            return {
                code: string(p.name),
                name: string(p.name),
                type: string(p.type),
                required: true,
            }
        }),
    }
}
export async function fetchAction(
    id: string,
    version: number,
    signal: AbortSignal
) {
    const r = await read('ACTION', id, version, signal),
        d = record(r.definition)
    const typeId = string(d.typeId)
    const required = list(d.required, string),
        defaults = bindings(d.defaults)
    const [type, current] = await Promise.all([
        fetchSource('OBJECT', typeId, signal),
        read('ACTION', id, 0, signal),
    ])
    return {
        latest: integer(current.version),
        name: string(d.name),
        typeName: string(r.typeName),
        typeId,
        effect: choice(actions, d.effect),
        review: !!string(d.reviewer),
        parameters: list(d.parameters, string).map((code) => {
            const p = type.fields.find((f) => f.code === code)
            return {
                code,
                name: p?.name ?? code,
                type: p?.type ?? '',
                required: required.includes(code) && !defaults[code]?.trim(),
            }
        }),
    }
}
export async function fetchReviewers(
    q: string,
    signal: AbortSignal
): Promise<Schema['ReviewerVO'][]> {
    return list(
        await requestJson(
            '/api/automation/approval/reviewers?' + new URLSearchParams({ q }),
            undefined,
            { signal }
        ),
        (value) => {
            const r = record(value)
            return { name: string(r.name), subject: string(r.subject) }
        }
    )
}
