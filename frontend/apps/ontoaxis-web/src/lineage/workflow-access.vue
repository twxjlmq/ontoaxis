<template>
    <el-popover
        v-model:visible="open"
        trigger="click"
        placement="bottom-start"
        :width="356">
        <template #reference>
            <el-button
                text
                :bg="!!result"
                aria-label="权限分析">
                <ont-icon name="lucide:shield-check" />
                权限分析
            </el-button>
        </template>
        <section class="ont-inspect">
            <header>
                <strong>检查访问权限</strong>
                <el-button
                    text
                    @click="reset">
                    清除着色
                </el-button>
            </header>
            <el-select
                v-if="inspectOthers"
                v-model="subject"
                filterable
                remote
                clearable
                :remote-method="search"
                :loading="searching"
                aria-label="检查用户"
                placeholder="当前用户 · 搜索其他用户"
                @change="switchAction">
                <el-option
                    v-for="u in users"
                    :key="u.id"
                    :value="u.id"
                    :label="
                        (u.displayName || u.username) + ' · ' + u.username
                    " />
            </el-select>
            <small v-else>当前用户 · 仅核对画布中的可见资源</small>
            <el-select
                v-model="action"
                filterable
                clearable
                aria-label="检查动作"
                placeholder="选择动作检查提交条件"
                @change="switchAction">
                <el-option
                    v-for="a in actions"
                    :key="a.id"
                    :value="a.id"
                    :label="a.name" />
            </el-select>
            <el-input
                v-if="action && !subject"
                :disabled="loading"
                @input="clearOutcome"
                v-model="objectId"
                maxlength="64"
                aria-label="对象实例 ID"
                placeholder="可选，输入对象实例 ID"
                @keyup.enter="refresh">
                <template #append>
                    <el-button @click="refresh">检查</el-button>
                </template>
            </el-input>
            <el-alert
                v-if="error"
                :title="error"
                type="error"
                :closable="false" />
            <el-skeleton
                v-if="loading"
                animated
                :rows="3" />
            <template v-else-if="result">
                <div class="ont-counts">
                    <button
                        v-for="group in groups"
                        :key="group.key"
                        type="button"
                        :disabled="!group.rows.length"
                        @click="workflow.select(group.rows.map(keyOf), true)">
                        <span :style="{ background: group.color }" />
                        {{ group.name }} {{ group.rows.length }}
                    </button>
                </div>
                <small v-if="!result.enabled">此用户已停用。</small>
                <template v-if="result.action">
                    <header>
                        <strong>提交条件 · V{{ result.action.version }}</strong>
                        <span>
                            {{
                                result.action.requiresReview
                                    ? '需审批'
                                    : '直接提交'
                            }}
                        </span>
                    </header>
                    <div
                        v-for="check in result.action.checks"
                        :key="check.label"
                        class="ont-check">
                        <span :class="check.state">
                            {{
                                check.state === 'PASSED'
                                    ? '通过'
                                    : check.state === 'BLOCKED'
                                      ? '阻止'
                                      : '待核实'
                            }}
                        </span>
                        <b>{{ check.label }}</b>
                        <small>{{ check.reason }}</small>
                    </div>
                </template>
                <div
                    v-for="n in nodes"
                    :key="keyOf(n)"
                    class="ont-access-row">
                    <button
                        type="button"
                        @click="workflow.focus(keyOf(n))">
                        <span :style="{ background: color(n.access) }" />
                        {{ workflow.graph.value.get(keyOf(n))?.resource.name }}
                    </button>
                    <small>{{ n.reason }}</small>
                </div>
            </template>
            <el-button
                v-if="error"
                @click="refresh">
                重试
            </el-button>
        </section>
    </el-popover>
</template>
<script setup lang="ts">
import { computed, onScopeDispose, ref, shallowRef, watch } from 'vue'
import {
    ElButton,
    ElPopover,
    ElSelect,
    ElOption,
    ElAlert,
    ElSkeleton,
    ElInput,
} from 'element-plus'
import { OntIcon, usePermissions } from '@ontoaxis/ui'
import {
    requestJson,
    record,
    string,
    integer,
    list,
    boolean,
    failureMessage,
    type DirectoryUser,
} from '@ontoaxis/web'
import { fetchMemberCandidates } from '@ontoaxis/basic'
import type { components } from '@ontoaxis/contract/management'
import type { Workflow } from './use-workflow'
import { keyOf } from './graph'
type Result = components['schemas']['LineagePermissionsVO']
const { workflow } = defineProps<{ workflow: Workflow }>()
const emit = defineEmits<{ colors: [value: Map<string, string> | undefined] }>()
const { can } = usePermissions()
const inspectOthers = computed(
    () => can('system:directory:read') && can('system:role:authorize')
)
const subject = ref(''),
    open = ref(false),
    loading = ref(false),
    error = ref(''),
    searching = ref(false),
    action = ref(''),
    objectId = ref('')
const users = shallowRef<DirectoryUser[]>([]),
    result = shallowRef<Result>()
