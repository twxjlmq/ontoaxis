<template>
    <el-skeleton
        v-if="loading"
        animated />
    <el-alert
        v-else-if="error"
        :title="error"
        type="error"
        :closable="false">
        <el-button
            link
            @click="load">
            重新加载
        </el-button>
    </el-alert>
    <div
        v-else-if="draft && saved"
        class="ont-security">
        <header>
            <strong>安全策略</strong>
            <el-tag effect="plain">
                {{ saved.version ? 'V' + saved.version : '尚未配置' }}
            </el-tag>
            <el-tag
                v-if="dirty"
                type="warning">
                未保存
            </el-tag>
            <div class="ont-end" />
            <el-button
                :disabled="!draft.enabled"
                @click="preview = true">
                预览权限
            </el-button>
            <el-button
                v-if="dirty"
                @click="reset = true">
                放弃更改
            </el-button>
            <el-button
                type="primary"
                :disabled="!dirty && !saved.stale"
                @click="showReview">
                {{ saved.stale ? '重新校验并保存' : '查看策略更改' }}
            </el-button>
        </header>
        <el-alert
            v-if="saved.stale"
            type="warning"
            :closable="false"
            show-icon
            title="对象类型已变更，原策略已失效。"
            description="启用的旧策略会阻止读取。请核对条件和属性，按当前类型版本重新校验并保存。" />
        <el-card shadow="never">
            <header>
                <ont-icon name="lucide:shield-check" />
                <strong>对象数据权限</strong>
                <el-switch
                    v-model="draft.enabled"
                    aria-label="启用安全策略"
                    inline-prompt
                    :active-text="saved.stale ? '待校验' : '已启用'"
                    inactive-text="未启用" />
                <div class="ont-end" />
                <el-button
                    v-if="draft.enabled"
                    :disabled="draft.rules.length >= 32"
                    @click="editing = { index: -1 }">
                    <ont-icon name="lucide:plus" />
                    添加规则
                </el-button>
            </header>
            <p v-if="!draft.enabled">
                沿用类型负责人可见范围。启用后，按规则决定每个对象及属性的可见范围。
            </p>
            <template v-else>
                <p>
                    规则按对象逐条匹配。未命中规则的对象不可见，未授权的属性默认隐藏。
                </p>
                <el-alert
                    v-if="!draft.rules.length"
                    type="warning"
                    :closable="false"
                    title="当前没有授权规则，保存后所有用户都将无法读取实例。" />
                <ont-data-table
                    v-else
                    :data="draft.rules"
                    row-key="name">
                    <rule-column
                        prop="name"
                        label="规则名称"
                        min-width="144" />
                    <rule-column
                        label="授权对象"
                        min-width="164">
                        <template #default="{ row }">
                            {{ subjects[row.subjectKind] }} ·
                            {{ row.subjectName || '已绑定' }}
                        </template>
                    </rule-column>
                    <rule-column
                        label="对象范围"
                        min-width="216"
                        show-overflow-tooltip>
                        <template #default="{ row }">
                            {{ describe(row, properties) }}
                        </template>
                    </rule-column>
                    <rule-column
                        label="属性权限"
                        min-width="144">
                        <template #default="{ row }">
                            明文 {{ row.plain.length }} · 脱敏
                            {{ row.masked.length }}
                            <div>
                                {{ operationLabels(row.operations) }}
                                <span v-if="row.editable?.length">
                                    · 可写 {{ row.editable.length }}
                                </span>
                            </div>
                        </template>
                    </rule-column>
                    <rule-column
                        fixed="right"
                        width="116"
                        label="操作">
                        <template #default="{ row, $index }">
                            <el-button
                                link
                                type="primary"
                                @click="
                                    editing = { index: $index, initial: row }
                                ">
                                编辑
                            </el-button>
                            <el-button
                                link
                                type="danger"
                                @click="removing = row">
                                删除
                            </el-button>
                        </template>
                    </rule-column>
                </ont-data-table>
            </template>
        </el-card>
        <el-card
            v-if="draft.enabled"
            shadow="never">
            <header>
                <ont-icon name="lucide:eye-off" />
                <strong>属性权限与脱敏</strong>
                <div class="ont-end" />
                <el-input
                    v-model="keyword"
                    clearable
                    aria-label="查找属性"
                    placeholder="搜索属性名称或编码" />
            </header>
            <p>
                下表按规则汇总。编辑规则可调整明文、脱敏、隐藏和可写范围，点击脱敏方式可批量设置模板。
            </p>
            <ont-data-table
                :data="filtered"
                row-key="code"
                max-height="410"
                size="small">
                <property-column
                    label="属性"
                    min-width="140"
                    prop="name" />
                <property-column
                    label="类型"
                    min-width="102">
                    <template #default="{ row }">
                        {{ types[row.type] }}
                    </template>
                </property-column>
                <property-column
                    label="明文规则"
                    min-width="150"
                    show-overflow-tooltip>
                    <template #default="{ row }">
                        {{ grants(row, 'plain') }}
                    </template>
                </property-column>
                <property-column
                    label="脱敏规则"
                    min-width="150"
                    show-overflow-tooltip>
                    <template #default="{ row }">
                        {{ grants(row, 'masked') }}
                    </template>
                </property-column>
                <property-column
                    label="可写规则"
                    min-width="115"
                    show-overflow-tooltip>
                    <template #default="{ row }">
                        {{ grants(row, 'editable') }}
                    </template>
                </property-column>
                <property-column
                    label="脱敏方式"
                    min-width="125">
                    <template #default="{ row }">
                        <el-button
                            v-if="masks.has(row.code)"
                            link
                            type="primary"
                            @click="mask = masks.get(row.code)">
                            {{ labels[masks.get(row.code)?.kind ?? ''] }}
                            <ont-icon name="lucide:pencil" />
                        </el-button>
                        <span v-else>—</span>
                    </template>
                </property-column>
            </ont-data-table>
        </el-card>
        <ont-record-details
            v-if="saved.audit"
            :record="saved" />
        <rule-editor
            v-if="editing"
            :initial="editing.initial"
            :properties="properties"
            :identity="detail.definition.identity"
            :others="draft.rules.filter((_, i) => i !== editing?.index)"
            @close="editing = undefined"
            @apply="apply" />
        <mask-editor
            v-if="mask"
            :initial="mask"
            :properties="properties.filter((p) => masks.has(p.code))"
            @close="mask = undefined"
            @apply="applyMasks" />
        <permission-preview
            v-if="preview"
            :id="detail.summary.id"
            :policy="draft"
            :properties="properties"
            @close="preview = false" />
        <ont-confirm-dialog
            v-if="removing"
            title="删除规则"
            :message="'删除规则「' + removing.name + '」？保存策略后生效。'"
            confirm-icon="lucide:trash-2"
            confirm-text="删除"
            @close="removing = undefined"
            @confirm="remove" />
        <ont-confirm-dialog
            v-if="reset"
            title="放弃策略更改"
            message="恢复为最近保存的版本？"
            confirm-icon="lucide:undo-2"
            confirm-text="放弃"
            @close="reset = false"
            @confirm="discard" />
        <ont-management-dialog
            v-if="review"
            title="查看安全策略更改"
            description="保存后立即生效，请先核对数据范围和属性权限。"
            save-text="保存并生效"
            :busy="saving"
            @close="review = false"
            @save="save">
            <el-alert
                v-if="saveError"
                type="error"
                :title="saveError"
                :closable="false" />
            <el-alert
                v-if="!draft.enabled || !draft.rules.length"
                type="warning"
                :closable="false"
                :title="
                    draft.enabled
                        ? '空策略将阻止所有实例访问。'
                        : '停用后将恢复原负责人访问范围。'
                " />
            <ul>
                <li
                    v-for="change in changes"
                    :key="change">
                    {{ change }}
                </li>
            </ul>
        </ont-management-dialog>
    </div>
