<template>
    <ont-list-page
        :title="view.title"
        :description="view.description"
        :loading="loading"
        :error="error"
        :page="page"
        :total="total"
        @retry="load(page)"
        @page-change="load">
        <template #filters>
            <ont-list-search
                :key="view.category"
                v-model="filters"
                :fields="fields"
                :loading="loading"
                @search="search"
                v-slot="{ field, filters: values }">
                <el-input
                    v-if="field === 'query'"
                    v-model="values.query"
                    maxlength="128"
                    clearable
                    placeholder="用户名、资源名称或操作编码"
                    aria-label="日志关键词" />
                <el-date-picker
                    v-else-if="field === 'start'"
                    v-model="values.start"
                    type="datetime"
                    style="width: 100%"
                    placeholder="起始时间（设备时间）"
                    aria-label="起始时间（设备时间）" />
                <el-date-picker
                    v-else
                    v-model="values.end"
                    type="datetime"
                    style="width: 100%"
                    placeholder="结束时间（不含）"
                    aria-label="结束时间（不含）" />
            </ont-list-search>
        </template>
        <template #actions>
            <el-button
                :loading="loading"
                @click="load(page)">
                <template #icon><ont-icon name="lucide:refresh-cw" /></template>
                刷新
            </el-button>
        </template>
        <ont-data-table
            :data="rows"
            empty-text="暂无匹配的日志">
            <audit-column
                :label="`创建时间 · ${zone || '设备时区'}`"
                min-width="218">
                <template #default="{ row }">
                    {{ formatter.format(new Date(row.occurredAt)) }}
                </template>
            </audit-column>
            <audit-column
                label="操作人"
                prop="actor"
                min-width="120" />
            <audit-column
                v-if="view.category !== 'login'"
                label="资源"
                min-width="116">
                <template #default="{ row }">
                    {{ resources[row.resourceType] ?? row.resourceType }}
                </template>
            </audit-column>
            <audit-column
                label="操作"
                min-width="145">
                <template #default="{ row }">
                    <el-tag
                        :type="abnormal.has(row.operation) ? 'danger' : 'info'"
                        effect="plain">
                        {{ operations[row.operation] ?? row.operation }}
                    </el-tag>
                </template>
            </audit-column>
            <audit-column
                v-if="view.category !== 'login'"
                label="对象"
                min-width="168"
                show-overflow-tooltip>
                <template #default="{ row }">
                    {{
                        [row.resourceName, row.target]
                            .filter(Boolean)
                            .join(' · ') ||
                        row.resourceId ||
                        '—'
                    }}
                </template>
            </audit-column>
            <audit-column
                label="详情"
                width="90">
                <template #default="{ row }">
                    <el-button
                        link
                        type="primary"
                        @click="selected = row">
                        <template #icon>
                            <ont-icon name="lucide:eye" />
                        </template>
                        查看
                    </el-button>
                </template>
            </audit-column>
        </ont-data-table>
        <template #overlays>
            <ont-management-dialog
                v-if="selected"
                title="日志详情"
                :description="
                    operations[selected.operation] ?? selected.operation
                "
                @close="selected = undefined">
                <el-descriptions
                    :column="1"
                    border>
                    <el-descriptions-item label="创建时间">
                        {{ formatter.format(new Date(selected.occurredAt)) }} ·
                        {{ formatter.resolvedOptions().timeZone }}
                    </el-descriptions-item>
                    <el-descriptions-item label="操作人">
                        {{ selected.actor }}
                    </el-descriptions-item>
                    <el-descriptions-item
                        v-if="selected.actorIssuer"
                        label="身份来源">
                        {{ selected.actorIssuer }}
                    </el-descriptions-item>
                    <el-descriptions-item
                        v-if="selected.actorSubject"
                        label="主体标识">
                        {{ selected.actorSubject }}
                    </el-descriptions-item>
                    <el-descriptions-item
                        v-if="selected.target"
                        label="目标用户">
                        {{ selected.target }}
                    </el-descriptions-item>
                    <el-descriptions-item
                        v-if="selected.resourceName"
                        label="资源名称">
                        {{ selected.resourceName }}
                    </el-descriptions-item>
                    <el-descriptions-item label="资源标识">
                        {{ selected.resourceId }}
                    </el-descriptions-item>
                    <el-descriptions-item label="操作编码">
                        {{ selected.operation }}
                    </el-descriptions-item>
                    <el-descriptions-item label="记录标识">
                        {{ selected.id }}
                    </el-descriptions-item>
                </el-descriptions>
                <template #footer>
                    <el-button @click="selected = undefined">
                        <template #icon><ont-icon name="lucide:x" /></template>
                        关闭
                    </el-button>
                </template>
            </ont-management-dialog>
        </template>
    </ont-list-page>
