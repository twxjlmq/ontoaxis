import { queryObjects } from '../explorer/api'
import { fetchLinks } from '../links/api'
import { fetchReviewers } from './api'

export function instanceChoices(typeId: string) {
    return async (search: string, page: number, signal: AbortSignal) => {
        const result = await queryObjects(
            typeId,
            {
                search,
                page,
                pageSize: 20,
                sort: '',
                descending: true,
                filters: [],
            },
            signal
        )
        return {
            ...result,
            items: result.items.map((row) => ({
                ...row,
                name:
                    row.businessKey &&
                    row.title &&
                    row.title !== row.businessKey
                        ? row.title + ' · ' + row.businessKey
                        : row.title || row.businessKey,
            })),
        }
    }
}
export function outgoing(typeId: string) {
    return async (search: string, page: number, signal: AbortSignal) => {
        const result = await fetchLinks(search, page, signal, typeId, true)
        return {
            ...result,
            items: result.items
                .filter((row) => row.definition.sourceTypeId === typeId)
                .map((row) => ({
                    ...row,
                    name:
                        row.definition.forwardName + ' → ' + row.targetTypeName,
                })),
        }
    }
}
export async function reviewers(
    search: string,
    _page: number,
    signal: AbortSignal
) {
    const items = (await fetchReviewers(search, signal)).map((row) => ({
        id: row.subject,
        name: row.name,
    }))
    return { items, total: items.length }
}
