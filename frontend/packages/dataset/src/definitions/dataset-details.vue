<template>
    <div class="ont-details">
        <el-radio-group
            v-model="section"
            aria-label="详情视图">
            <el-radio-button value="架构">架构</el-radio-button>
            <el-radio-button value="质量检查">质量检查</el-radio-button>
            <el-radio-button
                v-if="upstream"
                value="字段血缘">
                字段血缘
            </el-radio-button>
            <el-radio-button
                v-if="upstream"
                value="作业规范">
                作业规范
            </el-radio-button>
            <el-radio-button
                v-if="can('object:type:read')"
                value="对象映射">
                对象映射
            </el-radio-button>
        </el-radio-group>
        <template v-if="section === '架构'">
            <div class="ont-heading">
                <h3>表结构 · {{ detail.fields.length }} 列</h3>
                <el-button
                    v-if="mayEdit"
                    @click="emit('edit')">
                    编辑元数据
                </el-button>
            </div>
            <ont-data-table
                row-key="name"
                :data="detail.fields">
                <column
                    label="名称"
                    prop="name"
                    min-width="160"
                    show-overflow-tooltip>
                    <template #default="{ row, $index }">
                        <ont-field-type-icon
                            :type="detail.plan.fields[$index]?.type"
                            decorative />
                        {{ row.name }}
                    </template>
                </column>
                <column
                    label="类型"
                    min-width="122">
                    <template #default="{ $index }">
                        {{ detail.plan.fields[$index]?.type }}
                    </template>
                </column>
                <column
                    label="描述"
                    prop="meaning"
                    min-width="130"
                    show-overflow-tooltip />
                <column
                    v-if="upstream"
                    label="来源"
                    min-width="152"
                    show-overflow-tooltip>
                    <template #default="{ $index }">
                        {{ detail.plan.fields[$index]?.origin }}
                    </template>
                </column>
                <column
                    label="约束"
                    min-width="106">
                    <template #default="{ row }">
                        {{
                            [
                                row.required ? '必填' : '',
                                row.unique ? '唯一' : '',
                            ]
                                .filter(Boolean)
                                .join('、') || '—'
                        }}
                    </template>
                </column>
                <column
                    label="单位"
                    prop="unit"
                    min-width="92" />
                <column
                    label="时间口径"
                    prop="timeBasis"
                    min-width="108" />
            </ont-data-table>
        </template>
        <field-lineage
            v-if="section === '字段血缘' && upstream"
            :key="detail.summary.id + ':' + detail.revision"
            :detail="detail" />
        <dataset-quality
            v-if="section === '质量检查'"
            :key="detail.revision"
            :id="detail.summary.id"
            :revision="detail.revision" />
        <template v-if="section === '作业规范' && upstream">
            <h3>{{ detail.plan.name }} · V{{ detail.plan.release }}</h3>
            <pre>{{ detail.plan.sql }}</pre>
            <h3>输入</h3>
            <ont-data-table
                row-key="fingerprint"
                :data="detail.plan.inputs">
                <input-column
                    label="原始表 ID"
                    prop="tableId"
                    min-width="200"
                    show-overflow-tooltip />
                <input-column
                    label="来源 ID"
                    prop="sourceId"
                    min-width="160"
                    show-overflow-tooltip />
                <input-column
                    label="来源版本"
                    prop="sourceVersion"
                    width="110" />
                <input-column
                    label="结构指纹"
                    prop="fingerprint"
                    min-width="166"
                    show-overflow-tooltip />
            </ont-data-table>
        </template>
        <template v-if="section === '对象映射' && can('object:type:read')">
            <h3>引用此数据集的对象类型</h3>
            <el-alert
                v-if="error"
                type="error"
                :title="error"
                :closable="false">
                <el-button
                    link
                    @click="reload++">
                    重试
                </el-button>
            </el-alert>
            <p
                v-else-if="loading"
                role="status">
                正在加载映射…
            </p>
            <p v-else-if="!mappings.length">暂无对象映射</p>
            <p
                v-for="entry in mappings"
                :key="entry">
                {{ entry }}
            </p>
        </template>
    </div>
</template>
<script setup lang="ts">
import { ref, watch } from 'vue'
import FieldLineage from './field-lineage.vue'
import DatasetQuality from './dataset-quality.vue'
import {
    ElRadioButton,
    ElRadioGroup,
    ElButton,
    ElAlert,
    ElTableColumn,
} from 'element-plus'
import { OntDataTable, OntFieldTypeIcon, usePermissions } from '@ontoaxis/ui'
import { loadMappings, errorMessage, type Detail } from './api'
const { detail, upstream, mayEdit } = defineProps<{
    detail: Detail
    upstream: boolean
    mayEdit: boolean
}>()
const section = defineModel<string>({ required: true })
const emit = defineEmits<{ edit: [] }>()
const { can } = usePermissions()
const Column = ElTableColumn<Detail['fields'][number]>
const InputColumn = ElTableColumn<Detail['plan']['inputs'][number]>
const mappings = ref<string[]>([]),
    error = ref(''),
    loading = ref(false),
    reload = ref(0)
watch(
    [section, reload, () => can('object:type:read'), () => upstream],
    async (_, __, cleanup) => {
        if (['作业规范', '字段血缘'].includes(section.value) && !upstream)
            section.value = '架构'
        if (section.value !== '对象映射') return
        if (!can('object:type:read')) {
            section.value = '架构'
            return
        }
        const abort = new AbortController()
        cleanup(() => abort.abort())
        mappings.value = []
        loading.value = true
        error.value = ''
        try {
            const rows = await loadMappings(detail.summary.id, abort.signal)
            if (!abort.signal.aborted) mappings.value = rows
        } catch (e) {
            if (!abort.signal.aborted) error.value = errorMessage(e)
        } finally {
            if (!abort.signal.aborted) loading.value = false
        }
    },
    { immediate: true }
)
</script>
<style scoped>
.ont-details {
    padding: 16px;
    min-width: 0;
}
.ont-heading {
    display: flex;
    align-items: center;
    justify-content: space-between;
    gap: 10px;
    flex-wrap: wrap;
}
pre {
    padding: 16px;
    overflow: auto;
    background: var(--el-fill-color-light);
    line-height: 1.7;
}
</style>
