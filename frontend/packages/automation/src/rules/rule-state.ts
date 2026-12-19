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
    fetchAgent,
    fetchTypeName,
    operators,
    effectNames,
    runEvents,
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
    const agent = useStepResources(d, 'AGENT', fetchAgent)
    const action = useStepResources(d, 'ACTION', fetchAction)
    const types = useResourceCache(() => {
        const ids = new Map<string, string>()
        for (const step of d.steps) {
            if (step.kind !== 'FUNCTION') continue
            for (const { typeId } of logic(step)?.data?.inputs ?? []) {
                if (!typeId) continue
                if (typeId === d.sourceId && d.triggerType !== 'DATASET')
                    continue
                ids.set(typeId, typeId)
            }
        }
        return ids
    }, fetchTypeName)
    function typeName(id: string) {
        return id === d.sourceId && d.triggerType !== 'DATASET'
            ? source.data.value?.name
            : types.get(id)?.data
    }
    return reactive({ source, logic, agent, action, types, typeName })
}

// 复用同一版本的详情。调整顺序不重载，最后一个引用消失时立即取消请求。
function useStepResources<T>(
    d: Definition,
    kind: Step['kind'],
    read: (id: string, version: number, signal: AbortSignal) => Promise<T>
) {
    const keyOf = (s: Step) => s.refId + ':' + s.version
    const cache = useResourceCache(
        () =>
            new Map(
                d.steps
                    .filter((s) => s.kind === kind && s.refId)
                    .map((s) => [
                        keyOf(s),
                        { refId: s.refId, version: s.version },
                    ])
            ),
        ({ refId, version }, signal) => read(refId, version, signal)
    )
    return (s: Step) => cache.get(keyOf(s))
}

function useResourceCache<R, T>(
    references: () => Map<string, R>,
    read: (resource: R, signal: AbortSignal) => Promise<T>
) {
    const scopes = new Map<string, EffectScope>()
    const query = (resource: R) =>
        proxyRefs(useQuery((signal) => read(resource, signal)))
    const cache = shallowReactive(new Map<string, ReturnType<typeof query>>())
    watch(
        references,
        (needed) => {
            for (const [key, scope] of scopes) {
                if (!needed.has(key)) {
                    scope.stop()
                    scopes.delete(key)
                    cache.delete(key)
                }
            }
            for (const [key, resource] of needed) {
                if (scopes.has(key)) continue
                const scope = effectScope(true)
                scopes.set(key, scope)
                scope.run(() => cache.set(key, query(resource)))
            }
        },
        { immediate: true }
    )
    onScopeDispose(() => scopes.forEach((scope) => scope.stop()))
    return cache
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
export function eventIdLabel(kind: string, member = false) {
    if (kind === 'QUALITY') return '检查读取号'
    if (kind === 'PUBLISH') return '数据集标识'
    return member ? '对象标识' : '事件标识'
}
export function versionLabel(d: Definition) {
    if (d.triggerType === 'DATASET') return '数据集修订号'
    return perObject(d) ? '对象版本' : '事件版本'
}
export function eventLabel(kind: string, version: number) {
    const label =
        Object.entries(runEvents).find(([key]) => key === kind)?.[1] ?? '事件'
    if (kind === 'TIME' || kind === 'OBJECT_SET')
        return (
            label +
            ' · ' +
            new Date(version * 60000).toLocaleString('zh-CN', { hour12: false })
        )
    return label + ' · V' + version
}
export function perObject(d: Definition) {
    return (
        d.triggerType === 'OBJECT_SET' &&
        (d.schedule?.memberMode ?? 'COUNT') !== 'COUNT'
    )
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
        if (t.setId && (!t.setVersion || t.setVersion < 1))
            return '请选择有效的集合版本'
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
            s.kind === 'FUNCTION' || s.kind === 'AGENT'
                ? [{ key: s.key, kind: s.kind, label: i + 1 + '. ' + s.name }]
                : []
        )
}
export function isSetBinding(value: string) {
    return value === '$set' || value === '$object' || value.startsWith('$all.')
}

