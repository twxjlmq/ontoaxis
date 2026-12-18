/** 列表和详情共用的审计信息。 */
export type RecordDisplay = {
    audit?: {
        creator?: string | null
        creatorId?: string | null
        createTime?: string | null
        updater?: string | null
        updaterId?: string | null
        updateTime?: string | null
    } | null
}

const formatter = new Intl.DateTimeFormat('zh-CN', {
    dateStyle: 'medium',
    timeStyle: 'medium',
    timeZone: 'Asia/Shanghai',
})
export function formatRecordTime(value?: string | null) {
    const time = value ? Date.parse(value) : NaN
    return Number.isFinite(time) ? formatter.format(time) : '—'
}

export function recordCreator(row: RecordDisplay) {
    return row.audit?.creator?.trim() || row.audit?.creatorId?.trim() || '—'
}
export function recordUpdater(row: RecordDisplay) {
    return row.audit?.updater?.trim() || row.audit?.updaterId?.trim()
}

export function latestRecord(row: RecordDisplay) {
    const { audit } = row
    if (!audit) return { name: '—', time: '—' }
    const initial =
        !audit.updateTime ||
        (audit.createTime &&
            Date.parse(audit.createTime) === Date.parse(audit.updateTime))
    return {
        name: recordUpdater(row) || (initial ? recordCreator(row) : '—'),
        time: formatRecordTime(audit.updateTime ?? audit.createTime),
    }
}