</template>
<script lang="ts" setup>
import { ref, computed, onMounted, watch } from 'vue'
import {
    ElButton,
    ElTag,
    ElTableColumn,
    ElInput,
    ElDatePicker,
    ElDescriptions,
    ElDescriptionsItem,
} from 'element-plus'
import {
    OntDataTable,
    OntListPage,
    OntListSearch,
    OntIcon,
    OntManagementDialog,
} from '@ontoaxis/ui'
import { failureMessage } from '@ontoaxis/web'
import { fetchProfile } from '../profile/api'
import { fetchEntries, type AuditEntry, type AuditPage } from './api'
const props = defineProps<{ view: AuditPage }>()
const AuditColumn = ElTableColumn<AuditEntry>
const operations: Record<string, string> = {
    CREATE: '新增',
    UPDATE: '修改',
    DELETE: '删除',
    PUBLISH: '发布',
    DISABLE: '停用',
    RESTORE: '恢复',
    SYNC: '同步',
    DETACH: '解除关联',
    ROLE_CREATED: '新增角色',
    ROLE_UPDATED: '修改角色',
    ROLE_DELETED: '删除角色',
    ROLE_ASSIGNED: '分配初始角色',
    ROLE_GROUP_BOUND: '绑定群组',
    ROLE_GROUP_UNBOUND: '解除群组',
    ROLE_MEMBER_ASSIGNED: '分配成员',
    ROLE_MEMBER_REVOKED: '撤销成员',
    ROLE_PERMISSIONS_CHANGED: '变更权限',
    ROLE_PERMISSIONS_GRANTED: '授予权限',
    ROLE_PERMISSIONS_REVOKED: '撤销权限',
    ROLE_PERMISSIONS_UPDATED: '修改权限',
    ROLE_DATA_SCOPE_UPDATED: '修改数据范围',
    ACCESS_RESTORED: '恢复访问',
    ACCESS_SUSPENDED: '暂停访问',
    LOGIN_SUCCESS: '登录成功',
    TOKEN_CREATED: '创建令牌',
    TOKEN_ROTATED: '轮换令牌',
    TOKEN_REVOKED: '撤销令牌',
    TOKEN_REPLACED: '轮换时停用旧令牌',
    CREDENTIAL_USED: '凭据访问',
    MACHINE_REGISTERED: '登记应用',
    MACHINE_UPDATED: '编辑应用',
    MACHINE_DISABLED: '停用应用',
    MACHINE_ENABLED: '启用应用',
    MACHINE_INVALIDATED: '使旧令牌失效',
    LOGIN_FAILURE: '登录失败',
    LOGOUT: '退出登录',
    AUTHORIZATION_FAILURE: '授权读取失败',
    IDENTITY_NOT_ADMITTED: '准入拒绝',
    AUTHENTICATION_EXPIRED: '登录已过期',
    ACCESS_DENIED: '访问被拒绝',
}
const abnormal = new Set([
    'LOGIN_FAILURE',
    'AUTHORIZATION_FAILURE',
    'IDENTITY_NOT_ADMITTED',
    'ACCESS_DENIED',
    'ACCESS_SUSPENDED',
])
const resources: Record<string, string> = {
    LOGIC_FUNCTION: 'Logic 函数',
    AUTOMATION_RULE: '自动化',
    PIPELINE_FLOW: '管道',
    DATASET: '数据集',
    OBJECT_TYPE: '对象类型',
    DATA_SOURCE: '数据源',
    SOURCE_FILE: '文件',
    SOURCE_FOLDER: '文件目录',
    RAW_TABLE: '原始表',
    API_ENDPOINT: 'API 接口',
    SOURCE_SYNC_PLAN: '同步计划',
    ONLINE_DOCUMENT: '在线文档',
    SOURCE_VERSION: '来源版本',
    MENU: '菜单',
    OPERATION_TYPE: '操作类型',
    DICTIONARY: '字典',
    PARAMETER: '系统参数',
    ROLE: '角色',
    ROLE_DATA_SCOPE: '数据范围',
    IDENTITY: '用户',
    SESSION: '会话',
    PERSONAL_TOKEN: '个人令牌',
    MACHINE_APPLICATION: '接入应用',
}
const rows = ref<AuditEntry[]>([]),
    selected = ref<AuditEntry>(),
    page = ref(1),
    total = ref(0),
    filters = ref(emptyFilters()),
    zone = ref(''),
    error = ref(''),
    loading = ref(false)
const formatter = computed(
    () =>
        new Intl.DateTimeFormat('zh-CN', {
            timeZone: zone.value || undefined,
            year: 'numeric',
            month: '2-digit',
            day: '2-digit',
            hour: '2-digit',
            minute: '2-digit',
            second: '2-digit',
            hour12: false,
        })
)
function emptyFilters() {
    return { query: '', start: null as Date | null, end: null as Date | null }
}
const fields = [
    { key: 'query', label: '日志关键词' },
    { key: 'start', label: '起始时间（设备时间）' },
    { key: 'end', label: '结束时间（不含）' },
] as const
let applied = emptyFilters()
function search() {
    applied = { ...filters.value }
    void load(1)
}
let sequence = 0
async function load(requested: number) {
    const current = ++sequence
    loading.value = true
    error.value = ''
    rows.value = []
    page.value = requested
    try {
        const result = await fetchEntries(
            props.view.category,
            applied.query,
            requested,
            applied.start,
            applied.end
        )
        if (sequence !== current) return
        rows.value = result.items
        total.value = result.total
    } catch (e) {
        if (current === sequence) {
            error.value = failureMessage(e)
            total.value = 0
        }
    } finally {
        if (current === sequence) loading.value = false
    }
}
watch(
    () => props.view.category,
    () => {
        selected.value = undefined
        filters.value = emptyFilters()
        applied = emptyFilters()
        total.value = 0
        void load(1)
    },
    { immediate: true }
)
onMounted(async () => {
    try {
        const preferred = (await fetchProfile()).timeZone
        if (preferred) {
            new Intl.DateTimeFormat('zh-CN', { timeZone: preferred })
            zone.value = preferred
        }
    } catch {
        zone.value = ''
    }
})
</script>
