<template>
    <ont-management-dialog
        :title="current ? '编辑提供商' : '注册提供商'"
        :description="
            current
                ? '修改后，已引用该提供商的业务模块需要重新确认模型配置。'
                : '使用 OpenAI 兼容接口。API Key 加密保存，保存后不会回显。'
        "
        :busy="saving"
        :save-disabled="!valid || discovering"
        :save-text="current ? '保存' : '注册'"
        width="min(94vw,680px)"
        @save="save"
        @close="emit('close')">
        <el-form
            label-position="top"
            :disabled="saving"
            @submit.prevent>
            <el-form-item label="配置方式">
                <el-radio-group
                    :model-value="mode"
                    aria-label="配置方式"
                    @change="switchMode">
                    <el-radio-button value="preset">预设服务商</el-radio-button>
                    <el-radio-button value="custom">
                        自定义服务商
                    </el-radio-button>
                </el-radio-group>
            </el-form-item>
            <div class="ont-form-grid">
                <el-form-item
                    v-if="mode === 'preset'"
                    label="服务商"
                    required>
                    <el-select
                        v-model="presetId"
                        filterable
                        placeholder="选择预设服务商"
                        aria-label="服务商"
                        :loading="loading"
                        @change="selectPreset">
                        <el-option
                            v-for="item in choices"
                            :key="item.id"
                            :label="item.name"
                            :value="item.id" />
                    </el-select>
                    <span
                        v-if="!choices.length && !loading"
                        class="ont-field-help">
                        暂无预设，请切换到自定义服务商。
                    </span>
                </el-form-item>
                <el-form-item
                    label="提供商名称"
                    required>
                    <el-input
                        v-model="name"
                        maxlength="80"
                        placeholder="填写设计器中显示的名称" />
                </el-form-item>
                <el-form-item
                    v-if="mode === 'custom'"
                    label="服务地址"
                    required>
                    <el-input
                        v-model.trim="endpoint"
                        maxlength="1024"
                        placeholder="http://localhost:11434"
                        autocomplete="off" />
                </el-form-item>
            </div>
            <div
                v-if="mode === 'custom'"
                class="hint">
                支持公网 HTTPS 地址或后端本机的 Ollama。可填写服务根地址、/v1
                或完整的 /chat/completions 地址。
            </div>
            <div
                v-else-if="endpoint"
                class="hint">
                {{ endpoint }}
            </div>
            <el-form-item label="API Key">
                <el-input
                    v-model="apiKey"
                    type="password"
                    autocomplete="new-password"
                    :maxlength="4096"
                    :disabled="clearKey"
                    :placeholder="
                        current?.keyConfigured
                            ? '已配置，留空保留原密钥'
                            : '无需认证的服务可留空'
                    " />
                <el-checkbox
                    v-if="current?.keyConfigured"
                    v-model="clearKey"
                    @change="apiKey = ''">
                    清除已保存的密钥
                </el-checkbox>
                <span
                    v-if="missingKey"
                    class="ont-field-help">
                    服务地址已变更，请重新填写 API Key 或勾选清除。
                </span>
                <span
                    v-if="!keyValid"
                    class="ont-field-help">
                    API Key 不能包含空格或非英文符号。
                </span>
            </el-form-item>
            <el-form-item
                label="模型"
                required>
                <div class="model-line">
                    <el-select
                        v-model="models"
                        multiple
                        filterable
                        allow-create
                        default-first-option
                        :reserve-keyword="false"
                        :multiple-limit="20"
                        aria-label="模型"
                        placeholder="选择模型，或输入模型标识后按回车">
                        <el-option
                            v-for="model in options"
                            :key="model"
                            :label="model"
                            :value="model" />
                    </el-select>
                    <el-button
                        :disabled="!connectionReady"
                        :loading="discovering"
                        @click="loadModels">
                        <template #icon>
                            <ont-icon name="lucide:refresh-cw" />
                        </template>
                        获取模型
                    </el-button>
                </div>
                <span class="ont-field-help">
                    {{
                        directoryNote ||
                        '最多选择 20 个。测试连接时调用第一个模型。'
                    }}
                </span>
                <span
                    v-if="models.length && !validModels"
                    class="ont-field-help">
                    模型标识最长 128 个字符，支持英文、数字和 _ . / : @ + -
                </span>
            </el-form-item>
            <el-form-item label="启用">
                <el-switch
                    v-model="enabled"
                    aria-label="启用" />
            </el-form-item>
            <el-alert
                v-if="error"
                type="error"
                :title="error"
                :closable="false" />
        </el-form>
    </ont-management-dialog>
</template>
<script setup lang="ts">
import { computed, ref, onBeforeUnmount, onMounted, watch } from 'vue'
import {
    ElAlert,
    ElButton,
    ElCheckbox,
    ElForm,
    ElFormItem,
    ElInput,
    ElOption,
    ElRadioButton,
    ElRadioGroup,
    ElSelect,
    ElSwitch,
} from 'element-plus'
import { OntManagementDialog, OntIcon } from '@ontoaxis/ui'
import { failureMessage, HttpError } from '@ontoaxis/web'
import {
    discover,
    presets,
    saveProvider,
    type Provider,
    type Preset,
} from './api'

