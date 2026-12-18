<template>
    <ont-list-page
        title="LLM 提供商"
        description="注册使用 OpenAI 兼容接口的提供商。统一维护各应用可用的模型和连接凭据，调用权限单独授权。"
        :loading="loading"
        :error="error"
        @retry="load">
        <template #actions>
            <el-button
                :loading="loading"
                @click="load">
                <template #icon><ont-icon name="lucide:refresh-cw" /></template>
                刷新
            </el-button>
            <el-button
                v-if="allowed('create')"
                type="primary"
                :disabled="loading"
                @click="edit()">
                <template #icon><ont-icon name="lucide:plus" /></template>
                注册提供商
            </el-button>
        </template>
        <ont-data-table
            :data="rows"
            empty-text="尚未注册 LLM 提供商">
            <provider-column
                label="提供商"
                prop="name"
                min-width="150" />
            <provider-column
                label="接口地址"
                prop="endpoint"
                show-overflow-tooltip
                min-width="220" />
            <provider-column
                label="API Key"
                width="110">
                <template #default="{ row }">
                    {{ row.keyConfigured ? '已配置' : '未配置' }}
                </template>
            </provider-column>
            <provider-column
                label="模型"
                show-overflow-tooltip
                min-width="180">
                <template #default="{ row }">
                    {{ row.models.join('、') }}
                </template>
            </provider-column>
            <provider-column
                label="状态"
                width="90">
                <template #default="{ row }">
                    <el-tag :type="row.enabled ? 'success' : 'info'">
                        {{ row.enabled ? '启用' : '停用' }}
                    </el-tag>
                </template>
            </provider-column>
            <ont-record-columns />
            <provider-column
                v-if="allowed('update') || allowed('delete')"
                label="操作"
                width="244"
                fixed="right">
                <template #default="{ row }">
                    <el-button
                        v-if="allowed('update')"
                        link
                        type="primary"
                        :disabled="busy"
                        @click="edit(row)">
                        <template #icon>
                            <ont-icon name="lucide:square-pen" />
                        </template>
                        编辑
                    </el-button>
                    <el-button
                        v-if="allowed('update')"
                        link
                        type="primary"
                        :loading="testing === row.id"
                        :disabled="busy"
                        @click="test(row)">
                        <template #icon>
                            <ont-icon name="lucide:plug" />
                        </template>
                        测试连接
                    </el-button>
                    <el-button
                        v-if="allowed('delete')"
                        link
                        type="danger"
                        :disabled="busy || row.enabled"
                        :title="
                            row.enabled
                                ? '请先在编辑中停用提供商'
                                : '删除提供商'
                        "
                        @click="removing = row">
                        <template #icon>
                            <ont-icon name="lucide:trash" />
                        </template>
                        删除
                    </el-button>
                </template>
            </provider-column>
        </ont-data-table>
        <template #overlays>
            <provider-dialog
                v-if="editing && allowed(current ? 'update' : 'create')"
                :current="current"
                @close="closeEditor"
                @saved="saved" />
            <ont-confirm-dialog
                v-if="removing && allowed('delete')"
                title="删除提供商"
                :message="
                    '删除「' +
                    removing.name +
                    '」后，所有引用该提供商的功能都将无法继续调用它。'
                "
                confirm-text="删除"
                confirm-icon="lucide:trash"
                :busy="busy"
                @close="removing = undefined"
                @confirm="remove" />
        </template>
    </ont-list-page>
</template>
<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { ElButton, ElMessage, ElTableColumn, ElTag } from 'element-plus'
import {
    OntIcon,
    OntListPage,
    OntDataTable,
    OntRecordColumns,
    OntConfirmDialog,
    usePermissions,
} from '@ontoaxis/ui'
import ProviderDialog from './provider-dialog.vue'
import { failureMessage, HttpError } from '@ontoaxis/web'
import { providerPath, providers, providerAction, type Provider } from './api'

const ProviderColumn = ElTableColumn<Provider>
const { canOperate } = usePermissions()
const allowed = (action: string) => canOperate(providerPath, action)
const rows = ref<Provider[]>([])
const editing = ref(false)
const loading = ref(false),
    busy = ref(false),
    testing = ref('')
const error = ref('')
const current = ref<Provider>(),
    removing = ref<Provider>()
const lifetime = new AbortController()
onBeforeUnmount(() => lifetime.abort())
onMounted(load)
async function load() {
    if (loading.value) return
    loading.value = true
    error.value = ''
    try {
        rows.value = await providers(lifetime.signal)
    } catch (e) {
        error.value = failureMessage(e)
    } finally {
        loading.value = false
    }
}
function edit(row?: Provider) {
    current.value = row
    editing.value = true
}
function closeEditor() {
    editing.value = false
    current.value = undefined
}
function saved() {
    closeEditor()
    ElMessage.success('已保存提供商')
    void load()
}
async function test(row: Provider) {
    if (busy.value) return
    busy.value = true
    testing.value = row.id
    try {
        await providerAction(row, 'test')
        ElMessage.success(row.models[0] + ' 连接成功')
    } catch (e) {
        ElMessage.error(
            e instanceof HttpError && e.status === 502
                ? '连接测试失败，请检查模型、接口地址和凭据。'
                : failureMessage(e)
        )
    } finally {
        busy.value = false
        testing.value = ''
    }
}
async function remove() {
    if (!removing.value || busy.value) return
    busy.value = true
    try {
        await providerAction(removing.value, 'delete')
        removing.value = undefined
        ElMessage.success('已删除提供商')
        await load()
    } catch (e) {
        ElMessage.error(failureMessage(e))
    } finally {
        busy.value = false
    }
}
</script>
