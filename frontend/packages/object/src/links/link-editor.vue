<template>
    <section class="ont-link-editor">
        <el-steps
            v-if="!readonly"
            :active="step"
            finish-status="success"
            align-center>
            <el-step title="对象类型" />
            <el-step title="数据来源" />
            <el-step title="关联名称" />
        </el-steps>
        <el-alert
            v-if="error"
            :title="error"
            type="error"
            :closable="false">
            <el-button
                v-if="!ready"
                link
                @click="initialize">
                重新加载
            </el-button>
        </el-alert>
        <el-skeleton
            v-if="!ready && !error"
            animated />
        <el-form
            v-if="ready"
            label-position="top"
            :disabled="readonly || busy"
            @submit.prevent>
            <div v-if="step === 0">
                <h3>选择要关联的对象类型</h3>
                <div class="ont-grid">
                    <el-form-item
                        v-for="side in sides"
                        :key="side"
                        required
                        :label="labels[side]">
                        <el-button
                            class="ont-choice"
                            @click="picker = side">
                            <ont-icon name="lucide:boxes" />
                            {{ ends[side]?.summary.name || '选择对象类型' }}
                        </el-button>
                    </el-form-item>
                </div>
                <el-form-item
                    required
                    label="基数">
                    <el-radio-group
                        v-model="cardinality"
                        @change="resetMapping">
                        <el-radio-button
                            v-for="(label, code) in cardinalities"
                            :key="code"
                            :value="code">
                            {{ label }}
                        </el-radio-button>
                    </el-radio-group>
                </el-form-item>
                <p>
                    {{
                        datasetMode
                            ? '使用关系数据集将两列分别映射到两个对象类型的主键。'
                            : foreignSide === 'source'
                              ? '来源对象的外键指向目标对象的主键。'
                              : '目标对象的外键指向来源对象的主键。'
                    }}
                </p>
            </div>
            <div v-else-if="step === 1">
                <h3>{{ datasetMode ? '关系数据集' : '外键关联' }}</h3>
                <div
                    v-if="datasetMode"
                    class="ont-grid">
                    <el-form-item
                        label="数据集"
                        required>
                        <el-button
                            class="ont-choice"
                            @click="picker = 'dataset'">
                            <ont-icon name="lucide:database" />
                            {{ dataset?.name || '选择关系数据集' }}
                        </el-button>
                    </el-form-item>
                    <el-form-item
                        v-if="dataset"
                        label="定义版本"
                        required>
                        <el-select
                            :model-value="dataset.revision"
                            aria-label="定义版本"
                            @change="changeRevision">
                            <el-option
                                v-for="revision in dataset.versions"
                                :key="revision"
                                :label="'V' + revision"
                                :value="revision" />
                        </el-select>
                    </el-form-item>
                </div>
                <div class="ont-grid">
                    <el-form-item
                        v-for="side in sides"
                        :key="side"
                        required
                        :label="
                            ends[side]?.summary.name +
                            ' · ' +
                            (datasetMode
                                ? '数据集字段'
                                : side === foreignSide
                                  ? '外键'
                                  : '主键')
                        ">
                        <el-select
                            v-model="keys[side]"
                            :aria-label="labels[side] + '字段'"
                            filterable
                            placeholder="选择字段"
                            :disabled="!datasetMode && side !== foreignSide">
                            <el-option
                                v-for="field in fields(side)"
                                :key="field.code"
                                :label="field.label"
                                :value="field.code" />
                        </el-select>
                        <small v-if="datasetMode">
                            匹配主键 {{ ends[side]?.definition.identity[0] }}
                        </small>
                    </el-form-item>
                </div>
                <div class="ont-head">
                    <h3>关联属性</h3>
                    <el-button
                        v-if="!readonly"
                        @click="
                            attributes.push({
                                id: ++nextId,
                                name: '',
                                value: '',
                            })
                        ">
                        添加属性
                    </el-button>
                </div>
                <p v-if="!attributes.length">未配置关联属性</p>
                <div
                    v-for="item in attributes"
                    :key="item.id"
                    class="ont-field">
                    <el-form-item
                        required
                        label="属性 API 名称">
                        <el-input
                            v-model="item.name"
                            maxlength="64"
                            placeholder="例如 quantity" />
                    </el-form-item>
                    <el-form-item
                        required
                        :label="datasetMode ? '数据集字段' : '外键端属性'">
                        <el-select
                            v-model="item.value"
                            filterable
                            placeholder="选择字段">
                            <el-option
                                v-for="field in fields(foreignSide)"
                                :key="field.code"
                                :label="field.label"
                                :value="field.code" />
                        </el-select>
                    </el-form-item>
                    <el-button
                        v-if="!readonly"
                        text
                        aria-label="移除属性"
                        @click="
                            attributes = attributes.filter(
                                (a) => a.id !== item.id
                            )
                        ">
                        <ont-icon name="lucide:trash-2" />
                    </el-button>
                </div>
                <p
                    v-if="attributes.length && !attributesValid"
                    role="alert">
                    请为每个属性选择字段，API
                    名称须唯一、以英文字母开头且仅含字母、数字、下划线。
                </p>
            </div>
            <div v-else>
                <h3>
                    {{ ends.source?.summary.name }} ·
                    {{ cardinalities[cardinality] }} ·
                    {{ ends.target?.summary.name }}
                </h3>
                <el-form-item
                    required
                    label="API 名称">
                    <el-input
                        v-model.trim="code"
                        maxlength="64"
                        placeholder="例如 customerOrders" />
                    <small>以英文字母开头，仅含字母、数字、下划线。</small>
                </el-form-item>
                <div class="ont-grid">
                    <el-form-item
                        required
                        :label="
                            '正向名称 · ' +
                            ends.source?.summary.name +
                            ' → ' +
                            ends.target?.summary.name
                        ">
                        <el-input
                            v-model="forward"
                            maxlength="100"
                            placeholder="例如 购买的订单" />
                    </el-form-item>
                    <el-form-item
                        required
                        :label="
                            '反向名称 · ' +
                            ends.target?.summary.name +
                            ' → ' +
                            ends.source?.summary.name
                        ">
                        <el-input
                            v-model="reverse"
                            maxlength="100"
                            placeholder="例如 下单客户" />
                    </el-form-item>
                </div>
                <el-form-item label="说明">
                    <el-input
                        v-model="description"
                        type="textarea"
                        maxlength="1000"
                        :rows="3"
                        placeholder="描述此关联的业务含义" />
                </el-form-item>
            </div>
        </el-form>
        <footer v-if="!readonly">
            <el-button
                :disabled="busy"
                @click="emit('cancel')">
                取消
            </el-button>
            <el-button
                v-if="step > 0"
                :disabled="busy"
                @click="step--">
                上一步
            </el-button>
            <el-button
                v-if="step < 2"
                type="primary"
                :disabled="!ready || busy || !(step === 0 ? hasEnds : mapped)"
                @click="step++">
                下一步
            </el-button>
            <el-button
                v-else
                type="primary"
                :disabled="!valid"
                :loading="busy"
                @click="review = true">
                查看更改
            </el-button>
        </footer>
        <resource-picker
            v-if="picker"
            :reference="picker !== 'dataset'"
            @type="choose"
            @dataset="setDataset"
            @close="picker = undefined" />
        <ont-management-dialog
            v-if="review"
            title="查看更改"
            width="min(94vw,600px)"
            save-text="保存至本体"
            :busy="busy"
            @save="save"
            @close="review = false">
            <el-alert
                v-if="error"
                :title="error"
                type="error"
                :closable="false" />
            <el-descriptions :column="1">
                <el-descriptions-item label="关联类型">
                    {{ code }} · {{ cardinalities[cardinality] }}
                </el-descriptions-item>
                <el-descriptions-item label="正向">
                    {{ ends.source?.summary.name }} → {{ forward }} →
                    {{ ends.target?.summary.name }}
                </el-descriptions-item>
                <el-descriptions-item label="反向">
                    {{ ends.target?.summary.name }} → {{ reverse }} →
                    {{ ends.source?.summary.name }}
                </el-descriptions-item>
                <el-descriptions-item label="映射">
                    {{
                        datasetMode
                            ? dataset?.name + ' V' + dataset?.revision
                            : '外键'
                    }}
                    · {{ keys.source }} ↔ {{ keys.target }}
                </el-descriptions-item>
                <el-descriptions-item
                    v-for="item in attributes"
                    :key="item.id"
                    :label="item.name">
                    {{ item.value }}
                </el-descriptions-item>
                <el-descriptions-item label="说明">
                    {{ description || '—' }}
                </el-descriptions-item>
            </el-descriptions>
            <p>保存定义后，请在同步页预览匹配结果，再同步关联实例。</p>
        </ont-management-dialog>
    </section>
