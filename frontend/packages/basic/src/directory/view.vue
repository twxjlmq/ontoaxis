<template>
    <ont-management-dialog
        title="用户详情"
        description="身份和组织由 Keycloak 维护。暂停访问只影响本枢。"
        :busy="busy"
        @close="$emit('close')">
        <el-alert
            v-if="error"
            :title="error"
            type="error"
            :closable="false" />
        <el-descriptions
            v-if="detail"
            :column="1"
            border>
            <el-descriptions-item label="用户">
                {{ getIdentityOptionLabel(detail.user) }}
            </el-descriptions-item>
            <el-descriptions-item label="身份来源">
                {{ detail.issuer }}
            </el-descriptions-item>
            <el-descriptions-item label="身份标识">
                {{ detail.user.id }}
            </el-descriptions-item>
            <el-descriptions-item label="直属群组">
                {{
                    detail.departments.map((group) => group.path).join('、') ||
                    '无'
                }}
            </el-descriptions-item>
            <el-descriptions-item label="Keycloak 状态">
                {{ detail.user.enabled ? '启用' : '停用' }}
            </el-descriptions-item>
            <el-descriptions-item label="本地访问">
                <el-tag :type="detail.suspended ? 'danger' : 'success'">
                    {{ detail.suspended ? '已暂停' : '未暂停' }}
                </el-tag>
            </el-descriptions-item>
            <el-descriptions-item label="生效角色">
                <div
                    v-for="label in sources"
                    :key="label">
                    {{ label }}
                </div>
                <span v-if="!sources.length">无</span>
            </el-descriptions-item>
        </el-descriptions>
        <ont-record-details
            v-if="detail?.user.audit"
            :record="detail.user" />
        <template #footer>
            <el-button
                :loading="busy"
                @click="load">
                <template #icon><ont-icon name="lucide:refresh-cw" /></template>
                刷新
            </el-button>
            <el-button
                v-if="
                    detail &&
                    administrator &&
                    canOperate('/system/directory', 'update')
                "
                :disabled="busy"
                :type="detail.suspended ? 'primary' : 'danger'"
                @click="confirming = true">
                <template #icon>
                    <ont-icon
                        :name="
                            detail.suspended
                                ? 'lucide:shield-check'
                                : 'lucide:shield-ban'
                        " />
                </template>
                {{ action }}
            </el-button>
        </template>
    </ont-management-dialog>
    <ont-confirm-dialog
        v-if="confirming && detail"
        :title="action"
        :message="`确定对“${getIdentityOptionLabel(detail.user)}”执行${action}？该操作不修改 Keycloak 账号。`"
        :confirm-text="action"
        :confirm-icon="
            detail.suspended ? 'lucide:shield-check' : 'lucide:shield-ban'
        "
        @confirm="save"
        @close="confirming = false" />
</template>
<script lang="ts" setup>
import { computed, ref, onMounted } from 'vue'
import {
    ElAlert,
    ElButton,
    ElDescriptions,
    ElDescriptionsItem,
    ElMessage,
    ElTag,
} from 'element-plus'
import {
    OntRecordDetails,
    OntConfirmDialog,
    OntManagementDialog,
    OntIcon,
    usePermissions,
} from '@ontoaxis/ui'
import { failureMessage, getIdentityOptionLabel } from '@ontoaxis/web'
import { fetchDetail, changeAccess, type Detail } from './api'
const props = defineProps<{ subject: string; administrator: boolean }>()
const emit = defineEmits<{ close: []; changed: [] }>()
const { canOperate } = usePermissions()
const detail = ref<Detail>(),
    busy = ref(false),
    confirming = ref(false),
    error = ref('')
const action = computed(() =>
    detail.value?.suspended ? '恢复访问' : '暂停访问'
)
const sources = computed(() => {
    const labels = new Set<string>(),
        data = detail.value
    if (data)
        for (const grant of data.grants) {
            if (grant.direct) labels.add(grant.name + ' · 直接分配')
            if (grant.groupId)
                labels.add(
                    grant.name +
                        ' · ' +
                        (data.departments.find((d) => d.id === grant.groupId)
                            ?.path ?? '群组映射')
                )
        }
    return [...labels]
})
async function load() {
    busy.value = true
    error.value = ''
    detail.value = undefined
    try {
        detail.value = await fetchDetail(props.subject)
    } catch (e) {
        error.value = failureMessage(e)
    } finally {
        busy.value = false
    }
}
async function save() {
    if (!detail.value || busy.value) return
    confirming.value = false
    busy.value = true
    try {
        await changeAccess(detail.value)
        emit('changed')
        ElMessage.success('本地访问状态已更新')
        await load()
    } catch (e) {
        error.value = failureMessage(e)
    } finally {
        busy.value = false
    }
}
onMounted(load)
</script>
