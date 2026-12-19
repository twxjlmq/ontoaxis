<template>
    <section class="profile">
        <h1>个人中心</h1>
        <el-alert
            v-if="error"
            :title="error"
            type="error"
            :closable="false" />
        <el-card header="账号信息">
            <el-descriptions :column="1">
                <el-descriptions-item label="姓名 / 昵称">
                    {{ getIdentityDisplayName(currentUser) }}
                </el-descriptions-item>
                <el-descriptions-item label="用户名">
                    {{ currentUser.username }}
                </el-descriptions-item>
                <el-descriptions-item label="身份来源">
                    {{ profile?.issuer }}
                </el-descriptions-item>
                <el-descriptions-item label="身份标识">
                    {{ profile?.subject }}
                </el-descriptions-item>
            </el-descriptions>
            <el-button
                type="primary"
                plain
                @click="$router.push({ name: 'profile.tokens' })">
                <template #icon><ont-icon name="lucide:key-round" /></template>
                管理个人访问令牌
            </el-button>
            <el-button
                v-if="can('mcp:action:execute')"
                @click="$router.push({ name: 'profile.mcp' })">
                <template #icon>
                    <ont-icon name="lucide:shield-check" />
                </template>
                MCP 动作确认
            </el-button>
            <el-link
                v-if="accountUrl"
                :href="accountUrl"
                target="_blank"
                rel="noopener noreferrer"
                type="primary">
                在 Keycloak 管理密码和多因素认证
                <ont-icon
                    name="lucide:external-link"
                    class="el-icon--right" />
            </el-link>
        </el-card>
        <el-card header="显示偏好">
            <el-form
                label-position="top"
                @submit.prevent="save">
                <el-form-item label="设备主题"><theme-switcher /></el-form-item>
                <el-form-item label="日志时区">
                    <el-select
                        v-model="zone"
                        clearable
                        filterable
                        placeholder="跟随当前设备"
                        :disabled="!profile || busy"
                        value-on-clear="">
                        <el-option
                            v-for="item in zones"
                            :key="item"
                            :label="item"
                            :value="item" />
                    </el-select>
                </el-form-item>
                <el-button
                    type="primary"
                    native-type="submit"
                    :loading="busy"
                    :disabled="!profile || profile.timeZone === zone">
                    <template #icon><ont-icon name="lucide:save" /></template>
                    保存偏好
                </el-button>
                <el-button
                    v-if="error"
                    @click="load">
                    <template #icon>
                        <ont-icon name="lucide:refresh-cw" />
                    </template>
                    重新加载
                </el-button>
            </el-form>
        </el-card>
    </section>
</template>
<script lang="ts" setup>
import { ref, computed, onMounted } from 'vue'
import {
    ElAlert,
    ElForm,
    ElFormItem,
    ElSelect,
    ElOption,
    ElCard,
    ElButton,
    ElLink,
    ElDescriptions,
    ElDescriptionsItem,
    ElMessage,
} from 'element-plus'
import type { components } from '@ontoaxis/contract/session'
import { fetchProfile, saveTimeZone, type Profile } from '@ontoaxis/basic'
import { getIdentityDisplayName, failureMessage } from '@ontoaxis/web'
import { OntIcon, usePermissions } from '@ontoaxis/ui'
import ThemeSwitcher from '../theme/theme-switcher.vue'
defineProps<{ currentUser: components['schemas']['CurrentUserView'] }>()
const { can } = usePermissions()
const profile = ref<Profile>(),
    zone = ref(''),
    error = ref(''),
    busy = ref(false)
const zones = ['UTC', ...Intl.supportedValuesOf('timeZone')]
const accountUrl = computed(() => {
    const issuer = profile.value?.issuer
    if (!issuer || !/^https?:\/\//i.test(issuer)) return ''
    return issuer.replace(/\/$/, '') + '/account/'
})
async function load() {
    error.value = ''
    try {
        profile.value = await fetchProfile()
        zone.value = profile.value.timeZone
    } catch (e) {
        error.value = failureMessage(e)
    }
}
async function save() {
    if (!profile.value || busy.value) return
    busy.value = true
    error.value = ''
    try {
        await saveTimeZone(zone.value)
        profile.value.timeZone = zone.value
        ElMessage.success('已保存显示偏好')
    } catch (e) {
        error.value = failureMessage(e)
    } finally {
        busy.value = false
    }
}
onMounted(load)
</script>
<style scoped>
.profile {
    display: grid;
    gap: 20px;
    max-width: 760px;
    margin-inline: auto;
    overflow-wrap: anywhere;
}
.profile h1 {
    margin: 0;
    font-size: var(--el-font-size-extra-large);
}
</style>