</template>
<script setup lang="ts">
import { computed, onMounted, onBeforeUnmount, ref, watch } from 'vue'
import {
    ElAlert,
    ElSteps,
    ElStep,
    ElSkeleton,
    ElForm,
    ElFormItem,
    ElButton,
    ElRadioGroup,
    ElRadioButton,
    ElInput,
    ElSelect,
    ElOption,
    ElDescriptions,
    ElDescriptionsItem,
} from 'element-plus'
import { OntIcon, OntManagementDialog } from '@ontoaxis/ui'
import { failureMessage } from '@ontoaxis/web'
import {
    fetchDataset,
    fetchDetail,
    type Detail,
    type Dataset,
} from '../types/api'
import ResourcePicker from '../types/resource-picker.vue'
import { cardinalities, saveLink, type LinkType } from './api'
const { type, readonly = false } = defineProps<{
    type?: LinkType
    readonly?: boolean
}>()
const emit = defineEmits<{
    cancel: []
    saved: [type: LinkType]
    busy: [value: boolean]
}>()
const sides = ['source', 'target'] as const
type Side = (typeof sides)[number]
const labels = { source: '来源对象类型', target: '目标对象类型' }
const initial = type?.definition
const ends = ref<Partial<Record<Side, Detail>>>({}),
    keys = ref({
        source: initial?.sourceField ?? '',
        target: initial?.targetField ?? '',
    })
