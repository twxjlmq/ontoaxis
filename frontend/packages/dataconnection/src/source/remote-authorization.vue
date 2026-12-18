<template>
    <el-form-item
        label="授权方式"
        required>
        <el-select
            v-model="type"
            aria-label="授权方式"
            @change="reset">
            <el-option
                v-for="(label, id) in choices"
                :key="id"
                :value="id"
                :label="label" />
        </el-select>
    </el-form-item>
    <div
        v-if="canKeep"
        class="ont-auth-status">
        <span>
            {{
                replace
                    ? '保存时将替换原授权。'
                    : '沿用已保存的授权，凭据不会回显。'
            }}
        </span>
        <el-button
            link
            type="primary"
            @click="toggle">
            {{ replace ? '沿用原授权' : '更换凭据' }}
        </el-button>
    </div>
    <p
        v-if="type === 'NONE' && saved !== 'NONE'"
        class="ont-field-help">
        保存后将移除已保存的授权。
    </p>
    <template v-if="!canKeep || replace">
        <p
            v-if="addressChanged && saved !== 'NONE' && type !== 'NONE'"
            class="ont-field-help">
            地址已变化，请为新地址重新填写授权信息。
        </p>
        <feishu-login
            v-if="type === 'FEISHU' && online"
            v-model="loginId"
            :source="source"
            :target="target" />
        <template v-else-if="type === 'BASIC' || type === 'OAUTH2'">
            <el-form-item
                v-if="type === 'OAUTH2'"
                label="令牌地址"
                required>
                <el-input
                    v-model="tokenUrl"
                    placeholder="https://…/oauth/token"
                    maxlength="1024"
                    autocomplete="off" />
            </el-form-item>
            <div class="ont-form-grid">
                <el-form-item
                    :label="type === 'BASIC' ? '用户名' : '客户端 ID'"
                    required>
                    <el-input
                        v-model="principal"
                        maxlength="256"
                        autocomplete="off" />
                </el-form-item>
                <el-form-item
                    :label="type === 'BASIC' ? '密码' : '客户端密钥'"
                    required>
                    <el-input
                        v-model="secret"
                        type="password"
                        show-password
                        autocomplete="new-password"
                        maxlength="8192" />
                </el-form-item>
            </div>
            <el-form-item
                v-if="type === 'OAUTH2'"
                label="授权范围">
                <el-input
                    v-model="scope"
                    placeholder="可选，多个 scope 用空格分隔"
                    maxlength="512" />
            </el-form-item>
            <p
                v-if="type === 'OAUTH2'"
                class="ont-field-help">
                令牌端点须允许 client_secret_basic，并返回 Bearer 令牌。
            </p>
        </template>
        <el-form-item
            v-else-if="type === 'BEARER'"
            label="访问令牌"
            required>
            <el-input
                v-model="secret"
                type="password"
                show-password
                autocomplete="new-password"
                placeholder="只填写令牌，无需 Bearer 前缀"
                maxlength="8192" />
        </el-form-item>
        <template v-else-if="type === 'API_KEY' || type === 'CUSTOM'">
            <div
                v-for="(item, i) in headers"
                :key="item.id"
                class="ont-auth-header">
                <el-form-item
                    required
                    label="请求头名称">
                    <el-input
                        v-model="item.name"
                        :aria-label="'请求头名称 ' + (i + 1)"
                        placeholder="如 X-API-Key"
                        autocomplete="off"
                        maxlength="64" />
                </el-form-item>
                <el-form-item
                    required
                    :label="type === 'API_KEY' ? 'API Key' : '请求头值'">
                    <el-input
                        v-model="item.value"
                        :aria-label="'请求头值 ' + (i + 1)"
                        type="password"
                        show-password
                        autocomplete="new-password"
                        maxlength="8192"
                        placeholder="填写完整的请求头值" />
                </el-form-item>
                <el-button
                    v-if="headers.length > 1"
                    text
                    circle
                    type="danger"
                    :aria-label="'移除请求头 ' + (i + 1)"
                    @click="headers.splice(i, 1)">
                    <ont-icon name="lucide:trash" />
                </el-button>
            </div>
            <p
                v-if="headerError"
                role="alert"
                class="ont-header-error">
                {{ headerError }}
            </p>
            <el-button
                v-if="type === 'CUSTOM'"
                :disabled="headers.length >= 8"
                @click="add('')">
                <template #icon><ont-icon name="lucide:plus" /></template>
                添加请求头
            </el-button>
        </template>
    </template>
