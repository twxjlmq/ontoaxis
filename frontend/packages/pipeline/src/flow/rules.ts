import type { Rule } from './api'

export function replaceRule(nodes: Rule[], rule: Rule) {
    return nodes.map((node) => (node.id === rule.id ? rule : node))
}

export const palette = [
    {
        title: '输入与输出',
        items: [
            { kind: 'SOURCE', name: '原始表', icon: 'table-2' },
            { kind: 'OUTPUT', name: '输出', icon: 'package-check' },
        ],
    },
    {
        title: '清洗与转换',
        items: [
            { kind: 'TRANSFORM', name: '转换', icon: 'square-function' },
            { kind: 'USE_LLM', name: 'Use LLM', icon: 'wand-sparkles' },
            { kind: 'SELECT', name: '选择字段', icon: 'list-checks' },
            { kind: 'RENAME', name: '重命名', icon: 'text-cursor-input' },
            { kind: 'FILTER', name: '过滤', icon: 'list-filter' },
            { kind: 'FILL', name: '填充空值', icon: 'paint-bucket' },
            { kind: 'CAST', name: '类型转换', icon: 'arrow-left-right' },
            { kind: 'MAP', name: '字典映射', icon: 'book-open' },
            { kind: 'CALCULATE', name: '计算字段', icon: 'calculator' },
            { kind: 'UNIT', name: '单位换算', icon: 'ruler' },
            { kind: 'DATE', name: '标准日期', icon: 'calendar-days' },
        ],
    },
    {
        title: '关联与质量',
        items: [
            { kind: 'UNION', name: '合并', icon: 'layers' },
            { kind: 'SPLIT', name: '拆分', icon: 'git-fork' },
            { kind: 'JOIN', name: '关联', icon: 'combine' },
            { kind: 'DEDUP', name: '优先去重', icon: 'copy-check' },
            { kind: 'AGGREGATE', name: '分组聚合', icon: 'sigma' },
            { kind: 'QUALITY', name: '质量检查', icon: 'shield-check' },
        ],
    },
]

export const operators: Record<string, Record<string, string>> = {
    CAST: {
        VARCHAR: '文本',
        BIGINT: '整数',
        DOUBLE: '浮点数',
        DATE: '日期',
        TIMESTAMP: '时间戳',
        BOOLEAN: '布尔值',
    },
    FILTER: {
        EQ: '等于',
        NE: '不等于',
        GT: '大于',
        GE: '大于等于',
        LT: '小于',
        LE: '小于等于',
        CONTAINS: '包含',
        IS_NULL: '为空',
        NOT_NULL: '非空',
    },
    CALCULATE: { ADD: '加', SUBTRACT: '减', MULTIPLY: '乘', DIVIDE: '除' },
    AGGREGATE: {
        SUM: '求和',
        AVG: '平均值',
        COUNT: '计数',
        MIN: '最小值',
        MAX: '最大值',
    },
    JOIN: {
        LEFT: '左关联',
        INNER: '内关联',
        RIGHT: '右关联',
        FULL: '全外关联',
    },
    DEDUP: { ASC: '优先最小值', DESC: '优先最大值' },
    QUALITY: { REQUIRED: '必填', UNIQUE: '唯一' },
}
const catalog = new Map(
    palette.flatMap((group) => group.items).map((item) => [item.kind, item])
)
export function meta(kind: string) {
    return (
        catalog.get(kind) ?? {
            kind,
            name: '未知规则',
            icon: 'circle-exclamation-point',
        }
    )
}

export function inputCount(kind: string) {
    if (kind === 'UNION') return 4
    return kind === 'SOURCE' ? 0 : kind === 'JOIN' ? 2 : 1
}

