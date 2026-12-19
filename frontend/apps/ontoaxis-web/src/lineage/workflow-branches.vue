<template>
    <el-button
        v-if="permitted"
        text
        @click="open">
        <ont-icon name="lucide:git-branch" />
        分支
    </el-button>
    <el-drawer
        v-if="opened"
        v-model="opened"
        direction="ltr"
        title="工作流分支"
        size="min(478px,100vw)"
        append-to-body
        :close-on-click-modal="!saving"
        :close-on-press-escape="!saving"
        :show-close="!saving"
        :before-close="closeDrawer"
        @closed="cancel">
        <section class="ont-branches">
            <header>
                <el-button
                    v-if="editing"
                    text
                    :disabled="saving"
                    @click="back">
                    <ont-icon name="lucide:arrow-left" />
                    分支列表
                </el-button>
                <el-button
                    v-else
                    type="primary"
                    @click="select()">
                    <ont-icon name="lucide:plus" />
                    新建分支
                </el-button>
                <el-button
                    v-if="!editing"
                    :disabled="loading"
                    @click="load(page)">
                    刷新
                </el-button>
                <el-tag v-if="current">
                    {{ states.get(current.status) }} · V{{ current.version }}
                </el-tag>
            </header>
            <el-alert
                v-if="error"
                :title="error"
                :closable="false"
                type="error" />
            <template v-if="!editing">
                <small>
                    在分支上核对函数引用，提交变更提案。合并后更新工作稿，已发布版本保持不变。
                </small>
                <el-skeleton
                    v-if="loading"
                    animated
                    :rows="4" />
                <el-empty
                    v-else-if="!items.length"
                    description="暂无工作流分支"
                    :image-size="70" />
                <button
                    type="button"
                    v-for="b in items"
                    :key="b.id"
                    class="ont-branch"
                    @click="select(b)">
                    <span>
                        <strong>{{ b.name }}</strong>
                        <el-tag size="small">{{ states.get(b.status) }}</el-tag>
                    </span>
                    <small>
                        {{ b.changes.length }} 项变更 ·
                        {{ b.audit.updater || b.audit.creator || '本人' }} ·
                        {{ date(b) }}
                    </small>
                </button>
                <footer v-if="page > 1 || items.length >= 20">
                    <el-button
                        :disabled="page <= 1 || loading"
                        @click="load(page - 1)">
                        上一页
                    </el-button>
                    {{ page }}
                    <el-button
                        :disabled="items.length < 20 || loading"
                        @click="load(page + 1)">
                        下一页
                    </el-button>
                </footer>
            </template>
            <template v-else>
                <el-alert
                    v-if="!writable"
                    type="info"
                    title="部分工作稿缺少修改权限，此分支仅可查看。"
                    :closable="false" />
                <label>
                    分支名称
                    <el-input
                        v-model="name"
                        maxlength="50"
                        aria-label="分支名称"
                        :disabled="!editable || saving"
                        placeholder="例如，升级订单校验函数" />
                </label>
                <template v-if="editable">
                    <label>
                        添加工作流资源
                        <el-select
                            filterable
                            v-model="target"
                            aria-label="分支资源"
                            :disabled="saving"
                            placeholder="选择 Workshop 或自动化"
                            @change="inspect">
                            <el-option
                                v-for="r in options"
                                :key="r.key"
                                :label="
                                    r.resource.name +
                                    ' · ' +
                                    label(r.resource.kind)
                                "
                                :value="r.key" />
                        </el-select>
                    </label>
                    <el-skeleton
                        v-if="loading"
                        animated
                        :rows="2" />
                    <small v-else-if="target && !suggestions.length && !error">
                        没有可升级的函数引用。
                    </small>
                    <div
                        v-for="c in suggestions"
                        :key="key(c)"
                        class="ont-change">
                        <div>
                            <strong>{{ functionName(c) }}</strong>
                            · V{{ c.fromVersion }} → V{{ c.toVersion }}
                            <small>{{ c.reason }}</small>
                        </div>
                        <el-button
                            :disabled="
                                !c.compatible ||
                                saving ||
                                included(c) ||
                                changes.length >= 50
                            "
                            @click="changes.push(change(c))">
                            {{ included(c) ? '已添加' : '添加变更' }}
                        </el-button>
                    </div>
                </template>
                <header>
                    <strong>变更清单 · {{ changes.length }}</strong>
                    <el-button
                        text
                        :disabled="dirty || !changes.length || saving"
                        @click="locate">
                        在图中定位
                    </el-button>
                </header>
                <small v-if="!changes.length">
                    请添加通过兼容性检查的函数升级。每个分支最多 50 项。
                </small>
                <div
                    v-for="(c, i) in changes"
                    :key="key(c)"
                    class="ont-change">
                    <div>
                        <strong>{{ resourceName(c) }}</strong>
                        · 工作稿 V{{ c.baseVersion }}
                        <small>
                            {{ functionName(c) }} · V{{ c.fromVersion }} → V{{
                                c.toVersion
                            }}
                        </small>
                    </div>
                    <el-button
                        text
                        v-if="editable"
                        :disabled="saving"
                        @click="changes.splice(i, 1)">
                        移除
                    </el-button>
                </div>
                <small v-if="current?.status === 'PROPOSED'">
                    合并时将再次核对所有资源的工作稿版本和函数兼容性。任一冲突会取消整次合并。
                </small>
            </template>
        </section>
        <template
            #footer
            v-if="editing">
            <footer>
                <el-button
                    v-if="current && editable"
                    type="danger"
                    text
                    :disabled="saving"
                    @click="confirm('DISCARD')">
                    放弃分支
                </el-button>
                <el-button
                    v-if="editable"
                    :disabled="
                        saving || !dirty || !name.trim() || !changes.length
                    "
                    @click="save">
                    保存分支
                </el-button>
                <el-button
                    v-if="current && editable"
                    type="primary"
                    :disabled="dirty || saving"
                    @click="confirm('PROPOSE')">
                    提交提案
                </el-button>
                <template v-if="writable && current?.status === 'PROPOSED'">
                    <el-button
                        :disabled="saving"
                        @click="confirm('WITHDRAW')">
                        撤回提案
                    </el-button>
                    <el-button
                        type="primary"
                        :disabled="saving"
                        @click="confirm('MERGE')">
                        合并到主分支
                    </el-button>
                </template>
            </footer>
        </template>
    </el-drawer>
