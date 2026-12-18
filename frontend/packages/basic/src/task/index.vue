<template>
    <ont-list-page
        title="任务管理"
        description="查看本人发起的后台任务。终止请求将在当前读取阶段结束后生效。"
        :loading="loading"
        :error="error"
        :page="page"
        :total="total"
        @retry="load(page)"
        @page-change="load">
        <template #filters>
            <ont-list-search
                v-model="filters"
                :fields="fields"
                :loading="loading"
                @search="search"
                v-slot="{ filters: values }">
                <el-select
                    v-model="values.state"
                    clearable
                    aria-label="任务状态"
                    placeholder="全部状态">
                    <el-option
                        v-for="(label, key) in states"
                        :key="key"
                        :value="key"
                        :label="label" />
                </el-select>
            </ont-list-search>
        </template>
        <template #actions>
            <el-button
                :disabled="busy || loading"
                @click="load(page)">
                <template #icon><ont-icon name="lucide:refresh-cw" /></template>
                刷新
            </el-button>
            <el-button
                v-if="canOperate(path, 'create')"
                type="primary"
                :disabled="busy || loading"
                @click="perform()">
                <template #icon><ont-icon name="lucide:activity" /></template>
                检查目录连接
            </el-button>
        </template>
        <ont-data-table
            :data="rows"
            empty-text="暂无符合条件的任务">
            <task-column
                prop="name"
                label="任务类型"
                min-width="146" />
            <task-column
                label="状态"
                width="118">
                <template #default="{ row }">
                    <el-tag :type="tone(row)">{{ states[row.state] }}</el-tag>
                </template>
            </task-column>
            <task-column
                label="进度"
                width="136">
                <template #default="{ row }">
                    <el-progress :percentage="row.progress" />
                </template>
            </task-column>
            <task-column
                prop="stage"
                label="当前阶段"
                min-width="166"
                show-overflow-tooltip />
            <task-column
                label="开始时间"
                width="182">
                <template #default="{ row }">
                    {{ time(row.startedAt) }}
                </template>
            </task-column>
            <task-column
                label="结束时间"
                width="182">
                <template #default="{ row }">
                    {{ time(row.finishedAt) }}
                </template>
            </task-column>
            <task-column
                label="耗时"
                width="98">
                <template #default="{ row }">{{ duration(row) }}</template>
            </task-column>
            <task-column
                label="发起人"
                min-width="100"
                show-overflow-tooltip>
                <template #default="{ row }">
                    {{ recordCreator(row) }}
                </template>
            </task-column>
            <task-column
                label="更新时间"
                width="182">
                <template #default="{ row }">
                    {{ time(row.updatedAt) }}
                </template>
            </task-column>
            <task-column
                label="操作"
                fixed="right"
                width="146">
                <template #default="{ row }">
                    <ont-row-actions>
                        <el-button
                            link
                            type="primary"
                            @click="open(row)">
                            详情
                        </el-button>
                        <el-button
                            v-if="
                                canOperate(path, 'update') &&
                                (row.canCancel || row.canRetry)
                            "
                            link
                            :disabled="busy"
                            :type="row.canCancel ? 'danger' : 'primary'"
                            @click="pending = row">
                            {{ row.canCancel ? '终止' : '重试' }}
                        </el-button>
                    </ont-row-actions>
                </template>
            </task-column>
        </ont-data-table>
        <template #overlays>
            <ont-confirm-dialog
                v-if="pending"
                :title="pending.canCancel ? '终止任务' : '重试任务'"
                :message="
                    pending.canCancel
                        ? '确认终止该任务？正在执行的读取操作会在当前阶段结束后停止。'
                        : '重新执行此任务？每项任务最多执行三次。'
                "
                :confirm-icon="
                    pending.canCancel ? 'lucide:square' : 'lucide:rotate-cw'
                "
                @close="pending = null"
                @confirm="perform(pending)" />
            <ont-management-dialog
                v-if="detail"
                title="任务详情"
                width="min(94vw,680px)"
                @close="close">
                <el-descriptions :column="2">
                    <el-descriptions-item label="任务类型">
                        {{ detail.name }}
                    </el-descriptions-item>
                    <el-descriptions-item label="状态">
                        {{ states[detail.state] }} · {{ detail.progress }}%
                    </el-descriptions-item>
                    <el-descriptions-item
                        label="任务标识"
                        :span="2">
                        {{ detail.id }}
                    </el-descriptions-item>
                    <el-descriptions-item label="发起人">
                        {{ recordCreator(detail) }}
                    </el-descriptions-item>
                    <el-descriptions-item label="创建时间">
                        {{ time(detail.createdAt) }}
                    </el-descriptions-item>
                    <el-descriptions-item label="执行次数">
                        {{ detail.attempt }}
                    </el-descriptions-item>
                    <el-descriptions-item
                        label="执行结果"
                        :span="2">
                        {{ detail.result || detail.stage }}
                        {{ detail.errorCode }}
                    </el-descriptions-item>
                </el-descriptions>
                <h3>执行日志</h3>
                <div
                    v-for="line in history"
                    :key="line">
                    {{ line }}
                </div>
                <template #footer>
                    <el-button @click="close">关闭</el-button>
                </template>
            </ont-management-dialog>
        </template>
    </ont-list-page>
