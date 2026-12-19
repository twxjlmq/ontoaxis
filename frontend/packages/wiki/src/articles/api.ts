import type { components } from '@ontoaxis/contract/management'
import {
    requestJson,
    boolean,
    record,
    string,
    integer,
    list,
    parseRecordAudit,
} from '@ontoaxis/web'

type Schema = components['schemas']
export type Summary = Schema['WikiSummaryVO']
export type Detail = Schema['WikiDetailVO']
export type Definition = Schema['WikiDefinitionVO']
export type Reference = Schema['WikiReferenceVO']
export type SourceInput = Schema['WikiSourceVO']
export type Candidate = Schema['WikiCandidateVO']
export type ModelReader = (signal: AbortSignal) => Promise<
    {
        key: string
        providerId: string
        providerVersion: number
        model: string
        label: string
    }[]
>
export const originNames = {
    TEXT: '粘贴资料',
    CHAT: '会话答复',
    ACTION: '动作执行',
    LOGIC: '函数执行',
}
export const categories = {
    TERM: '业务术语',
    METRIC: '指标口径',
    RULE: '规则解释',
    FAQ: '常见问题',
    GUIDE: '操作指引',
    CASE: '处理案例',
}
export const statuses = {
    DRAFT: '草稿',
    PENDING: '待审核',
    PUBLISHED: '已发布',
    RETIRED: '已废止',
}
export const resources = {
    OBJECT: '对象类型',
    PROPERTY: '对象属性',
    LINK: '关联类型',
    ACTION: '动作类型',
    FUNCTION: 'Logic 函数',
}
export const transitions = {
    submit: '提交审核',
    reject: '驳回',
    publish: '审核发布',
    retire: '废止',
    delete: '删除',
}
export const path = '/wiki/articles'
const base = '/api/wiki/article'
const url = (id: string) => base + '/' + encodeURIComponent(id)

function option<T extends string>(
    choices: Record<T, string>,
    value: unknown
): T {
    if (typeof value !== 'string' || !Object.hasOwn(choices, value))
        throw new Error('Invalid wiki option')
    return value as T
}
type Kind = keyof typeof resources
const catalog = {
    OBJECT: '/api/object/type',
    PROPERTY: '/api/object/type',
    FUNCTION: '/api/logic/function',
    LINK: '/api/object/link',
    ACTION: '/api/object/action',
}
function describe(kind: Kind, row: Record<string, unknown>) {
    const info =
        kind === 'ACTION' || kind === 'LINK' ? record(row.definition) : row
    const published =
        kind === 'OBJECT' || kind === 'PROPERTY'
            ? integer(row.publishedVersion)
            : kind === 'FUNCTION'
              ? integer(row.release)
              : integer(row.version)
    return {
        id: string(row.id),
        label:
            string(kind === 'LINK' ? info.forwardName : info.name) +
            ' · ' +
            string(info.code),
        published,
    }
}

export function findResources(
    kind: Kind,
    query: string,
    page: number,
    signal: AbortSignal
) {
    return fetchPage(
        catalog[kind] + '/list',
        kind === 'ACTION' ? { q: query } : { query },
        page,
        (value) => describe(kind, record(value)),
        signal
    )
}

