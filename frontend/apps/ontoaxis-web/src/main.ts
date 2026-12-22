import { createApp } from 'vue'
import { router } from './router'
import { verifySessionHandoff } from './router/session-handoff'
import App from './app.vue'
import './styles/element/index.scss'
import './workspace.css'

async function bootstrap() {
    if (!(await verifySessionHandoff())) return
    createApp(App).use(router).mount('#app')
}

void bootstrap()
