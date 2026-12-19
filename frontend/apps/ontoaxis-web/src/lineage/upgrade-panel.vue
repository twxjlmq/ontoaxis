<template>
    <el-drawer
        :model-value="true"
        append-to-body
        direction="btt"
        title="更新资源"
        size="min(88dvh, 620px)"
        :show-close="!saving"
        :close-on-press-escape="!saving"
        :close-on-click-modal="false"
        @close="emit('close', changed)">
        <el-tabs
            :model-value="mode"
            @tab-change="switchTab">
            <el-tab-pane
                v-for="tab in tabs"
                :key="tab.value"
                :label="tab.label"
                :name="tab.value"
                :disabled="saving" />
        </el-tabs>
        <div class="ont-options">
            <template v-if="!publish">
                <el-radio-group
                    v-model="partial"
                    :disabled="locked"
                    @change="selectAll(true)">
                    <el-radio-button :value="false">
                        全部兼容才升级
                    </el-radio-button>
                    <el-radio-button :value="true">部分升级</el-radio-button>
                </el-radio-group>
                <el-button
                    :disabled="locked || !targets.size"
                    @click="editVersions">
                    选择版本
                </el-button>
                <span>
                    {{
                        partial
                            ? '跳过不兼容或无法读取的绑定。'
                            : '逐个资源检查，全部绑定兼容才允许更新。'
                    }}
                    仅保存工作稿。
                </span>
            </template>
            <span v-else>
                发布所选应用的完整工作稿，包括此前未发布的改动。已发布最新版本的应用会自动跳过。
            </span>
        </div>
        <el-skeleton
            v-if="loading"
            animated
            :rows="5" />
        <el-empty
            v-else-if="!rows.length"
            description="没有可处理的资源" />
        <div
            v-else
            class="ont-entries">
            <div class="ont-bar">
                <el-checkbox
                    :model-value="
                        available.length > 0 &&
                        available.length === chosen.length
                    "
                    :indeterminate="
                        chosen.length > 0 && chosen.length < available.length
                    "
                    :disabled="locked || !available.length"
                    @change="selectAll($event === true)">
                    全选
                </el-checkbox>
                <small>{{ rows.length }} 个资源</small>
            </div>
            <section
                v-for="row in rows"
                :key="row.resource.id">
                <div class="ont-bar">
                    <el-checkbox
                        :disabled="locked || !selectable(row)"
                        :model-value="selected.includes(row.resource.id)"
                        @change="select(row, $event === true)">
                        {{ row.draft?.data.summary.name || row.resource.name }}
                    </el-checkbox>
                    <small v-if="row.draft">
                        工作稿 V{{ row.draft.data.summary.version }}
                    </small>
                    <span
                        v-if="results[row.resource.id]"
                        :class="
                            results[row.resource.id]?.ok
                                ? 'ont-ready'
                                : 'ont-error'
                        ">
                        {{ results[row.resource.id]?.label }}
                    </span>
                    <span
                        v-else-if="row.error"
                        class="ont-error">
                        {{ row.error }}
                    </span>
                    <span
                        v-else-if="publish"
                        :class="selectable(row) ? 'ont-ready' : ''">
                        {{ selectable(row) ? '待发布' : '已发布最新版本' }}
                    </span>
                    <span v-else-if="!row.changes.length">
                        工作稿中没有匹配的函数绑定
                    </span>
                </div>
                <div
                    v-for="(change, i) in row.changes"
                    :key="i"
                    class="ont-change">
                    <span>{{ change.label }}</span>
                    <b>{{ change.name }}</b>
                    <span>
                        V{{ change.version }} →
                        {{ change.target ? 'V' + change.target : '—' }}
                    </span>
                    <span :class="'ont-' + change.state">
                        {{ change.message }}
                    </span>
                </div>
            </section>
        </div>
        <template #footer>
            <div class="ont-buttons">
                <span role="status">
                    {{
                        done
                            ? (publish ? '已发布 ' : '已保存 ') +
                              saved.length +
                              ' / ' +
                              chosen.length
                            : '已选 ' + chosen.length + ' 个资源'
                    }}
                </span>
                <el-button
                    :disabled="loading || saving"
                    @click="reload">
                    重新读取
                </el-button>
                <el-button
                    :disabled="saving"
                    @click="emit('close', changed)">
                    {{ done ? '关闭' : '取消' }}
                </el-button>
                <el-button
                    v-if="
                        done &&
                        mode === 'WORKSHOP' &&
                        canPublish &&
                        saved.length
                    "
                    type="primary"
                    @click="continuePublish">
                    继续发布
                </el-button>
                <el-button
                    v-else-if="!done"
                    type="primary"
                    :disabled="locked || !chosen.length"
                    :loading="saving"
                    @click="confirming = true">
                    {{ publish ? '发布应用' : '升级函数' }}
                </el-button>
            </div>
        </template>
    </el-drawer>
    <ont-management-dialog
        v-if="editing"
        title="选择版本"
        width="min(94vw, 540px)"
        @close="editing = false">
        <p>
            填写目标发布序号，留空使用最新发布版本。已绑定更高版本时不会降级。
        </p>
        <el-form label-position="top">
            <el-form-item
                v-for="[id, target] of targets"
                :key="id"
                :label="target.name + ' · ' + id">
                <el-input-number
                    v-model="editingVersions[id]"
                    :aria-label="target.name + ' 目标版本'"
                    :min="1"
                    :precision="0"
                    :controls="false"
                    placeholder="最新发布版本" />
            </el-form-item>
        </el-form>
        <template #footer>
            <el-button @click="editing = false">取消</el-button>
            <el-button
                type="primary"
                @click="applyVersions">
                检查兼容性
            </el-button>
        </template>
    </ont-management-dialog>
    <ont-management-dialog
        v-if="confirming"
        :title="publish ? '确认发布应用' : '确认升级函数'"
        width="min(94vw, 520px)"
        @close="confirming = false">
        <p>
            {{
                publish
                    ? '所选工作稿的全部变更将立即生效。'
                    : '每个资源单独保存，当前运行版本保持不变。'
            }}某项失败不会撤销其他已完成项。
        </p>
        <ul>
            <li
                v-for="row in chosen"
                :key="row.resource.id">
                {{ row.draft?.data.summary.name }} · V{{
                    row.draft?.data.summary.version
                }}
                <div v-if="!publish">{{ changesText(row) }}</div>
            </li>
        </ul>
        <template #footer>
            <el-button @click="confirming = false">取消</el-button>
            <el-button
                type="primary"
                @click="submit">
                {{ publish ? '确认发布' : '确认升级' }} {{ chosen.length }} 项
            </el-button>
        </template>
    </ont-management-dialog>