</template>
<script setup lang="ts">
import { ref, shallowRef, computed, watch, onScopeDispose } from 'vue'
import {
    ElDrawer,
    ElButton,
    ElInput,
    ElSelect,
    ElOption,
    ElTag,
    ElSkeleton,
    ElEmpty,
    ElAlert,
    ElMessageBox,
    ElMessage,
} from 'element-plus'
import { automationLineage } from '@ontoaxis/automation'
import { workshopLineage } from '@ontoaxis/workshop'
import { usePermissions, OntIcon, notifyListChange } from '@ontoaxis/ui'
import { failureMessage } from '@ontoaxis/web'
import { label } from './graph'
import type { Workflow } from './use-workflow'
import {
    branches,
    candidates,
    saveBranch,
    transition,
    change,
    type Change,
    type Branch,
    type Candidate,
} from './branches'
const { workflow } = defineProps<{ workflow: Workflow }>()
const emit = defineEmits<{ updated: [] }>()
const { can, canOperate } = usePermissions()
const states = new Map([
    ['DRAFT', '草稿'],
    ['PROPOSED', '待合并'],
    ['MERGED', '已合并'],
    ['DISCARDED', '已放弃'],
])
function editableType(kind: string) {
    return kind === 'WORKSHOP'
        ? can('workshop:app:read') && canOperate(workshopLineage.path, 'update')
        : kind === 'AUTOMATION' &&
              can('automation:rule:read') &&
              canOperate(automationLineage.path, 'update')
}
const permitted = computed(
    () =>
        can('logic:function:read') &&
        (editableType('WORKSHOP') || editableType('AUTOMATION'))
)
const options = computed(() =>
    Array.from(workflow.source.value.values()).filter((r) =>
        editableType(r.resource.kind)
    )
)
const opened = ref(false),
    editing = ref(false),
    loading = ref(false),
    saving = ref(false),
    error = ref(''),
    page = ref(1)
const current = shallowRef<Branch>(),
    items = shallowRef<Branch[]>([]),
    suggestions = shallowRef<Candidate[]>([])
const changes = ref<Change[]>([]),
    name = ref(''),
    target = ref('')
const writable = computed(
    () =>
        !current.value ||
        current.value.changes.every((c) => editableType(c.kind))
)
const editable = computed(
    () => writable.value && (!current.value || current.value.status === 'DRAFT')
)
const dirty = computed(
    () =>
        !current.value ||
        name.value.trim() !== current.value.name ||
        JSON.stringify(changes.value) !== JSON.stringify(current.value.changes)
)
const key = (c: Change) =>
    [c.kind, c.resourceId, c.functionId, c.fromVersion].join(':')
const included = (c: Change) =>
    changes.value.some((item) => key(item) === key(c))
const functionName = (c: Change) =>
    workflow.source.value.get('FUNCTION:' + c.functionId)?.resource.name ??
    '函数 ' + c.functionId
const resourceName = (c: Change) =>
    workflow.source.value.get(c.kind + ':' + c.resourceId)?.resource.name ??
    label(c.kind) + ' ' + c.resourceId
