<template>
    <div class="ont-sync">
        <header>
            <strong>
                <ont-icon name="lucide:database" />
                {{ datasetName || '逻辑数据集' }} · V{{
                    detail.definition.revision
                }}
            </strong>
            <ont-icon name="lucide:arrow-right" />
            <strong>
                {{ displayName(detail.definition) }} · V{{ detail.release }}
            </strong>
            <div v-if="editable">
                <el-button
                    :disabled="disabled"
                    :loading="pending?.preview === true"
                    @click="execute(true, cursorField)">
                    预览差异
                </el-button>
                <el-button
                    type="primary"
                    :disabled="disabled"
                    :loading="pending?.preview === false"
                    @click="confirm()">
                    立即同步
                </el-button>
            </div>
        </header>
        <cursor-picker
            v-if="editable"
            v-model="cursorField"
            :dataset-id="detail.definition.datasetId"
            :revision="detail.definition.revision"
            :disabled="disabled || !!confirmation" />
        <sync-schedule
            :type-id="detail.summary.id"
            :release="detail.release"
            :editable="editable" />
        <el-alert
            v-if="error"
            :title="error"
            :closable="false"
            type="error">
            <el-button
                v-if="unconfirmed && editable"
                link
                type="primary"
                :loading="!!pending"
                @click="
                    execute(unconfirmed.preview, unconfirmed.cursorField || '')
                ">
                使用原运行号重试
            </el-button>
        </el-alert>
        <header>
            <strong>同步历史</strong>
            <el-button
                text
                aria-label="刷新同步历史"
                :loading="loading"
                @click="load(1)">
                <ont-icon name="lucide:refresh-cw" />
            </el-button>
        </header>
        <el-alert
            v-if="loadError"
            :title="loadError"
            :closable="false"
            type="error">
            <el-button
                link
                type="primary"
                @click="load()">
                重试
            </el-button>
        </el-alert>
        <template v-else>
            <ont-data-table
                row-key="id"
                :data="runs"
                size="small"
                :empty-text="
                    loading ? '加载中…' : pending ? '正在启动…' : '暂无同步记录'
                ">
                <column
                    label="任务"
                    width="114">
                    <template #default="{ row }">
                        {{ task(row) }} · V{{ row.release }}
                    </template>
                </column>
                <column
                    label="状态"
                    width="88">
                    <template #default="{ row }">
                        <el-tag :type="tag(row)">
                            {{ labels[row.status] }}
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
                    label="开始时间"
                    min-width="176">
                    <template #default="{ row }">
                        {{ date.format(new Date(row.startedAt)) }}
                    </template>
                </column>
                <column
                    v-for="(label, key) in metrics"
                    :key="key"
                    :label="label"
                    width="76"
                    align="right">
                    <template #default="{ row }">
                        {{ row.status === 'SUCCEEDED' ? row[key] : '—' }}
                    </template>
                </column>
                <column
                    label="发起人"
                    min-width="110"
                    show-overflow-tooltip>
                    <template #default="{ row }">
                        {{ recordCreator(row) }}
                    </template>
                </column>
                <column
                    label="操作"
                    width="112"
                    fixed="right">
                    <template #default="{ row }">
                        <el-button
                            link
                            type="primary"
                            @click="selected = row">
                            详情
                        </el-button>
                        <el-button
                            v-if="editable && row.status === 'RUNNING'"
                            link
                            type="danger"
                            :loading="cancelling === row.id"
                            @click="cancel(row.id)">
                            取消
                        </el-button>
                        <el-button
                            v-if="
                                editable &&
                                ['FAILED', 'CANCELLED'].includes(row.status) &&
                                row.release === detail.release
                            "
                            link
                            type="primary"
                            :disabled="disabled"
                            @click="
                                row.preview
                                    ? execute(true, row.cursorField, row.id)
                                    : confirm(row)
                            ">
                            重试
                        </el-button>
                    </template>
                </column>
            </ont-data-table>
            <el-pagination
                v-if="total > 10"
                :current-page="page"
                :total="total"
                :page-size="10"
                :disabled="!!pending"
                layout="prev,pager,next"
                @current-change="load" />
        </template>
        <ont-confirm-dialog
            v-if="confirmation && editable"
            title="确认同步对象"
            confirm-text="开始同步"
            confirm-icon="lucide:refresh-cw"
            :message="
                summary +
                syncNotice(confirmation.field) +
                '将重新读取数据并应用本次差异，实际结果可能与预览不同。'
            "
            @close="confirmation = undefined"
            @confirm="submit" />
        <ont-management-dialog
            v-if="run"
            :title="task(run) + ' · ' + labels[run.status]"
            :description="
                date.format(new Date(run.startedAt)) +
                ' · ' +
                recordCreator(run)
            "
            @close="selected = undefined">
            <dl>
                <dt>类型与映射</dt>
                <dd>V{{ run.release }}</dd>
                <dt>数据集</dt>
                <dd>{{ run.datasetId }} · V{{ run.revision }}</dd>
                <dt>游标列与进度</dt>
                <dd>{{ progress(run) }}</dd>
                <dt>同步运行</dt>
                <dd>{{ run.id }}</dd>
                <dt>数据集读取</dt>
                <dd>{{ run.readId }}</dd>
                <template v-if="run.retryOf">
                    <dt>重试来源</dt>
                    <dd>{{ run.retryOf }}</dd>
                </template>
                <dt>结束时间</dt>
                <dd>
                    {{
                        run.finishedAt
                            ? date.format(new Date(run.finishedAt))
                            : '—'
                    }}
                </dd>
                <template v-if="run.status === 'SUCCEEDED'">
                    <template
                        v-for="(label, key) in metrics"
                        :key="key">
                        <dt>{{ label }}</dt>
                        <dd>{{ run[key] }}</dd>
                    </template>
                </template>
            </dl>
            <el-alert
                v-if="run.issues.length"
                type="error"
                title="质量问题与失败原因"
                :closable="false">
                <p
                    v-for="issue in [...new Set(run.issues)]"
                    :key="issue">
                    {{ issue }}
                </p>
            </el-alert>
            <template #footer>
                <el-button @click="selected = undefined">关闭</el-button>
            </template>
        </ont-management-dialog>
    </div>
