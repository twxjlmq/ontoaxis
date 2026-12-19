import type { components } from '@ontoaxis/contract/management'
import {
    boolean,
    integer,
    list,
    record,
    requestJson,
    string,
} from '@ontoaxis/web'
import type { Index } from './graph'
import type { Snapshot } from './workflow'
import { restore } from './use-frames'

type Schema = components['schemas']
export type View = Omit<Schema['LineageViewVO'], 'layout'> & {
    layout?: Snapshot
}
const base = '/api/lineage/views'

function parseView(value: unknown, graph: Index): View {
    const row = record(value)
    const title = string(row.title)
    // 服务端按整幅画面授权，本地资源集已变化时也不能基于残缺布局保存新版本。
    const state = restore({ title, state: row.layout }, graph, true)?.state
    return {
        id: string(row.id),
        version: integer(row.version),
        owned: boolean(row.owned),
        title: state ? title : '部分资源不可见',
        createdAt: string(row.createdAt),
        creator: string(row.creator),
        recipient: state ? string(row.recipient) : '',
        layout: state,
    }
}

export async function readViews(
    graph: Index,
    signal: AbortSignal,
    page: number,
    id = ''
) {
    const data = await requestJson(
        base +
            (id ? '?id=' + encodeURIComponent(id) + '&' : '?') +
            'page=' +
            page,
        undefined,
        { signal }
    )
    return list(data, (item) => parseView(item, graph)).filter(
        (row) => row.owned || row.layout
    )
}

// 显式提取位置与批注，避免把授权着色、统计值或资源快照随画面发出。
export function saveView(
    baseView: View | undefined,
    title: string,
    recipient: string,
    state: Snapshot
) {
    const layout = {
        width: state.width,
        mode: state.mode,
        viewport: state.viewport,
        entries: state.entries.map(({ key, x, y, color, note, pin }) => ({
            key,
            x,
            y,
            color,
            note,
            pin: !!pin,
        })),
    }
    const body = {
        id: baseView?.id ?? '',
        version: baseView?.version ?? 0,
        title,
        recipient,
        layout,
    } satisfies Schema['LineageViewWriteVO']
    return requestJson(base + '/save', body)
}
export function deleteView(row: View) {
    return requestJson(base + '/' + encodeURIComponent(row.id) + '/delete', {
        version: row.version,
    })
}
