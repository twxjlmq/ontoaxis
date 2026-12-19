<template>
    <el-button
        :disabled="disabled"
        @click="list">
        我的视图
    </el-button>
    <el-button
        v-if="canSave"
        :disabled="disabled || !query"
        @click="create">
        保存视图
    </el-button>
    <ont-management-dialog
        v-if="mode"
        :title="mode === 'save' ? '保存个人视图' : '我的视图'"
        description="仅保存当前起点的查询条件和显示方式。重新打开时按当前权限获取最新结果，节点布局不保留。"
        width="min(94vw,620px)"
        :busy="busy"
        @close="mode = undefined">
        <el-form
            v-if="mode === 'save'"
            label-position="top"
            @submit.prevent>
            <el-form-item
                label="视图名称"
                required>
                <el-input
                    v-model="name"
                    maxlength="80"
                    show-word-limit
                    :disabled="busy"
                    placeholder="输入不重复的名称" />
            </el-form-item>
        </el-form>
        <template v-else>
            <div
                v-for="view in views"
                :key="view.id"
                class="ont-view">
                <div>
                    <strong>{{ view.name }}</strong>
                    <p v-if="view.query">
                        {{ view.query.linkTypeIds.length }} 跳 ·
                        {{ view.table ? '表格' : '关系图' }} ·
                        {{
                            view.query.search ||
                            (view.query.targetId ? '指定终点' : '全部终点')
                        }}
                    </p>
                    <p v-else>当前视图不可用，关联或访问权限可能已变化。</p>
                </div>
                <el-button
                    link
                    type="primary"
                    :disabled="busy || !view.query"
                    @click="open(view)">
                    打开
                </el-button>
                <el-button
                    v-if="canDelete"
                    type="danger"
                    link
                    :disabled="busy"
                    @click="removing = view">
                    删除
                </el-button>
            </div>
            <p v-if="!views.length && !error">
                {{ busy ? '正在读取…' : '此起点尚无已保存的视图。' }}
            </p>
        </template>
        <el-alert
            v-if="error"
            :title="error"
            type="error"
            :closable="false" />
        <template #footer>
            <el-button
                :disabled="busy"
                @click="mode = undefined">
                关闭
            </el-button>
            <el-button
                v-if="mode === 'save'"
                type="primary"
                :disabled="!name.trim() || !query || !canSave"
                :loading="busy"
                @click="save">
                保存
            </el-button>
            <el-button
                v-else-if="error"
                :disabled="busy"
                @click="list">
                重试
            </el-button>
        </template>
    </ont-management-dialog>
    <ont-confirm-dialog
        v-if="removing"
        title="删除个人视图"
        :message="'确认删除视图「' + removing.name + '」？对象和关联不受影响。'"
        confirm-text="删除"
        confirm-icon="lucide:trash-2"
        @close="removing = undefined"
        @confirm="remove" />
</template>
<script setup lang="ts">
import { ref, computed, onScopeDispose } from 'vue'
import {
    ElButton,
    ElAlert,
    ElForm,
    ElFormItem,
    ElInput,
    ElMessage,
} from 'element-plus'
import {
    OntManagementDialog,
    OntConfirmDialog,
    usePermissions,
} from '@ontoaxis/ui'
import { failureMessage } from '@ontoaxis/web'
import {
    fetchViews,
    saveView,
    deleteView,
    path,
    type GraphQuery,
    type GraphView,
} from './api'
const props = defineProps<{
    startId: string
    query?: GraphQuery
    table: boolean
    disabled: boolean
}>()
const emit = defineEmits<{ open: [view: GraphView] }>()
const mode = ref<'save' | 'list'>(),
    busy = ref(false),
    name = ref(''),
    error = ref('')
const views = ref<GraphView[]>([]),
    removing = ref<GraphView>()
const { can, canOperate } = usePermissions()
const canSave = computed(
    () => can('object:graph:create') && canOperate(path, 'save_view')
)
const canDelete = computed(
    () => can('object:graph:delete') && canOperate(path, 'delete_view')
)
const controller = new AbortController()
onScopeDispose(() => controller.abort())
async function perform(work: () => Promise<void>) {
    if (busy.value) return
    error.value = ''
    busy.value = true
    try {
        await work()
    } catch (e) {
        if (!controller.signal.aborted) error.value = failureMessage(e)
    } finally {
        busy.value = false
    }
}
function list() {
    mode.value = 'list'
    views.value = []
    void perform(async () => {
        views.value = await fetchViews(props.startId, controller.signal)
    })
}
function create() {
    error.value = name.value = ''
    mode.value = 'save'
}
function save() {
    const query = props.query
    if (!canSave.value || !name.value.trim() || !query) return
    void perform(async () => {
        await saveView({ name: name.value.trim(), query, table: props.table })
        mode.value = undefined
        ElMessage.success('已保存个人视图')
    })
}
function open(view: GraphView) {
    mode.value = undefined
    emit('open', view)
}
function remove() {
    const row = removing.value
    removing.value = undefined
    if (!canDelete.value || !row) return
    void perform(async () => {
        await deleteView(row.id)
        views.value = views.value.filter((v) => v.id !== row.id)
    })
}
</script>
<style scoped>
.ont-view {
    display: flex;
    align-items: center;
    gap: 8px;
    padding: 12px 0;
    border-bottom: 1px solid var(--el-border-color-lighter);
}
.ont-view > div {
    margin-right: auto;
    overflow-wrap: anywhere;
}
p {
    margin: 5px 0 0;
    color: var(--el-text-color-regular);
}
</style>
