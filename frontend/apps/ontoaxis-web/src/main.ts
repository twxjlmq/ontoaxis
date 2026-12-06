import { createApp } from 'vue'
import { router } from './router'
import App from './app.vue'
import 'element-plus/dist/index.css'

import './workspace.css'

createApp(App).use(router).mount('#app')
