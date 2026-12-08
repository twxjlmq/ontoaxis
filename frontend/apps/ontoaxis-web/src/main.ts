import { createApp } from 'vue'
import { router } from './router'
import App from './app.vue'
import { initializeTheme } from './theme/theme'
import 'element-plus/dist/index.css'
import 'element-plus/theme-chalk/dark/css-vars.css'

import './workspace.css'

const stopTheme = initializeTheme()
const app = createApp(App)
app.onUnmount(stopTheme)
app.use(router).mount('#app')
