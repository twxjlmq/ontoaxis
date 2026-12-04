<template>
    <main class="ont-login-page">
        <section
            class="ont-login-card"
            :class="{
                'ont-workspace-card': currentUser && $slots.authenticated,
            }"
            aria-labelledby="login-title"
        >
            <p class="ont-brand">ONTOAXIS</p>
            <h1 id="login-title">本枢</h1>
            <p class="ont-tagline">连接数据、知识与行动。</p>
            <p
                v-if="isLoading"
                role="status"
            >
                正在确认登录状态…
            </p>
            <template v-else-if="currentUser">
                <slot
                    name="authenticated"
                    :current-user="currentUser"
                >
                    <h2>
                        你好，{{
                            currentUser.displayName || currentUser.username
                        }}
                    </h2>
                    <el-tag
                        v-if="currentUser.administrator"
                        type="success"
                        >系统管理员</el-tag
                    >
                    <p>你已登录。业务工作台正在建设中。</p>
                    <el-button
                        :loading="isSubmitting"
                        @click="handleLogout"
                        >退出登录</el-button
                    >
                </slot>
            </template>
            <template v-else>
                <p>登录后，开启你的业务工作空间。</p>
                <el-button
                    type="primary"
                    :disabled="isSubmitting"
                    @click="navigateToLogin"
                    >登录本枢</el-button
                >
            </template>
            <el-alert
                class="ont-login-error"
                v-if="errorMessage"
                :title="errorMessage"
                type="error"
                :closable="false"
                show-icon
            />
            <el-button
                v-if="hasLoadError"
                link
                @click="loadSession"
                >重新检查</el-button
            >
        </section>
    </main>
</template>

<script lang="ts" setup>
import { onMounted, onUnmounted, ref } from 'vue'
import { ElAlert, ElButton, ElTag } from 'element-plus'
import type { components } from '@ontoaxis/contract/session'
import { HttpError, navigateToLogin, submitLogout } from '@ontoaxis/kernel'
import { fetchCurrentUser } from './api/session'

const currentUser = ref<components['schemas']['CurrentUser'] | null>(null)
const isLoading = ref(true)
const isSubmitting = ref(false)
const hasLoadError = ref(false)
const errorMessage = ref('')

async function loadSession(): Promise<void> {
    isLoading.value = true
    hasLoadError.value = false
    errorMessage.value = new URLSearchParams(window.location.search).has(
        'loginError'
    )
        ? '登录未完成，请重试或联系管理员确认访问权限。'
        : ''
    // 错误标识读取后清除，不将身份平台错误参数保留在页面地址中。
    if (window.location.search)
        window.history.replaceState(null, '', window.location.pathname)
    try {
        currentUser.value = await fetchCurrentUser()
    } catch (error) {
        currentUser.value = null
        if (!(error instanceof HttpError && error.status === 401)) {
            hasLoadError.value = true
            errorMessage.value =
                error instanceof HttpError && error.status === 403
                    ? '当前账户暂时无法访问本枢，请联系管理员。'
                    : '暂时无法连接服务，请稍后重试。'
        }
    } finally {
        isLoading.value = false
    }
}

async function handleLogout(): Promise<void> {
    if (isSubmitting.value) return
    isSubmitting.value = true
    errorMessage.value = ''
    try {
        await submitLogout()
        currentUser.value = null
    } catch {
        isSubmitting.value = false
        errorMessage.value = '退出未完成，请重试。'
    }
}

function handleInvalid(event: Event) {
    if (event instanceof CustomEvent && event.detail === 401)
        currentUser.value = null
}
onMounted(() => {
    loadSession()
    window.addEventListener('ont-session-invalid', handleInvalid)
})
onUnmounted(() =>
    window.removeEventListener('ont-session-invalid', handleInvalid)
)
</script>

<style scoped>
.ont-login-page {
    min-height: 100vh;
    display: grid;
    place-items: center;
    grid-template-columns: minmax(0, 1fr);
    padding: 24px;
    box-sizing: border-box;
    background: var(--el-bg-color-page);
    color: var(--el-text-color-primary);
}
.ont-login-card.ont-workspace-card {
    width: min(100%, 1440px);
}
.ont-login-card {
    min-width: 0;
    max-width: 100%;
    width: min(100%, 440px);
    padding: 40px;
    box-sizing: border-box;
    border: 1px solid var(--el-border-color-light);
    border-radius: var(--el-border-radius-base);
    background: var(--el-bg-color);
}
.ont-brand {
    color: var(--el-color-primary);
    letter-spacing: 0.18em;
}
h1 {
    margin: 12px 0;
    font-size: 40px;
}
h2 {
    font-size: 20px;
}
.ont-tagline {
    margin-bottom: 32px;
    color: var(--el-text-color-secondary);
}
.ont-login-error {
    margin-top: 20px;
}
</style>

<style scoped>
@media (max-width: 600px) {
    .ont-login-page {
        padding: 12px;
    }
    .ont-login-card {
        padding: 20px;
    }
}
</style>
