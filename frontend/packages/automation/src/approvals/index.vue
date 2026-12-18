<template>
    <ont-list-page
        title="审批"
        :description="
            source === 'action'
                ? '查看我发起和需要我处理的动作申请。审批通过后，系统重新检查执行权限和对象版本。'
                : '按顺序逐级审批。全部通过后自动化继续执行，任何一级拒绝都会终止后续步骤。'
        "
        :page="page"
        :total="total"
        :error="error"
        :loading="loading"
        @page-change="load"
        @retry="load(page)">
        <template #actions>
            <el-radio-group
                v-model="source"
                aria-label="审批来源"
                :disabled="saving"
                @change="load(1)">
                <el-radio-button value="action">动作审批</el-radio-button>
                <el-radio-button value="automation">自动化审批</el-radio-button>
            </el-radio-group>
            <el-button
                :loading="loading"
                @click="load(page)">
                刷新
            </el-button>
        </template>
        <ont-data-table
            :data="rows"
            row-key="id"
            empty-text="暂无审批记录">
            <column
                :label="source === 'action' ? '动作' : '自动化规则'"
                min-width="165"
                show-overflow-tooltip>
                <template #default="{ row }">
                    <el-button
                        type="primary"
                        link
                        @click="open(row)">
                        {{ row.source === 'action' ? row.name : row.ruleName }}
                    </el-button>
                </template>
            </column>
            <column
                v-if="source === 'automation'"
                label="审批步骤"
                min-width="152"
                show-overflow-tooltip>
                <template #default="{ row }">
                    <span v-if="row.source === 'automation'">
                        {{ row.stepName }} · {{ row.level }}/{{ row.levels }} 级
                    </span>
                </template>
            </column>
            <column
                label="申请人"
                prop="applicant"
                min-width="105"
                show-overflow-tooltip />
            <column
                label="申请时间"
                min-width="174">
                <template #default="{ row }">
                    {{ date.format(new Date(row.createTime)) }}
                </template>
            </column>
            <column
                label="审批状态"
                min-width="105">
                <template #default="{ row }">
                    <el-tag
                        :type="row.status === 'PENDING' ? 'warning' : 'info'">
                        {{ status[row.status] }}
                    </el-tag>
                </template>
            </column>
            <column
                label="执行状态"
                min-width="105">
                <template #default="{ row }">
                    {{ execution[row.executionStatus] }}
                </template>
            </column>
            <column
                label="意见"
                min-width="140"
                show-overflow-tooltip>
                <template #default="{ row }">
                    {{
                        (row.source === 'action'
                            ? row.comment
                            : row.decisions.at(-1)?.comment) || '—'
                    }}
                </template>
            </column>
            <column
                label="操作"
                width="86"
                fixed="right">
                <template #default="{ row }">
                    <ont-row-actions>
                        <el-button
                            type="primary"
                            link
                            @click="open(row)">
                            {{ row.canDecide ? '处理' : '详情' }}
                        </el-button>
                    </ont-row-actions>
                </template>
            </column>
        </ont-data-table>
        <template #overlays>
            <ont-management-dialog
                v-if="active"
                :busy="saving"
                :title="
                    active.source === 'action'
                        ? active.name
                        : active.ruleName + ' · v' + active.release
                "
                :description="
                    active.applicant +
                    ' · ' +
                    date.format(new Date(active.createTime))
                "
                @close="active = undefined">
                <el-descriptions :column="1">
                    <el-descriptions-item label="审批状态">
                        {{ status[active.status] }}
                    </el-descriptions-item>
                    <el-descriptions-item label="执行状态">
                        {{ execution[active.executionStatus] }}
                    </el-descriptions-item>
                    <el-descriptions-item label="请求编号">
                        {{ active.id }}
                    </el-descriptions-item>
                    <el-descriptions-item
                        v-if="active.source === 'automation'"
                        label="运行编号">
                        {{ active.runId }}
                    </el-descriptions-item>
                    <el-descriptions-item
                        v-if="active.source === 'automation'"
                        label="触发方式">
                        {{ trigger[active.triggerType] || '其他' }}
                    </el-descriptions-item>
                    <el-descriptions-item
                        v-if="active.source === 'automation'"
                        label="通过后可能执行">
                        <span>
                            {{
                                active.followingSteps.join(' → ') ||
                                '无后续步骤'
                            }}
                        </span>
                    </el-descriptions-item>
                    <el-descriptions-item
                        v-if="active.source === 'automation'"
                        label="审批步骤">
                        {{ active.stepName }} · 第 {{ active.level }} 级，共
                        {{ active.levels }} 级
                    </el-descriptions-item>
                    <el-descriptions-item
                        v-else
                        label="变更摘要">
                        <span>{{ active.summary }}</span>
                    </el-descriptions-item>
                    <el-descriptions-item
                        v-if="
                            active.source === 'action' &&
                            active.status !== 'PENDING'
                        "
                        label="审批意见">
                        {{ active.comment || '—' }}
                    </el-descriptions-item>
                </el-descriptions>
                <el-timeline
                    v-if="
                        active.source === 'automation' &&
                        active.decisions.length
                    ">
                    <el-timeline-item
                        v-for="(item, index) in active.decisions"
                        :key="item.subject"
                        :type="item.approve ? 'success' : 'danger'"
                        :timestamp="date.format(new Date(item.decidedAt))">
                        第 {{ index + 1 }} 级 · {{ item.name }} ·
                        {{ item.approve ? '已通过' : '已拒绝' }}
                        <div v-if="item.comment">
                            <span>{{ item.comment }}</span>
                        </div>
                    </el-timeline-item>
                </el-timeline>
                <el-alert
                    v-if="active.source === 'action' && active.executionMessage"
                    :type="
                        active.executionStatus === 'FAILED' ? 'warning' : 'info'
                    "
                    :closable="false"
                    :title="active.executionMessage" />
                <el-form
                    v-if="active.canDecide && active.status === 'PENDING'"
                    label-position="top">
                    <el-form-item label="审批意见">
                        <el-input
                            type="textarea"
                            v-model="comment"
                            :rows="3"
                            :disabled="saving"
                            maxlength="500"
                            show-word-limit />
                    </el-form-item>
                </el-form>
                <el-alert
                    v-if="decisionError"
                    type="error"
                    :title="decisionError"
                    :closable="false" />
                <template #footer>
                    <el-button
                        :disabled="saving"
                        @click="active = undefined">
                        关闭
                    </el-button>
                    <template v-if="active.canDecide">
                        <template v-if="active.status === 'PENDING'">
                            <el-button
                                type="danger"
                                plain
                                :disabled="saving"
                                @click="submit(false)">
                                拒绝
                            </el-button>
                            <el-button
                                type="primary"
                                :loading="saving"
                                @click="submit(true)">
                                通过
                            </el-button>
                        </template>
                        <el-button
                            v-else
                            type="primary"
                            :loading="saving"
                            @click="submit(active.status === 'APPROVED')">
                            重试处理
                        </el-button>
                    </template>
                </template>
            </ont-management-dialog>
        </template>
    </ont-list-page>
