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
                    @click="execute(true)">
                    预览匹配
                </el-button>
                <el-button
                    :disabled="disabled"
                    :loading="pending === 'sync'"
                    type="primary"
                    @click="confirm = true">
                    同步关联
                </el-button>
            </template>
        </div>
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
                @click="execute(uncertain.preview)">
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
                label="操作"
                min-width="136">
                <template #default="{ row }">
                    {{ row.preview ? '预览匹配' : '同步关联' }} · V{{
                        row.release
                    }}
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
                label="详情"
                width="85"
                fixed="right">
                <template #default="{ row }">
                    <el-button
                        link
                        type="primary"
                        @click="selected = row">
                        查看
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
            @close="confirm = false">
            <p v-if="lastPreview">
                上次预览匹配 {{ lastPreview.matched }}，新增
                {{ lastPreview.created }}，结束 {{ lastPreview.ended }}。
            </p>
            将按 V{{ type.version }}
            重新读取并匹配，失效关联将转入历史。同步结果可能与预览不同。
            <template #footer>
                <el-button @click="confirm = false">取消</el-button>
                <el-button
                    type="primary"
                    :disabled="disabled"
                    @click="execute(false)">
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
            <p>
                {{ selected.preview ? '预览匹配' : '同步关联' }} · V{{
                    selected.release
                }}
                · {{ status[selected.status] }}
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
import { fetchRuns, path, sync, type LinkType, type Run } from './api'
import { useObjectPage } from '../use-object-page'
import { date } from '../types/api'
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
    confirm = ref(false)
const uncertain = ref<{ preview: boolean; id: string }>()
const disabled = computed(
    () => !!(pending.value || uncertain.value || loading.value)
)
const issues = computed(() =>
    page.value === 1 ? [...new Set(rows.value[0]?.issues)] : []
)
const lastPreview = computed(() =>
    page.value === 1
        ? rows.value.find(
              (r) =>
                  r.preview &&
                  r.status === 'SUCCEEDED' &&
                  r.release === type.version
          )
        : undefined
)
let disposed = false
watch(rows, (items, _, cleanup) => {
    if (uncertain.value && items.some((r) => r.id === uncertain.value?.id)) {
        uncertain.value = undefined
        writeError.value = ''
    }
    if (items.some((r) => r.status === 'RUNNING')) {
        const timer = setTimeout(() => void load(1), 3000)
        cleanup(() => clearTimeout(timer))
    }
})
async function execute(preview: boolean) {
    if (pending.value || !editable.value) return
    confirm.value = false
    writeError.value = ''
    pending.value = preview ? 'preview' : 'sync'
    const id = uncertain.value?.id ?? requestKey()
    try {
        await sync(type, preview, id)
        uncertain.value = undefined
    } catch (e) {
        if (e instanceof HttpError && e.status < 500) {
            writeError.value = failureMessage(e)
            uncertain.value = undefined
        } else {
            uncertain.value = { id, preview }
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
