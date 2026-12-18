<template>
    <ont-management-dialog
        :title="
            row
                ? '编辑数据源' + (selected ? ' · ' + selected.name : '')
                : picking
                  ? '选择数据源类型'
                  : '新增数据源 · ' + selected?.name
        "
        :description="
            picking
                ? '第 1 步，共 2 步。选择要接入的数据源类型。'
                : baseOnly
                  ? '保存时仍会校验主机与授权格式。可在接口管理中单独测试接口。'
                  : resource
                    ? row
                        ? '更换来源时先测试可用性，成功后才会切换。'
                        : '第 2 步，共 2 步。填写来源信息，保存时将验证可用性。'
                    : row
                      ? selected
                          ? '修改连接后会先验证新连接，验证通过才会切换 Catalog。'
                          : '原连接类型不可用，仅可修改名称和用途。'
                      : '第 2 步，共 2 步。保存时将验证连接并创建独立的 Trino Catalog。'
        "
        width="min(94vw,720px)"
        :save-text="picking ? undefined : '保存'"
        :busy="saving"
        :save-disabled="!valid"
        @close="emit('close')"
        @save="save">
        <type-picker
            v-if="picking"
            :types="types"
            @select="selectType" />
        <el-form
            v-else
            label-position="top"
            :disabled="saving || loadingUsername"
            @submit.prevent="save">
            <div :class="{ 'ont-form-grid': selected?.databaseLabel }">
                <el-form-item
                    required
                    label="数据源名称">
                    <el-input
                        v-model="name"
                        maxlength="80"
                        :placeholder="
                            resource ? '请输入数据源名称' : '如采购订单库'
                        " />
                </el-form-item>
                <el-form-item
                    v-if="selected?.databaseLabel"
                    :required="!isMySql"
                    :label="selected.databaseLabel">
                    <el-input
                        v-model="connection.database"
                        maxlength="100"
                        :clearable="isMySql"
                        :placeholder="
                            isMySql
                                ? '选填，留空显示所有可访问的库'
                                : '请输入' + selected.databaseLabel
                        " />
                </el-form-item>
            </div>
            <el-form-item
                v-if="row && !selected"
                label="数据库地址">
                <el-input
                    :model-value="row.address || '连接配置已移除'"
                    disabled />
            </el-form-item>
            <document-picker
                v-else-if="selected?.connector === 'document'"
                v-model="resourceTarget"
                :initial="row"
                :source-name="name"
                @busy="uploading = $event" />
            <template v-else-if="resource">
                <el-form-item
                    required
                    :label="
                        selected?.connector === 'rest-api'
                            ? 'API 地址'
                            : '在线文档地址'
                    ">
                    <el-input
                        v-model="resourceTarget"
                        @blur="normalizeFeishuLink"
                        maxlength="1024"
                        placeholder="https://…"
                        autocomplete="off" />
                </el-form-item>
                <p class="ont-field-help">
                    {{
                        selected?.connector === 'rest-api'
                            ? '可直接填写返回 JSON 的 GET 地址，或填写基础地址，保存后在接口管理中配置子路径。'
                            : '支持飞书新版云文档链接（/docx/），以及 TXT、Markdown、CSV 或 PDF 直链。'
                    }}
                    请使用获准主机的 HTTPS
                    地址，不带查询参数，不跟随跳转。响应上限 4 MiB。
                </p>
                <el-form-item v-if="selected?.connector === 'rest-api'">
                    <el-checkbox v-model="baseOnly">
                        仅登记基础地址，本次保存跳过 GET 试连
                    </el-checkbox>
                </el-form-item>
                <remote-authorization
                    v-model="auth"
                    :source="row"
                    :target="resourceTarget.trim()"
                    :online="selected?.connector === 'online-document'"
                    :saved="row?.authType ?? 'NONE'"
                    :address-changed="
                        !!row && resourceTarget.trim() !== originalTarget
                    " />
            </template>
            <template v-if="selected && !resource">
                <div class="ont-source-endpoint">
                    <el-form-item
                        required
                        label="主机地址">
                        <el-input
                            v-model="connection.host"
                            maxlength="200"
                            placeholder="主机名或 IPv4 地址"
                            autocomplete="off" />
                    </el-form-item>
                    <el-form-item
                        required
                        label="端口">
                        <el-input-number
                            v-model="connection.port"
                            :min="1"
                            :max="65535"
                            :precision="0"
                            :controls="false"
                            class="ont-field-control" />
                    </el-form-item>
                </div>
                <div
                    v-if="usernameError"
                    class="ont-field-help"
                    role="alert">
                    {{ usernameError }}
                    <el-button
                        v-if="!connection.username"
                        link
                        type="primary"
                        @click="loadUsername">
                        重试
                    </el-button>
                </div>
                <p
                    v-else-if="row"
                    class="ont-field-help">
                    {{
                        loadingUsername
                            ? '正在读取数据库账号…'
                            : keepAccount
                              ? '密码留空将沿用原密码。更换账号或连接目标后，请重新输入密码。'
                              : '请填写新连接的账号和密码。'
                    }}
                </p>
                <div class="ont-form-grid">
                    <el-form-item
                        :required="!row || (changed && !keepAccount)"
                        label="数据库账号">
                        <el-input
                            v-model="connection.username"
                            maxlength="128"
                            placeholder="请输入账号"
                            autocomplete="off" />
                    </el-form-item>
                    <el-form-item
                        :required="passwordRequired"
                        label="数据库密码">
                        <el-input
                            v-model="connection.password"
                            type="password"
                            show-password
                            maxlength="512"
                            :placeholder="
                                passwordRequired ? '请输入密码' : '留空保持不变'
                            "
                            autocomplete="new-password" />
                    </el-form-item>
                </div>
                <connection-parameters
                    v-model="parameters"
                    :options="selected.parameters" />
            </template>
            <div
                v-if="selected"
                class="ont-source-test">
                <el-button
                    :loading="testing"
                    :disabled="!ready"
                    @click="probe">
                    <template #icon><ont-icon name="lucide:plug" /></template>
                    测试连接
                </el-button>
                <span
                    v-if="result"
                    role="status"
                    :class="{ failed }">
                    {{ result }}
                </span>
            </div>
            <el-form-item
                required
                label="用途">
                <el-input
                    v-model="purpose"
                    type="textarea"
                    maxlength="300"
                    :rows="2"
                    show-word-limit
                    placeholder="说明业务用途" />
            </el-form-item>
            <el-alert
                v-if="error"
                :title="error"
                type="error"
                :closable="false" />
        </el-form>
        <template #footer>
            <el-button
                v-if="picking"
                @click="emit('close')">
                取消
            </el-button>
            <el-button
                v-else-if="!row"
                :disabled="saving || uploading"
                @click="back">
                <template #icon><ont-icon name="lucide:arrow-left" /></template>
                上一步
            </el-button>
        </template>
    </ont-management-dialog>