</template>
<script lang="ts" setup>
import { ref, onMounted, onBeforeUnmount } from 'vue'
import {
    ElButton,
    ElTableColumn,
    ElTag,
    ElDescriptions,
    ElDescriptionsItem,
    ElInput,
    ElForm,
    ElFormItem,
    ElAlert,
    ElRadioGroup,
    ElRadioButton,
    ElTimeline,
    ElTimelineItem,
} from 'element-plus'
import {
    OntListPage,
    OntManagementDialog,
    OntDataTable,
    OntRowActions,
} from '@ontoaxis/ui'
import { failureMessage } from '@ontoaxis/web'
import { status, execution, fetchApprovals, decide, type Review } from './api'
defineOptions({ name: 'ActionApprovalsPage' })
const Column = ElTableColumn<Review>
const trigger: Record<string, string> = {
    OBJECT: '对象事件',
    DATASET: '数据集事件',
    TIME: '定时触发',
    OBJECT_SET: '对象集合条件',
}
const source = ref<Review['source']>('action')
const date = new Intl.DateTimeFormat('zh-CN', {
    dateStyle: 'medium',
    timeStyle: 'medium',
    timeZone: 'Asia/Shanghai',
})
const rows = ref<Review[]>([]),
    active = ref<Review>(),
    comment = ref(''),
    saving = ref(false),
    decisionError = ref('')
const error = ref(''),
    loading = ref(false),
    page = ref(1),
    total = ref(0)
let controller: AbortController | undefined
async function load(target = 1) {
    controller?.abort()
    const request = (controller = new AbortController())
    error.value = ''
    loading.value = true
    rows.value = []
    if (target === 1) total.value = 0
    page.value = target
    try {
        const r = await fetchApprovals(source.value, target, request.signal)
        if (!request.signal.aborted) {
            rows.value = r.items
            total.value = r.total
        }
    } catch (e) {
        if (!request.signal.aborted) error.value = failureMessage(e)
    } finally {
        if (!request.signal.aborted) loading.value = false
    }
}
function open(row: Review) {
    active.value = row
    comment.value = row.source === 'action' ? row.comment : ''
    decisionError.value = ''
}
async function submit(approve: boolean) {
    if (!active.value || !active.value.canDecide || saving.value) return
    saving.value = true
    decisionError.value = ''
    try {
        await decide(active.value, {
            approve,
            comment: comment.value.trim(),
        })
        active.value = undefined
        if (!controller?.signal.aborted) void load(page.value)
    } catch (e) {
        decisionError.value =
            failureMessage(e) + ' 请关闭窗口刷新确认审批和执行状态。'
    } finally {
        saving.value = false
    }
}
onMounted(() => load())
onBeforeUnmount(() => controller?.abort())
</script>
<style scoped>
span {
    white-space: pre-wrap;
    overflow-wrap: anywhere;
}
</style>
