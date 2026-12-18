<template>
    <div class="ont-mapping-head">
        <div>
            <el-tag
                v-if="definition.datasetId"
                type="primary"
                effect="plain">
                {{ dataset?.name ?? '已绑定数据集' }} · V{{
                    definition.revision
                }}
            </el-tag>
            <el-tag
                v-else
                type="info">
                未绑定数据集
            </el-tag>
            <p v-if="dataset">
                <template v-if="dataset.grain">
                    一行代表{{ dataset.grain }} ·
                </template>
                {{ dataset.fields.length }} 个字段
            </p>
            <p v-else-if="!definition.datasetId">
                可绑定固定版本的逻辑数据集，或使用动作维护属性。
            </p>
        </div>
        <template v-if="editable && canRead">
            <el-select
                v-if="dataset"
                class="ont-revisions"
                aria-label="数据集版本"
                :model-value="dataset.revision"
                :disabled="busy"
                @change="emit('revision', $event)">
                <el-option
                    v-for="v in dataset.versions"
                    :key="v"
                    :value="v"
                    :label="'V' + v" />
            </el-select>
            <el-button
                v-if="!fixedSource"
                :disabled="busy"
                @click="picker = true">
                {{ definition.datasetId ? '更换数据集' : '选择数据集' }}
            </el-button>
            <el-button
                v-if="definition.datasetId && !fixedSource"
                :disabled="busy"
                @click="pending = null">
                解除绑定
            </el-button>
        </template>
    </div>
    <resource-picker
        v-if="picker"
        @close="picker = false"
        @dataset="select" />
    <ont-confirm-dialog
        v-if="pending !== undefined"
        :title="pending ? '更换数据集' : '解除绑定'"
        :message="
            pending
                ? sameSchema
                    ? '新数据集的字段名称和类型相同，将按列名自动匹配现有属性。'
                    : '新数据集的结构不同，将保留已有属性并清空字段映射。请重新匹配字段。'
                : '保留属性，清空原字段映射并转为动作来源。'
        "
        confirm-icon="lucide:unlink"
        @confirm="confirmChange"
        @close="pending = undefined" />
    <template v-if="dataset && editable">
        <div class="ont-mapping-head">
            <div>从字段生成属性</div>
            <el-button
                link
                type="primary"
                :disabled="!available.length"
                @click="selection = available.map((f) => f.name)">
                全选未映射字段
            </el-button>
        </div>
        <div class="ont-mapping-head">
            <el-select
                v-model="selection"
                aria-label="待导入字段"
                class="ont-field-picker"
                multiple
                clearable
                filterable
                collapse-tags
                collapse-tags-tooltip
                :max-collapse-tags="3"
                :placeholder="
                    available.length ? '选择未映射字段' : '所有字段均已映射'
                ">
                <el-option
                    v-for="f in available"
                    :key="f.name"
                    :value="f.name"
                    :label="f.name + ' · ' + f.meaning" />
            </el-select>
            <el-button
                type="primary"
                :disabled="
                    !selection.length ||
                    selection.length + definition.properties.length > 100
                "
                @click="importFields">
                生成属性{{
                    selection.length ? ' (' + selection.length + ')' : ''
                }}
            </el-button>
        </div>
    </template>
    <ont-data-table
        row-key="code"
        :data="definition.properties"
        empty-text="请从数据集生成属性，或在属性页手动添加。">
        <column
            label="对象属性"
            min-width="150">
            <template #default="{ row }">
                {{ row.name }}
                <div class="ont-meta">
                    {{ row.code }} · {{ types[row.type] }}
                </div>
            </template>
        </column>
        <column
            label="来源"
            min-width="95">
            <template #default="{ row }">{{ sources[row.source] }}</template>
        </column>
        <column
            label="数据集字段"
            min-width="204">
            <template #default="{ row }">
                <el-select
                    v-if="row.source === 'DATASET' && editable && dataset"
                    :aria-label="row.code + ' 映射字段'"
                    :model-value="row.field"
                    :disabled="
                        fixedSource && definition.identity.includes(row.code)
                    "
                    filterable
                    clearable
                    placeholder="请选择字段"
                    @update:model-value="assign(row, $event ?? '')">
                    <el-option
                        v-for="f in dataset.fields"
                        :key="f.name"
                        :value="f.name"
                        :label="f.name" />
                </el-select>
                <span v-else>{{ row.field || '无需映射' }}</span>
            </template>
        </column>
        <column
            label="源类型"
            min-width="148">
            <template #default="{ row }">
                {{
                    dataset?.fields.find((f) => f.name === row.field)?.type ??
                    (row.source === 'DATASET' ? '未匹配' : '—')
                }}
            </template>
        </column>
    </ont-data-table>
</template>
<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import {
    ElButton,
    ElSelect,
    ElOption,
    ElTableColumn,
    ElTag,
} from 'element-plus'
import { OntDataTable, OntConfirmDialog } from '@ontoaxis/ui'
import type { Definition, Dataset, Property } from './api'
import { types, sources, mapped } from './rules'
import ResourcePicker from './resource-picker.vue'
const definition = defineModel<Definition>({ required: true })
const { dataset, editable, canRead, busy, fixedSource } = defineProps<{
    dataset?: Dataset
    editable: boolean
    canRead: boolean
    fixedSource: boolean
    busy: boolean
}>()
const emit = defineEmits<{
    revision: [v: number]
    select: [dataset?: Dataset, remap?: boolean]
}>()
const Column = ElTableColumn<Property>
const picker = ref(false),
    pending = ref<Dataset | null>(),
    selection = ref<string[]>([])
const sameSchema = computed(() => {
    const fields = pending.value?.fields
    if (!fields || !dataset || fields.length !== dataset.fields.length)
        return false
    const typesByName = new Map(fields.map((f) => [f.name, f.type]))
    return dataset.fields.every((f) => typesByName.get(f.name) === f.type)
})
const available = computed(
    () =>
        dataset?.fields.filter(
            (f) => !definition.value.properties.some((p) => p.field === f.name)
        ) ?? []
)
watch(available, (fields) => {
    selection.value = selection.value.filter((name) =>
        fields.some((f) => f.name === name)
    )
})
function select(value: Dataset) {
    picker.value = false
    if (definition.value.datasetId && value.id !== definition.value.datasetId) {
        pending.value = value
        return
    }
    emit('select', value)
}
function confirmChange() {
    emit('select', pending.value ?? undefined, sameSchema.value)
    pending.value = undefined
}
function assign(row: Property, field: string) {
    const d = definition.value
    definition.value = {
        ...d,
        properties: d.properties.map((p) =>
            p.code === row.code ? { ...p, field } : p
        ),
    }
}
function importFields() {
    definition.value = mapped(
        definition.value,
        available.value.filter((f) => selection.value.includes(f.name))
    )
    selection.value = []
}
</script>
<style scoped>
.ont-mapping-head {
    display: flex;
    align-items: center;
    gap: 12px;
    flex-wrap: wrap;
    margin-bottom: 16px;
}
.ont-mapping-head > div:first-child {
    margin-right: auto;
}
.ont-mapping-head p,
.ont-meta {
    font-size: 13px;
    margin: 5px 0;
    color: var(--el-text-color-secondary);
}
.ont-revisions {
    width: 110px;
}
.ont-field-picker {
    flex: 1;
    min-width: min(200px, 100%);
}
</style>
