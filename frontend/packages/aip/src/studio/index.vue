<template>
    <agent-editor
        v-if="selected"
        :key="selected.id + '-' + selected.release"
        :id="selected.id"
        :release="selected.release"
        :register-leave-guard="registerLeaveGuard"
        @close="close"
        @launch="selected = { id: selected.id, release: $event }"
        @citation="citation"
        @handoff="handoff" />
    <ont-list-page
        v-else
        v-model="keyword"
        title="AIP Chatbot Studio"
        description="创建、测试和发布面向业务的对话助手。"
        search-label="搜索助手"
        search-placeholder="输入助手名称"
        :loading="loading"
        :error="error"
        :page="page"
        :total="total"
        @search="search"
        @page-change="load"
        @retry="load(page)">
        <template #actions>
            <el-button
                v-if="canOperate(path, 'create')"
                type="primary"
                @click="create">
                <template #icon><ont-icon name="lucide:plus" /></template>
                新建助手
            </el-button>
        </template>
        <el-radio-group
            v-model="recent"
            class="ont-views"
            aria-label="查看范围"
            @change="load()">
            <el-radio-button :value="true">最近打开</el-radio-button>
            <el-radio-button :value="false">全部</el-radio-button>
        </el-radio-group>
        <ont-data-table
            :data="rows"
            row-key="id"
            :empty-text="
                recent ? '暂无最近打开的助手，可切换到全部。' : '没有找到助手'
            ">
            <column
                label="助手"
                min-width="210"
                show-overflow-tooltip>
                <template #default="{ row }">
                    <el-button
                        link
                        type="primary"
                        @click="open(row)">
                        {{ row.avatar }} {{ row.name }}
                    </el-button>
                    <small>{{ row.description }}</small>
                </template>
            </column>
            <column
                label="发布版本"
                width="184">
                <template #default="{ row }">
                    <el-tag :type="row.release ? 'success' : 'info'">
                        {{ row.release ? 'V' + row.release : '草稿' }}
                    </el-tag>
                    {{ row.release && row.changed ? '有未发布更改' : '' }}
                </template>
            </column>
            <ont-record-columns />
            <column
                label="操作"
                fixed="right"
                width="206">
                <template #default="{ row }">
                    <ont-row-actions>
                        <el-button
                            type="primary"
                            link
                            @click="open(row)">
                            打开
                        </el-button>
                        <el-button
                            v-if="row.release"
                            type="primary"
                            link
                            @click="open(row, row.release)">
                            {{
                                canOperate(path, 'execute')
                                    ? '开始对话'
                                    : '查看会话'
                            }}
                        </el-button>
                        <el-button
                            v-if="canOperate(path, 'delete')"
                            type="danger"
                            link
                            @click="removing = row">
                            删除
                        </el-button>
                    </ont-row-actions>
                </template>
            </column>
        </ont-data-table>
        <template #overlays>
            <ont-management-dialog
                v-if="draft"
                title="新建助手"
                save-text="创建助手"
                :save-disabled="!draft.name.trim()"
                :busy="busy"
                @save="submit"
                @close="draft = undefined">
                <el-form
                    label-position="top"
                    @submit.prevent="submit">
                    <el-form-item
                        label="助手名称"
                        required>
                        <el-input
                            v-model="draft.name"
                            maxlength="128"
                            placeholder="例如，客户支持助手" />
                    </el-form-item>
                    <el-form-item label="说明">
                        <el-input
                            v-model="draft.description"
                            type="textarea"
                            maxlength="1000"
                            placeholder="描述助手的用途和适用范围" />
                    </el-form-item>
                    <el-form-item label="头像">
                        <el-input
                            v-model="draft.avatar"
                            maxlength="32"
                            placeholder="输入表情符号" />
                    </el-form-item>
                    <el-form-item label="保存位置">
                        <el-input
                            model-value="个人工作区"
                            readonly />
                    </el-form-item>
                    <el-form-item label="初始配置">
                        <el-select
                            v-model="sample"
                            placeholder="选择示例">
                            <el-option
                                :value="false"
                                label="空白助手" />
                            <el-option
                                :value="true"
                                label="示例 · 客户支持" />
                        </el-select>
                    </el-form-item>
                </el-form>
                <el-alert
                    v-if="issue"
                    type="error"
                    :title="issue"
                    :closable="false" />
            </ont-management-dialog>
            <ont-management-dialog
                v-if="removing"
                title="删除助手"
                save-text="确认删除"
                :busy="busy"
                @close="removing = undefined"
                @save="remove">
                确认删除“{{ removing.name }}”及其版本吗？此操作无法撤销。
                <el-alert
                    v-if="issue"
                    type="error"
                    :title="issue"
                    :closable="false" />
            </ont-management-dialog>
        </template>
    </ont-list-page>
