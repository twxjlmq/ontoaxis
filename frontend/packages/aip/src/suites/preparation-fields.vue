<template>
    <el-card
        class="ont-preparation"
        shadow="never">
        <header>
            <strong>准备操作</strong>
            <el-button
                v-if="editable && !active"
                link
                type="primary"
                @click="active = true">
                ＋ 添加准备函数
            </el-button>
            <el-button
                v-else-if="editable"
                link
                type="danger"
                @click="clear(false)">
                移除准备函数
            </el-button>
        </header>
        <p v-if="active">
            选择仅含应用动作、读取对象属性、常量和条件的已发布 AIP
            Logic，至少包含一个动作，输入不超过 12
            个。准备动作不计入目标的预期变更。
        </p>
        <tool-picker
            v-if="active && !preparation && editable"
            name="准备函数"
            :read="published"
            :label="(r) => r.name + ' · V' + r.release"
            @update:model-value="(r) => r && choose(r)" />
        <template v-if="preparation">
            <header>
                <strong>
                    {{ summary?.name || '准备函数' }} · V{{
                        preparation.release
                    }}
                </strong>
                <div v-if="editable">
                    <el-button
                        v-if="summary"
                        link
                        type="primary"
                        @click="versions = true">
                        选择版本
                    </el-button>
                    <el-button
                        link
                        type="primary"
                        @click="clear(true)">
                        更换函数
                    </el-button>
                </div>
            </header>
            <small v-if="actions.length">
                准备动作 · {{ actions.join(' → ') }}
            </small>
            <small v-if="actions.length">
                在用例列中填写动作编号（如
                @1）可引用准备对象。目标动作还需绑定准备后的版本号。
            </small>
            <el-alert
                v-if="error"
                :title="error"
                :closable="false"
                type="error">
                <el-button
                    link
                    @click="attempt++">
                    重新读取
                </el-button>
            </el-alert>
            <div class="ont-inputs">
                <el-form-item
                    v-for="(_, name) in preparation.bindings"
                    :key="name"
                    :label="'准备参数 · ' + name"
                    required>
                    <el-select
                        v-model="preparation.bindings[name]"
                        :aria-label="'准备参数 · ' + name"
                        filterable
                        placeholder="选择用例列">
                        <el-option
                            v-for="col in columns"
                            :key="col"
                            :value="col" />
                    </el-select>
                </el-form-item>
            </div>
        </template>
        <eval-versions
            v-if="versions && summary"
            :agent="summary"
            logic
            @close="versions = false"
            @choose="choose" />
    </el-card>
</template>
<script setup lang="ts">
import { computed, ref, shallowRef, watch } from 'vue'
import {
    ElCard,
    ElAlert,
    ElButton,
    ElFormItem,
    ElSelect,
    ElOption,
} from 'element-plus'
import { failureMessage } from '@ontoaxis/web'
import { listFunctions, readFunction, type Summary } from '../logic/api'
import ToolPicker from '../tools/tool-picker.vue'
import EvalVersions from '../studio/eval-versions.vue'
import type { Scenario } from './api'
const { columns } = defineProps<{ columns: string[]; editable: boolean }>()
const preparation = defineModel<Scenario['preparation']>()
const emit = defineEmits<{ status: [issue: string] }>()
const active = ref(!!preparation.value),
    summary = shallowRef<Summary>(),
    actions = ref<string[]>([]),
    versions = ref(false),
    attempt = ref(0),
    loading = ref(false),
    error = ref('')
function published(q: string, p: number, signal: AbortSignal) {
    return listFunctions(q, p, signal, '', true)
}
function clear(picking: boolean) {
    preparation.value = undefined
    active.value = picking
    summary.value = undefined
    versions.value = false
}
function choose(row: Pick<Summary, 'id' | 'release'>) {
    versions.value = false
    if (
        preparation.value?.resourceId === row.id &&
        preparation.value.release === row.release
    )
        return
    preparation.value = {
        resourceId: row.id,
        release: row.release,
        bindings: { ...(preparation.value?.bindings ?? {}) },
    }
}
watch(
    [
        () => preparation.value?.resourceId,
        () => preparation.value?.release,
        attempt,
    ],
    async (_, __, cleanup) => {
        const value = preparation.value
        error.value = ''
        actions.value = []
        loading.value = !!value
        if (!value) return
        const controller = new AbortController()
        cleanup(() => controller.abort())
        try {
            const detail = await readFunction(
                value.resourceId,
                value.release,
                controller.signal
            )
            if (controller.signal.aborted) return
            summary.value = detail.summary
            const { blocks, inputs } = detail.definition
            if (
                !detail.summary.published ||
                inputs.length > 12 ||
                !blocks.some((b) => b.kind === 'ACTION') ||
                blocks.some(
                    (b) =>
                        ![
                            'ACTION',
                            'VARIABLE',
                            'CONDITION',
                            'OBJECT_READ',
                        ].includes(b.kind)
                )
            ) {
                error.value =
                    '该版本不符合准备函数要求，请选择包含动作且无外部调用的发布版本。'
                return
            }
            actions.value = blocks
                .filter((b) => b.kind === 'ACTION')
                .map((b, i) => b.name + ' (@' + (i + 1) + ')')
            const bindings = inputs.map((key) => {
                if (Object.hasOwn(value.bindings, key)) {
                    const current = value.bindings[key]
                    if (columns.includes(current))
                        return [key, current] as const
                }
                const fallback = columns.includes(key) ? key : ''
                return [key, fallback] as const
            })
            value.bindings = Object.fromEntries(bindings)
        } catch (e) {
            if (!controller.signal.aborted) error.value = failureMessage(e)
        } finally {
            if (!controller.signal.aborted) loading.value = false
        }
    },
    { immediate: true }
)
const issue = computed(() => {
    if (!active.value) return ''
    if (!preparation.value) return '请选择已发布的准备函数。'
    if (loading.value) return '正在核对准备函数。'
    if (error.value) return '请先解决准备函数配置错误。'
    if (
        Object.values(preparation.value.bindings).some(
            (c) => !columns.includes(c)
        )
    )
        return '请将准备函数的每个输入映射到用例列。'
    return ''
})
watch(issue, (v) => emit('status', v), { immediate: true })
</script>
<style scoped>
.ont-preparation {
    margin: 12px 0;
    overflow-wrap: anywhere;
}
header {
    display: flex;
    align-items: center;
    justify-content: space-between;
    gap: 8px;
    flex-wrap: wrap;
}
.ont-inputs {
    display: grid;
    gap: 0 16px;
    grid-template-columns: repeat(auto-fit, minmax(min(220px, 100%), 1fr));
}
p,
small {
    color: var(--el-text-color-secondary);
    line-height: 1.6;
}
small {
    display: block;
    margin: 8px 0;
}
</style>
