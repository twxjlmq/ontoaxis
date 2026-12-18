import {
    reactive,
    shallowReactive,
    proxyRefs,
    watch,
    effectScope,
    onScopeDispose,
    type EffectScope,
} from 'vue'
import {
    fetchSource,
    fetchAction,
    fetchFunction,
    effectNames,
    events,
    type Step,
    type Definition,
    type Summary,
} from './api'
import { useQuery } from './use-query'

export function useReferences(d: Definition) {
    const source = useQuery((signal) =>
        d.sourceId
            ? fetchSource(
                  d.triggerType === 'DATASET' ? 'DATASET' : 'OBJECT',
                  d.sourceId,
                  signal
              )
            : undefined
    )
    const logic = useStepResources(d, 'FUNCTION', fetchFunction)
    const action = useStepResources(d, 'ACTION', fetchAction)
    return reactive({ source, logic, action })
}

// 复用同一版本的详情。调整顺序不重载，最后一个引用消失时立即取消请求。
function useStepResources<T>(
    d: Definition,
    kind: Step['kind'],
    read: (id: string, version: number, signal: AbortSignal) => Promise<T>
) {
    const scopes = new Map<string, EffectScope>()
    const query = (refId: string, version: number) =>
        proxyRefs(useQuery((signal) => read(refId, version, signal)))
    const cache = shallowReactive(new Map<string, ReturnType<typeof query>>())
    const keyOf = (s: Step) => s.refId + ':' + s.version
    watch(
        () =>
            d.steps
                .filter((s) => s.kind === kind && s.refId)
                .map((s) => [keyOf(s), s] as const),
        (entries) => {
            const needed = new Map(entries)
            for (const [key, scope] of scopes) {
                if (!needed.has(key)) {
                    scope.stop()
                    scopes.delete(key)
                    cache.delete(key)
                }
            }
            for (const [key, { refId, version }] of needed) {
                if (scopes.has(key)) continue
                const scope = effectScope(true)
                scopes.set(key, scope)
                scope.run(() => cache.set(key, query(refId, version)))
            }
        },
        { immediate: true }
    )
    onScopeDispose(() => scopes.forEach((scope) => scope.stop()))
    return (s: Step) => cache.get(keyOf(s))
}
export type References = ReturnType<typeof useReferences>
const legacyDefaults = () => ({
    functionId: '',
    functionRelease: 0,
    inputs: {},
    requireTrue: false,
    actionId: '',
    actionVersion: 0,
    parameters: {},
    notification: '',
})
export function emptyRule(): Definition {
    return {
        name: '',
        description: '',
        triggerType: 'OBJECT',
        sourceId: '',
        eventKind: 'CREATE',
        matchMode: 'EVERY',
        operator: 'ALWAYS',
        field: '',
        expected: '',
        ...legacyDefaults(),
        schedule: undefined,
        cooldownSeconds: 0,
        steps: [],
    }
}
export function emptyStep(kind: keyof typeof effectNames, key: string): Step {
    return {
        kind,
        key,
        name: effectNames[kind],
        refId: '',
        version: 0,
        bindings: {},
        requireTrue: false,
        text: '',
        reviewers: [],
        condition: '',
        expected: '',
    }
}
// 旧规则只在再次保存时升级，历史版本与线上执行计划保持不变。
export function upgrade(d: Definition) {
    if (d.steps.length || !(d.functionId || d.actionId || d.notification))
        return d
    const steps: Step[] = []
    if (d.functionId)
        steps.push({
            ...emptyStep('FUNCTION', 'logic'),
            refId: d.functionId,
            version: d.functionRelease,
            bindings: d.inputs,
            requireTrue: d.requireTrue,
        })
    if (d.actionId)
        steps.push({
            ...emptyStep('ACTION', 'action'),
            refId: d.actionId,
            version: d.actionVersion,
            bindings: Object.fromEntries(
                Object.entries(d.parameters).map(([key, value]) => [
                    key,
                    value === '$result' ? '$step.logic' : value,
                ])
            ),
        })
    if (d.notification)
        steps.push({ ...emptyStep('NOTIFY', 'notice'), text: d.notification })
    return { ...d, ...legacyDefaults(), steps }
}
export function status(row: Summary) {
    return row.enabled ? '运行中' : row.release ? '已停用' : '草稿'
}
export function eventLabel(kind: string, version: number) {
    const label =
        Object.entries(events).find(([key]) => key === kind)?.[1] ?? '事件'
    if (kind === 'TIME' || kind === 'OBJECT_SET')
        return (
            label +
            ' · ' +
            new Date(version * 60000).toLocaleString('zh-CN', { hour12: false })
        )
    return label + ' · V' + version
}
export function conditionIssue(d: Definition, refs: References) {
    if (d.triggerType !== 'TIME' && (!d.sourceId || !refs.source.data))
        return '请选择可用的事件来源'
    if (
        d.operator !== 'ALWAYS' &&
        !refs.source.data?.fields.some((f) => f.code === d.field)
    )
        return '请选择属性'
    if (
        d.triggerType === 'OBJECT' &&
        !['ALWAYS', 'EQ', 'NE'].includes(d.operator) &&
        !/^-?\d+(?:\.\d+)?$/.test(d.expected)
    )
        return '请填写有效的十进制比较值'
    if (d.triggerType === 'OBJECT_SET' && d.operator !== 'ALWAYS') {
        const type = refs.source.data?.fields.find(
            (f) => f.code === d.field
        )?.type
        if (!d.expected && type !== 'STRING') return '请填写属性比较值'
        if (d.expected.length > 256) return '集合属性比较值不能超过 256 个字符'
        if (type === 'INTEGER' && !/^[+-]?\d+$/.test(d.expected))
            return '请输入整数'
        if (
            type === 'DECIMAL' &&
            !/^[+-]?\d+(?:\.\d+)?(?:[eE][+-]?\d{1,3})?$/.test(d.expected)
        )
            return '请输入有效小数'
    }
    const t = d.schedule
    if (t) {
        if (
            t.frequency === 'INTERVAL' &&
            (!Number.isInteger(t.minutes) || t.minutes < 1 || t.minutes > 10080)
        )
            return '请输入 1 至 10080 分钟的间隔'
        if (t.frequency !== 'INTERVAL' && !t.time) return '请设置执行时间'
        if (!Number.isSafeInteger(t.threshold) || t.threshold < 0)
            return '请输入有效的对象数量'
    }
    if (
        !Number.isInteger(d.cooldownSeconds) ||
        d.cooldownSeconds < 0 ||
        d.cooldownSeconds > 2592000
    )
        return '请设置 0 到 2592000 秒之间的冷却窗口'
    return ''
}

