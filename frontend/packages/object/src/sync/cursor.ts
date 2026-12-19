import type { Run as ObjectRun } from './api'
import type { Run as LinkRun } from '../links/api'
/** 游标按字符串展示，避免 64 位整数在浏览器中丢失精度。 */
export function progress(run: ObjectRun | LinkRun) {
    if (!run.cursorField) return '—'
    return (
        run.cursorField +
        ' · ' +
        (run.status === 'SUCCEEDED' && !run.preview
            ? run.cursorValue || '暂无进度'
            : '未推进')
    )
}
export function syncNotice(field: string, relation = false) {
    if (!field) return '全量同步成功后清空增量进度。'
    return (
        '按 ' +
        field +
        ' 增量读取，包含上次边界行。' +
        (relation ? '不会根据缺行结束已有关联。' : '不会根据缺行标记待删除。')
    )
}