// 比较业务规则时排除画布坐标。节点和来源标识只用于匹配，不直接展示。
export function ruleDifferences(previous: Rule[], draft: Rule[]) {
    const changes: string[] = []
    const attributes: Partial<Record<keyof Rule, string>> = {
        kind: '变换类型',
        label: '名称',
        inputs: '上游连接',
        tableId: '原始表',
        fields: '读取字段',
        field: '处理字段',
        target: '输出名称',
        llm: '模型和提示词',
        operator: '处理方式',
        value: '参数值',
        other: '关联字段',
        keys: '分组或去重键',
        mapping: '字段映射',
        steps: '转换步骤',
        rightFields: '右表输出列',
        parameters: '参数',
    }
    for (const [index, node] of draft.entries()) {
        const old = previous.find((n) => n.id === node.id)
        const name = '第 ' + (index + 1) + ' 项「' + meta(node.kind).name + '」'
        if (!old) {
            changes.push('新增' + name)
            continue
        }
        const labels: string[] = []
        for (const key of Object.keys(attributes) as (keyof Rule)[]) {
            const label = attributes[key]
            if (label && JSON.stringify(old[key]) !== JSON.stringify(node[key]))
                labels.push(label)
        }
        if (labels.length) changes.push(name + '调整了' + labels.join('、'))
    }
    for (const node of previous) {
        if (!draft.some((n) => n.id === node.id))
            changes.push('移除「' + meta(node.kind).name + '」')
    }
    return changes
}

export const MAX_SOURCES = 16
export const MAX_OUTPUTS = 4
export const MAX_NODES = 32

export function nodeTitle(rule: Pick<Rule, 'kind' | 'label' | 'tableLabel'>) {
    return (
        rule.label?.trim() ||
        (rule.kind === 'SOURCE' ? rule.tableLabel?.trim() : undefined) ||
        meta(rule.kind).name
    )
}

export function hint(rule: Rule) {
    const op = operators[rule.kind]?.[rule.operator ?? '']
    switch (rule.kind) {
        case 'SOURCE':
            if (!rule.tableId) return '选择已登记的原始表'
            return rule.fields?.length
                ? '已选 ' + rule.fields.length + ' 列'
                : '全部字段'
        case 'OUTPUT':
            return rule.inputs.length ? '输出数据集' : '连接上游节点'
        case 'SELECT':
            return rule.fields?.join('、') || '选择输出字段'
        case 'USE_LLM':
            return rule.llm?.model || '选择模型'
        case 'TRANSFORM':
            return rule.steps?.length
                ? rule.steps.length + ' 个步骤'
                : '添加转换步骤'
        case 'SPLIT':
            return rule.steps?.length ? 'True / False' : '设置拆分条件'
        case 'UNION':
            return rule.inputs.length + ' 个输入 · 保留重复行'
        case 'JOIN':
            if (rule.mapping?.length)
                return op + ' · ' + rule.mapping.length + ' 个条件'
            return '连接左右两表'
        case 'FILTER':
            return (
                [rule.field, op, rule.value].filter(Boolean).join(' ') ||
                '选择字段'
            )
        default:
            return (
                [rule.field, op, rule.target && '→ ' + rule.target]
                    .filter(Boolean)
                    .join(' ') || '待配置'
            )
    }
}

export function freePosition(nodes: Rule[], x: number, y: number) {
    const columnGap = 240
    const rowGap = 110
    for (let column = 0; column < 6; column++) {
        const offsetX =
            column === 0
                ? 0
                : Math.ceil(column / 2) * columnGap * (column % 2 ? 1 : -1)
        for (let row = 0; row < 6; row++) {
            const offsetY =
                row === 0 ? 0 : Math.ceil(row / 2) * rowGap * (row % 2 ? 1 : -1)
            const candidate = { x: x + offsetX, y: y + offsetY }
            if (
                !nodes.some(
                    (node) =>
                        Math.abs(node.x - candidate.x) < 210 &&
                        Math.abs(node.y - candidate.y) < 90
                )
            )
                return candidate
        }
    }
    return { x, y }
}

