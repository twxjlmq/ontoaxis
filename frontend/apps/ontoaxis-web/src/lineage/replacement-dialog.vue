<template>
    <el-drawer
        :model-value="true"
        direction="btt"
        append-to-body
        title="替换模型"
        :size="compact ? '93dvh' : 'min(85dvh, 510px)'"
        :show-close="!saving"
        :close-on-press-escape="!saving"
        :close-on-click-modal="false"
        @close="emit('close')">
        <el-skeleton
            v-if="loading"
            animated
            :rows="5" />
        <div
            v-else
            class="ont-replace">
            <el-alert
                v-if="error"
                :title="error"
                type="error"
                :closable="false" />
            <template v-if="preview">
                <div
                    v-if="preview.sources.length"
                    class="ont-columns">
                    <el-form
                        label-position="top"
                        :disabled="locked">
                        <div class="ont-description">
                            从 AIP Logic
                            最新工作稿中查找直接调用。每个函数独立保存为新修订，当前发布版保持不变。
                        </div>
                        <el-form-item label="原模型">
                            <el-select
                                v-model="source"
                                filterable
                                aria-label="原模型"
                                @change="reset">
                                <el-option
                                    v-for="m in preview.sources"
                                    :key="m.key"
                                    :value="m.key"
                                    :label="m.label" />
                            </el-select>
                        </el-form-item>
                        <el-form-item label="替换为">
                            <el-select
                                v-model="target"
                                filterable
                                aria-label="替换为"
                                placeholder="选择可用模型">
                                <el-option
                                    v-for="m in preview.targets"
                                    :key="m.key"
                                    :value="m.key"
                                    :label="m.label"
                                    :disabled="m.key === source" />
                            </el-select>
                        </el-form-item>
                        <el-alert
                            v-if="
                                !preview.targets.some((m) => m.key !== source)
                            "
                            type="info"
                            title="暂无其他可用模型。"
                            :closable="false" />
                    </el-form>
                    <el-card
                        shadow="never"
                        :body-style="{ maxHeight: '170px', overflow: 'auto' }">
                        <template #header>
                            <div class="ont-header">
                                <strong>
                                    使用位置 · {{ matches.length }} 个函数
                                </strong>
                                <el-checkbox
                                    :disabled="locked"
                                    :model-value="all"
                                    :indeterminate="selected.length > 0 && !all"
                                    @change="selectAll(Boolean($event))">
                                    全选
                                </el-checkbox>
                            </div>
                        </template>
                        <el-checkbox-group
                            v-model="selected"
                            :disabled="locked"
                            aria-label="使用位置">
                            <div
                                v-for="{ draft, blocks } in matches"
                                :key="draft.summary.id"
                                class="ont-row">
                                <el-checkbox :value="draft.summary.id">
                                    {{ draft.summary.name }} · V{{
                                        draft.summary.version
                                    }}
                                </el-checkbox>
                                <div class="ont-help">
                                    步骤 · {{ blocks.join('、') }}
                                </div>
                                <div
                                    v-if="outcomes[draft.summary.id]"
                                    role="status">
                                    {{ outcomes[draft.summary.id] }}
                                </div>
                            </div>
                        </el-checkbox-group>
                    </el-card>
                </div>
                <el-alert
                    v-else
                    title="没有可替换的模型步骤。"
                    type="info"
                    :closable="false" />
                <details v-if="preview.skipped.length">
                    <summary>
                        已跳过 {{ preview.skipped.length }} 个函数
                    </summary>
                    <p
                        v-for="(reason, i) in preview.skipped"
                        :key="i">
                        {{ reason }}
                    </p>
                </details>
            </template>
        </div>
        <template #footer>
            <div class="ont-footer">
                <div
                    v-if="preview"
                    role="status">
                    {{ summary }}
                </div>
                <el-button
                    v-if="!loading"
                    :disabled="saving"
                    @click="load">
                    重新读取
                </el-button>
                <el-button
                    :disabled="saving"
                    @click="emit('close')">
                    {{ done ? '关闭' : '取消' }}
                </el-button>
                <el-button
                    v-if="!done"
                    :loading="saving"
                    :disabled="!ready"
                    type="primary"
                    @click="confirming = true">
                    替换模型
                </el-button>
            </div>
        </template>
    </el-drawer>
    <ont-confirm-dialog
        v-if="confirming"
        title="确认替换模型"
        :message="
            summary + '。将按当前修订逐项保存，失败的函数不会影响已保存的修订。'
        "
        confirm-text="确认替换"
        confirm-icon="lucide:replace"
        @close="confirming = false"
        @confirm="submit" />
</template>
<script setup lang="ts">
import { computed, onScopeDispose, ref, shallowRef } from 'vue'
import { useMediaQuery } from '@vueuse/core'
import {
    ElAlert,
    ElButton,
    ElCard,
    ElCheckbox,
    ElCheckboxGroup,
    ElDrawer,
    ElForm,
    ElFormItem,
    ElOption,
    ElSelect,
    ElSkeleton,
} from 'element-plus'
import { OntConfirmDialog, notifyListChange } from '@ontoaxis/ui'
import { aiLogicPath, fetchAipModels } from '@ontoaxis/aip'
import { failureMessage, HttpError } from '@ontoaxis/web'
import type { Resource } from './api'
import {
    bindingKey,
    choices,
    previewModels,
    replaceModel,
} from './model-replacement'

