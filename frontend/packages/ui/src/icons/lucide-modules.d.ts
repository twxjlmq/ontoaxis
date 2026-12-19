declare module 'virtual:ontoaxis-lucide' {
    import type { IconifyJSON } from '@iconify/vue/offline'

    export const base: Pick<IconifyJSON, 'width' | 'height' | 'icons'> & {
        aliases: [string, string][]
    }
    export const groups: {
        last: string
        load: () => Promise<{ default: IconifyJSON['icons'] }>
    }[]
}
