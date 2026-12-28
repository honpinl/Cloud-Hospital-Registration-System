import { createApp } from 'vue'
import { createPinia } from 'pinia'
import ElementPlus from 'element-plus'
import 'element-plus/dist/index.css'
import './styles/tokens.css'
import './styles/tech-ai.css'
import App from './App.vue'
import router from './router'
import { i18n } from './locales'
import { usePreferenceStore } from './stores/preference'

const app = createApp(App)
app.use(createPinia())
app.use(router)
app.use(i18n)
app.use(ElementPlus)

const preference = usePreferenceStore()
preference.loadLocal()

app.mount('#app')