</template>
<script setup lang="ts">
import { computed, onBeforeUnmount, ref, watch } from 'vue'
import {
    ElTableColumn,
    ElAlert,
    ElButton,
    ElTag,
    ElPagination,
} from 'element-plus'
import {
    OntIcon,
    OntDataTable,
    OntManagementDialog,
    OntConfirmDialog,
    recordCreator,
    usePermissions,
} from '@ontoaxis/ui'
import { date, type Detail } from '../types/api'
import { path, type Run } from './api'
import { displayName } from '../types/rules'
import CursorPicker from './cursor-picker.vue'
import { progress, syncNotice } from './cursor'
import SyncSchedule from './sync-schedule.vue'
import { useSyncRuns } from './use-sync-runs'
const { detail } = defineProps<{ detail: Detail; datasetName?: string }>()
const emit = defineEmits<{ syncing: [value: boolean] }>()
const { canOperate, can } = usePermissions()
const editable = computed(
    () => canOperate(path, 'execute') && can('object:sync:execute')
)
const {
    runs,
    page,
    total,
    loading,
    loadError,
    pending,
    unconfirmed,
    cancelling,
    error,
    disabled,
    active,
    load,
    execute,
    cancel,
} = useSyncRuns(detail.summary.id, detail.release)
const running = computed(() => !!pending.value || active.value)
watch(running, (value) => emit('syncing', value), { immediate: true })
onBeforeUnmount(() => emit('syncing', false))
const Column = ElTableColumn<Run>
const selected = ref<Run>(),
    cursorField = ref(''),
    confirmation = ref<{ field: string; retryOf: string }>()
function task(row: Run) {
    if (row.cursorField) return row.preview ? '增量预览' : '增量同步'
    return row.preview ? '差异预览' : '全量同步'
}
const run = computed(
    () =>
        runs.value.find((row) => row.id === selected.value?.id) ??
        selected.value
)
const metrics = {
    created: '新增',
    updated: '更新',
    unchanged: '未变化',
    missing: '待删除',
}
const labels: Record<Run['status'], string> = {
    RUNNING: '运行中',
    SUCCEEDED: '成功',
    FAILED: '失败',
    CANCELLED: '已取消',
}
function tag(row: Run) {
    return row.status === 'SUCCEEDED'
        ? 'success'
        : row.status === 'FAILED'
          ? 'danger'
          : row.status === 'RUNNING'
            ? 'primary'
            : 'info'
}
const summary = computed(() => {
    const latest = runs.value[0]
    return page.value === 1 &&
        latest?.preview &&
        latest.status === 'SUCCEEDED' &&
        latest.release === detail.release &&
        latest.cursorField === confirmation.value?.field
        ? '上次预览预计新增 ' +
              latest.created +
              '、更新 ' +
              latest.updated +
              (latest.cursorField ? '' : '、待删除 ' + latest.missing) +
              '。'
        : ''
})
function confirm(row?: Run) {
    if (!disabled.value)
        confirmation.value = {
            field: row?.cursorField ?? cursorField.value,
            retryOf: row?.id || '',
        }
}
function submit() {
    if (!confirmation.value || !editable.value) return
    const { field, retryOf } = confirmation.value
    confirmation.value = undefined
    void execute(false, field, retryOf)
}
</script>
<style scoped>
.ont-sync {
    display: grid;
    grid-template-columns: minmax(0, 1fr);
    gap: 14px;
}
header {
    display: flex;
    align-items: center;
    gap: 12px;
    flex-wrap: wrap;
    overflow-wrap: anywhere;
}
header div {
    margin-left: auto;
}
p {
    margin: 0;
    color: var(--el-text-color-regular);
    line-height: 1.65;
    overflow-wrap: anywhere;
}
dl {
    display: grid;
    grid-template-columns: max-content minmax(0, 1fr);
    gap: 12px;
}
dt {
    color: var(--el-text-color-secondary);
}
dd {
    overflow-wrap: anywhere;
    margin: 0;
}
</style>