</template>
<script setup lang="ts">
import { ref, computed, reactive, watch, onMounted, onBeforeUnmount } from 'vue'
import {
    ElAlert,
    ElCheckbox,
    ElButton,
    ElForm,
    ElFormItem,
    ElInput,
    ElInputNumber,
} from 'element-plus'
import { OntManagementDialog, OntIcon } from '@ontoaxis/ui'

import {
    createSource,
    updateSource,
    type Connection,
    testConnection,
    testResource,
    resourceInfo,
    fetchMetadata,
    fetchEditUsername,
    connectionError,
    type Source,
    type SourceType,
} from './api'
import TypePicker from './type-picker.vue'
import DocumentPicker from './document-picker.vue'
import RemoteAuthorization from './remote-authorization.vue'
import type { RemoteAuth } from './api'
import ConnectionParameters from './connection-parameters.vue'

const { row, types } = defineProps<{
    row: Source | null
    types: SourceType[]
}>()
const emit = defineEmits<{ close: []; saved: [source: Source] }>()
const selected = ref(types.find((type) => type.connector === row?.connector))
const isMySql = computed(() => selected.value?.connector === 'mysql')
const resource = computed(() => resourceInfo(selected.value?.connector ?? ''))
const originalTarget =
    row?.documentId || (resource.value ? (row?.address ?? '') : '')
