<template>
    <aside aria-label="选中对象">
        <header>
            <strong>选中对象</strong>
            <el-button
                text
                aria-label="关闭详情"
                @click="emit('close')">
                ×
            </el-button>
        </header>
        <el-alert
            v-if="error"
            type="error"
            :closable="false"
            :title="error">
            <el-button
                link
                @click="attempt++">
                重试
            </el-button>
        </el-alert>
        <template v-else-if="detail">
            <h4>{{ detail.instance.title || detail.instance.businessKey }}</h4>
            <small>
                {{ displayName(detail.definition) }} · V{{
                    detail.instance.version
                }}
            </small>

            <el-button
                v-if="!origin"
                link
                type="primary"
                @click="emit('open')">
                打开对象详情
            </el-button>
            <el-segmented
                v-if="detail.instance.businessKey"
                v-model="tab"
                :options="['属性', '变更']"
                aria-label="对象详情分类" />
            <dl v-if="tab === '属性' || !detail.instance.businessKey">
                <template v-if="detail.instance.businessKey">
                    <dt>业务主键</dt>
                    <dd>{{ detail.instance.businessKey }}</dd>
                </template>
                <template
                    v-for="p in properties"
                    :key="p.code">
                    <dt>{{ p.name }}</dt>
                    <dd>
                        <ont-object-value
                            :property="p"
                            :values="detail.instance.properties" />
                    </dd>
                </template>
            </dl>
            <template v-else>
                <p v-if="!detail.events.length">暂无变更记录。</p>
                <p
                    v-for="event in detail.events"
                    :key="event.version">
                    {{ changes[event.kind] || event.kind }} · V{{
                        event.version
                    }}
                    <br />
                    <small>{{ date.format(new Date(event.createdAt)) }}</small>
                </p>
            </template>
        </template>
        <span v-else>正在读取对象…</span>
    </aside>
</template>
<script setup lang="ts">
import { ref, watch, computed } from 'vue'
import { ElAlert, ElButton, ElSegmented } from 'element-plus'
import { failureMessage } from '@ontoaxis/web'
import { OntObjectValue } from '@ontoaxis/renderer'
import { fetchObject, type ObjectView } from '../explorer/api'
import { date } from '../types/api'
import { displayName } from '../types/rules'
const props = defineProps<{ typeId: string; id: string; origin: boolean }>()
const emit = defineEmits<{ close: []; open: [] }>()
const tab = ref('属性'),
    attempt = ref(0),
    error = ref(''),
    detail = ref<ObjectView>()
const changes: Record<string, string> = {
    CREATE: '创建',
    UPDATE: '更新',
    MISSING: '待删除',
    RESTORE: '恢复',
    DELETE: '删除',
}
const properties = computed(() =>
    detail.value?.definition.properties.filter((p) => p.display !== 'HIDDEN')
)
watch(
    () => [props.id, props.typeId, attempt.value],
    async (_, __, cleanup) => {
        const controller = new AbortController()
        cleanup(() => controller.abort())
        detail.value = undefined
        error.value = ''
        tab.value = '属性'
        try {
            const data = await fetchObject(
                props.typeId,
                props.id,
                controller.signal
            )
            if (controller.signal.aborted) return
            if (data.instance.id !== props.id)
                throw new Error('Wrong graph selection')
            detail.value = data
        } catch (e) {
            if (!controller.signal.aborted) error.value = failureMessage(e)
        }
    },
    { immediate: true }
)
</script>
<style scoped>
small + .el-button {
    margin-left: 10px;
}
aside {
    box-sizing: border-box;
    width: clamp(210px, 22%, 300px);
    padding: 12px;
    background: var(--el-bg-color);
    border-left: 1px solid var(--el-border-color);
    overflow: auto;
    overflow-wrap: anywhere;
    font-size: var(--el-font-size-base);
}
header {
    display: flex;
    align-items: center;
    justify-content: space-between;
}
h4,
dd {
    margin: 6px 0;
}
dt,
small {
    color: var(--el-text-color-secondary);
}
dt,
.el-segmented {
    margin-top: 12px;
}
.el-segmented {
    width: 100%;
}
@media (max-width: 760px) {
    aside {
        position: absolute;
        inset: 0 0 0 auto;
        z-index: 10;
        width: min(82%, 260px);
    }
}
</style>