</template>
<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { ElButton, ElFormItem, ElInput, ElOption, ElSelect } from 'element-plus'
import { OntIcon } from '@ontoaxis/ui'
import FeishuLogin from './feishu-login.vue'
import { authLabels, type Source, type AuthType, type RemoteAuth } from './api'

const { saved, addressChanged, online, source, target } = defineProps<{
    online: boolean
    source: Source | null
    target: string
    saved: AuthType
    addressChanged: boolean
}>()
// undefined 沿用原授权，null 表示草稿未填完，NONE 明确移除。
const auth = defineModel<RemoteAuth | null | undefined>({ required: true })
const type = ref<AuthType>(saved)
const choices = computed(() =>
    Object.fromEntries(
        Object.entries(authLabels).filter(([key]) => key !== 'FEISHU' || online)
    )
)
const loginId = ref('')
const replace = ref(false)
const canKeep = computed(
    () => saved !== 'NONE' && type.value === saved && !addressChanged
)
const principal = ref(''),
    secret = ref(''),
    tokenUrl = ref(''),
    scope = ref('')
const headers = ref<{ id: number; name: string; value: string }[]>([])
let nextId = 0
function add(name: string) {
    headers.value.push({ id: nextId++, name, value: '' })
}
function reset() {
    loginId.value = ''
    replace.value = false
    principal.value = secret.value = tokenUrl.value = scope.value = ''
    headers.value = []
    if (type.value === 'CUSTOM' || type.value === 'API_KEY')
        add(type.value === 'API_KEY' ? 'X-API-Key' : '')
}
function toggle() {
    const editing = !replace.value
    reset()
    replace.value = editing
}
reset()
watch(() => addressChanged, reset)
const headerError = computed(() => {
    const names = new Set<string>()
    for (const row of headers.value) {
        const name = row.name.trim().toLowerCase()
        if (!name) continue
        if (names.has(name)) return '请求头名称不能重复'
        if (!/^[a-z][a-z0-9_-]*$/.test(name))
            return '请求头名称须以字母开头，只能使用字母、数字、短横线或下划线'
        if (
            /^(host|connection|cookie|content-length|transfer-encoding|forwarded|proxy-.*|x-forwarded-.*)$/.test(
                name
            )
        )
            return '该请求头由系统管理'
        names.add(name)
    }
    return ''
})
const draft = computed<RemoteAuth | null | undefined>(() => {
    const mode = type.value
    if (canKeep.value && !replace.value) return undefined
    if (mode === 'FEISHU')
        return online && loginId.value
            ? { type: mode, loginId: loginId.value }
            : null
    if (mode === 'NONE') return saved === 'NONE' ? undefined : { type: mode }
    if (mode === 'API_KEY' || mode === 'CUSTOM') {
        if (
            headerError.value ||
            !headers.value.length ||
            headers.value.some(
                (item) => !item.name.trim() || !item.value.trim()
            )
        )
            return null
        return {
            type: mode,
            headers: Object.fromEntries(
                headers.value.map((row) => [row.name.trim(), row.value])
            ),
        }
    }
    if (!secret.value.trim()) return null
    if (mode === 'BEARER') return { type: mode, secret: secret.value.trim() }
    if (!principal.value.trim()) return null
    const pair = {
        type: mode,
        principal: principal.value,
        secret: secret.value,
    }
    if (mode === 'BASIC') return pair
    if (!tokenUrl.value.trim()) return null
    return {
        ...pair,
        tokenUrl: tokenUrl.value.trim(),
        ...(scope.value.trim() ? { scope: scope.value.trim() } : {}),
    }
})
watch(
    draft,
    (value) => {
        auth.value = value
    },
    { immediate: true }
)
</script>
<style scoped>
.ont-auth-status {
    display: flex;
    flex-wrap: wrap;
    align-items: center;
    gap: 10px;
    margin-bottom: 12px;
    font-size: var(--el-font-size-base);
    color: var(--el-text-color-regular);
}
.ont-field-help,
.ont-header-error {
    margin: 0 0 12px;
}
.ont-header-error {
    color: var(--el-color-danger);
}
.ont-auth-header {
    display: grid;
    grid-template-columns: minmax(0, 1fr) minmax(0, 1fr) auto;
    gap: 0 10px;
    align-items: end;
}
.ont-auth-header > .el-button {
    margin-bottom: 20px;
}
@media (max-width: 480px) {
    .ont-auth-header {
        grid-template-columns: minmax(0, 1fr) auto;
    }
    .ont-auth-header > :first-child {
        grid-column: 1/-1;
    }
}
</style>