</template>
<script lang="ts" setup>
import { ref, computed, watch, onMounted, onScopeDispose } from 'vue'
import {
    ElMessage,
    ElAlert,
    ElCard,
    ElSkeleton,
    ElTag,
    ElButton,
    ElSwitch,
    ElTableColumn,
    ElInput,
} from 'element-plus'
import {
    OntDataTable,
    OntIcon,
    OntConfirmDialog,
    OntManagementDialog,
    OntRecordDetails,
} from '@ontoaxis/ui'
import { failureMessage, HttpError } from '@ontoaxis/web'
import type { Property, Detail } from '../types/api'
import { types } from '../types/rules'
import {
    fetchSecurity,
    saveSecurity,
    type Draft,
    type Policy,
    type Rule,
    type Mask,
} from './api'
import {
    defaultMask,
    describe,
    labels,
    subjects,
    operationLabels,
} from './rules'
import RuleEditor from './rule-editor.vue'
import MaskEditor from './mask-editor.vue'
import PermissionPreview from './permission-preview.vue'
const { detail } = defineProps<{ detail: Detail }>()
const emit = defineEmits<{ state: [dirty: boolean, saving: boolean] }>()
const RuleColumn = ElTableColumn<Rule>,
    PropertyColumn = ElTableColumn<Property>
