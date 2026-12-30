<template>
    <div class="ont-object-collection">
        <div class="ont-summary">
            <span>{{ total.toLocaleString('zh-CN') }} 个对象</span>
            <el-popover
                trigger="click"
                width="min(275px, 90vw)">
                <template #reference>
                    <el-button
                        text
                        aria-label="配置显示列">
                        <ont-icon name="lucide:columns-3" />
                    </el-button>
                </template>
                <el-checkbox-group
                    v-model="visible"
                    :min="1"
                    aria-label="显示列">
                    <el-checkbox
                        v-for="field in fields"
                        :key="field.code"
                        :label="field.name"
                        :value="field.code" />
                </el-checkbox-group>
            </el-popover>
        </div>
        <ont-data-table
            :data="rows"
            size="small"
            row-key="id"
            max-height="390"
            highlight-current-row
            :current-row-key="selected?.id"
            empty-text="没有匹配的对象"
            @row-click="emit('select', $event)"
            @sort-change="emitSortChange">
            <column
                v-for="(field, index) in columns"
                :key="field.code"
                :label="field.name"
                :prop="field.code"
                min-width="128"
                sortable="custom"
                show-overflow-tooltip>
                <template #header>
                    <span class="ont-collection-header">
                        <ont-field-type-icon
                            v-if="field.type"
                            :type="field.type"
                            decorative />
                        <span>{{ field.name }}</span>
                    </span>
                </template>
                <template #default="{ row }">
                    <button
                        v-if="index === 0"
                        type="button"
                        :aria-pressed="row.id === selected?.id"
                        :aria-label="'选择 ' + (row.title || row.businessKey)"
                        @click.stop="emit('select', row)">
                        <ont-object-value
                            :property="field"
                            :values="row.properties" />
                    </button>
                    <ont-object-value
                        v-else
                        :property="field"
                        :values="row.properties" />
                </template>
            </column>
        </ont-data-table>
        <el-pagination
            v-if="total > pageSize"
            size="small"
            layout="prev, pager, next"
            :current-page="page"
            :total="total"
            :pager-count="5"
            :page-size="pageSize"
            @current-change="emit('page-change', $event)" />
    </div>
</template>
<script lang="ts" setup>
import { computed, ref, watch } from 'vue'
import {
    ElButton,
    ElCheckbox,
    ElCheckboxGroup,
    ElPagination,
    ElPopover,
    ElTableColumn,
} from 'element-plus'
import { OntDataTable, OntFieldTypeIcon, OntIcon } from '@ontoaxis/ui'
import type { components } from '@ontoaxis/contract/management'
import OntObjectValue from './object-value.vue'

defineOptions({ name: 'OntObjectCollection' })
type Schema = components['schemas']
type Instance = Schema['ObjectInstanceVO']
const Column = ElTableColumn<Instance>
const { fields } = defineProps<{
    fields: Schema['ObjectPropertyVO'][]
    rows: Instance[]
    selected?: Instance
    total: number
    page: number
    pageSize: number
}>()
const emit = defineEmits<{
    select: [row: Instance]
    'page-change': [page: number]
    'sort-change': [sort: string, descending: boolean]
}>()
const visible = ref<string[]>([])
const columns = computed(() =>
    fields.filter(
        (p) => visible.value.includes(p.code) && p.display !== 'HIDDEN'
    )
)
watch(
    () => fields.map((p) => p.code).join(','),
    () => {
        visible.value = fields
            .filter((p) => p.display !== 'HIDDEN')
            .map((p) => p.code)
    },
    { immediate: true }
)
function emitSortChange({
    prop,
    order,
}: {
    prop: string
    order: string | null
}) {
    emit('sort-change', order ? prop : '', order === 'descending')
}
</script>
<style scoped>
.ont-object-collection {
    min-width: 0;
    display: grid;
    grid-template-columns: minmax(0, 1fr);
    gap: 10px;
}
.ont-collection-header {
    display: inline;
    max-width: 100%;
}
.ont-summary {
    display: flex;
    align-items: center;
    justify-content: space-between;
    color: var(--el-text-color-secondary);
}
button[aria-pressed] {
    font: inherit;
    background: none;
    border: 0;
    color: var(--el-color-primary);
    padding: 0;
    cursor: pointer;
    max-width: 100%;
    text-align: left;
}
button[aria-pressed='true'] {
    font-weight: 600;
}
.el-pagination {
    justify-self: end;
    max-width: 100%;
    overflow: auto;
}
</style>