let directory: AbortController | undefined, request: AbortController | undefined
const legend = [
    ['VISIBLE', '可见', 'var(--el-color-success)'],
    ['BLOCKED', '受限', 'var(--el-color-danger)'],
    ['UNKNOWN', '未知', 'var(--el-color-info)'],
] as const
const color = (key: string) =>
    legend.find(([k]) => k === key)?.[2] ?? legend[2][2]
const actions = computed(() =>
    [...workflow.visible.value]
        .map((key) => workflow.graph.value.get(key)?.resource)
        .filter((n): n is NonNullable<typeof n> => n?.kind === 'ACTION')
)
const nodes = computed(
    () =>
        result.value?.nodes.filter((n) =>
            workflow.visible.value.has(keyOf(n))
        ) ?? []
)
const groups = computed(() =>
    legend.map(([key, name, color]) => ({
        key,
        name,
        color,
        rows: nodes.value.filter((n) => n.access === key),
    }))
)
async function search(q: string) {
    directory?.abort()
    const { signal } = (directory = new AbortController())
    searching.value = true
    try {
        const body = await fetchMemberCandidates(q, 1, undefined, 'directory')
        if (!signal.aborted) users.value = body.users
    } catch (e) {
        if (!signal.aborted) error.value = failureMessage(e)
    } finally {
        if (!signal.aborted) searching.value = false
    }
}
function parse(data: unknown): Result {
    const v = record(data),
        a = v.action ? record(v.action) : undefined
    return {
        self: boolean(v.self),
        enabled: boolean(v.enabled),
        nodes: list(v.nodes, (row) => {
            const n = record(row)
            return {
                kind: string(n.kind),
                id: string(n.id),
                access: string(n.access),
                reason: string(n.reason),
            }
        }),
        action: a
            ? {
                  id: string(a.id),
                  typeId: string(a.typeId),
                  version: integer(a.version),
                  effect: string(a.effect),
                  conditionField: string(a.conditionField),
                  requiresReview: boolean(a.requiresReview),
                  status: string(a.status),
                  checks: list(a.checks, (row) => {
                      const c = record(row)
                      return {
                          label: string(c.label),
                          state: string(c.state),
                          reason: string(c.reason),
                      }
                  }),
              }
            : undefined,
    }
}
function reset() {
    request?.abort()
    directory?.abort()
    loading.value = searching.value = false
    error.value = ''
    subject.value = action.value = objectId.value = ''
    users.value = []
    result.value = undefined
    emit('colors', undefined)
    open.value = false
}
function clearOutcome() {
    error.value = ''
    if (result.value) result.value = { ...result.value, action: undefined }
}
function switchAction() {
    objectId.value = ''
    void refresh()
}
async function refresh() {
    request?.abort()
    const { signal } = (request = new AbortController())
    loading.value = true
    error.value = ''
    result.value = undefined
    emit('colors', undefined)
    try {
        const q = new URLSearchParams()
        if (subject.value && inspectOthers.value)
            q.set('subject', subject.value)
        if (action.value) q.set('actionId', action.value)
        if (!subject.value && objectId.value.trim() && action.value)
            q.set('objectId', objectId.value.trim())
        const responseData = await requestJson(
            '/api/lineage/permissions?' + q,
            undefined,
            {
                signal,
            }
        )
        const response = parse(responseData)
        if (signal.aborted) return
        result.value = response
        emit(
            'colors',
            new Map(response.nodes.map((n) => [keyOf(n), color(n.access)]))
        )
    } catch (e) {
        if (!signal.aborted) error.value = failureMessage(e)
    } finally {
        if (!signal.aborted) loading.value = false
    }
}
watch(open, (v) => {
    if (v) {
        action.value =
            workflow.active.value?.resource.kind === 'ACTION'
                ? workflow.active.value.resource.id
                : ''
        switchAction()
    }
})
watch([workflow.source, inspectOthers], reset)
onScopeDispose(() => {
    directory?.abort()
    request?.abort()
})
</script>
<style scoped>
.ont-inspect {
    display: grid;
    gap: 12px;
    max-height: 65dvh;
    overflow: auto;
    padding: 4px;
    overflow-wrap: anywhere;
}
.ont-inspect header,
.ont-counts {
    display: flex;
    align-items: center;
    justify-content: space-between;
}
.ont-access-row,
.ont-check {
    border-top: 1px solid var(--el-border-color-lighter);
    padding-top: 10px;
}
.ont-inspect small {
    color: var(--el-text-color-secondary);
    display: block;
    line-height: 1.65;
}
.ont-access-row button,
.ont-counts button {
    border: 0;
    cursor: pointer;
    background: none;
    color: var(--el-text-color-primary);
    padding: 4px 0;
    text-align: left;
}
.ont-counts button:disabled {
    opacity: 0.55;
    cursor: default;
}
.ont-access-row button span,
.ont-counts span {
    display: inline-block;
    width: 10px;
    height: 10px;
    border-radius: 50%;
    margin-right: 5px;
}
.ont-check span {
    margin-right: 8px;
    color: var(--el-color-info);
}
.ont-check .PASSED {
    color: var(--el-color-success);
}
.ont-check .BLOCKED {
    color: var(--el-color-danger);
}
</style>