const loading = ref(true),
    error = ref(''),
    saving = ref(false),
    saveError = ref(''),
    saved = ref<Policy>(),
    draft = ref<Draft>(),
    keyword = ref('')
const editing = ref<{ index: number; initial?: Rule }>(),
    mask = ref<Mask>(),
    removing = ref<Rule>(),
    preview = ref(false),
    review = ref(false),
    reset = ref(false)
const properties = computed(() =>
    detail.definition.properties.filter((p) => p.display !== 'HIDDEN')
)
const filtered = computed(() =>
    properties.value.filter((p) =>
        (p.name + ' ' + p.code)
            .toLowerCase()
            .includes(keyword.value.trim().toLowerCase())
    )
)
const masks = computed(
    () => new Map(draft.value?.masks.map((m) => [m.property, m]))
)
const dirty = computed(
    () =>
        !!draft.value &&
        (draft.value.enabled !== saved.value?.enabled ||
            JSON.stringify(draft.value.rules) !==
                JSON.stringify(saved.value?.rules) ||
            JSON.stringify(draft.value.masks) !==
                JSON.stringify(saved.value?.masks))
)
watch([dirty, saving], () => emit('state', dirty.value, saving.value), {
    flush: 'sync',
})
const changes = computed(() => {
    const a = saved.value,
        b = draft.value
    if (!a || !b) return []
    const lines: string[] = []
    const names = (codes: string[]) =>
        codes
            .map(
                (code) =>
                    properties.value.find((p) => p.code === code)?.name ??
                    '已失效'
            )
            .join('、') || '无'
    if (a.stale)
        lines.push('按当前对象类型 V' + b.typeVersion + ' 重新校验全部规则')
    if (a.enabled !== b.enabled)
        lines.push(b.enabled ? '启用安全策略' : '停用安全策略')
    for (const rule of a.rules)
        if (!b.rules.some((r) => r.name === rule.name))
            lines.push('删除规则 · ' + rule.name)
    for (const rule of b.rules) {
        const prev = a.rules.find((r) => r.name === rule.name)
        if (JSON.stringify(prev) !== JSON.stringify(rule))
            lines.push(
                (prev ? '修改' : '新增') +
                    '规则 · ' +
                    rule.name +
                    ' · ' +
                    rule.subjectName +
                    ' · ' +
                    describe(rule, properties.value) +
                    ' · 明文 ' +
                    names(rule.plain) +
                    ' · 脱敏 ' +
                    names(rule.masked) +
                    ' · ' +
                    operationLabels(rule.operations) +
                    ' · 可写 ' +
                    names(rule.editable ?? [])
            )
    }
    for (const m of b.masks)
        if (
            JSON.stringify(m) !==
            JSON.stringify(a.masks.find((x) => x.property === m.property))
        )
            lines.push(
                '脱敏模板 · ' +
                    (properties.value.find((p) => p.code === m.property)
                        ?.name ?? m.property) +
                    ' · ' +
                    labels[m.kind] +
                    (m.kind === 'CUSTOM'
                        ? '（保留前' +
                          m.prefix +
                          '位、后' +
                          m.suffix +
                          '位，其他替换为' +
                          m.symbol +
                          '）'
                        : '')
            )
    return lines
})
function grants(p: Property, kind: 'plain' | 'masked' | 'editable') {
    return (
        draft.value?.rules
            .filter((r) => r[kind]?.includes(p.code))
            .map((r) => r.name)
            .join('、') || '—'
    )
}
const controller = new AbortController()
function display(data: Policy) {
    if (data.typeVersion !== detail.summary.version)
        throw new Error('对象类型已变更，请重新打开。')
    saved.value = data
    const { enabled, rules, masks, version, typeVersion } = data
    const body = { enabled, rules, masks, version, typeVersion }
    draft.value = JSON.parse(JSON.stringify(body))
}
async function load() {
    loading.value = true
    error.value = ''
    try {
        const data = await fetchSecurity(detail.summary.id, controller.signal)
        if (!controller.signal.aborted) display(data)
    } catch (e) {
        error.value =
            e instanceof HttpError
                ? failureMessage(e)
                : '安全策略或对象类型发生变化，请重新打开。'
    } finally {
        loading.value = false
    }
}
function refreshMasks() {
    const policy = draft.value
    if (!policy) return
    const codes = new Set(policy.rules.flatMap((r) => r.masked))
    const previous = masks.value
    policy.masks = properties.value
        .filter((p) => codes.has(p.code))
        .map((p) => previous.get(p.code) ?? defaultMask(p.code))
}
function apply(rule: Rule) {
    if (!draft.value || !editing.value) return
    if (editing.value.index < 0) draft.value.rules.push(rule)
    else draft.value.rules.splice(editing.value.index, 1, rule)
    editing.value = undefined
    refreshMasks()
}
function remove() {
    if (!draft.value) return
    draft.value.rules = draft.value.rules.filter(
        (r) => r.name !== removing.value?.name
    )
    removing.value = undefined
    refreshMasks()
}
function applyMasks(values: Mask[]) {
    if (draft.value)
        draft.value.masks = draft.value.masks.map(
            (m) => values.find((v) => v.property === m.property) ?? m
        )
    mask.value = undefined
}
function showReview() {
    saveError.value = ''
    review.value = true
}
function discard() {
    if (saved.value) display(saved.value)
    reset.value = false
}
async function save() {
    if (!draft.value || saving.value) return
    saving.value = true
    saveError.value = ''
    try {
        const result = await saveSecurity(detail.summary.id, draft.value)
        if (controller.signal.aborted) return
        display(result)
        review.value = false
        ElMessage.success('安全策略已生效')
    } catch (e) {
        saveError.value =
            e instanceof HttpError && e.status === 409
                ? '版本已变化，已保留当前修改。请核对后重新打开。'
                : failureMessage(e)
    } finally {
        saving.value = false
    }
}
onMounted(load)
onScopeDispose(() => {
    controller.abort()
    emit('state', false, false)
})
</script>
<style scoped>
.ont-security {
    display: grid;
    gap: 16px;
    grid-template-columns: minmax(0, 1fr);
}
header {
    display: flex;
    align-items: center;
    gap: 10px;
    flex-wrap: wrap;
}
header .ont-end {
    flex: 1;
}
header .el-input {
    width: min(100%, 240px);
}
header button {
    margin: 0;
}
p,
li {
    font-size: var(--el-font-size-small);
    line-height: 1.7;
    color: var(--el-text-color-regular);
    overflow-wrap: anywhere;
}
</style>
