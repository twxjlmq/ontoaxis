import type { components } from '@ontoaxis/contract/management'
import {
    requestJson,
    record,
    string,
    boolean,
    integer,
    list,
} from '@ontoaxis/web'

export type Dictionary = components['schemas']['DictionaryVO']
export type DictionaryInput = components['schemas']['SaveDictionaryVO']
export const dictionaryPath = '/system/dictionaries'
const base = '/api/system/dictionary'

export async function fetchItemLimit() {
    return integer(await requestJson(base + '/item-limit'))
}

function parseDictionary(value: unknown): Dictionary {
    const data = record(value)
    return {
        id: string(data.id),
        code: string(data.code),
        name: string(data.name),
        enabled: boolean(data.enabled),
        sortOrder: integer(data.sortOrder),
        version: integer(data.version),
        publishedVersion: integer(data.publishedVersion),
        items: list(data.items, (entry) => {
            const item = record(entry)
            return {
                id: string(item.id),
                code: string(item.code),
                name: string(item.name),
                enabled: boolean(item.enabled),
                sortOrder: integer(item.sortOrder),
            }
        }),
    }
}

async function loadPage(path: string) {
    const data = record(await requestJson(path))
    return {
        items: list(data.items, parseDictionary),
        total: integer(data.total),
    }
}

export function fetchDictionaries(query: string, page: number) {
    return loadPage(
        `${base}/list?query=${encodeURIComponent(query)}&page=${page}&pageSize=20`
    )
}

export function fetchRelease(id: string, page: number) {
    return loadPage(
        `${base}/${encodeURIComponent(id)}/releases?page=${page}&pageSize=1`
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

function versionCommand(
    dictionary: Dictionary
): components['schemas']['DictionaryVersionVO'] {
    return { version: dictionary.version }
}

export async function publishDictionary(dictionary: Dictionary) {
    return parseDictionary(
        await requestJson(
            `${base}/${encodeURIComponent(dictionary.id)}/publish`,
            versionCommand(dictionary)
        )
    )
}

export async function deleteDictionary(dictionary: Dictionary) {
    await requestJson(
        `${base}/${encodeURIComponent(dictionary.id)}/delete`,
        versionCommand(dictionary)
    )
}
