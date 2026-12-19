<template>
    <ont-list-page
        :title="machine ? '应用接入管理' : '个人访问令牌'"
        :description="
            machine
                ? '登记需要调用本枢接口的外部应用，为每个应用配置独立的 Keycloak 服务账号、业务角色和访问范围。密钥在 Keycloak 轮换，访问令牌最长有效 5 分钟。'
                : '用于外部 API 和 MCP，权限随本人当前授权变化。令牌仅在创建或轮换时显示一次。'
        "
        :loading="loading"
        :error="error"
        :page="page"
        :total="total"
        @page-change="load"
        @retry="load(page)">
        <template #actions>
            <el-button
                :loading="loading"
                @click="load(page)">
                <template #icon><ont-icon name="lucide:refresh-cw" /></template>
                刷新
            </el-button>
            <el-button
                v-if="!machine || canManage('create')"
                type="primary"
                @click="editor = true">
                <template #icon>
                    <ont-icon
                        :name="
                            machine ? 'lucide:app-window' : 'lucide:key-round'
                        " />
                </template>
                {{ machine ? '登记应用' : '创建令牌' }}
            </el-button>
        </template>
        <ont-data-table
            :data="rows"
            :empty-text="machine ? '尚未登记外部应用' : '尚未创建个人令牌'">
            <credential-column
                label="名称"
                prop="name"
                min-width="150"
                show-overflow-tooltip />
            <credential-column
                v-if="machine"
                label="客户端"
                prop="clientId"
                min-width="146"
                show-overflow-tooltip />
            <credential-column
                v-if="machine"
                label="负责人"
                prop="ownerName"
                min-width="104"
                show-overflow-tooltip />
            <credential-column
                v-if="machine"
                label="用途"
                prop="purpose"
                min-width="126"
                show-overflow-tooltip />
            <credential-column
                label="访问范围"
                min-width="176">
                <template #default="{ row }">
                    {{ row.scopes.map(scopeLabel).join('、') }}
                </template>
            </credential-column>
            <credential-column
                label="状态"
                width="90">
                <template #default="{ row }">
                    <el-tag :type="active(row) ? 'success' : 'info'">
                        {{
                            row.revokedAt
                                ? machine
                                    ? '已停用'
                                    : '已撤销'
                                : active(row)
                                  ? '有效'
                                  : '已过期'
                        }}
                    </el-tag>
                </template>
            </credential-column>
            <credential-column
                v-if="!machine"
                label="到期时间"
                min-width="172">
                <template #default="{ row }">
                    {{ time(row.expiresAt) }}
                </template>
            </credential-column>
            <credential-column
                label="最近使用"
                min-width="172">
                <template #default="{ row }">
                    {{ time(row.lastUsedAt) }}
                </template>
            </credential-column>
            <ont-record-columns />
            <credential-column
                label="操作"
                fixed="right"
                :width="machine ? (canManage('update') ? 350 : 92) : 154">
                <template #default="{ row }">
                    <el-button
                        v-if="machine"
                        link
                        type="primary"
                        @click="mcp = row">
                        <template #icon>
                            <ont-icon name="lucide:plug" />
                        </template>
                        MCP
                    </el-button>
                    <el-button
                        v-if="machine && canManage('update')"
                        link
                        type="primary"
                        @click="editor = row">
                        <template #icon>
                            <ont-icon name="lucide:square-pen" />
                        </template>
                        编辑
                    </el-button>
                    <el-button
                        v-for="action in actions(row)"
                        :key="action"
                        link
                        :type="
                            action === 'revoke' || action === 'disable'
                                ? 'danger'
                                : 'primary'
                        "
                        :disabled="saving"
                        @click="pending = { row, action }">
                        <template #icon>
                            <ont-icon :name="commands[action].icon" />
                        </template>
                        {{ commands[action].title }}
                    </el-button>
                </template>
            </credential-column>
        </ont-data-table>
        <template #overlays>
            <machine-policy
                v-if="mcp"
                :entry="mcp"
                :editable="canManage('update')"
                @close="mcp = undefined"
                @saved="savedPolicy" />
            <credential-editor
                v-if="editor"
                :machine="machine"
                :row="editor === true ? undefined : editor"
                @close="editor = undefined"
                @saved="saved" />
            <ont-confirm-dialog
                v-if="pending"
                :title="
                    commands[pending.action].title + ' · ' + pending.row.name
                "
                :message="commands[pending.action].message"
                :confirm-icon="commands[pending.action].icon"
                :confirm-text="commands[pending.action].title"
                @close="pending = undefined"
                @confirm="apply" />
            <ont-management-dialog
                v-if="token"
                title="保存个人访问令牌"
                description="请立即复制并安全保管。关闭后无法再次查看，遗失时请轮换令牌。"
                @close="token = ''">
                <el-input
                    readonly
                    :model-value="token"
                    aria-label="新令牌"
                    type="textarea"
                    :rows="2"
                    resize="none" />
                <template #footer>
                    <el-button @click="token = ''">
                        <template #icon>
                            <ont-icon name="lucide:check" />
                        </template>
                        已保存，关闭
                    </el-button>
                    <el-button
                        type="primary"
                        @click="copy">
                        <template #icon>
                            <ont-icon name="lucide:copy" />
                        </template>
                        复制令牌
                    </el-button>
                </template>
            </ont-management-dialog>
        </template>
    </ont-list-page>