export function priorFunctions(d: Definition, index: number) {
    return d.steps
        .slice(0, index)
        .flatMap((s, i) =>
            s.kind === 'FUNCTION'
                ? [{ key: s.key, label: i + 1 + '. ' + s.name }]
                : []
        )
}
export function effectIssue(d: Definition, refs: References) {
    if (!d.steps.length) return '请至少配置一项效果'
    for (const [index, s] of d.steps.entries()) {
        const issue = stepIssue(d, refs, s, index)
        if (issue) return '第 ' + (index + 1) + ' 步 · ' + issue
    }
    return ''
}
function stepIssue(d: Definition, refs: References, s: Step, index: number) {
    const prior = priorFunctions(d, index).map((f) => f.key)
    if (!s.name.trim()) return '请填写步骤名称'
    if (s.condition && !prior.includes(s.condition))
        return '执行条件请选择当前步骤之前的函数'
    if (s.kind === 'NOTIFY') return s.text.trim() ? '' : '请填写通知内容'
    if (s.kind === 'APPROVAL')
        return s.reviewers.length ? '' : '请添加至少一级审批人'
    const action = s.kind === 'ACTION' ? refs.action(s)?.data : undefined,
        logic = s.kind === 'FUNCTION' ? refs.logic(s)?.data : undefined
    if (s.kind === 'FUNCTION' && !logic) return '请选择有效的 Logic 函数版本'
    if (s.kind === 'ACTION' && !action) return '请选择有效的动作版本'
    if (action && action.latest !== s.version)
        return '动作版本已变化，请选择当前版本。'
    if (s.requireTrue && logic?.output !== 'BOOLEAN')
        return '只有布尔函数可以作为执行条件'
    if (
        action &&
        action.effect !== 'CREATE' &&
        (d.triggerType !== 'OBJECT' ||
            action.typeId !== d.sourceId ||
            !['CREATE', 'UPDATE', 'RESTORE'].includes(d.eventKind))
    )
        return '修改或删除动作须使用相同对象类型的创建、更新或恢复事件'
    for (const p of logic?.inputs ?? action?.parameters ?? []) {
        if (!Object.hasOwn(s.bindings, p.code)) {
            if (p.required) return '请配置参数 ' + p.name
            continue
        }
        const value = s.bindings[p.code]
        if (value.startsWith('$step.') && !prior.includes(value.slice(6)))
            return '参数 ' + p.name + ' 只能引用前序函数结果'
        if (
            value.startsWith('$field.') &&
            (d.triggerType !== 'OBJECT' ||
                !refs.source.data?.fields.some(
                    (f) => f.code === value.slice(7)
                ))
        )
            return '请重新选择 ' + p.name + ' 的来源属性'
        if (action && value.length > 4000) return '动作参数不能超过 4000 个字符'
        if (!value.trim() && (action || p.type !== 'STRING') && p.required)
            return '请填写参数 ' + p.name
    }
    return ''
}
