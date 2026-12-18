<template>
    <section class="ont-automation-detail">
        <header>
            <el-button
                text
                circle
                :disabled="busy"
                aria-label="返回自动化列表"
                @click="back">
                <ont-icon name="lucide:arrow-left" />
            </el-button>
            <h2>
                {{
                    editing
                        ? current
                            ? '编辑自动化'
                            : '新建自动化'
                        : current?.name || '自动化'
                }}
            </h2>
            <el-tag v-if="current">
                {{ status(current)
                }}{{
                    current.changed && current.release ? ' · 有未发布更改' : ''
                }}
            </el-tag>
            <div
                class="ont-tools"
                v-if="current && !editing">
                <el-button
                    :disabled="busy"
                    v-if="canOperate(path, 'update')"
                    @click="edit">
                    编辑草稿
                </el-button>
                <el-button
                    :disabled="busy"
                    v-if="
                        !release &&
                        tab === 'summary' &&
                        canOperate(path, 'execute')
                    "
                    @click="test">
                    预览草稿
                </el-button>
                <el-button
                    :disabled="busy"
                    v-if="current.enabled && canOperate(path, 'publish')"
                    @click="confirm = 'disable'">
                    停用
                </el-button>
                <el-button
                    :disabled="busy"
                    v-if="
                        !release &&
                        tab === 'summary' &&
                        (!current.enabled || current.changed) &&
                        canOperate(path, 'publish') &&
                        canOperate(path, 'execute')
                    "
                    type="primary"
                    @click="confirm = 'publish'">
                    发布并启用
                </el-button>
            </div>
        </header>
        <el-alert
            v-if="error"
            type="error"
            :title="error"
            :closable="false">
            <el-button
                v-if="!current && !editing"
                link
                @click="load(0)">
                重新加载
            </el-button>
        </el-alert>
        <template
            v-for="resource in warnings"
            :key="resource.label">
            <el-alert
                v-if="resource.error"
                type="warning"
                :title="resource.label + ' · ' + resource.error"
                :closable="false">
                <el-button
                    link
                    @click="resource.refresh()">
                    重试
                </el-button>
            </el-alert>
        </template>
        <rule-wizard
            v-if="editing"
            v-model="draft"
            :refs="refs"
            :owner="current?.owner"
            :busy="busy"
            @cancel="back"
            @save="save" />
        <el-tabs
            v-else-if="current"
            v-model="tab">
            <el-tab-pane
                name="summary"
                label="概述">
                <div class="ont-grid">
                    <article>
                        <el-select
                            :disabled="busy"
                            :model-value="release"
                            aria-label="查看版本"
                            @change="load">
                            <el-option
                                label="当前草稿"
                                :value="0" />
                            <el-option
                                v-for="v in current.release"
                                :key="v"
                                :label="'已发布 V' + (current.release - v + 1)"
                                :value="current.release - v + 1" />
                        </el-select>
                        <rule-summary
                            :d="draft"
                            :refs="refs" />
                    </article>
                    <aside>
                        <h3>{{ draft.name }}</h3>
                        <p>{{ draft.description || '未填写说明' }}</p>
                        <p>执行身份 · {{ current.owner }}</p>
                        <p v-if="current.enabled">
                            运行版本 · V{{ current.release }}
                        </p>
                        <ont-record-details
                            v-if="!release"
                            :record="current" />
                        <p v-else-if="snapshot">
                            发布人 · {{ recordCreator(snapshot) }}
                            <br />
                            {{ formatRecordTime(snapshot.audit.createTime) }}
                        </p>
                    </aside>
                </div>
            </el-tab-pane>
            <el-tab-pane
                name="history"
                label="历史">
                <run-history
                    v-if="tab === 'history'"
                    :id="current.id" />
            </el-tab-pane>
        </el-tabs>
        <el-skeleton
            v-else-if="busy"
            animated />
        <ont-management-dialog
            v-if="preview"
            title="草稿预览"
            description="根据当前条件预检，不会提交动作、发起审批或发送通知。"
            @close="preview = undefined">
            <el-alert
                :type="preview.matched ? 'success' : 'info'"
                :title="preview.message"
                :closable="false" />
            <p v-if="preview.eventId">
                {{ eventLabel(preview.kind, preview.eventVersion) }}
            </p>
            <p v-if="preview.result">Logic 函数结果 · {{ preview.result }}</p>
            <template #footer>
                <el-button @click="preview = undefined">关闭</el-button>
            </template>
        </ont-management-dialog>
        <ont-confirm-dialog
            v-if="confirm"
            :title="confirm === 'publish' ? '发布并启用' : '停用自动化'"
            :message="
                confirm === 'publish'
                    ? '以执行人身份按当前已保存的草稿处理发布后的新事件，可能产生实际业务变更。'
                    : '停止接收新事件，已创建的运行仍按原版本继续。'
            "
            :confirm-text="confirm === 'publish' ? '确认发布' : '确认停用'"
            confirm-icon="lucide:check"
            @close="confirm = undefined"
            @confirm="toggle" />
        <ont-confirm-dialog
            v-if="discard"
            title="放弃更改"
            message="离开后将丢失尚未保存的配置。"
            confirm-text="放弃更改"
            confirm-icon="lucide:trash"
            @close="resolve(false)"
            @confirm="resolve(true)" />
    </section>