function date(b: Branch) {
    const v = b.audit.updateTime || b.audit.createTime
    return v ? new Date(v).toLocaleString() : ''
}
let active: AbortController | undefined
function cancel() {
    active?.abort()
    loading.value = false
}
async function read<T>(
    task: (signal: AbortSignal) => Promise<T>,
    update: (value: T) => void
) {
    cancel()
    const { signal } = (active = new AbortController())
    loading.value = true
    error.value = ''
    try {
        const data = await task(signal)
        if (!signal.aborted) update(data)
    } catch (e) {
        if (!signal.aborted) error.value = failureMessage(e)
    } finally {
        if (!signal.aborted) loading.value = false
    }
}
function open() {
    opened.value = true
    editing.value = false
    current.value = undefined
    load(1)
}
function load(n: number) {
    items.value = []
    void read(
        (signal) => branches(n, signal),
        (data) => {
            items.value = data
            page.value = n
        }
    )
}
async function mayLeave() {
    if (saving.value) return false
    if (
        !editing.value ||
        !dirty.value ||
        (!current.value && !name.value.trim() && !changes.value.length)
    )
        return true
    try {
        await ElMessageBox.confirm(
            '当前修改尚未保存，确定放弃吗？',
            '离开分支',
            { confirmButtonText: '放弃修改', cancelButtonText: '继续编辑' }
        )
        return true
    } catch {
        return false
    }
}
async function closeDrawer(done: () => void) {
    if (await mayLeave()) done()
}
async function back() {
    if (!(await mayLeave())) return
    cancel()
    editing.value = false
    current.value = undefined
    load(page.value)
}
function select(b?: Branch) {
    cancel()
    error.value = ''
    current.value = b
    name.value = b?.name ?? ''
    changes.value = b ? [...b.changes] : []
    editing.value = true
    target.value = ''
    suggestions.value = []
    const selected = workflow.active.value
    if (!b && selected && editableType(selected.resource.kind)) {
        target.value = selected.key
        inspect()
    }
}
function inspect() {
    const targetNode = workflow.source.value.get(target.value)
    suggestions.value = []
    if (targetNode)
        void read(
            (signal) =>
                candidates(
                    targetNode.resource.kind,
                    targetNode.resource.id,
                    signal
                ),
            (data) => {
                suggestions.value = data
            }
        )
}
function locate() {
    workflow.add(
        changes.value.flatMap((c) => [
            c.kind + ':' + c.resourceId,
            'FUNCTION:' + c.functionId,
        ])
    )
    opened.value = false
}
async function write(task: () => Promise<Branch>) {
    if (saving.value) return
    cancel()
    saving.value = true
    error.value = ''
    try {
        const b = await task()
        if (!opened.value) return
        select(b)
        ElMessage.success('分支已更新')
        if (b.status === 'MERGED') {
            for (const kind of new Set(b.changes.map((c) => c.kind))) {
                notifyListChange(
                    kind === 'WORKSHOP'
                        ? workshopLineage.path
                        : automationLineage.path
                )
            }
            emit('updated')
        }
    } catch (e) {
        error.value = failureMessage(e)
    } finally {
        saving.value = false
    }
}
function save() {
    void write(() =>
        saveBranch({
            id: current.value?.id ?? '',
            version: current.value?.version ?? 0,
            name: name.value.trim(),
            changes: changes.value,
        })
    )
}
async function confirm(op: string) {
    const b = current.value
    if (!b || (dirty.value && op !== 'DISCARD')) return
    const title = (
        {
            PROPOSE: '提交提案',
            MERGE: '合并到主分支',
            WITHDRAW: '撤回提案',
            DISCARD: '放弃分支',
        } as Record<string, string>
    )[op]!
    const message =
        op === 'MERGE'
            ? '本次提交会同时修改全部所列工作稿，需另行发布。'
            : '将处理分支“' +
              b.name +
              '”的 ' +
              b.changes.length +
              ' 项已保存变更。'
    try {
        await ElMessageBox.confirm(message, title, {
            confirmButtonText: '确认',
            cancelButtonText: '取消',
        })
    } catch {
        return
    }
    if (current.value === b && opened.value)
        await write(() => transition(b, op))
}
watch(permitted, (value) => {
    if (!value) {
        opened.value = false
        cancel()
    }
})
onScopeDispose(cancel)
</script>
<style scoped>
.ont-branches,
.ont-branch,
label {
    display: grid;
    gap: 12px;
}
.ont-branches {
    padding: 0 4px;
    overflow-wrap: anywhere;
}
.ont-branch,
.ont-change {
    border: 1px solid var(--el-border-color-light);
    border-radius: 6px;
    padding: 14px;
    background: var(--el-bg-color);
    color: var(--el-text-color-primary);
    text-align: left;
}
.ont-branch {
    cursor: pointer;
}
.ont-branch:hover {
    border-color: var(--el-color-primary);
    background: var(--el-color-primary-light-9);
}
.ont-branch span,
header,
.ont-change,
footer {
    display: flex;
    align-items: center;
    justify-content: space-between;
    gap: 8px;
}
small {
    display: block;
    color: var(--el-text-color-regular);
    line-height: 1.6;
}
footer {
    justify-content: flex-end;
    flex-wrap: wrap;
}
</style>
