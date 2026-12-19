<template>
    <ont-management-dialog
        :title="item ? '编辑目标函数' : '添加目标函数'"
        width="min(680px,96vw)"
        @close="emit('close')">
        <el-form
            label-position="top"
            @submit.prevent>
            <template v-if="!draft">
                <el-segmented
                    aria-label="函数类型"
                    v-model="kind"
                    :options="options" />
                <tool-picker
                    :key="kind"
                    :read="read"
                    name="目标函数"
                    :size="20"
                    :label="(r) => r.name + ' · V' + r.release"
                    :disabled="(r) => !r.release || loading"
                    @update:model-value="(r) => r && choose(r)" />
            </template>
            <template v-else>
                <p>
                    {{ draft.kind === 'LOGIC' ? 'AIP Logic' : '助手' }} ·
                    {{ resourceName || draft.resourceId }} · V{{
                        draft.release
                    }}
                    <el-button
                        link
                        type="primary"
                        @click="replace">
                        重新选择
                    </el-button>
                    <el-button
                        v-if="summary"
                        link
                        type="primary"
                        @click="versions = true">
                        选择版本
                    </el-button>
                </p>
                <el-form-item
                    label="目标名称"
                    required>
                    <el-input
                        v-model="draft.name"
                        maxlength="64"
                        placeholder="为本次比较中的目标命名" />
                </el-form-item>
                <h4>将函数输入映射到用例列</h4>
                <p v-if="!Object.keys(draft.bindings).length">
                    该函数无需输入。
                </p>
                <el-form-item
                    v-for="(_, key) in draft.bindings"
                    :key="key"
                    :label="String(key)"
                    required>
                    <el-select
                        v-model="draft.bindings[key]"
                        filterable
                        placeholder="选择用例列">
                        <el-option
                            v-for="c in columns"
                            :key="c"
                            :value="c" />
                    </el-select>
                </el-form-item>
            </template>
            <el-button
                v-if="!draft && summary"
                link
                type="primary"
                @click="versions = true">
                选择版本
            </el-button>
            <el-alert
                v-if="error"
                :closable="false"
                type="error"
                :title="error" />
        </el-form>
        <template #footer>
            <el-button @click="emit('close')">取消</el-button>
            <el-button
                :disabled="!draft || !valid"
                type="primary"
                :loading="loading"
                @click="draft && emit('apply', draft)">
                确定
            </el-button>
        </template>
        <eval-versions
            v-if="versions && summary"
            :agent="summary"
            :logic="kind === 'AIP Logic'"
            @close="versions = false"
            @choose="choose" />
    </ont-management-dialog>
</template>
<script setup lang="ts">
import { computed, onScopeDispose, ref, shallowRef } from 'vue'
import {
    ElAlert,
    ElButton,
    ElForm,
    ElFormItem,
    ElInput,
    ElSelect,
    ElOption,
    ElSegmented,
} from 'element-plus'
import { OntManagementDialog, usePermissions } from '@ontoaxis/ui'
import { functionStatus } from '../studio/run-api'
import { failureMessage } from '@ontoaxis/web'
import { type Summary as Agent, listAgents } from '../studio/api'
import {
    listFunctions,
    readFunction,
    type Summary as Logic,
} from '../logic/api'
import ToolPicker from '../tools/tool-picker.vue'
import EvalVersions from '../studio/eval-versions.vue'
import type { Target } from './api'
const { item, columns } = defineProps<{ item?: Target; columns: string[] }>()
const emit = defineEmits<{ close: []; apply: [value: Target] }>()
const { canOperate } = usePermissions()
const options = ['AIP Logic', '助手'].filter((name) =>
    canOperate(name === '助手' ? '/aip/evals' : '/aip/logic', 'update')
)
const kind = ref(
    item ? (item.kind === 'AGENT' ? '助手' : 'AIP Logic') : options[0]
)
const draft = ref<Target | undefined>(
    item ? { ...item, bindings: { ...item.bindings } } : undefined
)
const summary = shallowRef<Agent | Logic>(),
    versions = ref(false),
    resourceName = ref(''),
    loading = ref(false),
    error = ref('')
const valid = computed(
    () =>
        draft.value?.name.trim() &&
        Object.values(draft.value.bindings).every((v) => columns.includes(v))
)
const controller = new AbortController()
onScopeDispose(() => controller.abort())
function replace() {
    draft.value = undefined
    summary.value = undefined
    error.value = ''
}
async function read(
    q: string,
    p: number,
    s: AbortSignal
): Promise<{ items: (Agent | Logic)[]; total: number }> {
    return kind.value === '助手'
        ? listAgents(q, false, p, s, '', true)
        : listFunctions(q, p, s, '', true)
}
async function choose(row: Agent | Logic) {
    versions.value = false
    const logic = 'published' in row
    loading.value = true
    error.value = ''
    try {
        if (
            !logic &&
            !(await functionStatus(row.id, row.release, controller.signal))
                .enabled
        ) {
            summary.value = row
            error.value = '此版本未启用助手只读函数，请选择其他已发布版本。'
            return
        }
        const keys = logic
            ? (await readFunction(row.id, row.release, controller.signal))
                  .definition.inputs
            : ['question']
        resourceName.value = row.name
        summary.value = row
        kind.value = logic ? 'AIP Logic' : '助手'
        draft.value = {
            name: row.name.slice(0, 64),
            resourceId: row.id,
            release: row.release,
            kind: logic ? 'LOGIC' : 'AGENT',
            bindings: Object.fromEntries(
                keys.map((k, i) => [
                    k,
                    columns.includes(k) ? k : i === 0 ? columns[0] : '',
                ])
            ),
        }
    } catch (e) {
        error.value = failureMessage(e)
    } finally {
        loading.value = false
    }
}
</script>
