<template>
    <ont-management-dialog
        title="隔离场景"
        :description="
            item.name + ' · 每个目标的每次迭代相互隔离，变更不会写回正式本体。'
        "
        width="min(820px,96vw)"
        @close="emit('close')">
        <el-form
            label-position="top"
            :disabled="!editable"
            @submit.prevent>
            <el-segmented
                v-model="mode"
                aria-label="场景类型"
                :options="[
                    { label: '合成对象', value: 'SYNTHETIC' },
                    {
                        label: '本体模拟',
                        value: 'ONTOLOGY',
                        disabled: !targets.length || !canReadLogic,
                    },
                ]" />
            <p v-if="!ontology">
                使用自定义对象和场景输入，对比目标输出的变更序列。
            </p>
            <template v-else>
                <p>
                    配置准备函数后，每次调用先执行准备操作，再运行目标。助手、Logic
                    函数和对象查询共享本次模拟快照。已授权的模拟数据可能作为上下文发送至模型。
                </p>
                <preparation-fields
                    v-if="canReadLogic"
                    v-model="preparation"
                    :editable="editable"
                    :columns="columns"
                    @status="preparationIssue = $event" />
                <el-alert
                    v-if="error"
                    type="error"
                    :closable="false"
                    :title="error">
                    <el-button
                        link
                        @click="retry++">
                        重试
                    </el-button>
                </el-alert>
                <small v-if="onlyLogic && actions.length">
                    使用属性编码检查变更值，也可用 $objectId、$targetId、$linkId
                    核对对象、目标或关联标识。
                </small>
                <small v-else-if="!loading && !error">
                    用普通评估器检查目标输出。仅当全部目标都有同名动作步骤时，才能检查目标的预期变更。
                </small>
            </template>
            <template
                v-for="section in visibleSections"
                :key="section.key">
                <div
                    v-if="
                        !ontology && section.key === 'expected' && paths.length
                    ">
                    <h4>场景输入</h4>
                    <p>
                        选择属性将替换并清空该列的手动输入。对象属性可能发送至目标模型。
                    </p>
                    <div class="inputs">
                        <el-form-item
                            v-for="c in columns"
                            :key="c"
                            :label="c">
                            <el-select
                                :model-value="inputs[c]"
                                clearable
                                placeholder="使用用例值"
                                @update:model-value="
                                    (v) =>
                                        v ? (inputs[c] = v) : delete inputs[c]
                                ">
                                <el-option
                                    v-for="path in paths"
                                    :key="path"
                                    :value="path" />
                            </el-select>
                        </el-form-item>
                    </div>
                </div>
                <div class="row">
                    <strong>{{ section.label }}</strong>
                    <el-button
                        link
                        type="primary"
                        :disabled="steps[section.key].length >= 12"
                        @click="
                            steps[section.key].push(make(undefined, ontology))
                        ">
                        ＋ 添加{{ section.label }}
                    </el-button>
                </div>
                <section
                    v-for="(step, i) in steps[section.key]"
                    :key="step.key">
                    <div
                        class="row"
                        :class="{ 'ont-ontology': ontology }">
                        <el-select
                            v-model="step.operation"
                            :aria-label="section.label + '操作'"
                            @change="
                                !ontology &&
                                step.operation !== 'DELETE' &&
                                !step.fields.length &&
                                step.fields.push(field())
                            ">
                            <el-option
                                label="创建"
                                value="CREATE" />
                            <el-option
                                label="修改"
                                value="EDIT" />
                            <el-option
                                label="删除"
                                value="DELETE" />
                            <el-option
                                v-if="ontology"
                                label="建立关联"
                                value="LINK" />
                            <el-option
                                v-if="ontology"
                                label="解除关联"
                                value="UNLINK" />
                        </el-select>
                        <el-select
                            v-if="ontology"
                            v-model="step.object"
                            :loading="loading"
                            filterable
                            class="ont-action-step"
                            aria-label="预期动作步骤"
                            placeholder="选择动作步骤">
                            <el-option
                                v-for="name in actions"
                                :key="name"
                                :value="name"
                                :label="name" />
                        </el-select>
                        <el-input
                            v-else
                            v-model="step.object"
                            :aria-label="section.label + '对象'"
                            placeholder="类型/标识，例如 Order/1"
                            maxlength="129" />
                        <el-button
                            link
                            :disabled="i === 0"
                            aria-label="上移"
                            @click="move(steps[section.key], i)">
                            <ont-icon name="lucide:arrow-up" />
                        </el-button>
                        <el-button
                            link
                            type="danger"
                            @click="steps[section.key].splice(i, 1)">
                            移除
                        </el-button>
                    </div>
                    <template v-if="ontology || step.operation !== 'DELETE'">
                        <div
                            class="row"
                            v-for="(prop, j) in step.fields"
                            :key="prop.key">
                            <el-input
                                v-model="prop.name"
                                :aria-label="section.label + '属性名'"
                                maxlength="64"
                                placeholder="属性名" />
                            <el-input
                                v-model="prop.value"
                                :aria-label="section.label + '属性值'"
                                maxlength="2000"
                                placeholder="属性值" />
                            <el-button
                                link
                                :disabled="
                                    !ontology && step.fields.length === 1
                                "
                                aria-label="移除属性"
                                @click="step.fields.splice(j, 1)">
                                <ont-icon name="lucide:x" />
                            </el-button>
                        </div>
                        <el-button
                            link
                            type="primary"
                            :disabled="step.fields.length >= 12"
                            @click="step.fields.push(field())">
                            ＋ 添加属性
                        </el-button>
                    </template>
                </section>
            </template>
            <p v-if="!ontology">
                目标的最终输出需要是以下格式的 JSON
                数组，按顺序检查操作、对象与属性值。
            </p>
            <pre v-if="!ontology">{{
                JSON.stringify(steps.expected.map(serialize))
            }}</pre>
            <el-alert
                v-if="issue"
                :title="issue"
                type="warning"
                :closable="false" />
        </el-form>
        <template #footer>
            <el-button
                v-if="editable && item.scenario"
                type="danger"
                text
                @click="emit('apply')">
                移除场景
            </el-button>
            <el-button @click="emit('close')">
                {{ editable ? '取消' : '关闭' }}
            </el-button>
            <el-button
                v-if="editable"
                type="primary"
                :disabled="!!issue"
                @click="
                    emit('apply', {
                        ...(ontology ? { mode: 'ONTOLOGY', preparation } : {}),
                        inputs: ontology ? {} : inputs,
                        setup: steps.setup.map(serialize),
                        expected: steps.expected.map(serialize),
                    })
                ">
                应用场景
            </el-button>
        </template>
    </ont-management-dialog>
