<template>
    <section>
        <div class="ont-toolbar">
            <strong>同步历史</strong>
            <el-button
                :loading="loading"
                @click="load(page)">
                刷新
            </el-button>
            <template v-if="editable">
                <el-button
                    :disabled="disabled"
                    :loading="pending === 'preview'"
                    @click="execute(true, cursorField)">
                    预览匹配
                </el-button>
                <el-button
                    :disabled="disabled"
                    :loading="pending === 'sync'"
                    type="primary"
                    @click="confirm = { field: cursorField, retryOf: '' }">
                    同步关联
                </el-button>
            </template>
        </div>
        <cursor-picker
            v-if="editable"
            v-model="cursorField"
            :dataset-id="supportsCursor ? type.definition.datasetId : ''"
            :revision="type.definition.revision"
            :disabled="disabled || !!confirm"
            relation />
        <el-alert
            v-if="!pending && rows.some((r) => r.status === 'RUNNING')"
            type="info"
            :closable="false"
            title="存在运行中的任务。若运行已中断，请重新预览匹配，系统会检查是否已超时。" />
        <el-alert
            v-if="writeError"
            :title="writeError"
            type="error"
            :closable="false">
            <el-button
                v-if="uncertain && editable"
                link
                :disabled="!!pending"
                @click="submit(uncertain)">
                用原运行号重试
            </el-button>
        </el-alert>
        <el-alert
            v-if="error"
            :title="error"
            type="error"
            :closable="false" />
        <el-alert
            v-else-if="issues.length"
            title="匹配异常"
            type="error"
            :closable="false">
            <p
                v-for="issue in issues"
                :key="issue">
                {{ issue }}
            </p>
        </el-alert>
        <ont-data-table
            size="small"
            :data="rows"
            row-key="id"
            :empty-text="loading ? '正在读取…' : '暂无同步记录'">
            <column
                label="任务"
                min-width="136">
                <template #default="{ row }">
                    {{ task(row) }} · V{{ row.release }}
                </template>
            </column>
            <column
                label="状态"
                width="94">
                <template #default="{ row }">
                    <el-tag
                        :type="
                            row.status === 'FAILED'
                                ? 'danger'
                                : row.status === 'RUNNING'
                                  ? 'primary'
                                  : 'success'
                        ">
                        {{ status[row.status] }}
                    </el-tag>
                </template>
            </column>
            <column
                label="游标列与进度"
                min-width="215"
                show-overflow-tooltip>
                <template #default="{ row }">{{ progress(row) }}</template>
            </column>
            <column
                v-for="field in counts"
                :key="field.key"
                :label="field.label"
                width="86">
                <template #default="{ row }">
                    {{ row.status === 'SUCCEEDED' ? row[field.key] : '—' }}
                </template>
            </column>
            <column
                label="发起人"
                min-width="120"
                show-overflow-tooltip>
                <template #default="{ row }">
                    {{ row.audit?.creator || row.audit?.creatorId || '—' }}
                </template>
            </column>
            <column
                label="开始时间"
                min-width="170">
                <template #default="{ row }">
                    {{ date.format(new Date(row.startedAt)) }}
                </template>
            </column>
            <column
                label="结束时间"
                min-width="170">
                <template #default="{ row }">
                    {{
                        row.finishedAt
                            ? date.format(new Date(row.finishedAt))
                            : '—'
                    }}
                </template>
            </column>
            <column
                label="操作"
                width="118"
                fixed="right">
                <template #default="{ row }">
                    <el-button
                        link
                        type="primary"
                        @click="selected = row">
                        查看
                    </el-button>
                    <el-button
                        v-if="
                            editable &&
                            row.status === 'FAILED' &&
                            row.release === type.version &&
                            (!row.cursorField || supportsCursor)
                        "
                        link
                        type="primary"
                        :disabled="disabled"
                        @click="retry(row)">
                        重试
                    </el-button>
                </template>
            </column>
        </ont-data-table>
        <el-pagination
            layout="total,prev,slot,next"
            :total="total"
            :page-size="20"
            :current-page="page"
            @current-change="load">
            {{ page }}
        </el-pagination>
        <ont-management-dialog
            v-if="confirm"
            title="同步关联"
            width="min(94vw,500px)"
            @close="confirm = undefined">
            <p v-if="lastPreview">
                上次预览匹配 {{ lastPreview.matched }}，新增
                {{ lastPreview.created
                }}{{ confirm.field ? '' : '，结束 ' + lastPreview.ended }}。
            </p>
            将按 V{{ type.version }} 重新读取并匹配。{{
                syncNotice(confirm.field, true)
            }}{{
                confirm.field ? '' : '失效关联将转入历史。'
            }}同步结果可能与预览不同。
            <template #footer>
                <el-button @click="confirm = undefined">取消</el-button>
                <el-button
                    type="primary"
                    :disabled="disabled"
                    @click="execute(false, confirm.field, confirm.retryOf)">
                    确认同步
                </el-button>
            </template>
        </ont-management-dialog>
        <ont-management-dialog
            v-if="selected"
            title="运行详情"
            width="min(94vw,620px)"
            @close="selected = undefined">
            <p>运行号 {{ selected.id }}</p>
            <p v-if="selected.retryOf">重试来源 {{ selected.retryOf }}</p>
            <p v-if="selected.cursorField">
                游标列与进度 {{ progress(selected) }}
            </p>
            <p>
                {{ task(selected) }} · V{{ selected.release }} ·
                {{ status[selected.status] }}
            </p>
            <p v-if="selected.status === 'SUCCEEDED'">
                匹配 {{ selected.matched }} · 新增 {{ selected.created }} · 结束
                {{ selected.ended }}
            </p>
            <p
                v-for="issue in new Set(selected.issues)"
                :key="issue">
                {{ issue }}
            </p>
            <template #footer>
                <el-button @click="selected = undefined">关闭</el-button>
            </template>
        </ont-management-dialog>
    </section>
