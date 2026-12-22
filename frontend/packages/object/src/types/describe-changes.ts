import type { Definition } from './api'
import { statuses, visibilities } from './rules'
export function describeChanges(
    before: Definition,
    after: Definition,
    dataset?: string
) {
    const changes: string[] = []
    const labels = {
        name: '英文名称',
        code: 'API 名称',
        pluralName: '显示名称',
        description: '说明',
        deprecationReason: '弃用原因',
        deprecationDate: '计划停用日期',
        icon: '图标',
        color: '颜色',
        titleProperty: '标题键',
    }
    function diff(label: string, oldValue?: string, newValue?: string) {
        if (oldValue !== newValue)
            changes.push(
                label +
                    ' · ' +
                    (oldValue || '未设置') +
                    ' → ' +
                    (newValue || '未设置')
            )
    }
    for (const [name, label] of Object.entries(labels)) {
        const key = name as keyof typeof labels
        diff(label, before[key], after[key])
    }
    diff('状态', statuses[before.status], statuses[after.status])
    diff(
        '可见性',
        visibilities[before.visibility],
        visibilities[after.visibility]
    )
    diff('主键', before.identity[0], after.identity[0])
    if (before.replacementId !== after.replacementId)
        changes.push('更新替代对象类型')
    if (
        before.datasetId !== after.datasetId ||
        before.revision !== after.revision
    )
        changes.push(
            after.datasetId
                ? '绑定 ' + (dataset ?? '数据集') + ' · V' + after.revision
                : '移除数据来源'
        )
    for (const item of after.properties) {
        const label = item.name + ' (' + item.code + ')'
        const previous = before.properties.find((p) => p.code === item.code)
        if (!previous)
            changes.push(
                '新增属性 · ' + label + (item.field ? ' ← ' + item.field : '')
            )
        else if (JSON.stringify(previous) !== JSON.stringify(item))
            changes.push(
                '修改属性 · ' +
                    label +
                    (item.field !== previous.field
                        ? ' · ' +
                          (previous.field || '未映射') +
                          ' → ' +
                          (item.field || '未映射')
                        : '')
            )
    }
    for (const item of before.properties)
        if (!after.properties.some((p) => p.code === item.code))
            changes.push('移除属性 · ' + item.name + ' (' + item.code + ')')
    return changes
}