export function createRule(kind: string, nodes: Rule[], selected?: Rule): Rule {
    const parent =
        kind !== 'SOURCE' && selected?.kind !== 'OUTPUT' ? selected : undefined
    const x = parent ? parent.x + 266 : 40
    let y = parent?.y ?? 80
    while (nodes.some((n) => Math.abs(n.x - x) < 210 && Math.abs(n.y - y) < 90))
        y += 130
    return {
        id: 'n_' + crypto.getRandomValues(new Uint32Array(4)).join('_'),
        kind,
        x,
        y,
        inputs: parent ? [port(parent)] : [],
        operator:
            kind === 'UNIT'
                ? 'MULTIPLY'
                : Object.keys(operators[kind] ?? {})[0],
        target: kind === 'JOIN' ? 'r_' : undefined,
        value: kind === 'QUALITY' ? 'REJECT' : undefined,
    }
}

export function joinKeys(rule: Rule) {
    return rule.mapping?.length ? rule.mapping : [{ from: '', to: '' }]
}

// 普通节点的输出引用就是节点标识，拆分节点的两个端口分别作为独立输入。
export function sourceId(input: string) {
    return input.split(':')[0]
}
export function port(rule: Rule, branch = 'true') {
    return rule.kind === 'SPLIT' ? rule.id + ':' + branch : rule.id
}
export function inputOptions(nodes: Rule[], rule: Rule) {
    return nodes.flatMap((item, i) => {
        if (!canInput(nodes, rule, item)) return []
        const label = i + 1 + ' · ' + nodeTitle(item)
        return item.kind === 'SPLIT'
            ? [
                  { label: label + ' · True', value: port(item) },
                  { label: label + ' · False', value: port(item, 'false') },
              ]
            : [{ label, value: item.id }]
    })
}

const boards = ['TRANSFORM', 'USE_LLM', 'JOIN', 'UNION', 'SPLIT']

export function boardKinds(canUseModel: boolean) {
    return boards.filter((kind) => kind !== 'USE_LLM' || canUseModel)
}

export function isBoard(kind: string) {
    return boards.includes(kind)
}

export function usesModel(nodes: Rule[], rule?: Rule) {
    if (!rule) return nodes.some((n) => n.kind === 'USE_LLM')
    return (
        rule.kind === 'USE_LLM' ||
        (rule.kind === 'OUTPUT' &&
            nodes.some(
                (n) => n.kind === 'USE_LLM' && rule.inputs.includes(n.id)
            ))
    )
}

// 连接时排除自己和所有下游。允许断开、替换，不在客户端猜测上游列结构。
export function canInput(nodes: Rule[], rule: Rule, candidate: Rule) {
    const visited = new Set<string>()
    function upstream(item: Rule): boolean {
        if (item.id === rule.id) return false
        if (visited.has(item.id)) return true
        visited.add(item.id)
        return nodes
            .filter((n) =>
                item.inputs.some((input) => sourceId(input) === n.id)
            )
            .every(upstream)
    }
    if (candidate.kind === 'USE_LLM' && rule.kind !== 'OUTPUT') return false
    return candidate.kind !== 'OUTPUT' && upstream(candidate)
}

function outputProblem(mapping: Rule['mapping']) {
    const names = new Set<string>()
    for (const { from, to } of mapping ?? []) {
        if (!from) return '请选择上游字段'
        if (!to.trim()) return '请填写输出名称'
        if (from !== to && !/^[\p{L}_][\p{L}\p{N}_]{0,127}$/u.test(to))
            return '输出名称须以文字或下划线开头，仅可包含文字、数字和下划线'
        const name = to.toLowerCase()
        if (name.startsWith('__oa_')) return '输出名称不能使用 __oa_ 前缀'
        if (names.has(name)) return '输出名称重复，请修改「' + to + '」'
        names.add(name)
    }
    return ''
}