</template>
<script setup lang="ts">
import { computed, reactive, ref, watch } from 'vue'
import {
    ElAlert,
    ElButton,
    ElForm,
    ElFormItem,
    ElInput,
    ElOption,
    ElSegmented,
    ElSelect,
} from 'element-plus'
import PreparationFields from './preparation-fields.vue'
import { OntIcon, OntManagementDialog, usePermissions } from '@ontoaxis/ui'
import { failureMessage } from '@ontoaxis/web'
import { readFunction } from '../logic/api'
import type { TestCase, Edit, Scenario, Target } from './api'
const { item, targets } = defineProps<{
    item: TestCase
    targets: Target[]
    columns: string[]
    editable: boolean
}>()
const emit = defineEmits<{ close: []; apply: [scenario?: Scenario] }>()
const { can } = usePermissions()
const canReadLogic = computed(() => can('aip:logic:read'))
const initial = item.scenario?.preparation
const preparation = ref<Scenario['preparation']>(
    initial ? { ...initial, bindings: { ...initial.bindings } } : undefined
)
const preparationIssue = ref('')
const mode = ref(item.scenario?.mode === 'ONTOLOGY' ? 'ONTOLOGY' : 'SYNTHETIC')
const ontology = computed(() => mode.value === 'ONTOLOGY')
const onlyLogic = computed(
    () => targets.length > 0 && targets.every((t) => t.kind === 'LOGIC')
)
const actions = ref<string[]>([]),
    loading = ref(false),
    error = ref(''),
    retry = ref(0)
