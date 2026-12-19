import { logicWorkshopBindings } from '@ontoaxis/logic'
import { workshopLineage } from '@ontoaxis/workshop'
import { automationLineage } from '@ontoaxis/automation'
import { failureMessage, HttpError } from '@ontoaxis/web'
import type { Resource } from './api'

type App = Awaited<ReturnType<typeof workshopLineage.fetchApp>>
type Rule = Awaited<ReturnType<typeof automationLineage.fetchRule>>
type Fn = Awaited<ReturnType<typeof logicWorkshopBindings.fetchFunction>>
type Draft =
    { kind: 'WORKSHOP'; data: App } | { kind: 'AUTOMATION'; data: Rule }
type Reference = {
    label: string
    refId: string
    version: number
    set: (version: number) => void
}
type Change = Omit<Reference, 'set'> & {
    name: string
    target: number
    state: 'ready' | 'unchanged' | 'breaking' | 'error'
    message: string
}
export type Preview = {
    resource: Resource
    draft?: Draft
    changes: Change[]
    error?: string
}

export function issue(error: unknown) {
    return error instanceof HttpError && error.status === 409
        ? '版本冲突，请重新读取后核对'
        : failureMessage(error)
}

// 仅访问应用实际执行的函数位置。标识相同的动作、助手、集合与其他步骤均不参与替换。
function references(draft: Draft) {
    const refs: Reference[] = []
    function add(label: string, slot?: { refId: string; version: number }) {
        if (slot?.refId)
            refs.push({
                label,
                refId: slot.refId,
                version: slot.version,
                set: (value) => {
                    slot.version = value
                },
            })
    }
    if (draft.kind === 'AUTOMATION') {
        const rule = draft.data.definition
        if (!rule.steps.length && rule.functionId) {
            refs.push({
                label: '调用函数',
                refId: rule.functionId,
                version: rule.functionRelease,
                set: (value) => {
                    rule.functionRelease = value
                },
            })
        }
        for (const step of rule.steps)
            if (step.kind === 'FUNCTION') add(step.name, step)
    } else {
        for (const page of draft.data.definition.pages) {
            for (const section of page.sections) {
                for (const widget of section.widgets) {
                    const label = [page.name, section.name, widget.name].join(
                        ' / '
                    )
                    if (widget.kind === 'FUNCTION') add(label, widget)
                    if (widget.kind !== 'XY' || !widget.analysis) continue
                    add(label + ' · 主图层', widget.analysis.function)
                    widget.analysis.layers?.forEach((layer, index) =>
                        add(
                            label +
                                ' · ' +
                                (layer.name || '图层 ' + (index + 2)),
                            layer.function
                        )
                    )
                }
            }
        }
    }
    return refs
}

function incompatibility(before: Fn, after: Fn) {
    const previous = before.definition
    const next = after.definition
    if (previous.outputType !== next.outputType) return '返回类型变化'
    if (previous.inputs.length !== next.inputs.length) return '参数数量变化'
    // 参数按名称绑定，调整显示顺序不改变调用。对象集合须保持同一对象类型。
    for (const input of previous.inputs) {
        const replacement = next.inputs.find((it) => it.name === input.name)
        if (!replacement) return '缺少参数 ' + input.name
        if (
            replacement.type !== input.type ||
            (replacement.typeId ?? '') !== (input.typeId ?? '')
        )
            return '参数类型变化 · ' + input.name
    }
    return ''
}

