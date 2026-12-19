import type { components } from '@ontoaxis/contract/management'
import {
    integer,
    list,
    nullableString,
    record,
    requestJson,
    string,
} from '@ontoaxis/web'
export type AuditEntry = components['schemas']['AuditEntryVO']
export const auditPages = [
    {
        category: 'operation',
        title: '操作日志',
        icon: 'lucide:scroll-text',
        description:
            '查看系统配置、数据接入、管道、数据集和对象类型的变更记录。',
    },
    {
        category: 'login',
        title: '登录日志',
        icon: 'lucide:log-in',
        description: '查看本枢登录、退出、会话过期及准入结果。',
    },
    {
        category: 'security',
        title: '安全审计',
        icon: 'lucide:shield-check',
        description: '查看角色、授权、用户访问状态变更与认证异常。',
    },
] as const
export type AuditPage = (typeof auditPages)[number]
function parseEntry(value: unknown): AuditEntry {
    const data = record(value)
    return {
        id: string(data.id),
        occurredAt: string(data.occurredAt),
        resourceType: string(data.resourceType),
        resourceId: string(data.resourceId),
        operation: string(data.operation),
        actor: string(data.actor),
        actorSubject: nullableString(data.actorSubject),
        actorIssuer: nullableString(data.actorIssuer),
        target: nullableString(data.target),
        resourceName: nullableString(data.resourceName),
    }
}
export async function fetchEntries(
    category: AuditPage['category'],
    query: string,
    page: number,
    start: Date | null,
    end: Date | null
) {
    const params = new URLSearchParams({
        q: query.trim(),
        page: String(page),
        pageSize: '20',
    })
    if (start) params.set('start', start.toISOString())
    if (end) params.set('end', end.toISOString())
    const response = await requestJson(
        `/api/system/audit/${category}/list?${params}`
    )
    const data = record(response)
    return { items: list(data.items, parseEntry), total: integer(data.total) }
}
