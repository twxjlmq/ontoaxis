import { createApp } from 'vue'
import { router } from './router'
import App from './app.vue'
import './styles/element/index.scss'
import './workspace.css'

createApp(App).use(router).mount('#app')
