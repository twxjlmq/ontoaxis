import type { components } from '@ontoaxis/contract/management'
import {
    requestJson,
    record,
    string,
    boolean,
    integer,
    list,
} from '@ontoaxis/platform'
export type OperationType = components['schemas']['OperationTypeVO']
export type OperationTypeInput = components['schemas']['SaveOperationTypeVO']
export function operationType(value: unknown): OperationType {
    const v = record(value)
    return {
        id: string(v.id),
        code: string(v.code),
        name: string(v.name),
        description: string(v.description),
        builtin: boolean(v.builtin),
        enabled: boolean(v.enabled),
        sortOrder: integer(v.sortOrder),
        version: integer(v.version),
    }
}
export async function fetchOperationTypes(query: string, page: number) {
    const v = record(
        await requestJson(
            `/api/system/operation-type/list?query=${encodeURIComponent(query)}&page=${page}&pageSize=20`
        )
    )
    return { items: list(v.items, operationType), total: integer(v.total) }
}
export async function fetchOperationTypeOptions() {
    return list(
        await requestJson('/api/system/operation-type/options'),
        operationType
    )
}
export async function saveOperationType(
    id: string | null,
    body: OperationTypeInput
) {
    return operationType(
        await requestJson(
            id
                ? `/api/system/operation-type/${encodeURIComponent(id)}/update`
                : '/api/system/operation-type/create',
            body
        )
    )
}
export async function deleteOperationType(id: string) {
    await requestJson(
        `/api/system/operation-type/${encodeURIComponent(id)}/delete`,
        {}
    )
}
