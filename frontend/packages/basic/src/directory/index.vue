<template>
    <ont-list-page
        title="用户与组织"
        description="实时查看 Keycloak 用户、直属群组和角色来源。选择部门时包含全部下级人员。">
        <directory-browser
            ref="browser"
            usage="directory"
            v-model:searching="loading"
            v-slot="{ users }">
            <ont-data-table
                :data="users"
                :empty-text="loading ? '正在读取身份目录…' : '暂无用户'">
                <user-column
                    label="姓名 / 昵称"
                    prop="displayName"
                    min-width="160" />
                <user-column
                    label="用户名"
                    prop="username"
                    min-width="160" />
                <user-column
                    label="Keycloak 状态"
                    min-width="135">
                    <template #default="{ row }">
                        <el-tag :type="row.enabled ? 'success' : 'info'">
                            {{ row.enabled ? '启用' : '停用' }}
                        </el-tag>
                    </template>
                </user-column>
                <ont-record-columns time-only />
                <user-column
                    label="操作"
                    width="100">
                    <template #default="{ row }">
                        <el-button
                            link
                            type="primary"
                            @click="subject = row.id">
                            <template #icon>
                                <ont-icon name="lucide:contact-round" />
                            </template>
                            详情
                        </el-button>
                    </template>
                </user-column>
            </ont-data-table>
        </directory-browser>
        <template #overlays>
            <directory-detail
                v-if="subject"
                :subject="subject"
                :administrator="administrator"
                @changed="browser?.refresh()"
                @close="subject = ''" />
        </template>
    </ont-list-page>
</template>
<script lang="ts" setup>
import { ref, useTemplateRef } from 'vue'
import { ElTag, ElButton, ElTableColumn } from 'element-plus'
import {
    OntListPage,
    OntDataTable,
    OntRecordColumns,
    OntIcon,
} from '@ontoaxis/ui'
import type { DirectoryUser } from '../role/api'
import DirectoryBrowser from './browser.vue'
import DirectoryDetail from './view.vue'
defineProps<{ administrator: boolean }>()
const UserColumn = ElTableColumn<DirectoryUser>
const browser = useTemplateRef('browser')
const loading = ref(false),
    subject = ref('')
</script>