export function problem(rule: Rule) {
    const { kind, field, target, value, operator } = rule
    if (!catalog.has(kind)) return '无法识别的规则'
    if (kind === 'UNION')
        return rule.inputs.length >= 2 && rule.inputs.length <= 4
            ? ''
            : '请连接 2 至 4 个输入'
    if (inputCount(kind) !== rule.inputs.length) return '请连接上游节点'
    if (kind === 'SOURCE')
        return rule.tableId && rule.sourceId ? '' : '请选择原始表'
    if (kind === 'OUTPUT') return outputProblem(rule.mapping)
    if (kind === 'USE_LLM') {
        if (!rule.llm?.providerId || !rule.llm.model) return '请选择模型'
        if (!rule.fields?.length) return '请选择要发送的输入字段'
        if (!rule.llm.prompt.trim()) return '请填写提示词'
        if (!rule.target?.trim()) return '请填写结果列名'
        return ''
    }
    if (kind === 'SELECT') return rule.fields?.length ? '' : '请选择输出字段'
    if (kind === 'TRANSFORM' || kind === 'SPLIT')
        return rule.steps?.length ? '' : '请配置' + meta(kind).name
    if (kind === 'JOIN') {
        const pairs = joinKeys(rule)
        if (pairs.some((pair) => !pair.from || !pair.to))
            return '请选择两侧的关联字段'
        if (
            new Set(pairs.map((pair) => JSON.stringify([pair.from, pair.to])))
                .size !== pairs.length
        )
            return '关联条件重复'
        return ''
    }
    if (!field) return '请选择字段'
    if (
        ['RENAME', 'CALCULATE', 'UNIT', 'AGGREGATE'].includes(kind) &&
        !target?.trim()
    )
        return '请填写输出名称或前缀'
    if (kind === 'DEDUP' && !rule.keys?.length) return '请选择去重键'
    if (kind === 'MAP' && !rule.mapping?.length) return '请配置映射条目'
    if (
        kind === 'FILTER' &&
        operator !== 'IS_NULL' &&
        operator !== 'NOT_NULL' &&
        value == null
    )
        return '请填写比较值'
    if (kind === 'FILL' && value == null) return '请填写替代值'
    if (
        (kind === 'UNIT' || (kind === 'CALCULATE' && !rule.other)) &&
        (!value?.trim() || !Number.isFinite(Number(value)))
    )
        return '请填写有效数字'
    return ''
}

// 按最长输入链分层，保留同级节点原有上下顺序。
export function layoutRules(nodes: Rule[]) {
    const layers = new Map<string, number>()
    const pending = [...nodes].sort((a, b) => a.y - b.y)
    while (pending.length) {
        const index = pending.findIndex((n) =>
            n.inputs.every((id) => layers.has(sourceId(id)))
        )
        if (index < 0) return nodes
        const [node] = pending.splice(index, 1)
        layers.set(
            node.id,
            Math.max(
                0,
                ...node.inputs.map((id) => (layers.get(sourceId(id)) ?? 0) + 1)
            )
        )
    }
    const groups = new Map<number, string[]>()
    for (const [id, layer] of layers) {
        const ids = groups.get(layer) ?? []
        ids.push(id)
        groups.set(layer, ids)
    }
    const max = Math.max(...Array.from(groups.values(), (ids) => ids.length))
    return nodes.map((node) => {
        const layer = layers.get(node.id) ?? 0
        const ids = groups.get(layer) ?? []
        return {
            ...node,
            x: 40 + layer * 260,
            y: 40 + (max - ids.length) * 60 + ids.indexOf(node.id) * 120,
        }
    })
}

// 只解释编译器明确标记的节点前缀，列名、常量和正文可能恰好包含同样的短标识。
const nodeIssue = /^节点 ([A-Za-z0-9_-]{1,64})(?::(true|false))?(?=\s|$)/
export function issueNode(message: string) {
    return nodeIssue.exec(message)?.[1]
}
export function formatIssue(nodes: Rule[], message: string) {
    return message.replace(nodeIssue, (_, id: string, branch?: string) => {
        const index = nodes.findIndex((node) => node.id === id)
        if (index < 0) return '未找到节点'
        const port =
            branch === 'true' ? ' · True' : branch === 'false' ? ' · False' : ''
        return (
            '节点 ' + (index + 1) + ' · ' + meta(nodes[index].kind).name + port
        )
    })
}
