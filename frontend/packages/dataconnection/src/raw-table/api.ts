import type { components } from '@ontoaxis/contract/management'
import {
    boolean,
    integer,
    list,
    record,
    requestJson,
    string,
} from '@ontoaxis/web'
import { parseRawTable, type RawTable, type TableSource } from '../source/api'

export type TableRow = RawTable & { source: TableSource }

function parseTableRow(value: unknown): TableRow {
    const row = record(value)
    const summary: components['schemas']['RawTableSummaryVO'] = {
        ...parseRawTable(row),
        sourceId: string(row.sourceId),
        sourceName: string(row.sourceName),
        sourceEnabled: boolean(row.sourceEnabled),
        sourceVersion: integer(row.sourceVersion),
        connector: string(row.connector),
    }
    return {
        ...summary,
        source: {
            id: summary.sourceId,
            name: summary.sourceName,
            enabled: summary.sourceEnabled,
            version: summary.sourceVersion,
            connector: summary.connector,
        },
    }
}

export async function fetchManagedTables(
    sourceId: string | undefined,
    query: string,
    page: number,
    signal: AbortSignal
) {
    const params = new URLSearchParams({
        query,
        page: String(page),
        pageSize: '20',
    })
    if (sourceId) params.set('sourceId', sourceId)
    const response = await requestJson(
        '/api/dataconnection/raw-table/list?' + params,
        undefined,
        { signal }
    )
    const result = record(response)
    return {
        items: list(result.items, parseTableRow),
        total: integer(result.total),
    }
}
