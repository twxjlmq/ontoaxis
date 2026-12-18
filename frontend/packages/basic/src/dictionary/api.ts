import type { components } from '@ontoaxis/contract/management'
import {
    parseRecordAudit,
    requestJson,
    record,
    string,
    boolean,
    integer,
    nullableString,
    list,
} from '@ontoaxis/web'

export type Dictionary = components['schemas']['DictionaryVO']
export type DictionaryInput = components['schemas']['SaveDictionaryVO']
export const dictionaryPath = '/system/dictionaries'
const base = '/api/system/dictionary'

function parseDictionary(value: unknown): Dictionary {
    const data = record(value)
    return {
        id: string(data.id),
        audit: parseRecordAudit(data.audit),
        code: string(data.code),
        name: string(data.name),
        enabled: boolean(data.enabled),
        sortOrder: integer(data.sortOrder),
        parentId: nullableString(data.parentId ?? null),
        remark: nullableString(data.remark ?? null),
        hasChildren:
            data.hasChildren == null ? null : boolean(data.hasChildren),
    }
}

async function loadPage(path: string) {
    const data = record(await requestJson(path))
    return {
        items: list(data.items, parseDictionary),
        total: integer(data.total),
    }
}

export function fetchDictionaries(
    query: string,
    page: number,
    parentId?: string
) {
    return loadPage(
        `${base}/list?query=${encodeURIComponent(query)}&page=${page}&pageSize=20` +
            (parentId ? '&parentId=' + encodeURIComponent(parentId) : '')
    )
}

export async function saveDictionary(
    id: string | undefined,
    body: DictionaryInput
) {
    const path = id
        ? `${base}/${encodeURIComponent(id)}/update`
        : `${base}/create`
    return parseDictionary(await requestJson(path, body))
}

export async function deleteDictionary(dictionary: Dictionary) {
    await requestJson(`${base}/${encodeURIComponent(dictionary.id)}/delete`, {})
}
