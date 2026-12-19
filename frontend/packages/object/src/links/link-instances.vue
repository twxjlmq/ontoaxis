<template>
    <section>
        <div class="ont-tools">
            <el-segmented
                v-model="scope"
                :options="['当前', '历史']"
                aria-label="关联有效期"
                @change="load()" />
            <el-segmented
                v-if="objectId"
                v-model="view"
                :options="['表格', '关系图']"
                aria-label="关联视图" />
            <el-button
                :loading="loading"
                @click="load(page)">
                刷新
            </el-button>
        </div>
        <el-alert
            v-if="error"
            type="error"
            :title="error"
            :closable="false" />
        <template v-else>
            <relationship-graph
                v-if="objectId && view === '关系图' && rows.length"
                :paths="graph"
                @open="open" />
            <ont-data-table
                v-else
                row-key="id"
                :data="rows"
                :empty-text="loading ? '正在读取…' : '暂无' + scope + '关联'"
                size="small">
                <column
                    v-if="!objectId"
                    label="来源对象"
                    prop="sourceTitle"
                    min-width="148"
                    show-overflow-tooltip />
                <column
                    label="关联"
                    min-width="124"
                    show-overflow-tooltip>
                    <template #default="{ row }">
                        {{ reverse(row) ? row.reverseName : row.forwardName }}
                    </template>
                </column>
                <column
                    :label="objectId ? '关联对象' : '目标对象'"
                    min-width="153"
                    show-overflow-tooltip>
                    <template #default="{ row }">
                        <el-button
                            v-if="objectId"
                            type="primary"
                            link
                            @click="open(other(row).id, other(row).typeId)">
                            {{ other(row).title }}
                        </el-button>
                        <template v-else>{{ row.targetTitle }}</template>
                    </template>
                </column>
                <column
                    label="生效时间"
                    min-width="174">
                    <template #default="{ row }">
                        {{ date.format(new Date(row.validFrom)) }}
                    </template>
                </column>
                <column
                    v-if="scope === '历史'"
                    label="结束时间"
                    min-width="174">
                    <template #default="{ row }">
                        {{
                            row.validTo
                                ? date.format(new Date(row.validTo))
                                : '—'
                        }}
                    </template>
                </column>
                <column
                    label="操作"
                    fixed="right"
                    width="92">
                    <template #default="{ row }">
                        <ont-row-actions>
                            <el-button
                                link
                                type="primary"
                                @click="selected = row">
                                详情
                            </el-button>
                        </ont-row-actions>
                    </template>
                </column>
            </ont-data-table>
            <el-pagination
                :page-size="20"
                :current-page="page"
                :total="total"
                layout="total, prev, slot, next"
                @current-change="load">
                {{ page }}
            </el-pagination>
        </template>
        <ont-management-dialog
            v-if="selected"
            title="关联详情"
            width="min(94vw,640px)"
            :busy="busy"
            @close="close">
            <el-descriptions :column="1">
                <el-descriptions-item label="正向">
                    {{ selected.sourceTitle }} → {{ selected.forwardName }} →
                    {{ selected.targetTitle }}
                </el-descriptions-item>
                <el-descriptions-item label="反向">
                    {{ selected.targetTitle }} → {{ selected.reverseName }} →
                    {{ selected.sourceTitle }}
                </el-descriptions-item>
                <el-descriptions-item label="有效期">
                    {{ date.format(new Date(selected.validFrom)) }} 至
                    {{
                        selected.validTo
                            ? date.format(new Date(selected.validTo))
                            : '今'
                    }}
                </el-descriptions-item>
                <el-descriptions-item
                    v-for="(value, key) in selected.properties"
                    :key="key"
                    :label="key">
                    {{ value ?? '—' }}
                </el-descriptions-item>
                <el-descriptions-item label="关联类型版本">
                    V{{ selected.release }}
                </el-descriptions-item>
                <el-descriptions-item
                    v-if="!readOnly"
                    label="同步运行">
                    {{ selected.runId || '人工动作' }}
                </el-descriptions-item>
            </el-descriptions>
            <ont-record-details
                v-if="!readOnly"
                :record="selected" />
            <el-alert
                v-if="!readOnly && !selected.runId && !selected.validTo"
                title="请在对象浏览器中使用解除关联动作"
                type="info"
                :closable="false" />
            <el-alert
                v-if="confirm"
                type="warning"
                :closable="false"
                title="确认解除此关联？历史记录仍会保留。若数据来源继续匹配，下次同步可能重新建立关联。" />
            <el-alert
                v-if="writeError"
                type="error"
                :title="writeError"
                :closable="false" />
            <template #footer>
                <el-button
                    :disabled="busy"
                    @click="close">
                    关闭
                </el-button>
                <el-button
                    v-if="
                        !readOnly &&
                        selected.runId &&
                        !selected.validTo &&
                        canOperate(path, 'unlink')
                    "
                    type="danger"
                    :loading="busy"
                    @click="confirm ? endLink() : (confirm = true)">
                    {{ confirm ? '确认解除' : '解除关联' }}
                </el-button>
            </template>
        </ont-management-dialog>
    </section>
