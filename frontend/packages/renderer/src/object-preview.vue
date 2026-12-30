<template>
    <div
        class="preview"
        aria-label="对象预览">
        <el-alert
            v-if="!columns"
            type="error"
            title="属性结构含有不支持的定义，无法预览。"
            :closable="false" />
        <template v-else>
            <div class="toolbar">
                <el-radio-group
                    v-model="mode"
                    aria-label="显示方式">
                    <el-radio-button value="table">列表</el-radio-button>
                    <el-radio-button value="detail">详情</el-radio-button>
                    <el-radio-button value="form">表单</el-radio-button>
                </el-radio-group>
                <el-select
                    v-if="mode !== 'table' && rows.length"
                    v-model="selected"
                    style="width: 220px"
                    aria-label="选择样例对象">
                    <el-option
                        v-for="(row, i) in rows"
                        :key="i"
                        :label="
                            row[fields.indexOf(titleProperty)] ||
                            '第 ' + (i + 1) + ' 行'
                        "
                        :value="i" />
                </el-select>
            </div>
            <ont-data-table
                v-if="mode === 'table'"
                :data="records"
                row-key="index"
                max-height="380"
                empty-text="暂无样例对象">
                <column
                    v-for="col in columns"
                    :key="col.code"
                    :label="col.label"
                    min-width="156"
                    show-overflow-tooltip>
                    <template #header>
                        <span class="preview-header">
                            <ont-field-type-icon
                                v-if="col.kind"
                                :type="col.kind"
                                decorative />
                            <span>{{ col.label }}</span>
                        </span>
                    </template>
                    <template #default="{ row }">
                        <el-button
                            v-if="col.code === titleProperty"
                            link
                            type="primary"
                            @click="showDetail(row.index)">
                            {{ row.values[col.index] ?? '—' }}
                        </el-button>
                        <el-tag
                            v-else-if="
                                col.display === 'BADGE' &&
                                row.values[col.index] != null
                            "
                            effect="plain">
                            {{ row.values[col.index] }}
                        </el-tag>
                        <template v-else>
                            {{ row.values[col.index] ?? '—' }}
                        </template>
                    </template>
                </column>
            </ont-data-table>
            <dl
                v-else-if="mode === 'detail'"
                class="details">
                <div
                    v-for="col in columns"
                    :key="col.code">
                    <dt>{{ col.label }}</dt>
                    <dd>{{ rows[selected]?.[col.index] ?? '—' }}</dd>
                </div>
            </dl>
            <el-form
                v-else
                label-position="top"
                class="fields"
                @submit.prevent>
                <el-form-item
                    v-for="col in columns"
                    :key="col.code"
                    :label="col.label"
                    :required="col.required">
                    <el-select
                        v-if="col.choices"
                        v-model="values[col.index]"
                        clearable>
                        <el-option
                            v-for="item in col.choices"
                            :key="item"
                            :label="item"
                            :value="item" />
                    </el-select>
                    <el-input
                        v-else
                        v-model="values[col.index]"
                        :type="col.kind === 'DATE' ? 'date' : 'text'"
                        :placeholder="col.help || col.label"
                        :readonly="col.kind === 'REFERENCE'" />
                </el-form-item>
                <p class="note">表单仅供预览，输入内容不会保存。</p>
            </el-form>
        </template>
    </div>
</template>
<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import {
    ElAlert,
    ElButton,
    ElForm,
    ElFormItem,
    ElInput,
    ElOption,
    ElRadioButton,
    ElRadioGroup,
    ElSelect,
    ElTableColumn,
    ElTag,
} from 'element-plus'
import { OntDataTable, OntFieldTypeIcon } from '@ontoaxis/ui'
import { previewColumns } from './preview-columns'
const { schema, fields, rows, titleProperty } = defineProps<{
    schema: string
    fields: string[]
    rows: (string | null)[][]
    titleProperty: string
}>()
const mode = ref<'table' | 'detail' | 'form'>('table')
const selected = ref(0)
function showDetail(index: number) {
    selected.value = index
    mode.value = 'detail'
}
const values = ref<string[]>([])
const columns = computed(() => previewColumns(schema, fields))
const records = computed(() => rows.map((values, index) => ({ values, index })))
const Column = ElTableColumn<(typeof records.value)[number]>
watch(
    () => rows,
    () => {
        selected.value = 0
    }
)
watch(
    [selected, () => rows, columns],
    () => {
        values.value = fields.map(
            (_, i) =>
                rows[selected.value]?.[i] ??
                columns.value?.find((col) => col.index === i)?.fallback ??
                ''
        )
    },
    { immediate: true }
)
</script>
<style scoped>
.preview {
    min-width: 0;
}
.preview-header {
    display: inline;
    max-width: 100%;
}
.toolbar {
    display: flex;
    align-items: center;
    justify-content: space-between;
    flex-wrap: wrap;
    gap: 12px;
    margin: 12px 0 16px;
}
.details,
.fields {
    display: grid;
    grid-template-columns: repeat(auto-fit, minmax(min(230px, 100%), 1fr));
    gap: 14px 22px;
    margin: 0;
}
.details div {
    padding: 10px 0 14px;
    border-bottom: 1px solid var(--el-border-color-lighter);
}
dt,
.note {
    color: var(--el-text-color-secondary);
    font-size: 13px;
}
dd {
    margin: 7px 0 0;
    overflow-wrap: anywhere;
}
.note {
    grid-column: 1/-1;
    margin: 0;
}
.fields :deep(.el-form-item) {
    margin-bottom: 0;
}
</style>
