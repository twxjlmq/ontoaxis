import type { components } from '@ontoaxis/contract/management'
import {
    integer,
    string,
    list,
    boolean,
    record,
    requestJson,
    parseRecordAudit,
    parseDirectoryUser,
} from '@ontoaxis/web'

type S = components['schemas']
export type Policy = S['ObjectSecurityVO']
export type Draft = S['ObjectSecurityWriteVO']
export type Rule = Draft['rules'][number]
export type Mask = Draft['masks'][number]
export type Group = Rule['groups'][number]
export type Condition = Group['conditions'][number]
export type Preview = S['ObjectSecurityPreviewVO']
export type Choice = { id: string; name: string }

const url = (id: string) => '/api/object/security/' + encodeURIComponent(id)

function parseCondition(value: unknown): Condition {
    const v = record(value)
    return {
        property: string(v.property),
        operator: string(v.operator),
        source: string(v.source),
        values: list(v.values, string),
    }
}
function parseRule(value: unknown): Rule {
    const v = record(value)
    return {
        name: string(v.name),
        subjectKind: string(v.subjectKind),
        subject: string(v.subject),
        subjectName: string(v.subjectName),
        match: string(v.match),
        groups: list(v.groups, (item) => {
            const group = record(item)
            return {
                match: string(group.match),
                conditions: list(group.conditions, parseCondition),
            }
        }),
        plain: list(v.plain, string),
        masked: list(v.masked, string),
        operations: list(v.operations ?? [], string),
        editable: list(v.editable ?? [], string),
    }
}
function parsePolicy(value: unknown): Policy {
    const v = record(value)
    return {
        version: integer(v.version),
        typeVersion: integer(v.typeVersion),
        stale: boolean(v.stale),
        enabled: boolean(v.enabled),
        audit: parseRecordAudit(v.audit),
        rules: list(v.rules, parseRule),
        masks: list(v.masks, (item) => {
            const mask = record(item)
            return {
                property: string(mask.property),
                kind: string(mask.kind),
                prefix: integer(mask.prefix),
                suffix: integer(mask.suffix),
                symbol: string(mask.symbol),
            }
        }),
    }
}

export async function fetchSecurity(id: string, signal: AbortSignal) {
    const response = await requestJson(url(id), undefined, { signal })
    return parsePolicy(response)
}
export async function saveSecurity(id: string, draft: Draft) {
    return parsePolicy(await requestJson(url(id) + '/save', draft))
}
export async function previewSecurity(
    id: string,
    body: S['ObjectSecurityPreviewRequestVO'],
    signal: AbortSignal
): Promise<Preview> {
    const response = await requestJson(url(id) + '/preview', body, { signal })
    const v = record(response)
    return {
        allowed: boolean(v.allowed),
        reason: string(v.reason),
        rules: list(v.rules, string),
        plain: list(v.plain, string),
        masked: list(v.masked, string),
        searchable: list(v.searchable, string),
        operations: list(v.operations, string),
        editable: list(v.editable, string),
    }
}

const directory = '/api/system/identity-platform/directory/'
export async function fetchDepartments(parentId: string, signal: AbortSignal) {
    const result = await requestJson(
        directory +
            'department/list' +
            (parentId ? '?parentId=' + encodeURIComponent(parentId) : ''),
        undefined,
        { signal }
    )
    return list(result, (item) => {
        const v = record(item)
        return {
            id: string(v.id),
            name: string(v.name),
            path: string(v.path),
            leaf: !boolean(v.hasChildren),
        }
    })
}

export function subjectChoices(kind: string) {
    return async (keyword: string, page: number, signal: AbortSignal) => {
        const q = new URLSearchParams({ page: String(page), pageSize: '20' })
        if (kind === 'APPLICATION') {
            const response = await requestJson(
                '/api/access/machine-application/list?' + q,
                undefined,
                { signal }
            )
            const r = record(response)
            return {
                items: list(r.items, (item) => {
                    const v = record(item)
                    return {
                        id: string(v.clientId),
                        name: string(v.name),
                        active: !v.revokedAt,
                    }
                }).filter((item) => item.active),
                total: integer(r.total),
            }
        }
        q.set('q', keyword)
        if (kind === 'ROLE') {
            const response = await requestJson(
                '/api/system/role/list?' + q,
                undefined,
                {
                    signal,
                }
            )
            const r = record(response)
            return {
                items: list(r.items, (item) => {
                    const v = record(item)
                    return {
                        id: string(v.id),
                        name: string(v.name),
                        active: boolean(v.enabled),
                    }
                }).filter((item) => item.active),
                total: integer(r.total),
            }
        }
        const response = await requestJson(
            directory + 'user/list?' + q,
            undefined,
            {
                signal,
            }
        )
        const r = record(response)
        const users = list(r.users, parseDirectoryUser)
        return {
            items: users
                .filter((u) => u.enabled)
                .map((u) => ({
                    id: u.id,
                    name:
                        u.displayName && u.displayName !== u.username
                            ? u.displayName + ' · ' + u.username
                            : u.username,
                })),
            total: boolean(r.hasMore)
                ? page * 20 + 1
                : (page - 1) * 20 + users.length,
        }
    }
}
