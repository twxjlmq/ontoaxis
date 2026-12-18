import type { components } from '@ontoaxis/contract/management'
import {
    boolean,
    failureMessage,
    HttpError,
    integer,
    list,
    parseRecordAudit,
    record,
    requestJson,
    string,
} from '@ontoaxis/web'

type Schema = components['schemas']
export type Definition = Schema['WorkshopDefinitionVO']
export type Widget = Schema['WorkshopWidgetVO']
export type WorkshopEvent = Schema['WorkshopEventVO']
export type Transform = Schema['WorkshopTransformVO']
export type SectionLayout = Schema['WorkshopLayoutVO']
export type WidgetButton = Schema['WorkshopButtonVO']
export type Control = Schema['WorkshopControlVO']
export type Analysis = Schema['WorkshopAnalysisVO']
export type Variable = Schema['WorkshopVariableVO']
export type Page = Schema['WorkshopPageVO']
export type Section = Schema['WorkshopSectionVO']
export type Summary = Schema['WorkshopSummaryVO']
export type Detail = Schema['WorkshopDetailVO']

export const path = '/workshop/apps'
const base = '/api/workshop/app'
const endpoint = (id: string) => base + '/' + encodeURIComponent(id)

export const kinds = {
    LIST: '对象列表',
    OBJECT_PICKER: '对象下拉框',
    OBJECT_SELECTOR: '对象选择器',
    DROPDOWN: '字符串下拉框',
    DATE_PICKER: '日期选择器',
    TEXT_INPUT: '文本输入',
    NUMBER_INPUT: '数字输入',
    CHECKBOX: '复选框',
    BUTTON_GROUP: '按钮组',
    PIVOT: '透视表',
    XY: 'XY 图表',
    PIE: '饼图',
    BUTTON: '按钮',
    FILTER: '筛选列表',
    TABLE: '对象表格',
    DETAIL: '对象详情',
    METRIC: '指标卡',
    CHART: '柱状图',
    GRAPH: '关系图',
    TEXT: '文本',
    FUNCTION: 'Logic 函数',
    ACTION: '动作',
} satisfies Record<Widget['kind'], string>
export const variables = {
    OBJECT_SET: '对象集合',
    STRING: '字符串',
    NUMBER: '数字',
    BOOLEAN: '布尔值',
} satisfies Record<Variable['kind'], string>

export function message(e: unknown) {
    if (e instanceof HttpError) {
        if (e.status === 413)
            return '结果超过展示范围，请缩小筛选范围或更换分组属性。'
        if (e.status === 404) return '未找到可用的应用、版本或绑定资源。'
        if (e.status === 422)
            return '请检查页面布局、对象字段、参数绑定与发布版本。'
        if (e.status === 409) return '版本或引用已变化，请重新打开核对。'
    }
    return failureMessage(e)
}

function choice<T extends string>(
    options: Record<T, string>,
    value: unknown
): T {
    const key = string(value)
    if (!Object.hasOwn(options, key)) throw new Error('Unknown option')
    return key as T
}

function summary(value: unknown): Summary {
    const row = record(value)
    const audit = parseRecordAudit(row.audit)
    if (!audit) throw new Error('Missing audit')
    return {
        id: string(row.id),
        name: string(row.name),
        description: string(row.description),
        release: integer(row.release),
        version: integer(row.version),
        changed: boolean(row.changed),
        audit,
    }
}
function named(item: Record<string, unknown>) {
    return { id: string(item.id), name: string(item.name) }
}
function layout(value: unknown): SectionLayout {
    const row = record(value)
    return {
        parent: string(row.parent),
        mode: choice({ INLINE: '', DRAWER: '', MODAL: '' }, row.mode),
        width: integer(row.width),
        height: integer(row.height),
        side: choice({ LEFT: '', RIGHT: '' }, row.side),
        collapsible: boolean(row.collapsible),
        collapsed: boolean(row.collapsed),
        visibleWhen: string(row.visibleWhen),
        stateVariable: string(row.stateVariable),
    }
}
function transform(value: unknown): Transform {
    const row = record(value)
    return {
        kind: choice(
            {
                CONCAT: '',
                UPPER: '',
                LOWER: '',
                EQUALS: '',
                NOT: '',
                AND: '',
                OR: '',
                ADD: '',
                INTERSECT: '',
                UNION: '',
                SUBTRACT: '',
            },
            row.kind
        ),
        left: string(row.left),
        right: string(row.right),
    }
}
function event(value: unknown): WorkshopEvent {
    const row = record(value)
    return {
        kind: choice(
            {
                SET: '',
                RESET: '',
                RECOMPUTE: '',
                NAVIGATE: '',
                OPEN: '',
                CLOSE: '',
                TOGGLE: '',
                EXPAND: '',
                COLLAPSE: '',
            },
            row.kind
        ),
        source: string(row.source),
        target: string(row.target),
        when: string(row.when),
    }
}