const code = ref(initial?.code ?? ''),
    forward = ref(initial?.forwardName ?? ''),
    reverse = ref(initial?.reverseName ?? ''),
    description = ref(initial?.description ?? '')
const step = ref(readonly ? 1 : 0),
    busy = ref(false),
    ready = ref(!initial),
    error = ref(''),
    review = ref(false)
const picker = ref<Side | 'dataset'>(),
    dataset = ref<Dataset>()
let nextId = 0
const attributes = ref(
    Object.entries(initial?.attributes ?? {}).map(([name, value]) => ({
        name,
        value,
        id: ++nextId,
    }))
)
const cardinality = ref<LinkType['definition']['cardinality']>('ONE_TO_MANY')
const datasetMode = computed(() => cardinality.value === 'MANY_TO_MANY')
const foreignSide = computed<Side>(() =>
    cardinality.value === 'ONE_TO_MANY' ? 'target' : 'source'
)
const hasEnds = computed(() => !!ends.value.source && !!ends.value.target)
const validCode = /^[a-zA-Z][A-Za-z0-9_]{0,63}$/
function fields(side: Side) {
    if (datasetMode.value)
        return (
            dataset.value?.fields.map((f) => ({
                code: f.name,
                label: f.name + ' · ' + f.type,
            })) ?? []
        )
    return (
        ends.value[side]?.definition.properties.map((p) => ({
            code: p.code,
            label: p.name + ' · ' + p.code,
        })) ?? []
    )
}
const attributesValid = computed(
    () =>
        attributes.value.every(
            (item) =>
                validCode.test(item.name) &&
                fields(foreignSide.value).some((f) => f.code === item.value)
        ) &&
        new Set(attributes.value.map((item) => item.name.toLowerCase()))
            .size === attributes.value.length
)
const mapped = computed(
    () =>
        hasEnds.value &&
        sides.every((side) =>
            fields(side).some((f) => f.code === keys.value[side])
        ) &&
        attributesValid.value
)
const valid = computed(
    () =>
        mapped.value &&
        !!forward.value.trim() &&
        !!reverse.value.trim() &&
        validCode.test(code.value)
)
const controller = new AbortController()
watch(busy, (value) => emit('busy', value), { flush: 'sync' })
async function task(work: () => Promise<void>) {
    if (busy.value) return
    busy.value = true
    error.value = ''
    try {
        await work()
    } catch (e) {
        if (!controller.signal.aborted) error.value = failureMessage(e)
    } finally {
        busy.value = false
    }
}
function initialize() {
    if (!initial) return
    const d = initial
    void task(async () => {
        cardinality.value = d.cardinality
        const [source, target, relation] = await Promise.all([
            fetchDetail(d.sourceTypeId, 0, controller.signal),
            fetchDetail(d.targetTypeId, 0, controller.signal),
            d.datasetId
                ? fetchDataset(d.datasetId, d.revision, controller.signal)
                : undefined,
        ])
        ends.value = { source, target }
        dataset.value = relation
        ready.value = true
    })
}
function resetMapping() {
    for (const side of sides)
        keys.value[side] =
            datasetMode.value || side === foreignSide.value
                ? ''
                : (ends.value[side]?.definition.identity[0] ?? '')
    attributes.value = []
    if (!datasetMode.value) dataset.value = undefined
}
function choose(id: string) {
    const side = picker.value
    if (!side || side === 'dataset') return
    picker.value = undefined
    if (ends.value[side]?.summary.id === id) return
    void task(async () => {
        ends.value[side] = await fetchDetail(id, 0, controller.signal)
        resetMapping()
    })
}
function setDataset(value: Dataset) {
    picker.value = undefined
    if (
        dataset.value?.id === value.id &&
        dataset.value.revision === value.revision
    )
        return
    dataset.value = value
    resetMapping()
}
function changeRevision(revision: number) {
    const previous = dataset.value
    if (previous)
        void task(async () => {
            const dataset = await fetchDataset(
                previous.id,
                revision,
                controller.signal
            )
            return setDataset(dataset)
        })
}
function save() {
    const { source, target } = ends.value
    if (!source || !target || !valid.value || readonly) return
    void task(async () => {
        const next = await saveLink(type?.id ?? '', {
            version: type?.version ?? 0,
            definition: {
                code: code.value,
                description: description.value.trim(),
                forwardName: forward.value.trim(),
                reverseName: reverse.value.trim(),
                sourceTypeId: source.summary.id,
                targetTypeId: target.summary.id,
                mode: datasetMode.value ? 'DATASET' : 'FOREIGN_KEY',
                cardinality: cardinality.value,
                datasetId: dataset.value?.id ?? '',
                revision: dataset.value?.revision ?? 0,
                sourceField: keys.value.source,
                targetField: keys.value.target,
                attributes: Object.fromEntries(
                    attributes.value.map((a) => [a.name, a.value])
                ),
            },
        })
        emit('saved', next)
    })
}
onMounted(initialize)
onBeforeUnmount(() => controller.abort())
</script>
<style scoped>
.ont-link-editor {
    max-width: 860px;
    margin: auto;
    display: grid;
    gap: 20px;
    padding: 24px 0;
}
.ont-grid,
.ont-field {
    display: grid;
    grid-template-columns: repeat(2, minmax(0, 1fr));
    gap: 0 18px;
}
.ont-field {
    grid-template-columns: repeat(2, minmax(0, 1fr)) auto;
    align-items: center;
}
.ont-head,
footer {
    display: flex;
    align-items: center;
    justify-content: space-between;
}
.ont-choice {
    width: 100%;
    justify-content: flex-start;
    overflow: hidden;
}
footer {
    justify-content: flex-end;
    border-top: 1px solid var(--el-border-color-lighter);
    padding-top: 16px;
}
p,
small {
    font-size: 13px;
    color: var(--el-text-color-secondary);
}
@media (max-width: 640px) {
    .ont-grid,
    .ont-field {
        grid-template-columns: minmax(0, 1fr);
    }
    .ont-field {
        border-bottom: 1px solid var(--el-border-color);
        padding: 12px 0;
    }
}
</style>