const props = defineProps<{ functions: Resource[]; sourceId?: string }>()
const compact = useMediaQuery('(max-width: 720px)')
const emit = defineEmits<{ close: [] }>()
const preview = shallowRef<Awaited<ReturnType<typeof previewModels>>>()
const source = ref(''),
    target = ref(''),
    selected = ref<string[]>([])
const loading = ref(false),
    confirming = ref(false),
    saving = ref(false),
    done = ref(false)
const locked = computed(() => saving.value || done.value)
const outcomes = ref<Record<string, string>>({}),
    saved = ref(0),
    error = ref('')
const controller = new AbortController()
onScopeDispose(() => controller.abort())
const matches = computed(() =>
    (preview.value?.drafts ?? [])
        .map((draft) => ({
            draft,
            blocks: draft.definition.blocks
                .filter(
                    (b) => b.kind === 'LLM' && bindingKey(b) === source.value
                )
                .map((b) => b.name),
        }))
        .filter((m) => m.blocks.length)
)
const all = computed(
    () =>
        matches.value.length > 0 &&
        selected.value.length === matches.value.length
)
const chosen = computed(() =>
    matches.value.filter((m) => selected.value.includes(m.draft.summary.id))
)
const current = computed(() =>
    preview.value?.sources.find((m) => m.key === source.value)
)
const next = computed(() =>
    preview.value?.targets.find((m) => m.key === target.value)
)
const ready = computed(
    () =>
        !loading.value &&
        !locked.value &&
        chosen.value.length > 0 &&
        current.value &&
        next.value &&
        source.value !== target.value
)
const summary = computed(() => {
    if (done.value)
        return (
            '已保存 ' +
            saved.value +
            ' / ' +
            chosen.value.length +
            (saved.value === chosen.value.length
                ? ' 个函数。请在 AIP Logic 中测试并按需发布。'
                : ' 个函数。未确认的结果请重新读取后核对。')
        )
    const total = chosen.value.reduce((count, m) => count + m.blocks.length, 0)
    return (
        '已选 ' +
        chosen.value.length +
        ' 个函数，' +
        total +
        ' 个步骤' +
        (next.value
            ? ' · ' + current.value?.label + ' → ' + next.value.label
            : '')
    )
})
function selectAll(value: boolean) {
    selected.value = value ? matches.value.map((m) => m.draft.summary.id) : []
}
function reset() {
    target.value = ''
    selectAll(!props.sourceId)
}
async function load() {
    if (loading.value || saving.value) return
    loading.value = true
    error.value = ''
    done.value = false
    saved.value = 0
    outcomes.value = {}
    preview.value = undefined
    try {
        preview.value = await previewModels(
            props.functions,
            props.sourceId,
            controller.signal
        )
        source.value = preview.value.sources[0]?.key ?? ''
        reset()
    } catch (reason) {
        error.value = failureMessage(reason)
    } finally {
        loading.value = false
    }
}

async function submit() {
    confirming.value = false
    const replacement = next.value
    if (!ready.value || !replacement) return
    saving.value = true
    error.value = ''
    try {
        const models = choices(await fetchAipModels(controller.signal))
        if (!models.some((m) => m.key === replacement.key)) {
            error.value = '目标模型或服务商版本已变化，请重新读取。'
            return
        }
        for (const { draft } of chosen.value) {
            if (controller.signal.aborted) break
            const id = draft.summary.id
            outcomes.value[id] = '正在保存…'
            try {
                const result = await replaceModel(
                    draft,
                    source.value,
                    replacement.binding
                )
                outcomes.value[id] = result.message
                if (result.saved) saved.value++
            } catch (reason) {
                outcomes.value[id] = failureMessage(reason)
                if (
                    reason instanceof HttpError &&
                    [401, 403].includes(reason.status)
                ) {
                    error.value = '身份或权限已变化，已停止后续保存。'
                    break
                }
            }
        }
    } catch (reason) {
        error.value = failureMessage(reason)
    } finally {
        saving.value = false
        done.value = true
        if (saved.value) notifyListChange(aiLogicPath)
    }
}
void load()
</script>
<style scoped>
.ont-replace {
    display: grid;
    gap: 16px;
    overflow-wrap: anywhere;
}
.ont-columns {
    display: grid;
    grid-template-columns: minmax(0, 2fr) minmax(0, 3fr);
    gap: 24px;
}
.ont-description {
    margin-bottom: 12px;
    color: var(--el-text-color-regular);
    line-height: 1.6;
}
.ont-footer {
    display: flex;
    align-items: center;
    justify-content: flex-end;
    flex-wrap: wrap;
    gap: 8px;
}
.ont-footer > div {
    margin-right: auto;
    text-align: left;
    flex: 1 1 260px;
    overflow-wrap: anywhere;
}
.ont-header {
    display: flex;
    align-items: center;
    justify-content: space-between;
    gap: 8px;
}
.ont-row {
    padding-bottom: 8px;
}
.ont-row + .ont-row {
    border-top: 1px solid var(--el-border-color-lighter);
    padding-top: 8px;
}
.ont-help {
    color: var(--el-text-color-secondary);
    font-size: var(--el-font-size-small);
    margin: 0 0 6px 22px;
}
summary {
    cursor: pointer;
}
@media (max-width: 720px) {
    .ont-footer > div {
        flex-basis: 100%;
    }
    .ont-columns {
        grid-template-columns: minmax(0, 1fr);
        gap: 4px;
    }
}
</style>