const baseOnly = ref(false)
const resourceTarget = ref(originalTarget)
function normalizeFeishuLink() {
    if (selected.value?.connector !== 'online-document') return
    const match = resourceTarget.value
        .trim()
        .match(
            /^(https:\/\/(?:[A-Za-z0-9-]+\.)?feishu\.cn\/docx\/[a-zA-Z0-9_-]{5,128}\/?)[?#]/
        )
    if (match) resourceTarget.value = match[1]!
}
const uploading = ref(false)
const existing = resource.value
    ? null
    : row?.address.match(/^([^:/]+):(\d+)(?:\/(.+))?$/)
const initial = {
    connector: row?.connector ?? '',
    host: existing?.[1] ?? '',
    port: existing ? Number(existing[2]) : (selected.value?.defaultPort ?? 0),
    database: selected.value?.databaseLabel ? (existing?.[3] ?? '') : '',
    username: '',
    password: '',
}
const connection = reactive<Connection>({ ...initial })
const auth = ref<RemoteAuth | null>()
const resourcePayload = () => ({
    ...(auth.value ? { auth: auth.value } : {}),
    connector: connection.connector,
    target: resourceTarget.value.trim(),
})
const endpointChanged = computed(
    () =>
        connection.host.trim() !== initial.host ||
        connection.port !== initial.port
)
const databaseChanged = computed(
    () => connection.database.trim() !== initial.database
)
const savedUsername = ref('')
const loadingUsername = ref(false)
const usernameError = ref('')
const usernameChanged = computed(
    () => connection.username.trim() !== savedUsername.value
)
const keepAccount = computed(
    () =>
        !!row?.dynamic &&
        !usernameChanged.value &&
        !endpointChanged.value &&
        (isMySql.value || !databaseChanged.value)
)
const savedParameters = row?.parameters ?? {}
const parameters = ref<Source['parameters'] | null>({ ...savedParameters })
const parametersChanged = computed(
    () =>
        !parameters.value ||
        Object.keys(savedParameters).length !==
            Object.keys(parameters.value).length ||
        Object.entries(parameters.value).some(
            ([key, value]) => savedParameters[key] !== value
        )
)
const changed = computed(() =>
    resource.value
        ? resourceTarget.value.trim() !== originalTarget ||
          auth.value !== undefined
        : endpointChanged.value ||
          databaseChanged.value ||
          parametersChanged.value ||
          usernameChanged.value ||
          !!connection.password
)
const picking = computed(() => !row && !selected.value)
const name = ref(row?.name ?? '')
const purpose = ref(row?.purpose ?? '')
const saving = ref(false)
const error = ref('')
const testing = ref(false)
const result = ref('')
const failed = ref(false)
let request: AbortController | undefined
const passwordRequired = computed(
    () => !row || (changed.value && !keepAccount.value)
)
const ready = computed(() =>
    row && !changed.value
        ? row.enabled && !!selected.value && !uploading.value
        : resource.value
          ? !!resourceTarget.value.trim() &&
            !uploading.value &&
            auth.value !== null
          : !!(
                selected.value &&
                connection.host.trim() &&
                connection.port &&
                (isMySql.value || connection.database.trim()) &&
                (keepAccount.value || connection.username.trim()) &&
                (!passwordRequired.value || connection.password) &&
                parameters.value !== null
            )
)
const valid = computed(
    () =>
        !testing.value &&
        !loadingUsername.value &&
        !uploading.value &&
        !!(
            name.value.trim() &&
            purpose.value.trim() &&
            ((row && !changed.value) || ready.value)
        )
)
function selectType(type: SourceType) {
    selected.value = type
    connection.connector = type.connector
    connection.port = type.defaultPort
}
function back() {
    baseOnly.value = false
    resetProbe()
    selected.value = undefined
    parameters.value = {}
    resourceTarget.value = ''
    auth.value = undefined
    uploading.value = false
    Object.assign(connection, {
        host: '',
        username: '',
        password: '',
        database: '',
        connector: '',
        port: 0,
    })
}
watch([connection, parameters, resourceTarget, auth], resetProbe, {
    flush: 'sync',
    deep: true,
})
function payload(): Connection {
    return {
        ...connection,
        // 同一目标沿用账号时仍按既有契约提交空串，避免将回填视为更换账号。
        username: keepAccount.value ? '' : connection.username.trim(),
        ...(parametersChanged.value && parameters.value
            ? { parameters: parameters.value }
            : {}),
    }
}
function resetProbe() {
    request?.abort()
    testing.value = false
    result.value = ''
    error.value = ''
}
const usernameRequest = new AbortController()
async function loadUsername() {
    if (
        !row?.dynamic ||
        resource.value ||
        !selected.value ||
        loadingUsername.value
    )
        return
    loadingUsername.value = true
    usernameError.value = ''
    try {
        const username = await fetchEditUsername(row, usernameRequest.signal)
        if (usernameRequest.signal.aborted) return
        savedUsername.value = username
        connection.username = username
    } catch (reason) {
        if (!usernameRequest.signal.aborted)
            usernameError.value =
                '读取数据库账号失败。' + connectionError(reason)
    } finally {
        loadingUsername.value = false
    }
}
onMounted(loadUsername)
onBeforeUnmount(() => {
    usernameRequest.abort()
    resetProbe()
    connection.password = ''
})

async function probe() {
    if (!ready.value || testing.value || saving.value) return
    const current = (request = new AbortController())
    testing.value = true
    result.value = ''
    error.value = ''
    try {
        if (resource.value) {
            await testResource(
                current.signal,
                row,
                row && !changed.value ? undefined : resourcePayload()
            )
            if (current.signal.aborted) return
            failed.value = false
            result.value = '连接成功，' + resource.value.success + '。'
            return
        }
        const count =
            row && !changed.value
                ? (await fetchMetadata(row.id, current.signal)).length
                : await testConnection(payload(), current.signal, row)
        if (current.signal.aborted) return
        failed.value = false
        result.value =
            isMySql.value && connection.database.trim() && count === 0
                ? '连接成功，但未找到指定数据库，请核对库名和访问权限。'
                : '连接成功，可访问 ' + count + ' 个库或模式。'
    } catch (e) {
        if (current.signal.aborted) return
        failed.value = true
        result.value = connectionError(e, connection.connector)
    } finally {
        if (!current.signal.aborted) testing.value = false
    }
}
async function save() {
    if (!valid.value || saving.value) return
    saving.value = true
    error.value = ''
    result.value = ''
    try {
        const binding = resource.value
            ? {
                  resource: {
                      ...resourcePayload(),
                      ...(baseOnly.value && connection.connector === 'rest-api'
                          ? { baseOnly: true }
                          : {}),
                  },
              }
            : { connection: payload() }
        const saved = row
            ? await updateSource(
                  row,
                  name.value.trim(),
                  purpose.value.trim(),
                  changed.value ? binding : undefined
              )
            : await createSource(
                  name.value.trim(),
                  purpose.value.trim(),
                  binding
              )
        emit('saved', saved)
    } catch (e) {
        error.value = connectionError(e, connection.connector)
    } finally {
        saving.value = false
    }
}
</script>
<style scoped>
.ont-field-help {
    margin: 0 0 12px;
}
.ont-source-endpoint {
    display: grid;
    grid-template-columns: minmax(0, 1fr) 120px;
    gap: 16px;
}
@media (max-width: 480px) {
    .ont-source-endpoint {
        grid-template-columns: minmax(0, 1fr) 86px;
        gap: 10px;
    }
}
.ont-source-test {
    display: flex;
    flex-wrap: wrap;
    align-items: center;
    gap: 12px;
    margin: 8px 0 18px;
    color: var(--el-color-success);
}
.ont-source-test .failed {
    color: var(--el-color-danger);
}
</style>