</template>
<script setup lang="ts">
import { computed, ref } from 'vue'
import {
    ElAlert,
    ElButton,
    ElDescriptions,
    ElDescriptionsItem,
    ElPagination,
    ElSegmented,
    ElTableColumn,
} from 'element-plus'
import {
    OntDataTable,
    OntManagementDialog,
    OntRecordDetails,
    OntRowActions,
    usePermissions,
} from '@ontoaxis/ui'
import { failureMessage } from '@ontoaxis/web'
import { date } from '../types/api'
import { fetchInstances, path, unlink, type Link } from './api'
import { useObjectPage } from '../use-object-page'
import RelationshipGraph from './relationship-graph.vue'
const { objectId, typeId, readOnly } = defineProps<{
    readOnly?: boolean
    objectId?: string
    typeId?: string
}>()
const emit = defineEmits<{ open: [id: string, typeId: string] }>()
const { canOperate } = usePermissions()
const Column = ElTableColumn<Link>
const selected = ref<Link>(),
    scope = ref('当前'),
    view = ref('表格'),
    confirm = ref(false),
    busy = ref(false),
    writeError = ref('')
const { load, rows, total, page, error, loading } = useObjectPage(
    (target, signal) =>
        fetchInstances(
            objectId ? { objectId } : { typeId },
            scope.value === '历史',
            target,
            signal
        )
)
function reverse(row: Link) {
    return !!objectId && row.sourceId !== objectId
}
function source(row: Link) {
    return {
        id: row.sourceId,
        typeId: row.sourceTypeId,
        title: row.sourceTitle,
    }
}
function target(row: Link) {
    return {
        id: row.targetId,
        typeId: row.targetTypeId,
        title: row.targetTitle,
    }
}
function other(row: Link) {
    return reverse(row) ? source(row) : target(row)
}
const graph = computed(() =>
    rows.value.map((row) => ({
        nodes: reverse(row)
            ? [target(row), source(row)]
            : [source(row), target(row)],
        labels: [reverse(row) ? row.reverseName : row.forwardName],
        edgeIds: [row.id],
    }))
)
function open(id: string, objectTypeId: string) {
    emit('open', id, objectTypeId)
}
function close() {
    selected.value = undefined
    confirm.value = false
    writeError.value = ''
}
async function endLink() {
    if (
        readOnly ||
        !selected.value ||
        busy.value ||
        !canOperate(path, 'unlink')
    )
        return
    busy.value = true
    try {
        await unlink(selected.value)
        close()
        void load(page.value)
    } catch (e) {
        writeError.value = failureMessage(e)
    } finally {
        busy.value = false
    }
}
</script>
<style scoped>
.ont-tools {
    display: flex;
    align-items: center;
    gap: 12px;
    flex-wrap: wrap;
    margin: 16px 0;
}
.el-pagination {
    justify-content: flex-end;
    margin-top: 12px;
}
</style>
