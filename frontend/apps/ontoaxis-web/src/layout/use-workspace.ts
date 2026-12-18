import { computed, onMounted, onUnmounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { fetchCapabilities } from '@ontoaxis/access'
import { fetchNavigation, auditPages } from '@ontoaxis/basic'
import { failureMessage, submitLogout } from '@ontoaxis/web'
import {
    buildApplications,
    filterApplicationMenus,
} from './application-navigation'

/** 管理可信能力刷新与应用上下文；异常/撤权清理，过期请求不能覆盖新结果。 */
export function useWorkspace() {
    const router = useRouter(),
        route = useRoute()
    const capabilities = ref<string[]>([]),
        navigation = ref<Awaited<ReturnType<typeof fetchNavigation>>>([])
    const loggingOut = ref(false)
    const loading = ref(true),
        error = ref(''),
        search = ref(''),
        menuOpen = ref(false)
    function canOpen(requiredPermissions: unknown) {
        return (
            Array.isArray(requiredPermissions) &&
            requiredPermissions.length > 0 &&
            requiredPermissions.every(
                (code) =>
                    typeof code === 'string' &&
                    capabilities.value.includes(code)
            )
        )
    }
    const recoveryLinks = computed(() =>
        [
            {
                name: 'system.roles',
                title: '角色管理',
                icon: 'lucide:shield-check',
                description: '管理角色、成员及功能权限。',
            },
            {
                name: 'system.llm-providers',
                title: 'LLM 提供商',
                icon: 'lucide:bot',
                description: '注册模型提供商，维护可用模型并测试连接。',
            },
            {
                name: 'system.menus',
                title: '菜单管理',
                icon: 'lucide:panels-top-left',
                description: '配置应用、分组、页面和导航图标。',
            },
            ...(canOpen(['system:menu:read']) &&
            ['create', 'update', 'delete'].some((operation) =>
                capabilities.value.includes(`system:menu:${operation}`)
            )
                ? [
                      {
                          name: 'system.menus',
                          title: '恢复菜单配置',
                          icon: 'lucide:rotate-ccw',
                          description:
                              '在菜单或操作绑定不可用时，按实际菜单权限修复配置。',
                          query: { recovery: 'true' },
                      },
                  ]
                : []),
            {
                name: 'system.operation-types',
                title: '操作类型',
                icon: 'lucide:mouse-pointer-click',
                description: '维护可配置的操作类型目录。',
            },
            {
                name: 'system.dictionaries',
                title: '字典管理',
                icon: 'lucide:book-open',
                description: '维护字典和多层字典项。',
            },
            {
                name: 'system.tasks',
                title: '任务管理',
                icon: 'lucide:list-checks',
                description: '查看本人发起的后台任务、执行进度和结果。',
            },
            {
                name: 'system.machine-applications',
                title: '应用接入管理',
                icon: 'lucide:blocks',
                description: '管理服务账号的角色、访问范围和启用状态。',
            },
            {
                name: 'system.directory',
                title: '用户与组织',
                icon: 'lucide:users',
                description: '查看身份平台用户、组织及角色来源。',
            },
            {
                name: 'system.parameters',
                title: '系统参数',
                icon: 'lucide:sliders-horizontal',
                description: '调整系统运行参数，查看默认值与生效范围。',
            },
            ...auditPages.map(({ category, title, description, icon }) => ({
                name: `system.${category}-logs`,
                title,
                description,
                icon,
            })),
        ].filter(
            (link) =>
                router.hasRoute(link.name) &&
                canOpen(
                    router.resolve({ name: link.name }).meta.requiredPermissions
                )
        )
    )
    const applications = computed(() =>
        buildApplications(
            navigation.value.filter(
                (menu) =>
                    menu.menuType !== 'PAGE' ||
                    (menu.routePath &&
                        router.resolve(menu.routePath).name !== 'not-found' &&
                        canOpen(
                            router.resolve(menu.routePath).meta
                                .requiredPermissions
                        ))
            ),
            router
        )
    )
    const activeApplication = computed(() => {
        if (route.path === '/') return undefined
        const candidates = applications.value.filter((application) =>
            application.pages.some((menu) => menu.routePath === route.path)
        )
        return (
            candidates.find(
                (application) => application.menu.id === route.query.application
            ) || candidates[0]
        )
    })
    const pageTitle = computed(
        () =>
            activeApplication.value?.pages.find(
                (menu) => menu.routePath === route.path
            )?.name ||
            (typeof route.meta.title === 'string' ? route.meta.title : '页面')
    )
    const visibleMenus = computed(() =>
        filterApplicationMenus(
            navigation.value,
            activeApplication.value,
            search.value
        )
    )
    const visibleApplications = computed(() =>
        applications.value.filter((application) =>
            application.menu.name
                .toLocaleLowerCase()
                .includes(search.value.trim().toLocaleLowerCase())
        )
    )
    const allowed = computed(() => {
        if (route.path === '/' || route.name === 'not-found') return true
        // 有功能权限声明时始终优先校验，不能由authenticatedOnly覆盖。
        if (route.meta.requiredPermissions !== undefined)
            return canOpen(route.meta.requiredPermissions)
        return route.meta.authenticatedOnly === true
    })
    let sequence = 0,
        pendingRefreshes = 0
    async function refresh() {
        const current = ++sequence
        pendingRefreshes++
        loading.value = true
        error.value = ''
        try {
            const [codes, menus] = await Promise.allSettled([
                fetchCapabilities(),
                fetchNavigation(),
            ])
            if (current !== sequence) return
            if (codes.status === 'rejected') throw codes.reason
            if (menus.status === 'rejected') throw menus.reason
            capabilities.value = codes.value
            navigation.value = menus.value
        } catch (cause) {
            if (current === sequence) {
                capabilities.value = []
                navigation.value = []
                error.value = failureMessage(cause)
            }
        } finally {
            pendingRefreshes--
            if (current === sequence) loading.value = false
        }
    }
    function invalid(event: Event) {
        if (!(event instanceof CustomEvent)) return
        capabilities.value = []
        navigation.value = []
        if (event.detail === 403 && pendingRefreshes === 0) void refresh()
    }
    async function logout() {
        if (loggingOut.value) return
        loggingOut.value = true
        try {
            await submitLogout()
        } catch (cause) {
            loggingOut.value = false
            error.value = failureMessage(cause)
        }
    }
    watch(
        // 新建后补入资源 ID 时保留当前画布、选中项和撤销历史。
        () => (route.meta.designerList ? route.name : route.path),
        () => {
            search.value = ''
            menuOpen.value = false
            void refresh()
        }
    )
    watch(
        () => route.query.application,
        () => {
            search.value = ''
            menuOpen.value = false
        }
    )
    watch(
        pageTitle,
        (title) => {
            document.title = route.meta.designerList
                ? title + ' · OntoAxis'
                : 'OntoAxis'
        },
        { immediate: true }
    )
    onMounted(() => {
        void refresh()
        window.addEventListener('ont-session-invalid', invalid)
    })
    onUnmounted(() => {
        sequence++
        window.removeEventListener('ont-session-invalid', invalid)
    })
    return {
        permissions: computed(() => capabilities.value),
        operationBindings: computed(() => navigation.value),
        route,
        pageTitle,
        loading,
        loggingOut,
        error,
        search,
        menuOpen,
        applications,
        activeApplication,
        visibleMenus,
        visibleApplications,
        recoveryLinks,
        allowed,
        refresh,
        logout,
    }
}