</template>
<script lang="ts" setup>
import { ref, onMounted, onUnmounted } from 'vue'
import {
    ElButton,
    ElTableColumn,
    ElTag,
    ElInput,
    ElMessage,
} from 'element-plus'
import {
    OntIcon,
    OntListPage,
    OntDataTable,
    OntRecordColumns,
    OntConfirmDialog,
    OntManagementDialog,
    usePermissions,
} from '@ontoaxis/ui'
import { failureMessage } from '@ontoaxis/web'
import {
    machinePath,
    fetchCredentials,
    changeCredential,
    type Credential,
    type Action,
} from './api'
import CredentialEditor from './edit.vue'
import MachinePolicy from '../mcp/machine-policy.vue'
const mcp = ref<Credential>()
function savedPolicy() {
    mcp.value = undefined
    ElMessage.success('MCP 授权已保存')
    void load(page.value)
}
const props = defineProps<{ machine: boolean; administrator: boolean }>()
const CredentialColumn = ElTableColumn<Credential>
const { canOperate } = usePermissions()
const commands = {
    rotate: {
        title: '轮换',
        icon: 'lucide:rotate-cw',
        message:
            '原令牌将立即失效，新令牌沿用原范围和有效天数。请及时更新使用它的脚本。',
    },
    revoke: {
        title: '撤销',
        icon: 'lucide:ban',
        message: '撤销后所有使用此令牌的请求都会被拒绝，无法恢复。',
    },
    disable: {
        title: '停用',
        icon: 'lucide:circle-pause',
        message:
            '立即停止该应用访问本枢。需要轮换密钥时，请在停用后前往 Keycloak 操作。',
    },
    enable: {
        title: '启用',
        icon: 'lucide:circle-play',
        message: '重新核验服务账号与角色。启用后需要在 Keycloak 重新获取令牌。',
    },
    invalidate: {
        title: '失效旧令牌',
        icon: 'lucide:key-round',
        message:
            '已签发的 JWT 将立即失效。此操作不会更换客户端密钥，密钥泄露时请先停用应用。',
    },
}
const rows = ref<Credential[]>([]),
    page = ref(1),
    total = ref(0),
    loading = ref(false),
    error = ref(''),
    saving = ref(false)
const editor = ref<Credential | true>(),
    pending = ref<{ row: Credential; action: Action }>(),
    token = ref('')
const now = ref(Date.now())
const formatter = new Intl.DateTimeFormat('zh-CN', {
    dateStyle: 'medium',
    timeStyle: 'medium',
})
let timer: number
function canManage(action: string) {
    return props.administrator && canOperate(machinePath, action)
}
function time(value?: string | null) {
    return value ? formatter.format(new Date(value)) : '—'
}
function scopeLabel(code: string) {
    return (
        (
            {
                'system:dictionary:read': '启用的字典项',
                'system:operation-type:read': '启用的操作类型',
                'object:type:read': '查看对象类型',
                'object:instance:read': '查看对象实例',
                'object:link:read': '查看对象关联',
                'logic:function:read': '查看函数',
                'logic:function:execute': '执行只读函数',
                'object:action:read': '查看动作类型',
                'object:action:execute': '预检动作（不执行）',
                'wiki:article:read': '查看知识词条',
                'mcp:action:execute': '发起动作（需本人确认）',
            } as Record<string, string>
        )[code] ?? '已下线范围'
    )
}
function active(row: Credential) {
    return (
        !row.revokedAt &&
        (!row.expiresAt || Date.parse(row.expiresAt) > now.value)
    )
}
function actions(row: Credential): Action[] {
    if (props.machine && !canManage('update')) return []
    if (props.machine)
        return row.revokedAt ? ['enable'] : ['invalidate', 'disable']
    return active(row) ? ['rotate', 'revoke'] : []
}
async function load(target: number) {
    if (loading.value) return
    loading.value = true
    error.value = ''
    try {
        const data = await fetchCredentials(props.machine, target)
        rows.value = data.items
        total.value = data.total
        page.value = target
        now.value = Date.now()
    } catch (e) {
        rows.value = []
        error.value = failureMessage(e)
    } finally {
        loading.value = false
    }
}
function saved(value: string) {
    editor.value = undefined
    token.value = value
    if (!value) ElMessage.success('已保存应用接入配置')
    void load(1)
}
async function apply() {
    if (!pending.value || saving.value) return
    const { row, action } = pending.value
    pending.value = undefined
    saving.value = true
    try {
        token.value = await changeCredential(row, action)
        if (!token.value) ElMessage.success('操作成功')
        await load(action === 'rotate' ? 1 : page.value)
    } catch (e) {
        ElMessage.error(failureMessage(e))
    } finally {
        saving.value = false
    }
}
async function copy() {
    try {
        await navigator.clipboard.writeText(token.value)
        ElMessage.success('已复制令牌')
    } catch {
        ElMessage.warning('无法访问剪贴板，请手动复制令牌')
    }
}
onMounted(() => {
    void load(1)
    if (!props.machine)
        timer = window.setInterval(() => {
            now.value = Date.now()
        }, 1000)
})
onUnmounted(() => {
    window.clearInterval(timer)
    token.value = ''
})
</script>