</template>
<script setup lang="ts">
import { computed, ref, shallowRef, onScopeDispose } from 'vue'
import {
    ElButton,
    ElDrawer,
    ElCheckbox,
    ElTabs,
    ElTabPane,
    ElRadioButton,
    ElRadioGroup,
    ElForm,
    ElFormItem,
    ElInputNumber,
    ElEmpty,
    ElSkeleton,
} from 'element-plus'
import { OntManagementDialog, notifyListChange } from '@ontoaxis/ui'
import { automationLineage } from '@ontoaxis/automation'
import { workshopLineage } from '@ontoaxis/workshop'
import type { Resource } from './api'
import {
    type Preview,
    applyUpgrade,
    eligible,
    issue,
    previewUpgrades,
} from './function-upgrade'

const props = defineProps<{
    resources: Resource[]
    functions: string[]
    canUpgrade: (kind: string) => boolean
    canPublish: boolean
}>()
const emit = defineEmits<{ close: [changed: boolean] }>()
const tabs = computed(() =>
    [
        { value: 'WORKSHOP', label: '更新 Workshop 应用' },
        { value: 'AUTOMATION', label: '更新自动化' },
        { value: 'PUBLISH', label: '发布 Workshop 应用' },
    ].filter((tab) =>
        tab.value === 'PUBLISH'
            ? props.canPublish &&
              props.resources.some((r) => r.kind === 'WORKSHOP')
            : props.canUpgrade(tab.value) &&
              props.resources.some((r) => r.kind === tab.value)
    )
)
const mode = ref(tabs.value[0]!.value)
const publish = computed(() => mode.value === 'PUBLISH')
const partial = ref(false),
    loading = ref(false),
    saving = ref(false),
    done = ref(false),
    changed = ref(false)
const editing = ref(false),
    confirming = ref(false)