export async function fetchResource(
    kind: Kind,
    id: string,
    signal: AbortSignal
) {
    const endpoint =
        catalog[kind] + '/' + encodeURIComponent(id) + '/detail?release='
    const response = await requestJson(endpoint + 0, undefined, { signal })
    const data = record(response)
    const title = describe(
        kind,
        kind === 'ACTION' || kind === 'LINK' ? data : record(data.summary)
    )
    const current =
        kind === 'ACTION' || kind === 'LINK' || !title.published
            ? data
            : record(
                  await requestJson(endpoint + title.published, undefined, {
                      signal,
                  })
              )
    const def = record(current.definition)
    const visible = new Set(
        kind === 'PROPERTY'
            ? list(record(data.definition).properties, (value) => {
                  const property = record(value)
                  return property.display === 'HIDDEN'
                      ? ''
                      : string(property.code)
              })
            : []
    )
    const fields =
        kind === 'PROPERTY'
            ? list(def.properties, (value) => {
                  const p = record(value)
                  return {
                      code: string(p.code),
                      name: string(p.name),
                      display: string(p.display),
                  }
              }).filter((p) => p.display !== 'HIDDEN' && visible.has(p.code))
            : []
    return { ...title, fields, description: string(def.description ?? '') }
}
function summary(value: unknown): Summary {
    const row = record(value)
    const audit = parseRecordAudit(row.audit)
    if (!audit) throw new Error('Missing wiki audit')
    return {
        id: string(row.id),
        title: string(row.title),
        topic: string(row.topic),
        category: option(categories, row.category),
        status: option(statuses, row.status),
        comment: string(row.comment),
        version: integer(row.version),
        release: integer(row.release),
        audit,
    }
}
function detail(value: unknown): Detail {
    const row = record(value)
    const d = record(row.definition)
    const origin = row.origin == null ? undefined : record(row.origin)
    return {
        summary: summary(row.summary),
        origin: origin
            ? {
                  kind: option(originNames, origin.kind),
                  sourceId: string(origin.sourceId),
                  sourceVersion: integer(origin.sourceVersion),
                  batchId: string(origin.batchId),
                  model: string(origin.model),
                  providerVersion: integer(origin.providerVersion),
                  promptVersion: integer(origin.promptVersion),
                  createdAt: string(origin.createdAt),
              }
            : undefined,
        definition: {
            title: string(d.title),
            topic: string(d.topic),
            category: option(categories, d.category),
            body: string(d.body),
            scope: string(d.scope),
            source: string(d.source),
            aliases: list(d.aliases, string),
            validFrom: string(d.validFrom),
            validUntil: string(d.validUntil),
            references: list(d.references, (v) => {
                const r = record(v)
                return {
                    kind: option(resources, r.kind),
                    refId: string(r.refId),
                    property: string(r.property),
                }
            }),
        },
    }
}
async function fetchPage<T>(
    endpoint: string,
    filters: Record<string, string>,
    page: number,
    parse: (value: unknown) => T,
    signal: AbortSignal
) {
    const params = new URLSearchParams({
        page: String(page),
        pageSize: '20',
        ...filters,
    })
    const response = await requestJson(endpoint + '?' + params, undefined, {
        signal,
    })
    const data = record(response)
    return { items: list(data.items, parse), total: integer(data.total) }
}
export function fetchArticles(
    filters: Record<string, string>,
    page: number,
    signal: AbortSignal
) {
    return fetchPage(base + '/list', filters, page, summary, signal)
}
export async function fetchTopics(signal: AbortSignal) {
    const response = await requestJson(base + '/topics', undefined, { signal })
    return list(response, string)
}
/** 同名结果优先排序。工作版本改名后，生效版本仍可能保留原标题。 */
export async function findSameTitle(
    title: string,
    excludeId: string,
    signal: AbortSignal
) {
    const q = title.trim()
    for (const published of [false, true]) {
        const page = await fetchArticles(
            {
                q,
                published: String(published),
                ...(!published && excludeId ? { status: 'PENDING' } : {}),
            },
            1,
            signal
        )
        const match = page.items.find(
            (row) =>
                row.id !== excludeId &&
                (published ||
                    (excludeId
                        ? row.status === 'PENDING'
                        : row.status !== 'RETIRED')) &&
                row.title.trim().toLowerCase() === q.toLowerCase()
        )
        if (match) {
            const release = published ? match.release : 0
            const article = await fetchArticle(match.id, release, signal)
            if (
                article.definition.title.trim().toLowerCase() ===
                q.toLowerCase()
            )
                return { article, release }
        }
    }
}
export async function previewSource(body: SourceInput, signal: AbortSignal) {
    const data = record(await requestJson(base + '/source', body, { signal }))
    return { excerpt: string(data.excerpt), version: integer(data.version) }
}
export async function createCandidate(body: Candidate, signal: AbortSignal) {
    const response = await requestJson(base + '/candidate', body, { signal })
    const data = record(response)
    return { article: detail(data.article), duplicate: boolean(data.duplicate) }
}
export function fetchHistory(id: string, page: number, signal: AbortSignal) {
    return fetchPage(url(id) + '/history', {}, page, summary, signal)
}
export async function fetchArticle(
    id: string,
    release: number,
    signal: AbortSignal
) {
    const response = await requestJson(
        url(id) + '/detail?release=' + release,
        undefined,
        {
            signal,
        }
    )
    return detail(response)
}
export async function saveArticle(definition: Definition, current?: Summary) {
    const response = await requestJson(
        current ? url(current.id) + '/update' : base + '/create',
        {
            version: current?.version ?? 0,
            definition,
        } satisfies Schema['WikiWriteVO']
    )
    return detail(response)
}
export async function changeArticle(
    current: Summary,
    action: keyof typeof transitions,
    comment: string
) {
    const value = await requestJson(url(current.id) + '/' + action, {
        version: current.version,
        comment,
    } satisfies Schema['WikiVersionVO'])
    if (action !== 'delete') return detail(value)
}

const retrieval = '/api/wiki/retrieval/'
export type Hit = Schema['WikiHitVO']
export async function searchKnowledge(
    body: Schema['WikiRetrievalVO'],
    signal: AbortSignal
) {
    const response = await requestJson(retrieval + 'search', body, { signal })
    return list(response, (value): Hit => {
        const row = record(value)
        return {
            id: string(row.id),
            release: integer(row.release),
            title: string(row.title),
            excerpt: string(row.excerpt),
            keywordRank: integer(row.keywordRank),
            vectorRank: integer(row.vectorRank),
            chunk: integer(row.chunk),
            page: integer(row.page),
            start: integer(row.start),
            end: integer(row.end),
        }
    })
}
export async function indexKnowledge(
    id: string,
    body: Schema['WikiIndexVO'],
    signal: AbortSignal
) {
    const response = await requestJson(
        retrieval + encodeURIComponent(id) + '/index',
        body,
        {
            signal,
            timeoutMs: 240000,
        }
    )
    return boolean(response)
}
export async function compareKnowledge(
    body: Schema['WikiCompareVO'],
    signal: AbortSignal
) {
    const response = await requestJson(retrieval + 'compare', body, { signal })
    return string(response)
}
