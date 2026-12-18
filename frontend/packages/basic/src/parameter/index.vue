<template>
    <ont-list-page
        title="系统参数"
        description="修改后立即生效。已有数据保持不变，新的操作按生效值校验。"
        :loading="loading"
        :error="error"
        @retry="load">
        <template #actions>
            <el-button
                :loading="loading"
                @click="load">
                <template #icon><ont-icon name="lucide:refresh-cw" /></template>
                刷新参数
            </el-button>
        </template>
        <ont-data-table
            :data="parameters"
            empty-text="暂无可用参数">
            <parameter-column
                label="参数名称"
                prop="name"
                min-width="190" />
            <parameter-column
                label="生效值"
                width="90">
                <template #default="{ row }">
                    <el-tag
                        disable-transitions
                        :type="
                            row.value === row.defaultValue ? 'info' : 'primary'
                        ">
                        {{ row.value }}
                    </el-tag>
                </template>
            </parameter-column>
            <parameter-column
                label="默认值"
                prop="defaultValue"
                width="90" />
            <parameter-column
                label="允许范围"
                width="110">
                <template #default="{ row }">
                    {{ row.minimum }} – {{ row.maximum }}
                </template>
            </parameter-column>
            <parameter-column
                label="生效说明"
                prop="description"
                min-width="240" />
            <ont-record-columns />
            <parameter-column
                v-if="canOperate(parameterPath, 'update')"
                label="操作"
                width="94">
                <template #default="{ row }">
                    <el-button
                        link
                        type="primary"
                        @click="editing = row">
                        <template #icon>
                            <ont-icon name="lucide:square-pen" />
                        </template>
                        编辑
                    </el-button>
                </template>
            </parameter-column>
        </ont-data-table>
        <template #overlays>
            <parameter-editor
                v-if="editing && canOperate(parameterPath, 'update')"
                :parameter="editing"
                @close="editing = null"
                @saved="handleSaved" />
        </template>
    </ont-list-page>
</template>
<script lang="ts" setup>
import { ref, onMounted } from 'vue'
import { ElButton, ElTableColumn, ElTag, ElMessage } from 'element-plus'
import {
    OntIcon,
    OntListPage,
    OntDataTable,
    OntRecordColumns,
    usePermissions,
} from '@ontoaxis/ui'
import { failureMessage } from '@ontoaxis/web'
import { fetchParameters, parameterPath, type SystemParameter } from './api'
import ParameterEditor from './edit.vue'

defineOptions({ name: 'OntParametersPage' })
const ParameterColumn = ElTableColumn<SystemParameter>
const { canOperate } = usePermissions()
const parameters = ref<SystemParameter[]>([])
const editing = ref<SystemParameter | null>(null)
const loading = ref(false)
const error = ref('')
async function load() {
    if (loading.value) return
    loading.value = true
    error.value = ''
    try {
        parameters.value = await fetchParameters()
    } catch (e) {
        parameters.value = []
        error.value = failureMessage(e)
    } finally {
        loading.value = false
    }
}
function handleSaved(parameter: SystemParameter) {
    editing.value = null
    parameters.value = parameters.value.map((row) =>
        row.id === parameter.id ? parameter : row
    )
    ElMessage.success(`${parameter.name}已生效，当前值为 ${parameter.value}`)
}
onMounted(load)
</script>