watch(
    [ontology, retry],
    async (_, __, cleanup) => {
        if (!ontology.value || !onlyLogic.value || !canReadLogic.value) return
        const controller = new AbortController()
        cleanup(() => controller.abort())
        loading.value = true
        error.value = ''
        try {
            const definitions = await Promise.all(
                targets.map((t) =>
                    readFunction(t.resourceId, t.release, controller.signal)
                )
            )
            if (controller.signal.aborted) return
            const names = definitions.map((d) =>
                d.definition.blocks
                    .filter((b) => b.kind === 'ACTION')
                    .map((b) => b.name)
            )
            actions.value = names[0].filter((name) =>
                names.every((list) => list.includes(name))
            )
            if (
                actions.value.length &&
                !item.scenario &&
                !simulation.expected.length &&
                !preparation.value
            )
                simulation.expected.push(make(undefined, true))
        } catch (e) {
            if (!controller.signal.aborted) error.value = failureMessage(e)
        } finally {
            if (!controller.signal.aborted) loading.value = false
        }
    },
    { immediate: true }
)
const sections = [
    { key: 'setup', label: '准备操作' },
    { key: 'expected', label: '预期变更' },
] as const
const visibleSections = computed(() =>
    ontology.value
        ? actions.value.length || simulation.expected.length
            ? [sections[1]]
            : []
        : sections
)
let key = 0
const field = (name = '', value = '') => ({ key: key++, name, value })
function make(e?: Edit, action = false) {
    return {
        key: key++,
        operation: e?.operation ?? 'CREATE',
        object: e?.object ?? '',
        fields: e
            ? Object.entries(e.properties).map(([n, v]) => field(n, v))
            : action
              ? []
              : [field()],
    }
}
type Step = ReturnType<typeof make>
function move(rows: Step[], i: number) {
    rows.splice(i - 1, 0, ...rows.splice(i, 1))
}
function serialize(step: Step): Edit {
    return {
        operation: step.operation,
        object: step.object,
        properties:
            !ontology.value && step.operation === 'DELETE'
                ? {}
                : Object.fromEntries(step.fields.map((f) => [f.name, f.value])),
    }
}
const synthetic = reactive({
    setup: item.scenario?.setup.map((e) => make(e)) ?? [],
    expected:
        !ontology.value && item.scenario
            ? item.scenario.expected.map((e) => make(e))
            : [make()],
})
const simulation = reactive({
    setup: [] as Step[],
    expected:
        ontology.value && item.scenario
            ? item.scenario.expected.map((e) => make(e, true))
            : ([] as Step[]),
})
const steps = computed(() => (ontology.value ? simulation : synthetic))
const inputs = reactive<Record<string, string>>({ ...item.scenario?.inputs })
const paths = computed(() => {
    const map = new Map<string, Set<string>>()
    for (const s of synthetic.setup) {
        if (s.operation === 'DELETE') {
            map.delete(s.object)
            continue
        }
        const values = map.get(s.object) ?? new Set<string>()
        for (const f of s.fields)
            if (s.object && f.name) values.add(s.object + '.' + f.name)
        map.set(s.object, values)
    }
    return Array.from(map.values()).flatMap((set) => Array.from(set))
})
watch(paths, (valid) => {
    for (const [column, path] of Object.entries(inputs))
        if (!valid.includes(path)) delete inputs[column]
})
const issue = computed(() => {
    if (ontology.value) {
        if (!canReadLogic.value) return '需要 AIP Logic 查看权限。'
        if (preparationIssue.value) return preparationIssue.value
        if (!onlyLogic.value && !preparation.value)
            return '助手参与评估时需要添加准备函数。'
        if (loading.value) return '正在读取发布版的动作步骤。'
        if (!simulation.expected.length)
            return preparation.value ? '' : '请添加准备函数或预期变更。'
        if (error.value || !actions.value.length)
            return '请为各目标配置同名的动作步骤。'
        const seen = new Set<string>()
        for (const step of simulation.expected) {
            if (!actions.value.includes(step.object) || seen.has(step.object))
                return '请选择适用于全部目标且不重复的动作步骤。'
            seen.add(step.object)
            if (
                step.fields.some(
                    (f) =>
                        !/^(?:[a-zA-Z_][a-zA-Z0-9_]{0,63}|\$(?:objectId|targetId|linkId))$/.test(
                            f.name
                        )
                ) ||
                new Set(step.fields.map((f) => f.name)).size !==
                    step.fields.length
            )
                return '请检查属性编码，不能留空或重复。'
        }
        return ''
    }
    if (!steps.value.expected.length) return '请添加至少一条预期变更。'
    if (Object.keys(inputs).length > 12) return '最多映射 12 个场景输入。'
    const active = new Set<string>()
    for (const s of [...synthetic.setup, ...synthetic.expected]) {
        if (!/^[\p{L}\p{N}_-]{1,64}\/[\p{L}\p{N}_-]{1,64}$/u.test(s.object))
            return '对象格式为类型/标识，仅支持文字、数字、下划线和短横线。'
        if (
            s.operation !== 'DELETE' &&
            (s.fields.some((f) => !/^[-\p{L}\p{N}_]{1,64}$/u.test(f.name)) ||
                new Set(s.fields.map((f) => f.name)).size !== s.fields.length)
        )
            return '请检查属性名，不能留空或重复。'
        if (active.has(s.object) === (s.operation === 'CREATE'))
            return '创建前对象不能存在，修改或删除前请先创建对象。'
        if (s.operation === 'DELETE') active.delete(s.object)
        else active.add(s.object)
    }
    return ''
})
</script>
<style scoped>
.row {
    display: flex;
    gap: 10px;
    justify-content: space-between;
    align-items: center;
    margin: 10px 0;
}
.row > * {
    min-width: 0;
}
.row .el-select {
    width: 110px;
    flex: none;
}
.ont-ontology .ont-action-step {
    width: auto;
    flex: 1;
}
@media (max-width: 540px) {
    .ont-ontology {
        flex-wrap: wrap;
    }
    .ont-ontology .ont-action-step {
        min-width: 128px;
    }
}
.inputs {
    display: grid;
    gap: 0 16px;
    grid-template-columns: repeat(auto-fit, minmax(min(220px, 100%), 1fr));
}
section,
pre {
    padding: 8px 14px;
    border-radius: 6px;
    background: var(--el-fill-color-light);
    margin: 8px 0;
}
pre {
    white-space: pre-wrap;
    overflow-wrap: anywhere;
}
</style>