function checker(versions: Map<string, number>, signal: AbortSignal) {
    const cache = new Map<string, Promise<Fn>>()
    function read(id: string, release: number) {
        signal.throwIfAborted()
        const key = id + '/' + release
        let request = cache.get(key)
        if (!request) {
            request = logicWorkshopBindings
                .fetchFunction(id, release, signal)
                .then((row) => {
                    if (
                        row.summary.id !== id ||
                        (release > 0 && row.summary.release !== release)
                    )
                        throw new Error('Unexpected function version')
                    return row
                })
            cache.set(key, request)
        }
        return request
    }
    return async ({ refId, version, label }: Reference): Promise<Change> => {
        const base = { label, refId, version, name: refId, target: 0 }
        try {
            const latest = (await read(refId, 0)).summary
            base.name = latest.name
            base.target = versions.get(refId) ?? latest.release
            if (!version || base.target < 1 || base.target > latest.release)
                return { ...base, state: 'error', message: '请检查发布版本' }
            if (base.target < version)
                return { ...base, state: 'unchanged', message: '保留更高版本' }
            const old = await read(refId, version)
            if (base.target === version)
                return { ...base, state: 'unchanged', message: '已是目标版本' }
            const next = await read(refId, base.target)
            const reason = incompatibility(old, next)
            return reason
                ? { ...base, state: 'breaking', message: reason }
                : { ...base, state: 'ready', message: '可升级' }
        } catch (e) {
            return { ...base, state: 'error', message: issue(e) }
        }
    }
}

async function readDraft(
    resource: Resource,
    signal: AbortSignal
): Promise<Draft> {
    const draft: Draft =
        resource.kind === 'WORKSHOP'
            ? {
                  kind: 'WORKSHOP',
                  data: await workshopLineage.fetchApp(resource.id, 0, signal),
              }
            : {
                  kind: 'AUTOMATION',
                  data: await automationLineage.fetchRule(
                      resource.id,
                      0,
                      signal
                  ),
              }
    if (draft.data.summary.id !== resource.id)
        throw new Error('Unexpected resource')
    return draft
}

export async function previewUpgrades(
    resources: Resource[],
    functions: string[],
    versions: Map<string, number>,
    publish: boolean,
    signal: AbortSignal
) {
    const check = checker(versions, signal)
    const preview: Preview[] = []
    for (const resource of resources) {
        signal.throwIfAborted()
        try {
            const draft = await readDraft(resource, signal)
            const changes: Change[] = []
            if (!publish) {
                for (const item of references(draft)) {
                    if (!functions.length || functions.includes(item.refId))
                        changes.push(await check(item))
                }
            }
            preview.push({ resource, draft, changes })
        } catch (e) {
            preview.push({ resource, changes: [], error: issue(e) })
        }
    }
    return preview
}

export function eligible(row: Preview, publish: boolean, partial: boolean) {
    if (!row.draft || row.error) return false
    if (publish)
        return (
            row.draft.kind === 'WORKSHOP' &&
            (!row.draft.data.summary.release || row.draft.data.summary.changed)
        )
    return (
        row.changes.some((c) => c.state === 'ready') &&
        (partial ||
            !row.changes.some(
                (c) => c.state === 'breaking' || c.state === 'error'
            ))
    )
}

// 确认对象必须与预览完全一致。再次读取后仍将原版本交给服务端做并发检查。
export async function applyUpgrade(
    row: Preview,
    publish: boolean,
    partial: boolean,
    signal: AbortSignal
): Promise<Preview> {
    if (!row.draft || !eligible(row, publish, partial))
        throw new Error('Missing preview')
    const draft = await readDraft(row.resource, signal)
    if (row.draft.data.summary.version !== draft.data.summary.version)
        return { ...row, error: '版本冲突，请重新读取后核对' }
    signal.throwIfAborted()
    if (!publish) {
        const slots = references(draft)
        for (const change of row.changes) {
            if (change.state !== 'ready') continue
            for (const slot of slots) {
                if (
                    slot.refId === change.refId &&
                    slot.version === change.version
                )
                    slot.set(change.target)
            }
        }
    }
    if (draft.kind === 'WORKSHOP') {
        draft.data = publish
            ? await workshopLineage.publishApp(draft.data.summary, 0)
            : await workshopLineage.saveApp(
                  draft.data.definition,
                  draft.data.summary
              )
    } else {
        draft.data = await automationLineage.saveRule(
            draft.data.definition,
            draft.data.summary
        )
    }
    const saved = draft.data.summary
    if (
        saved.id !== row.resource.id ||
        saved.version !== row.draft.data.summary.version + 1 ||
        (publish
            ? saved.release !== row.draft.data.summary.release + 1 ||
              saved.changed
            : saved.release !== row.draft.data.summary.release)
    )
        throw new Error('Unexpected resource revision')
    return { ...row, draft }
}