const locked = computed(() => loading.value || saving.value || done.value)
const rows = shallowRef<Preview[]>([])
const selected = ref<string[]>([])
const saved = shallowRef<Preview[]>([])
const results = ref<Record<string, { label: string; ok: boolean }>>({})
const versions = new Map<string, number>()
const editingVersions = ref<Record<string, number | undefined>>({})
const targets = computed(
    () =>
        new Map(
            rows.value.flatMap((row) =>
                row.changes.map((change) => [change.refId, change] as const)
            )
        )
)
const selectable = (row: Preview) => eligible(row, publish.value, partial.value)
const available = computed(() => rows.value.filter(selectable))
const chosen = computed(() =>
    available.value.filter((r) => selected.value.includes(r.resource.id))
)
function selectAll(active: boolean) {
    selected.value = active ? available.value.map((r) => r.resource.id) : []
}
function select(row: Preview, active: boolean) {
    const id = row.resource.id
    selected.value = active
        ? [...selected.value, id]
        : selected.value.filter((i) => i !== id)
}
function editVersions() {
    editingVersions.value = Object.fromEntries(versions)
    editing.value = true
}
function applyVersions() {
    versions.clear()
    for (const [id, version] of Object.entries(editingVersions.value)) {
        if (version) versions.set(id, version)
    }
    editing.value = false
    void reload()
}
function changesText(row: Preview) {
    return [
        ...new Set(
            row.changes
                .filter((c) => c.state === 'ready')
                .map((c) => c.name + ' V' + c.version + ' → V' + c.target)
        ),
    ].join('、')
}
let active: AbortController | undefined
onScopeDispose(() => active?.abort())
function reset() {
    results.value = {}
    saved.value = []
    done.value = false
    selected.value = []
    rows.value = []
}
async function reload() {
    if (saving.value) return
    active?.abort()
    const request = (active = new AbortController())
    reset()
    loading.value = true
    try {
        const kind = publish.value ? 'WORKSHOP' : mode.value
        const list = await previewUpgrades(
            props.resources.filter((r) => r.kind === kind),
            props.functions,
            versions,
            publish.value,
            request.signal
        )
        if (request.signal.aborted) return
        rows.value = list
        selectAll(!publish.value)
    } catch (e) {
        if (!request.signal.aborted) throw e
    } finally {
        if (!request.signal.aborted) loading.value = false
    }
}
function switchTab(value: string | number) {
    if (mode.value === value || saving.value) return
    mode.value = String(value)
    versions.clear()
    void reload()
}
function continuePublish() {
    const succeeded = saved.value
    mode.value = 'PUBLISH'
    reset()
    rows.value = succeeded.map((item) => ({ ...item, changes: [] }))
    selectAll(true)
}
async function submit() {
    if (!confirming.value || locked.value || !active) return
    confirming.value = false
    saving.value = true
    const signal = active.signal
    const successes: Preview[] = []
    try {
        for (const row of chosen.value) {
            if (signal.aborted) break
            if (
                publish.value
                    ? !props.canPublish
                    : !props.canUpgrade(mode.value)
            )
                break
            const id = row.resource.id
            try {
                const updated = await applyUpgrade(
                    row,
                    publish.value,
                    partial.value,
                    signal
                )
                if (updated.error) {
                    results.value[id] = { ok: false, label: updated.error }
                    continue
                }
                successes.push(updated)
                results.value[id] = {
                    ok: true,
                    label: publish.value
                        ? '已发布 V' + updated.draft?.data.summary.release
                        : '已保存 V' + updated.draft?.data.summary.version,
                }
            } catch (e) {
                results.value[id] = { ok: false, label: issue(e) }
            }
        }
    } finally {
        saved.value = successes
        if (successes.length) {
            changed.value = true
            notifyListChange(
                mode.value === 'AUTOMATION'
                    ? automationLineage.path
                    : workshopLineage.path
            )
        }
        done.value = true
        saving.value = false
    }
}
void reload()
</script>
<style scoped>
.ont-options,
.ont-bar,
.ont-buttons {
    display: flex;
    flex-wrap: wrap;
    align-items: center;
    gap: 12px;
}
.ont-options,
.ont-change,
.ont-bar small {
    color: var(--el-text-color-secondary);
    font-size: 13px;
}
.ont-options {
    margin: 4px 0 18px;
}
.ont-entries {
    border: 1px solid var(--el-border-color-light);
    border-radius: 8px;
    overflow-wrap: anywhere;
}
.ont-entries > .ont-bar {
    background: var(--el-fill-color-light);
}
.ont-bar {
    padding: 5px 14px;
}
.ont-bar span:last-child,
.ont-buttons span {
    margin-left: auto;
}
.ont-buttons span {
    margin-left: 0;
    margin-right: auto;
}
.ont-entries section {
    border-top: 1px solid var(--el-border-color-light);
    padding-bottom: 6px;
}
.ont-change {
    display: grid;
    grid-template-columns: 2fr 1fr 110px 1fr;
    gap: 8px;
    padding: 5px 18px 5px 36px;
    color: var(--el-text-color-regular);
}
.ont-change b {
    font-weight: 500;
}
.ont-ready {
    color: var(--el-color-success);
}
.ont-unchanged {
    color: var(--el-text-color-secondary);
}
.ont-breaking {
    color: var(--el-color-warning);
}
.ont-error {
    color: var(--el-color-danger);
}
.ont-buttons :deep(.el-button) {
    margin-left: 0;
}
ul {
    padding-inline-start: 22px;
    overflow-wrap: anywhere;
}
li {
    margin-bottom: 10px;
}
li div {
    font-size: 13px;
    color: var(--el-text-color-secondary);
}
@media (max-width: 720px) {
    .ont-change {
        grid-template-columns: 1fr 1fr;
        padding: 6px 12px;
    }
    .ont-bar {
        gap: 5px;
    }
}
</style>