</template>
<script setup lang="ts">
import { computed, onBeforeUnmount, ref, watch } from 'vue'
import {
    ElAlert,
    ElButton,
    ElPagination,
    ElTag,
    ElTableColumn,
} from 'element-plus'
import { OntManagementDialog, OntDataTable, usePermissions } from '@ontoaxis/ui'
import { HttpError, failureMessage, requestKey } from '@ontoaxis/web'
import {
    fetchRuns,
    path,
    sync,
    type LinkType,
    type RunRequest,
    type Run,
} from './api'
import { useObjectPage } from '../use-object-page'
import { date } from '../types/api'
import CursorPicker from '../sync/cursor-picker.vue'
import { progress, syncNotice } from '../sync/cursor'
const { type } = defineProps<{ type: LinkType }>()
const Column = ElTableColumn<Run>
const counts = [
    { key: 'matched', label: '匹配' },
    { key: 'created', label: '新增' },
    { key: 'ended', label: '结束' },
] as const
const status: Record<string, string> = {
    RUNNING: '运行中',
    SUCCEEDED: '成功',
    FAILED: '失败',
}
const { canOperate } = usePermissions()
const editable = computed(() => canOperate(path, 'execute'))
const { page, total, rows, error, loading, load } = useObjectPage((p, signal) =>
    fetchRuns(type.id, p, signal)
)
const pending = ref(''),
    writeError = ref(''),
    selected = ref<Run>(),
    confirm = ref<{ field: string; retryOf: string }>(),
    cursorField = ref('')
const supportsCursor = computed(
    () =>
        type.definition.mode === 'DATASET' &&
        type.definition.cardinality === 'MANY_TO_MANY'
)
const uncertain = ref<RunRequest>()
const disabled = computed(
    () => !!(pending.value || uncertain.value || loading.value)
)
const issues = computed(() =>
    page.value === 1 ? [...new Set(rows.value[0]?.issues)] : []
)
const lastPreview = computed(() => {
    const row = rows.value[0]
    if (
        page.value === 1 &&
        row?.preview &&
        row.status === 'SUCCEEDED' &&
        row.release === type.version &&
        row.cursorField === confirm.value?.field
    )
        return row
})
function task(row: Run) {
    if (row.cursorField) return row.preview ? '增量预览' : '增量同步'
    return row.preview ? '预览匹配' : '同步关联'
}
function retry(row: Run) {
    if (row.preview) void execute(true, row.cursorField, row.id)
    else confirm.value = { field: row.cursorField, retryOf: row.id }
}
let disposed = false
watch(rows, (items, _, cleanup) => {
    if (uncertain.value && items.some((r) => r.id === uncertain.value?.runId)) {
        uncertain.value = undefined
        writeError.value = ''
    }
    if (items.some((r) => r.status === 'RUNNING')) {
        const timer = setTimeout(() => void load(1), 3000)
        cleanup(() => clearTimeout(timer))
    }
})
function execute(preview: boolean, field: string, retryOf = '') {
    if (disabled.value || (field && !supportsCursor.value)) return
    confirm.value = undefined
    void submit({
        version: type.version,
        runId: requestKey(),
        preview,
        cursorField: field,
        retryOf,
    })
}
async function submit(request: RunRequest) {
    if (pending.value || !editable.value) return
    writeError.value = ''
    pending.value = request.preview ? 'preview' : 'sync'
    try {
        await sync(type.id, request)
        uncertain.value = undefined
    } catch (e) {
        if (e instanceof HttpError && e.status < 500) {
            writeError.value = failureMessage(e)
            uncertain.value = undefined
        } else {
            uncertain.value = request
            writeError.value = '未收到执行结果，请核对同步历史或重试原运行。'
        }
    } finally {
        pending.value = ''
        if (!disposed) void load(1)
    }
}
onBeforeUnmount(() => {
    disposed = true
})
</script>
<style scoped>
.ont-toolbar {
    display: flex;
    align-items: center;
    gap: 12px;
    flex-wrap: wrap;
    margin: 12px 0;
}
p {
    overflow-wrap: anywhere;
}
strong {
    margin-right: auto;
}
.el-pagination {
    justify-content: flex-end;
    margin-top: 14px;
}
.el-alert {
    margin-bottom: 12px;
}
</style>