</template>
<script setup lang="ts">
import { ref, watch } from 'vue'
import {
    ElAlert,
    ElTableColumn,
    ElButton,
    ElRadioGroup,
    ElRadioButton,
    ElForm,
    ElFormItem,
    ElInput,
    ElSelect,
    ElOption,
    ElTag,
} from 'element-plus'
import {
    OntListPage,
    OntDataTable,
    OntIcon,
    OntRecordColumns,
    OntRowActions,
    OntManagementDialog,
    usePermissions,
} from '@ontoaxis/ui'
import { failureMessage } from '@ontoaxis/web'
import {
    path,
    createDraft,
    saveAgent,
    markOpened,
    removeAgent,
    type Summary,
    type Definition,
} from './api'
import AgentEditor from './agent-editor.vue'
import { useAgentList } from './use-agent-list'
import type { Handoff } from './run-api'
defineOptions({ name: 'AipAgents', inheritAttrs: false })
defineProps<{ registerLeaveGuard: (guard: () => Promise<boolean>) => void }>()
const emit = defineEmits<{
    citation: [id: string, release: number, page?: number]
    handoff: [data: Handoff]
}>()
function citation(id: string, release: number, page?: number) {
    emit('citation', id, release, page)
}
function handoff(data: Handoff) {
    emit('handoff', data)
}
const { canOperate } = usePermissions()
const Column = ElTableColumn<Summary>
const selected = ref<{ id: string; release: number }>(),
    draft = ref<Definition>(),
    removing = ref<Summary>()
const {
    rows,
    keyword,
    recent,
    page,
    total,
    loading,
    error,
    search,
    load,
    cancel,
} = useAgentList({ paused: () => !!selected.value })
const busy = ref(false),
    issue = ref(''),
    sample = ref(false)
watch([draft, removing], () => (issue.value = ''))
function open(row: Summary, release = 0) {
    cancel()
    selected.value = { id: row.id, release }
    void markOpened(row.id).catch(() => {
        error.value = '未能更新最近打开记录。'
    })
}
function close() {
    selected.value = undefined
    void load(page.value)
}
function create() {
    draft.value = createDraft()
    sample.value = false
}
async function submit() {
    if (busy.value || !draft.value?.name.trim() || !canOperate(path, 'create'))
        return
    busy.value = true
    try {
        const definition = { ...draft.value, name: draft.value.name.trim() }
        if (sample.value) {
            definition.instructions =
                '你是客户支持助手。依据授权资料回答客户问题，信息不足时先澄清，再说明下一步。'
            definition.placeholder = '描述你要咨询的问题'
            definition.starters = [
                '办理退换货需要哪些资料？',
                '如何查询服务进度？',
            ]
        }
        const created = await saveAgent(definition, '')
        draft.value = undefined
        open(created.summary)
    } catch (e) {
        issue.value = failureMessage(e)
    } finally {
        busy.value = false
    }
}
async function remove() {
    if (busy.value || !removing.value || !canOperate(path, 'delete')) return
    busy.value = true
    try {
        await removeAgent(removing.value)
        removing.value = undefined
        void load(page.value)
    } catch (e) {
        issue.value = failureMessage(e)
    } finally {
        busy.value = false
    }
}
</script>
<style scoped>
.ont-views {
    margin: 12px 16px;
}
small {
    display: block;
    overflow: hidden;
    text-overflow: ellipsis;
    color: var(--el-text-color-secondary);
}
</style>
