<template>
    <ont-management-dialog
        :title="machine ? (row ? '编辑应用' : '登记应用') : '创建个人令牌'"
        :description="
            machine
                ? '请选择已开通服务账号且关闭用户登录的机密客户端。保存后需重新获取 JWT。'
                : '有效期为 1 至 30 天。请只选择脚本需要的访问范围。'
        "
        :busy="saving"
        :save-text="machine ? '保存应用' : '创建令牌'"
        :save-disabled="!valid"
        @close="emit('close')"
        @save="save">
        <el-alert
            v-if="error"
            :title="error"
            type="error"
            :closable="false"
            show-icon />
        <el-form
            label-position="top"
            @submit.prevent="save">
            <el-form-item
                label="名称"
                required>
                <el-input
                    v-model.trim="name"
                    maxlength="80"
                    placeholder="如每日同步" />
            </el-form-item>
            <template v-if="machine">
                <el-form-item
                    label="Keycloak 客户端标识"
                    required>
                    <template #label>
                        <ont-form-label
                            label="Keycloak 客户端标识"
                            description="从当前 Keycloak 领域搜索尚未登记的机密客户端。请先启用服务账号并关闭用户登录。登记后不可更换 Client ID。" />
                    </template>
                    <el-input
                        v-if="row"
                        :model-value="clientId"
                        disabled />
                    <machine-client-select
                        v-else
                        v-model="clientId" />
                </el-form-item>
                <el-form-item
                    label="用途"
                    required>
                    <el-input
                        v-model.trim="purpose"
                        maxlength="300"
                        placeholder="说明调用场景" />
                </el-form-item>
                <el-form-item
                    label="负责人"
                    required>
                    <template #label>
                        <ont-form-label
                            label="负责人"
                            description="从 Keycloak 用户目录选择已启用的用户，可按姓名或用户名搜索。" />
                    </template>
                    <el-select
                        v-model="ownerSubject"
                        filterable
                        remote
                        :remote-method="search"
                        :loading="searching"
                        placeholder="按姓名或用户名搜索">
                        <el-option
                            v-for="owner in owners"
                            :key="owner.id"
                            :label="owner.label"
                            :value="owner.id" />
                    </el-select>
                </el-form-item>
                <el-form-item
                    label="业务角色"
                    required>
                    <template #label>
                        <ont-form-label
                            label="业务角色"
                            description="来自本枢已启用的普通角色。请在角色管理的「授权 → 菜单与操作」中授予字典管理或操作类型的读取权限。" />
                    </template>
                    <el-select
                        v-model="roleId"
                        placeholder="选择普通业务角色"
                        filterable
                        :loading="loading"
                        no-data-text="暂无已启用的普通业务角色"
                        @change="selectRole">
                        <el-option
                            v-for="role in roles"
                            :key="role.id"
                            :label="
                                role.disabledReason
                                    ? role.name +
                                      '（' +
                                      role.disabledReason +
                                      '）'
                                    : role.name
                            "
                            :title="role.disabledReason ?? undefined"
                            :disabled="
                                !!role.disabledReason || !role.scopes.length
                            "
                            :value="role.id" />
                    </el-select>
                </el-form-item>
            </template>
            <el-form-item
                v-else
                label="有效天数"
                required>
                <el-input-number
                    v-model="days"
                    :min="1"
                    :max="30"
                    step-strictly
                    controls-position="right" />
            </el-form-item>
            <el-form-item
                label="访问范围"
                required>
                <template
                    v-if="machine"
                    #label>
                    <ont-form-label
                        label="访问范围"
                        description="仅列出业务角色和当前账号都能授予的外部读取权限。选择角色时默认全选，可取消不需要的权限，至少保留一项。" />
                </template>
                <el-checkbox-group
                    v-if="options.length"
                    v-model="scopes">
                    <el-checkbox
                        v-for="scope in options"
                        :key="scope.code"
                        :value="scope.code">
                        {{ scope.name }}
                    </el-checkbox>
                </el-checkbox-group>
                <el-text
                    v-else
                    type="info">
                    {{
                        loading
                            ? '正在读取范围…'
                            : machine
                              ? '请先选择具有外部读取权限的业务角色'
                              : '当前没有可申请的外部访问范围'
                    }}
                </el-text>
            </el-form-item>
        </el-form>
        <ont-record-details
            v-if="row?.audit"
            :record="row" />
    </ont-management-dialog>
