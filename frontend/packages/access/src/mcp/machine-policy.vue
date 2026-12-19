<template>
    <ont-management-dialog
        :title="'MCP · ' + entry.name"
        :description="
            '客户端 ' +
            entry.clientId +
            ' · 仅支持只读调用，权限取应用访问范围、工具授权与资源数据权限的交集。'
        "
        width="min(860px,96vw)"
        :busy="saving"
        @close="emit('close')">
        <el-alert
            v-if="error"
            type="error"
            :title="error"
            :closable="false">
            <el-button
                v-if="!policy"
                link
                @click="loadToolPolicy">
                重新加载
            </el-button>
        </el-alert>
        <el-skeleton
            v-if="loading"
            animated />
        <el-tabs
            v-if="policy"
            v-model="tab"
            :inert="saving">
            <el-tab-pane
                label="工具授权"
                name="tools">
                <el-alert
                    v-if="stale.length"
                    :title="
                        '以下工具已不在访问范围内，保存时将移除 · ' +
                        stale.join('、')
                    "
                    type="warning"
                    :closable="false" />
                <strong>
                    允许使用的工具 · {{ tools.length }} /
                    {{ policy.availableTools.length }}
                </strong>
                <el-checkbox-group
                    v-if="policy.availableTools.length"
                    v-model="tools"
                    :disabled="!editable || saving"
                    aria-label="允许使用的工具">
                    <el-checkbox
                        v-for="tool in policy.availableTools"
                        :key="tool"
                        :value="tool">
                        {{ labels[tool] ?? tool }}
                        <small>{{ tool }}</small>
                    </el-checkbox>
                </el-checkbox-group>
                <el-alert
                    v-else
                    title="暂无可授权工具，请先检查业务角色与应用访问范围。"
                    :closable="false" />
                <el-divider />
                <resource-grants
                    v-model="resources"
                    :editable="editable" />
                <p>
                    对象还需在对象类型的「安全」页授权给此机器应用，读取时按属性权限脱敏。函数和知识授权固定到所选发布版本。
                </p>
            </el-tab-pane>
            <el-tab-pane
                label="调用记录"
                name="calls">
                <p>最近 20 次调用，仅保留工具、状态、时间和耗时。</p>
                <ont-data-table
                    :data="policy.calls"
                    size="small"
                    max-height="400"
                    empty-text="暂无调用记录">
                    <call-column
                        label="工具"
                        min-width="196"
                        prop="tool" />
                    <call-column
                        label="状态"
                        min-width="118"
                        prop="status" />
                    <call-column
                        label="耗时 (ms)"
                        min-width="112"
                        prop="durationMs" />
                    <call-column
                        label="调用时间"
                        min-width="172">
                        <template #default="{ row }">
                            {{
                                new Date(row.createdAt).toLocaleString('zh-CN')
                            }}
                        </template>
                    </call-column>
                </ont-data-table>
            </el-tab-pane>
        </el-tabs>
        <template #footer>
            <el-button
                :disabled="saving"
                @click="emit('close')">
                关闭
            </el-button>
            <el-button
                v-if="editable && tab === 'tools'"
                type="primary"
                :loading="saving"
                :disabled="!modified"
                @click="saveToolPolicy">
                <template #icon><ont-icon name="lucide:save" /></template>
                保存授权
            </el-button>
        </template>
    </ont-management-dialog>
</template>
<script setup lang="ts">
import { computed, ref, onMounted, onScopeDispose } from 'vue'
import {
    ElButton,
    ElAlert,
    ElSkeleton,
    ElTabs,
    ElTabPane,
    ElCheckboxGroup,
    ElCheckbox,
    ElDivider,
    ElTableColumn,
} from 'element-plus'
import { OntManagementDialog, OntIcon, OntDataTable } from '@ontoaxis/ui'
import { failureMessage } from '@ontoaxis/web'
import ResourceGrants from './resources.vue'
import { readMachineMcp, saveMachineMcp, type Policy } from './api'
import type { Credential } from '../credentials/api'
const { entry, editable } = defineProps<{
    entry: Credential
    editable: boolean
}>()
const emit = defineEmits<{ close: []; saved: [] }>()
const labels: Record<string, string> = {
    list_object_types: '列出对象类型',
    describe_object_type: '读取对象结构',
    query_objects: '查询对象',
    get_object: '读取对象',
    aggregate_objects: '聚合对象',
    query_links: '查询关联',
    get_linked_objects: '查询关联对象',
    list_link_types: '列出关联类型',
    run_function: '执行只读函数',
    list_functions: '列出函数',
    describe_function: '读取函数签名',
    read_knowledge: '读取知识',
    search_knowledge: '搜索知识',
}
const CallColumn = ElTableColumn<Policy['calls'][number]>
const policy = ref<Policy>(),
    tools = ref<string[]>([]),
    resources = ref<string[]>([])
const error = ref(''),
    loading = ref(true),
    saving = ref(false),
    tab = ref('tools')
const stale = computed(
    () =>
        policy.value?.tools.filter(
            (t) => !policy.value?.availableTools.includes(t)
        ) ?? []
)
const modified = computed(() => {
    const current = policy.value
    if (!current) return false
    const changed = (a: string[], b: string[]) =>
        a.length !== b.length || a.some((v) => !b.includes(v))
    return (
        changed(current.tools, tools.value) ||
        changed(current.resources, resources.value)
    )
})
const controller = new AbortController()
async function loadToolPolicy() {
    error.value = ''
    loading.value = true
    try {
        const result = await readMachineMcp(entry.id, controller.signal)
        if (controller.signal.aborted) return
        policy.value = result
        tools.value = result.tools.filter((t) =>
            result.availableTools.includes(t)
        )
        resources.value = [...result.resources]
    } catch (e) {
        if (!controller.signal.aborted) error.value = failureMessage(e)
    } finally {
        loading.value = false
    }
}
async function saveToolPolicy() {
    if (!editable || saving.value || !policy.value || !modified.value) return
    saving.value = true
    error.value = ''
    try {
        await saveMachineMcp(entry.id, {
            version: policy.value.version,
            tools: tools.value,
            resources: resources.value,
        })
        if (!controller.signal.aborted) emit('saved')
    } catch (e) {
        error.value = failureMessage(e)
    } finally {
        saving.value = false
    }
}
onMounted(loadToolPolicy)
onScopeDispose(() => controller.abort())
</script>
<style scoped>
.el-checkbox-group {
    display: grid;
    grid-template-columns: repeat(auto-fit, minmax(min(100%, 290px), 1fr));
    gap: 6px 12px;
    margin-top: 12px;
}
.el-checkbox {
    margin: 0;
}
small,
p {
    color: var(--el-text-color-regular);
    font-size: var(--el-font-size-small);
}
.el-alert {
    margin-bottom: 12px;
}
</style>