</template>
<script setup lang="ts">
import { computed, ref, onMounted, onBeforeUnmount } from 'vue'
import {
    ElButton,
    ElSelect,
    ElOption,
    ElProgress,
    ElTag,
    ElDescriptions,
    ElDescriptionsItem,
    ElTableColumn,
} from 'element-plus'
import {
    recordCreator,
    OntConfirmDialog,
    OntDataTable,
    OntListPage,
    OntListSearch,
    OntRowActions,
    OntManagementDialog,
    OntIcon,
    usePermissions,
} from '@ontoaxis/ui'
import { failureMessage, requestKey } from '@ontoaxis/web'
import {
    fetchTasks,
    fetchDetail,
    checkDirectory,
    changeTask,
    states,
    type Task,
} from './api'
const TaskColumn = ElTableColumn<Task>
const { canOperate } = usePermissions(),
    path = '/system/tasks'
const fields = [{ key: 'state', label: '任务状态' }] as const
const filters = ref({ state: '' }),
    page = ref(1),
    total = ref(0),
    rows = ref<Task[]>([]),
    detail = ref<Task | null>(null),
    pending = ref<Task | null>(null)
const busy = ref(false),
    loading = ref(false),
    error = ref('')
const history = computed(
    () =>
        detail.value?.history
            ?.trim()
            .split('\n')
            .map((line) => {
                const [date, label] = line.split('  ')
                return time(date) + '  ' + label
            }) ?? []
)
const formatter = new Intl.DateTimeFormat('zh-CN', {
    dateStyle: 'medium',
    timeStyle: 'medium',
})
function time(v?: string | null) {
    return v ? formatter.format(new Date(v)) : '—'
}
function duration(row: Task) {
    if (!row.startedAt) return '—'
    const ms =
        (row.finishedAt ? Date.parse(row.finishedAt) : Date.now()) -
        Date.parse(row.startedAt)
    return (Math.max(0, ms) / 1000).toFixed(1) + ' 秒'
}
function tone(row: Task) {
    switch (row.state) {
        case 'SUCCEEDED':
            return 'success'
        case 'FAILED':
        case 'TIMED_OUT':
            return 'danger'
        case 'CANCEL_REQUESTED':
        case 'UNKNOWN':
            return 'warning'
        case 'RUNNING':
            return 'primary'
        default:
            return 'info'
    }
}
let applied = '',
    sequence = 0,
    detailId = '',
    key = '',
    timer: number | undefined,
    disposed = false
function search() {
    applied = filters.value.state
    void load(1)
}
function close() {
    detailId = ''
    detail.value = null
}
async function open(row: Task) {
    detailId = row.id
    try {
        const next = await fetchDetail(row.id)
        if (!disposed && detailId === row.id) detail.value = next
    } catch (e) {
        if (disposed || detailId !== row.id) return
        close()
        error.value = failureMessage(e)
    }
}
async function load(target: number, quiet = false) {
    if (disposed) return
    const id = ++sequence
    window.clearTimeout(timer)
    loading.value = !quiet
    error.value = ''
    try {
        const data = await fetchTasks(target, applied)
        if (id !== sequence || disposed) return
        rows.value = data.items
        total.value = data.total
        page.value = target
        if (detail.value && !detail.value.finishedAt) await open(detail.value)
        if (
            !disposed &&
            id === sequence &&
            (rows.value.some((row) => !row.finishedAt) ||
                (detail.value && !detail.value.finishedAt))
        ) {
            timer = window.setTimeout(() => load(page.value, true), 2500)
        }
    } catch (e) {
        if (id === sequence) {
            error.value = failureMessage(e)
            rows.value = []
            close()
        }
    } finally {
        if (id === sequence) loading.value = false
    }
}
async function perform(row?: Task) {
    if (busy.value) return
    busy.value = true
    window.clearTimeout(timer)
    sequence++
    loading.value = false
    pending.value = null
    try {
        if (row) await changeTask(row, row.canCancel ? 'cancel' : 'retry')
        else {
            key ||= requestKey()
            await checkDirectory(key)
            key = ''
            filters.value.state = applied = ''
        }
        await load(row ? page.value : 1)
    } catch (e) {
        if (row) await load(page.value)
        error.value = failureMessage(e)
    } finally {
        busy.value = false
    }
}
onMounted(() => load(1))
onBeforeUnmount(() => {
    disposed = true
    sequence++
    close()
    window.clearTimeout(timer)
})
</script>