</template>
<script lang="ts" setup>
import { ref, computed, onMounted } from 'vue'
import {
    ElAlert,
    ElCheckbox,
    ElCheckboxGroup,
    ElForm,
    ElFormItem,
    ElInput,
    ElInputNumber,
    ElOption,
    ElSelect,
    ElText,
} from 'element-plus'
import MachineClientSelect from './machine-client-select.vue'
import {
    OntRecordDetails,
    OntFormLabel,
    OntManagementDialog,
} from '@ontoaxis/ui'
import { failureMessage, getIdentityOptionLabel } from '@ontoaxis/web'
import {
    fetchOwners,
    fetchRoles,
    fetchScopes,
    createToken,
    saveMachine,
    type Credential,
    type CredentialScope,
    type MachineRole,
} from './api'
const { machine, row } = defineProps<{ machine: boolean; row?: Credential }>()
const emit = defineEmits<{ close: []; saved: [token: string] }>()
const name = ref(row?.name ?? ''),
    days = ref(7),
    scopes = ref<string[]>([]),
    clientId = ref(row?.clientId ?? ''),
    purpose = ref(row?.purpose ?? ''),
    roleId = ref(''),
    ownerSubject = ref(row?.ownerSubject ?? '')
const selectedOwner = ref(
    row ? { id: row.ownerSubject, label: row.ownerName } : undefined
)
const matches = ref<{ id: string; label: string }[]>([])
const owners = computed(() =>
    selectedOwner.value
        ? [
              selectedOwner.value,
              ...matches.value.filter(
                  (owner) => owner.id !== selectedOwner.value?.id
              ),
          ]
        : matches.value
)
const roles = ref<MachineRole[]>([]),
    personal = ref<CredentialScope[]>([])
const options = computed(() =>
    machine
        ? (roles.value.find((role) => role.id === roleId.value)?.scopes ?? [])
        : personal.value
)
function selectRole() {
    scopes.value = options.value.map((scope) => scope.code)
}
const loading = ref(true),
    saving = ref(false),
    searching = ref(false),
    error = ref('')
const valid = computed(
    () =>
        !loading.value &&
        !!name.value &&
        scopes.value.every((code) =>
            options.value.some((scope) => scope.code === code)
        ) &&
        scopes.value.length > 0 &&
        (machine
            ? !!(
                  roleId.value &&
                  ownerSubject.value &&
                  purpose.value &&
                  clientId.value
              )
            : Number.isInteger(days.value) &&
              days.value >= 1 &&
              days.value <= 30)
)
let queryId = 0
async function search(query: string) {
    const id = ++queryId
    selectedOwner.value = owners.value.find(
        (owner) => owner.id === ownerSubject.value
    )
    searching.value = true
    try {
        const data = await fetchOwners(query)
        if (id === queryId)
            matches.value = data.map((user) => ({
                id: user.id,
                label: getIdentityOptionLabel(user),
            }))
    } catch (e) {
        if (id === queryId) {
            matches.value = []
            error.value = failureMessage(e)
        }
    } finally {
        if (id === queryId) searching.value = false
    }
}
onMounted(async () => {
    try {
        if (!machine) {
            personal.value = await fetchScopes()
            return
        }
        roles.value = await fetchRoles()
        if (row) {
            roleId.value =
                roles.value.find(
                    (role) =>
                        role.id === row.roleId &&
                        !role.disabledReason &&
                        role.scopes.length
                )?.id ?? ''
            scopes.value = options.value
                .filter((scope) => row.scopes.includes(scope.code))
                .map((scope) => scope.code)
            if (scopes.value.length !== row.scopes.length)
                error.value = '原角色或部分权限已失效，请重新确认访问范围。'
        }
    } catch (e) {
        error.value = failureMessage(e)
    } finally {
        loading.value = false
    }
})
async function save() {
    if (!valid.value || saving.value) return
    saving.value = true
    error.value = ''
    try {
        if (machine) {
            await saveMachine(row?.id, {
                name: name.value,
                clientId: clientId.value,
                roleId: roleId.value,
                purpose: purpose.value,
                ownerSubject: ownerSubject.value,
                scopes: scopes.value,
                version: row?.version,
            })
            emit('saved', '')
        } else {
            emit(
                'saved',
                await createToken({
                    name: name.value,
                    days: days.value,
                    scopes: scopes.value,
                })
            )
        }
    } catch (e) {
        error.value = failureMessage(e)
    } finally {
        saving.value = false
    }
}
</script>
