import type { components } from '@ontoaxis/contract/management'

/** unknown JSON 边界校验，失败时不回显原始数据。 */
export function record(value: unknown): Record<string, unknown> {
    if (typeof value !== 'object' || value === null || Array.isArray(value))
        throw new Error('Invalid response')
    return value as Record<string, unknown>
}
export function string(value: unknown): string {
    if (typeof value !== 'string') throw new Error('Invalid string')
    return value
}
export function boolean(value: unknown): boolean {
    if (typeof value !== 'boolean') throw new Error('Invalid boolean')
    return value
}
export function integer(value: unknown): number {
    if (typeof value !== 'number' || !Number.isSafeInteger(value))
        throw new Error('Invalid integer')
    return value
}
export function nullableString(value: unknown): string | null {
    return value === null ? null : string(value)
}
export function parseRecordAudit(
    value: unknown
): components['schemas']['RecordAuditDTO'] | undefined {
    if (value == null) return undefined
    const data = record(value)
    return {
        creatorId: nullableString(data.creatorId ?? null),
        creator: nullableString(data.creator ?? null),
        createTime: nullableString(data.createTime ?? null),
        updaterId: nullableString(data.updaterId ?? null),
        updater: nullableString(data.updater ?? null),
        updateTime: nullableString(data.updateTime ?? null),
    }
}
export function list<T>(value: unknown, parse: (value: unknown) => T): T[] {
    if (!Array.isArray(value)) throw new Error('Invalid list')
    return value.map(parse)
}
export function failureMessage(error: unknown): string {
    const status =
        typeof error === 'object' && error !== null && 'status' in error
            ? error.status
            : null
    return status === 409
        ? '数据已变化或存在引用冲突，请刷新后重试。'
        : status === 403
          ? '权限已变化，请刷新当前能力。'
          : status === 401
            ? '登录已过期，请重新登录。'
            : '操作未完成，请检查输入或稍后重试。'
}
