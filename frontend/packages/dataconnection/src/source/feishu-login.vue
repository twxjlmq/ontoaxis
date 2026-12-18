<template>
    <el-form-item label="飞书账号">
        <div class="ont-feishu-login">
            <el-button
                type="primary"
                :plain="!!loginId"
                :disabled="!target || waiting"
                @click="start">
                {{ loginId ? '重新登录' : '登录飞书' }}
            </el-button>
            <el-button
                v-if="waiting"
                @click="clear">
                取消等待
            </el-button>
            <span
                v-if="loginId"
                role="status">
                授权成功，可测试连接或保存。
            </span>
            <span
                v-else-if="waiting"
                role="status">
                请在新窗口完成授权。
            </span>
        </div>
        <p
            v-if="error"
            role="alert"
            class="ont-feishu-error">
            {{ error }}
        </p>
        <p class="ont-field-help">
            请填写飞书新版文档链接。系统只读取该文档的纯文本，需允许离线访问以便定时同步。
        </p>
    </el-form-item>
</template>
<script setup lang="ts">
import { ref, onBeforeUnmount, watch } from 'vue'
import { ElButton, ElFormItem } from 'element-plus'
import {
    startFeishuLogin,
    feishuLoginReady,
    feishuError,
    type Source,
} from './api'
const { source, target } = defineProps<{
    source: Source | null
    target: string
}>()
const loginId = defineModel<string>({ required: true })
const error = ref(''),
    waiting = ref(false)
let controller: AbortController | undefined
let timer: number | undefined
let popup: Window | null = null
function stop() {
    controller?.abort()
    window.clearTimeout(timer)
    popup?.close()
    popup = null
    waiting.value = false
}
function clear() {
    stop()
    error.value = ''
    loginId.value = ''
}
watch(() => [target, source?.id, source?.version], clear)
onBeforeUnmount(stop)
async function start() {
    clear()
    popup = window.open('', '_blank', 'popup,width=580,height=720')
    if (!popup) {
        error.value = '浏览器阻止了授权窗口，请允许弹窗后重试。'
        return
    }
    popup.opener = null
    const current = (controller = new AbortController())
    waiting.value = true
    const deadline = Date.now() + 600000
    try {
        const entry = await startFeishuLogin(source, target, current.signal)
        if (current.signal.aborted) return
        popup?.location.replace(entry.authorizationUrl)
        const poll = async () => {
            try {
                const ready = await feishuLoginReady(
                    entry.loginId,
                    current.signal
                )
                if (current.signal.aborted) return
                if (ready) {
                    stop()
                    loginId.value = entry.loginId
                    timer = window.setTimeout(
                        () => {
                            clear()
                            error.value = '授权已超时，请重新登录。'
                        },
                        Math.max(0, deadline - Date.now())
                    )
                } else if (Date.now() >= deadline) {
                    stop()
                    error.value = '授权已超时，请重新登录。'
                } else timer = window.setTimeout(poll, 2000)
            } catch (e) {
                if (!current.signal.aborted) {
                    stop()
                    error.value = feishuError(e)
                }
            }
        }
        timer = window.setTimeout(poll, 1200)
    } catch (e) {
        if (!current.signal.aborted) {
            stop()
            error.value = feishuError(e)
        }
    }
}
</script>
<style scoped>
.ont-feishu-login {
    display: flex;
    align-items: center;
    gap: 12px;
    flex-wrap: wrap;
}
.ont-feishu-error {
    width: 100%;
    color: var(--el-color-danger);
    margin: 8px 0 0;
}
</style>