const { current } = defineProps<{ current?: Provider }>()
const emit = defineEmits<{ saved: []; close: [] }>()
const lifetime = new AbortController()
const loading = ref(true)
const saving = ref(false)
const error = ref('')
const mode = ref(current && !current.preset ? 'custom' : 'preset')
const choices = ref<Preset[]>([])
const presetId = ref(current?.preset ?? '')
const selected = computed(() =>
    choices.value.find((p) => p.id === presetId.value)
)
const name = ref(current?.name ?? '')
const endpoint = ref(current?.endpoint ?? '')
const apiKey = ref('')
const clearKey = ref(false)
const enabled = ref(current?.enabled ?? true)
const models = ref([...(current?.models ?? [])])
const directory = ref<string[]>([])
const discovering = ref(false)
const directoryNote = ref('')
const options = computed(() => [
    ...new Set([
        ...(selected.value?.models ?? []),
        ...directory.value,
        ...models.value,
    ]),
])
const missingKey = computed(
    () =>
        !!current?.keyConfigured &&
        endpoint.value !== current.endpoint &&
        !clearKey.value &&
        !apiKey.value
)
const keyValid = computed(() => /^[!-~]*$/.test(apiKey.value))
const connectionReady = computed(
    () =>
        !!endpoint.value &&
        !missingKey.value &&
        keyValid.value &&
        (mode.value === 'custom' || selected.value?.endpoint === endpoint.value)
)
const validModels = computed(
    () =>
        models.value.length > 0 &&
        models.value.length <= 20 &&
        models.value.every((m) => /^[a-zA-Z0-9_./:@+-]{1,128}$/.test(m))
)
const valid = computed(
    () => connectionReady.value && !!name.value.trim() && validModels.value
)

onMounted(async () => {
    try {
        choices.value = await presets(lifetime.signal)
    } catch {
        error.value = '预设服务商加载失败，可以手动配置地址。'
    } finally {
        loading.value = false
        if (
            mode.value === 'preset' &&
            (!choices.value.length ||
                (current && selected.value?.endpoint !== endpoint.value))
        ) {
            mode.value = 'custom'
            presetId.value = ''
        }
    }
})

function switchMode(value: unknown) {
    mode.value = String(value)
    presetId.value = ''
    selectPreset()
}
function selectPreset() {
    const preset = selected.value
    name.value = preset?.name ?? current?.name ?? ''
    endpoint.value = preset?.endpoint ?? ''
    models.value = []
    apiKey.value = ''
    clearKey.value = false
    error.value = ''
}

let request: AbortController | undefined
watch([endpoint, apiKey, clearKey], () => {
    request?.abort()
    request = undefined
    discovering.value = false
    directory.value = []
    directoryNote.value = ''
    error.value = ''
})
function connection() {
    return {
        endpoint: endpoint.value,
        apiKey: apiKey.value || undefined,
        clearApiKey: clearKey.value,
        version: current?.version ?? 0,
    }
}

async function loadModels() {
    if (!connectionReady.value || discovering.value) return
    const pending = new AbortController()
    directory.value = []
    directoryNote.value = ''
    request = pending
    discovering.value = true
    try {
        const items = await discover(connection(), pending.signal, current?.id)
        if (pending.signal.aborted) return
        directory.value = items
        directoryNote.value = items.length
            ? '已获取 ' + items.length + ' 个模型，可在列表中多选或手动输入。'
            : '未找到可用模型，可手动输入标识。'
    } catch (e) {
        if (!pending.signal.aborted)
            directoryNote.value =
                e instanceof HttpError && e.status === 422
                    ? '请检查接口地址和密钥，也可手动输入模型。'
                    : '未能获取模型，请检查连接和密钥，或手动输入模型。'
    } finally {
        if (request === pending) discovering.value = false
    }
}

async function save() {
    if (saving.value || discovering.value || !valid.value) return
    saving.value = true
    error.value = ''
    try {
        await saveProvider(
            {
                ...connection(),
                preset: presetId.value || undefined,
                name: name.value.trim(),
                models: models.value,
                enabled: enabled.value,
            },
            current?.id
        )
        emit('saved')
    } catch (e) {
        if (e instanceof HttpError && e.status === 422)
            error.value =
                '请检查服务地址、模板和密钥。公网仅支持 HTTPS，本机 Ollama 默认端口为 11434。'
        else if (e instanceof HttpError && e.status === 503)
            error.value = '无法保存，请检查凭据加密服务和存储配置。'
        else error.value = failureMessage(e)
    } finally {
        saving.value = false
    }
}
onBeforeUnmount(() => {
    lifetime.abort()
    request?.abort()
    apiKey.value = ''
})
</script>
<style scoped>
.model-line {
    display: flex;
    align-items: center;
    width: 100%;
    gap: 10px;
}
.model-line .el-select {
    min-width: 0;
    flex: 1;
}
.hint {
    color: var(--el-text-color-secondary);
    font-size: 12px;
    line-height: 1.6;
    overflow-wrap: anywhere;
    margin: -10px 0 15px;
}
.el-alert {
    margin-bottom: 12px;
}
.el-form-item:last-of-type {
    margin-bottom: 0;
}
</style>