</template>
<script lang="ts" setup>
import { computed, onBeforeUnmount, onMounted, ref, shallowRef } from 'vue'
import {
    ElAlert,
    ElButton,
    ElTabs,
    ElTabPane,
    ElTag,
    ElSkeleton,
    ElMessage,
    ElSelect,
    ElOption,
} from 'element-plus'
import {
    OntRecordDetails,
    OntConfirmDialog,
    OntManagementDialog,
    OntIcon,
    recordCreator,
    formatRecordTime,
    useUnsavedChanges,
    usePermissions,
} from '@ontoaxis/ui'
import {
    path,
    fetchRule,
    saveRule,
    previewRule,
    setEnabled,
    message,
    type Summary,
    type Detail,
    type Preview,
} from './api'
import {
    emptyRule,
    status,
    useReferences,
    upgrade,
    eventLabel,
} from './rule-state'
import RuleWizard from './rule-wizard.vue'
import RuleSummary from './rule-summary.vue'
import RunHistory from './run-history.vue'
const { id, registerLeaveGuard } = defineProps<{
    id: string
    registerLeaveGuard: (guard: () => Promise<boolean>) => void
}>()
const emit = defineEmits<{ close: []; saved: [id: string] }>()
const { canOperate } = usePermissions()
const draft = ref(emptyRule()),
    editing = ref(!id),
    busy = ref(false),
    error = ref(''),
    tab = ref('summary'),
    release = ref(0)
const current = shallowRef<Summary>(),
    snapshot = shallowRef<Summary>(),
    preview = shallowRef<Preview>()
const refs = useReferences(draft.value)
const warnings = computed(() => {
    const errors = [
        {
            label: '来源',
            error: refs.source.error,
            refresh: refs.source.refresh,
        },
    ]
    draft.value.steps.forEach((step, i) => {
        const item =
            step.kind === 'FUNCTION'
                ? refs.logic(step)
                : step.kind === 'ACTION'
                  ? refs.action(step)
                  : undefined
        if (item?.error)
            errors.push({
                label: '步骤 ' + (i + 1) + ' · ' + step.name,
                error: item.error,
                refresh: item.refresh,
            })
    })
    return errors
})
const confirm = ref<'publish' | 'disable'>()
const saved = shallowRef(emptyRule())
const dirty = computed(
    () =>
        editing.value &&
        JSON.stringify(saved.value) !== JSON.stringify(draft.value)
)
const controller = new AbortController()
onMounted(() => {
    if (id) void load(0)
})
onBeforeUnmount(() => controller.abort())
const { discard, resolve, canLeave } = useUnsavedChanges(
    dirty,
    busy,
    registerLeaveGuard
)
function accept(detail: Detail, version = 0) {
    if (!version) current.value = detail.summary
    snapshot.value = detail.summary
    release.value = version
    const definition = upgrade(detail.definition)
    Object.assign(draft.value, definition)
    saved.value = structuredClone(definition)
}
async function perform(job: () => Promise<void>) {
    if (busy.value) return
    busy.value = true
    error.value = ''
    try {
        await job()
    } catch (e) {
        error.value = message(e)
    } finally {
        busy.value = false
    }
}
function load(version: number) {
    return perform(async () =>
        accept(
            await fetchRule(
                current.value?.id ?? id,
                version,
                controller.signal
            ),
            version
        )
    )
}
async function edit() {
    if (release.value) await load(0)
    if (!release.value) {
        editing.value = true
        tab.value = 'summary'
    }
}
async function back() {
    if (editing.value && current.value) {
        if (!(await canLeave())) return
        Object.assign(draft.value, structuredClone(saved.value))
        editing.value = false
        error.value = ''
    } else emit('close')
}
function save() {
    return perform(async () => {
        const detail = await saveRule(draft.value, current.value)
        emit('saved', detail.summary.id)
        accept(detail)
        editing.value = false
        ElMessage.success('草稿已保存')
    })
}
function test() {
    return perform(async () => {
        if (current.value) preview.value = await previewRule(current.value)
    })
}
function toggle() {
    const enabled = confirm.value === 'publish'
    confirm.value = undefined
    return perform(async () => {
        if (!current.value) return
        accept(await setEnabled(current.value, enabled))
        emit('saved', current.value.id)
        ElMessage.success(enabled ? '已发布并启用' : '已停用')
    })
}
</script>
<style scoped>
.ont-automation-detail {
    height: 100%;
    overflow: auto;
    box-sizing: border-box;
    padding: 0 18px;
}
header,
.ont-tools {
    display: flex;
    flex-wrap: wrap;
    align-items: center;
    gap: 8px;
}
header {
    padding: 14px 0;
}
.ont-tools {
    margin-left: auto;
}
.ont-tools .el-button {
    margin: 0;
}
h2 {
    font-size: 18px;
    max-width: 32ch;
    overflow: hidden;
    white-space: nowrap;
    text-overflow: ellipsis;
    margin: 0;
}
.ont-grid {
    display: grid;
    gap: 20px;
    grid-template-columns: minmax(0, 1.7fr) minmax(240px, 1fr);
}
article,
aside {
    background: var(--el-bg-color);
    padding: 20px;
    min-width: 0;
    overflow-wrap: anywhere;
    border: 1px solid var(--el-border-color);
    border-radius: var(--el-border-radius-base);
}
aside h3 {
    margin-top: 0;
}
article > .el-select {
    max-width: 184px;
    margin-bottom: 18px;
}
p {
    overflow-wrap: anywhere;
}
@media (max-width: 840px) {
    .ont-grid {
        grid-template-columns: 1fr;
    }
}
</style>
