import type { Detail, Preview } from './api'
/** CSV 文本统一加引号，并阻止表格软件把来源文本作为公式执行。 */
function cell(value: string | null) {
    const text = value ?? ''
    const safe = /^\s*[=+@-]|^[\t\r\n]/.test(text) ? "'" + text : text
    return '"' + safe.replaceAll('"', '""') + '"'
}
export function saveCsv(detail: Detail, preview: Preview) {
    if (preview.truncated || preview.issues.length)
        throw new Error('Incomplete export')
    const rows = [detail.fields.map((item) => item.name), ...preview.rows]
    const csv = rows.map((row) => row.map(cell).join(',')).join('\r\n')
    const file = URL.createObjectURL(
        new Blob(['\ufeff', csv], { type: 'text/csv;charset=utf-8' })
    )
    const link = document.createElement('a')
    link.href = file
    link.download = detail.name + '-v' + detail.revision + '.csv'
    link.click()
    setTimeout(() => URL.revokeObjectURL(file), 1000)
}
