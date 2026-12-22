<template>
    <slot
        v-if="currentUser && $slots.authenticated"
        name="authenticated"
        :current-user="currentUser" />
    <main
        v-else-if="isLoading"
        class="ont-session-loading"
        aria-busy="true">
        <span
            class="ont-session-spinner"
            aria-hidden="true" />
        <p role="status">正在进入工作区…</p>
    </main>
    <main
        v-else
        class="ont-login-page ont-wallpaper">
        <div
            v-if="$slots.toolbar"
            class="ont-login-toolbar">
            <slot name="toolbar" />
        </div>
        <el-card
            class="ont-login-card"
            role="region"
            aria-labelledby="login-title">
            <span class="ont-brand ont-app-mark">
                <ont-icon name="lucide:orbit" />
            </span>
            <h1 id="login-title">OntoAxis</h1>
            <p class="ont-tagline">连接数据、知识与行动。</p>
            <template v-if="currentUser">
                <slot
                    name="authenticated"
                    :current-user="currentUser">
                    <h2>你好，{{ currentUser.username || 'Account' }}</h2>
                    <el-tag
                        v-if="currentUser.administrator"
                        type="success">
                        系统管理员
                    </el-tag>
                    <p>你已登录。业务工作台正在建设中。</p>
                    <el-button
                        :loading="isSubmitting"
                        @click="handleLogout">
                        <template #icon>
                            <ont-icon name="lucide:log-out" />
                        </template>
                        退出登录
                    </el-button>
                </slot>
            </template>
            <template v-else>
                <el-button
                    type="primary"
                    size="large"
                    class="ont-login-action"
                    :disabled="isSubmitting"
                    @click="startLogin">
                    登录 OntoAxis
                    <ont-icon
                        class="el-icon--right"
                        name="lucide:arrow-right" />
                </el-button>
            </template>
            <el-alert
                class="ont-login-error"
                v-if="errorMessage"
                :title="errorMessage"
                type="error"
                :closable="false"
                show-icon />
            <el-button
                v-if="hasLoadError"
                link
                @click="loadSession">
                <template #icon><ont-icon name="lucide:rotate-cw" /></template>
                重新检查
            </el-button>
        </el-card>
    </main>
</template>

<script lang="ts" setup>
import { onMounted, onUnmounted, ref } from 'vue'
import { ElAlert, ElButton, ElCard, ElTag } from 'element-plus'
import OntIcon from '@ontoaxis/ui/icon'
import type { components } from '@ontoaxis/contract/session'
import { HttpError, navigateToLogin, submitLogout } from '@ontoaxis/web'
import { fetchCurrentUser } from './api'

defineOptions({ name: 'OntLoginPage' })
const props = defineProps<{ beforeWorkspace?: () => Promise<void> }>()
const emit = defineEmits<{ beforeLogin: [retry: boolean] }>()
let retry = false

function startLogin() {
    emit('beforeLogin', retry)
    navigateToLogin()
}

const currentUser = ref<components['schemas']['CurrentUserView'] | null>(null)
const isLoading = ref(true)
const isSubmitting = ref(false)
const hasLoadError = ref(false)
const errorMessage = ref('')

async function loadSession(): Promise<void> {
    isLoading.value = true
    hasLoadError.value = false
    const url = new URL(window.location.href)
    retry = retry || url.searchParams.has('loginError')
    errorMessage.value = retry
        ? '登录未完成，请重试或联系管理员确认访问权限。'
        : ''
    if (url.searchParams.has('loginError')) {
        url.searchParams.delete('loginError')
        window.history.replaceState(window.history.state, '', url.href)
    }
    try {
        const user = await fetchCurrentUser()
        await props.beforeWorkspace?.()
        retry = false
        currentUser.value = user
    } catch (error) {
        currentUser.value = null
        if (!(error instanceof HttpError && error.status === 401)) {
            hasLoadError.value = true
            errorMessage.value =
                error instanceof HttpError && error.status === 403
                    ? '当前账户暂时无法访问 OntoAxis，请联系管理员。'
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
.ont-login-toolbar {
    position: absolute;
    top: 16px;
    right: 20px;
    border-radius: 50%;
    background: var(--el-bg-color);
}
.ont-login-page,
.ont-session-loading {
    min-height: 100vh;
    display: grid;
    place-items: center;
    grid-template-columns: minmax(0, 1fr);
    padding: 64px 24px 24px;
    box-sizing: border-box;
    color: var(--el-text-color-primary);
}
.ont-session-loading {
    align-content: center;
    gap: 14px;
    color: var(--el-text-color-secondary);
}
.ont-session-loading p {
    margin: 0;
    font-size: var(--el-font-size-base);
}
.ont-session-spinner {
    justify-self: center;
    width: 28px;
    height: 28px;
    border: 3px solid var(--el-border-color);
    border-top-color: var(--el-color-primary);
    border-radius: 50%;
    animation: ont-session-spin 0.8s linear infinite;
}
@keyframes ont-session-spin {
    to {
        transform: rotate(360deg);
    }
}
.ont-login-card {
    width: min(100%, 408px);
    box-sizing: border-box;
    text-align: center;
    --el-card-padding: clamp(24px, 5vw, 44px);
    --el-card-border-radius: 24px;
    box-shadow: var(--el-box-shadow);
}
.ont-brand {
    font-size: 40px;
}
h1 {
    margin: 22px 0 8px;
    font-size: 36px;
    letter-spacing: -0.04em;
}
h2 {
    font-size: 20px;
}
.ont-tagline {
    margin: 0 0 32px;
    font-size: var(--el-font-size-base);
    color: var(--el-text-color-secondary);
}
.ont-login-action {
    width: 100%;
}
.ont-login-error {
    margin-top: 20px;
}
@media (max-width: 600px) {
    .ont-login-page,
    .ont-session-loading {
        padding: 60px 12px 12px;
    }
}
</style>