// 编辑、审阅与保存校验使用相同的集合来源，额外范围必须由用户主动选择。
export function setSources(d: Definition, refs: References, typeId: string) {
    const name = refs.typeName(typeId)
    if (!name) return []
    const options = []
    if (typeId === d.sourceId && d.triggerType === 'OBJECT_SET') {
        const field = refs.source.data?.fields.find((f) => f.code === d.field)
        const filter = d.schedule?.setId
            ? '已保存的集合 · V' + d.schedule.setVersion
            : d.operator === 'ALWAYS'
              ? '无筛选条件'
              : [
                    field?.name,
                    operators[d.operator],
                    d.expected || '空字符串',
                ].join(' ')
        options.push({
            value: '$set',
            label: '满足条件的对象集合',
            detail: name + ' · ' + filter + ' · 执行此步时按当前可见数据计算',
        })
    }
    if (typeId === d.sourceId && (d.triggerType === 'OBJECT' || perObject(d))) {
        options.push({
            value: '$object',
            label: perObject(d) ? '当前触发对象' : '触发事件的对象',
            detail: name + ' · 执行时对象已删除或不可见则传入空集合',
        })
    }
    options.push({
        value: '$all.' + typeId,
        label: '全部可见对象',
        detail: name + ' · 执行此步时读取全部可见对象，不使用触发条件筛选',
    })
    return options
}
export function effectIssue(d: Definition, refs: References) {
    if (!d.steps.length) return '请至少配置一项效果'
    const modelOutputs = new Set<string>()
    for (const [index, s] of d.steps.entries()) {
        const depends =
            modelOutputs.has(s.condition) ||
            Object.values(s.bindings).some(
                (value) =>
                    value.startsWith('$step.') &&
                    modelOutputs.has(value.slice(6))
            )
        if (
            depends &&
            (s.kind === 'ACTION' || s.kind === 'APPROVAL' || s.requireTrue)
        )
            return (
                '第 ' +
                (index + 1) +
                ' 步 · 助手输出不能用于动作、审批或流程中止条件'
            )
        if (depends || s.kind === 'AGENT') modelOutputs.add(s.key)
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
    const agent = s.kind === 'AGENT' ? refs.agent(s)?.data : undefined
    if (s.kind === 'AGENT') {
        if (!agent?.enabled) return '请选择已开启只读函数调用的助手版本'
        if (!s.bindings.question?.trim()) return '请填写助手消息'
        if (!s.agentConfirmed) return '请确认无人值守调用助手的授权范围'
    }
    const action = s.kind === 'ACTION' ? refs.action(s)?.data : undefined,
        logic = s.kind === 'FUNCTION' ? refs.logic(s)?.data : undefined
    if (s.kind === 'FUNCTION' && !logic) return '请选择有效的 Logic 函数版本'
    if (s.kind === 'ACTION' && !action) return '请选择有效的动作版本'
    if (action && action.latest !== s.version)
        return '动作版本已变化，请选择当前版本。'
    if (s.requireTrue && logic?.output !== 'BOOLEAN')
        return '只有布尔函数可以作为执行条件'
    if (action && action.effect !== 'CREATE') {
        if (d.schedule?.memberMode === 'EXIT')
            return '对象离开集合时不能修改或删除对象，也不能变更关联'
        const objectEvent =
            d.triggerType === 'OBJECT' &&
            ['CREATE', 'UPDATE', 'RESTORE'].includes(d.eventKind)
        if (action.typeId !== d.sourceId || (!objectEvent && !perObject(d)))
            return '修改、删除或关联动作须使用同类型对象的创建、更新、恢复、加入集合或逐个处理条件'
    }
    for (const input of logic?.inputs ?? []) {
        if (input.type !== 'OBJECT_SET') continue
        if (!input.typeId || !refs.typeName(input.typeId))
            return '请确认 ' + input.name + ' 的对象类型可用'
        const options = setSources(d, refs, input.typeId)
        if (!options.some((o) => o.value === s.bindings[input.code]))
            return '请为 ' + input.name + ' 选择匹配的对象集合'
    }
    for (const p of logic?.inputs ??
        agent?.inputs ??
        action?.parameters ??
        []) {
        if (!Object.hasOwn(s.bindings, p.code)) {
            if (p.required) return '请配置参数 ' + p.name
            continue
        }
        const value = s.bindings[p.code]
        if (p.type !== 'OBJECT_SET' && isSetBinding(value))
            return '参数 ' + p.name + ' 不能绑定对象集合'
        if (value.startsWith('$step.') && !prior.includes(value.slice(6)))
            return '参数 ' + p.name + ' 只能引用前序函数结果'
        if (
            value.startsWith('$field.') &&
            ((d.triggerType !== 'OBJECT' && !perObject(d)) ||
                !refs.source.data?.fields.some(
                    (f) => f.code === value.slice(7)
                ))
        )
            return '请重新选择 ' + p.name + ' 的来源属性'
        if (
            value === '$count' &&
            (perObject(d) || d.triggerType !== 'OBJECT_SET')
        )
            return '请为 ' + p.name + ' 重新选择参数来源'
        if (
            agent &&
            (value.startsWith('$$') ? value.slice(1) : value).length > 2000
        )
            return '助手输入最多 2000 个字符'
        if (action?.relation && !value.startsWith('$field.') && value.trim()) {
            if (p.type === 'UUID') {
                if (
                    !/^[0-9a-f]{8}-(?:[0-9a-f]{4}-){3}[0-9a-f]{12}$/i.test(
                        value
                    )
                )
                    return p.name + '必须为 UUID'
            } else if (
                !/^[1-9][0-9]{0,18}$/.test(value) ||
                BigInt(value) > 9223372036854775807n
            )
                return p.name + '必须为有效正整数'
        }
        if (action && value.length > 4000) return '动作参数不能超过 4000 个字符'
        if (!value.trim() && (action || p.type !== 'STRING') && p.required)
            return '请填写参数 ' + p.name
    }
    return ''
}
