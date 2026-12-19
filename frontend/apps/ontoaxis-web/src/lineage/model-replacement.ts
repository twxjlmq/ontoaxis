import {
    fetchAipModels,
    readAiLogic,
    saveAiLogic,
    validateAiLogic,
} from '@ontoaxis/aip'
import { failureMessage, HttpError } from '@ontoaxis/web'
import type { Resource } from './api'

type Detail = Awaited<ReturnType<typeof readAiLogic>>
type Model = Awaited<ReturnType<typeof fetchAipModels>>[number]
type Binding = Pick<
    Detail['definition']['blocks'][number],
    'resourceId' | 'model' | 'version'
>

export function bindingKey(b: Binding) {
    return JSON.stringify([b.resourceId, b.version, b.model])
}
function choice(b: Binding, model?: Model) {
    return {
        key: bindingKey(b),
        label: (model?.label ?? '未登记 · ' + b.model) + ' · V' + b.version,
        binding: {
            resourceId: b.resourceId,
            model: b.model,
            version: b.version,
        },
    }
}
export function choices(models: Model[]) {
    return models.map((m) =>
        choice(
            {
                resourceId: m.providerId,
                version: m.providerVersion,
                model: m.model,
            },
            m
        )
    )
}

export async function previewModels(
    functions: Resource[],
    sourceId: string | undefined,
    signal: AbortSignal
) {
    const providers = await fetchAipModels(signal)
    const sources = new Map<string, ReturnType<typeof choice>>()
    const drafts: Detail[] = []
    const skipped: string[] = []
    // 按图上已选资源分批读取。发布节点和当前工作稿可能使用不同的模型。
    for (let i = 0; i < functions.length; i += 4) {
        signal.throwIfAborted()
        const part = functions.slice(i, i + 4)
        const results = await Promise.allSettled(
            part.map((r) => readAiLogic(r.id, 0, signal))
        )
        signal.throwIfAborted()
        for (const [index, result] of results.entries()) {
            if (result.status === 'rejected') {
                if (
                    result.reason instanceof HttpError &&
                    result.reason.status === 401
                )
                    throw result.reason
                skipped.push(
                    part[index].name + ' · ' + failureMessage(result.reason)
                )
                continue
            }
            const item = result.value
            const models = item.definition.blocks.filter(
                (b) =>
                    b.kind === 'LLM' &&
                    b.model &&
                    b.resourceId &&
                    (!sourceId || b.resourceId + '/' + b.model === sourceId)
            )
            if (!models.length) {
                skipped.push(item.summary.name + ' · 当前工作稿未使用所选模型')
                continue
            }
            drafts.push(item)
            for (const model of models) {
                sources.set(
                    bindingKey(model),
                    choice(
                        model,
                        providers.find(
                            (p) =>
                                p.providerId === model.resourceId &&
                                p.model === model.model
                        )
                    )
                )
            }
        }
    }
    return {
        sources: [...sources.values()],
        targets: choices(providers),
        drafts,
        skipped,
    }
}

// 只替换同一服务商、模型和配置版本的直接调用。保持提示词、绑定和其他步骤原样。
export async function replaceModel(
    item: Detail,
    source: string,
    target: Binding
) {
    const definition = {
        ...item.definition,
        blocks: item.definition.blocks.map((b) =>
            b.kind === 'LLM' && bindingKey(b) === source
                ? { ...b, ...target }
                : b
        ),
    }
    const issue = validateAiLogic(definition)
    if (issue) return { saved: false, message: '未提交 · ' + issue }
    const saved = await saveAiLogic(
        item.summary,
        definition,
        '工作流血缘 · 替换模型'
    )
    if (
        saved.summary.id !== item.summary.id ||
        saved.summary.version !== item.summary.version + 1 ||
        saved.summary.published
    )
        throw new Error('Unexpected draft revision')
    return { saved: true, message: '已保存 · V' + saved.summary.version }
}
