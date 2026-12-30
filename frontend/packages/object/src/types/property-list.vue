<template>
    <div class="ont-property-tools">
        <el-input
            v-model="filter"
            aria-label="搜索属性"
            clearable
            placeholder="筛选属性名称或 API 名称" />
        <el-button
            v-if="editable"
            type="primary"
            :disabled="definition.properties.length >= 100"
            @click="editor = {}">
            添加属性
        </el-button>
    </div>
    <ont-data-table
        class="ont-property-table"
        row-key="code"
        :data="rows"
        empty-text="暂无匹配属性">
        <column
            label="属性"
            min-width="150">
            <template #default="{ row }">
                <ont-field-type-icon
                    :type="row.type"
                    decorative />
                {{ row.name }}
                <el-button
                    v-if="
                        id &&
                        row.display !== 'HIDDEN' &&
                        can('wiki:article:read')
                    "
                    link
                    type="primary"
                    @click="emit('knowledge', id, row.code)">
                    相关知识
                </el-button>
                <div class="ont-meta">{{ row.code }}</div>
            </template>
        </column>
        <column
            label="类型"
            min-width="132">
            <template #default="{ row }">
                {{ types[row.type] }}
                {{
                    row.type === 'DECIMAL'
                        ? '(' + row.precision + ', ' + row.scale + ')'
                        : ''
                }}
                <div
                    v-if="row.unit || row.type === 'ENUM'"
                    class="ont-meta">
                    {{ row.unit || row.options.join('、') }}
                </div>
            </template>
        </column>
        <column
            label="来源"
            min-width="134">
            <template #default="{ row }">
                {{ sources[row.source] }}
                <div class="ont-meta">{{ row.field }}</div>
            </template>
        </column>
        <column
            label="约束"
            min-width="145">
            <template #default="{ row }">
                <el-tag
                    v-if="definition.identity.includes(row.code)"
                    effect="plain">
                    主键
                </el-tag>
                <el-tag
                    v-if="definition.titleProperty === row.code"
                    type="info"
                    effect="plain">
                    标题键
                </el-tag>
                {{ row.required ? '必填' : '可选' }}
                {{ row.indexed ? ' · 索引' : '' }}
            </template>
        </column>
        <column
            label="展示"
            min-width="90">
            <template #default="{ row }">{{ displays[row.display] }}</template>
        </column>
        <column
            label="默认值"
            min-width="94"
            show-overflow-tooltip>
            <template #default="{ row }">
                {{ row.defaultValue || '—' }}
            </template>
        </column>
        <column
            label="说明"
            min-width="140"
            prop="description"
            show-overflow-tooltip />
        <column
            v-if="editable"
            label="操作"
            fixed="right"
            width="114">
            <template #default="{ row }">
                <ont-row-actions>
                    <el-button
                        link
                        type="primary"
                        @click="editor = { initial: row }">
                        编辑
                    </el-button>
                    <el-button
                        link
                        type="danger"
                        :disabled="locked(row)"
                        @click="pending = row">
                        移除
                    </el-button>
                </ont-row-actions>
            </template>
        </column>
    </ont-data-table>
    <property-dialog
        v-if="editor && editable"
        :id="id"
        :locked="!!editor.initial && locked(editor.initial)"
        :initial="editor.initial"
        :definition="definition"
        :dataset="dataset"
        @close="editor = undefined"
        @apply="apply" />
    <ont-confirm-dialog
        v-if="pending && editable"
        title="移除属性"
        :message="
            '移除「' +
            pending.name +
            '」及对应的映射和键设置。保存前可以放弃更改。'
        "
        confirm-text="移除"
        confirm-icon="lucide:trash-2"
        @confirm="remove(pending)"
        @close="pending = undefined" />
</template>
<script setup lang="ts">
import { computed, ref } from 'vue'
import { ElButton, ElTableColumn, ElInput, ElTag } from 'element-plus'
import {
    OntDataTable,
    OntFieldTypeIcon,
    OntRowActions,
    OntConfirmDialog,
    usePermissions,
} from '@ontoaxis/ui'
import type { Definition, Dataset, Property } from './api'
import { types, sources, displays } from './rules'
import PropertyDialog from './property-dialog.vue'
const emit = defineEmits<{ knowledge: [id: string, property: string] }>()
const { can } = usePermissions()
const definition = defineModel<Definition>({ required: true })
const { lockedProperties } = defineProps<{
    id?: string
    dataset?: Dataset
    editable: boolean
    lockedProperties: Property[]
}>()
function locked(property: Property) {
    return lockedProperties.some((p) => p.code === property.code)
}
const editor = ref<{ initial?: Property }>(),
    pending = ref<Property>(),
    filter = ref('')
const Column = ElTableColumn<Property>
const rows = computed(() =>
    definition.value.properties.filter((p) =>
        (p.name + ' ' + p.code)
            .toLowerCase()
            .includes(filter.value.trim().toLowerCase())
    )
)
function apply(value: Property) {
    const d = definition.value
    const previous = editor.value?.initial?.code
    const properties = previous
        ? d.properties.map((p) => (p.code === previous ? value : p))
        : [...d.properties, value]
    definition.value = {
        ...d,
        properties,
        identity: d.identity.map((code) =>
            code === previous ? value.code : code
        ),
        titleProperty:
            d.titleProperty === previous ? value.code : d.titleProperty,
    }
    filter.value = ''
    editor.value = undefined
}
function remove(value: Property) {
    const d = definition.value
    definition.value = {
        ...d,
        properties: d.properties.filter((p) => p.code !== value.code),
        identity: d.identity.filter((code) => code !== value.code),
        titleProperty: d.titleProperty === value.code ? '' : d.titleProperty,
    }
    pending.value = undefined
}
</script>
<style scoped>
.ont-property-tools {
    display: flex;
    justify-content: space-between;
    gap: 12px;
    align-items: center;
    margin-bottom: 16px;
}
.ont-property-tools > div {
    max-width: 300px;
}
.ont-meta {
    font-size: 13px;
    color: var(--el-text-color-secondary);
    overflow-wrap: anywhere;
}
</style>