function button(value: unknown): WidgetButton {
    const r = record(value)
    return {
        label: string(r.label),
        style: choice({ PRIMARY: '', DEFAULT: '', DANGER: '' }, r.style),
        disabledWhen: string(r.disabledWhen),
        events: list(r.events, event),
    }
}
function control(value: unknown): Control {
    const r = record(value)
    return {
        variable: string(r.variable),
        placeholder: string(r.placeholder),
        multiline: boolean(r.multiline),
        options: list(r.options, string),
    }
}
function analysis(value: unknown): Analysis {
    const r = record(value)
    return {
        operator: choice(
            { COUNT: '', SUM: '', AVG: '', MAX: '', MIN: '' },
            r.operator
        ),
        measure: string(r.measure),
        display: choice(
            { TABLE: '', BAR: '', LINE: '', AREA: '', PIE: '', DONUT: '' },
            r.display
        ),
    }
}
function widget(value: unknown): Widget {
    const row = record(value)
    return {
        ...named(row),
        kind: choice(kinds, row.kind),
        ...(row.control == null ? {} : { control: control(row.control) }),
        ...(row.analysis == null ? {} : { analysis: analysis(row.analysis) }),
        ...(row.buttons == null ? {} : { buttons: list(row.buttons, button) }),
        ...(row.selection == null ? {} : { selection: string(row.selection) }),
        ...(row.events == null ? {} : { events: list(row.events, event) }),
        source: string(row.source),
        fields: list(row.fields, string),
        text: string(row.text),
        refId: string(row.refId),
        version: integer(row.version),
        bindings: Object.fromEntries(
            Object.entries(record(row.bindings)).map(([k, v]) => [k, string(v)])
        ),
    }
}
function detail(value: unknown): Detail {
    const row = record(value)
    const d = record(row.definition)
    return {
        summary: summary(row.summary),
        definition: {
            name: string(d.name),
            description: string(d.description),
            variables: list(d.variables, (v) => {
                const r = record(v)
                return {
                    ...named(r),
                    kind: choice(variables, r.kind),
                    ...(r.transform == null
                        ? {}
                        : { transform: transform(r.transform) }),
                    typeId: string(r.typeId),
                    value: string(r.value),
                }
            }),
            pages: list(d.pages, (v) => {
                const p = record(v)
                return {
                    ...named(p),
                    sections: list(p.sections, (x) => {
                        const s = record(x)
                        return {
                            ...named(s),
                            columns: integer(s.columns),
                            ...(s.layout == null
                                ? {}
                                : { layout: layout(s.layout) }),
                            widgets: list(s.widgets, widget),
                        }
                    }),
                }
            }),
        },
    }
}

export async function fetchApps(q: string, page: number, signal: AbortSignal) {
    const params = new URLSearchParams({
        q,
        page: String(page),
        pageSize: '20',
    })
    const r = record(
        await requestJson(base + '/list?' + params, undefined, { signal })
    )
    return { items: list(r.items, summary), total: integer(r.total) }
}
export async function fetchApp(
    id: string,
    release: number,
    signal: AbortSignal
) {
    return detail(
        await requestJson(
            endpoint(id) + '/detail?release=' + release,
            undefined,
            { signal }
        )
    )
}
export async function runApp(id: string, signal: AbortSignal) {
    return detail(
        await requestJson(endpoint(id) + '/run', undefined, { signal })
    )
}
export async function saveApp(definition: Definition, current?: Summary) {
    return detail(
        await requestJson(
            current ? endpoint(current.id) + '/update' : base + '/create',
            {
                version: current?.version ?? 0,
                definition,
            } satisfies Schema['WorkshopWriteVO']
        )
    )
}
export async function publishApp(row: Summary, release: number) {
    const body = release
        ? ({
              version: row.version,
              release,
          } satisfies Schema['WorkshopRollbackVO'])
        : ({ version: row.version } satisfies Schema['WorkshopVersionVO'])
    return detail(
        await requestJson(
            endpoint(row.id) + (release ? '/rollback' : '/publish'),
            body
        )
    )
}
export async function copyApp(row: Summary) {
    return detail(
        await requestJson(endpoint(row.id) + '/copy', {
            version: row.version,
        } satisfies Schema['WorkshopVersionVO'])
    )
}
export function deleteApp(row: Summary) {
    return requestJson(endpoint(row.id) + '/delete', {
        version: row.version,
    } satisfies Schema['WorkshopVersionVO'])
}
