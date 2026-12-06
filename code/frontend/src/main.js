import { createApp } from 'vue'
import { createPinia } from 'pinia'
import ElementPlus from 'element-plus'
import zhCn from 'element-plus/es/locale/lang/zh-cn'
import 'element-plus/dist/index.css'
import './styles/tokens.css'
import './styles/base.css'
import './styles/element-override.css'
import './styles/ai-admin.css'
import * as ElementPlusIconsVue from '@element-plus/icons-vue'
import App from './App.vue'
import router from './router'
import ProductCard from './components/ProductCard.vue'
import StatusTag from './components/StatusTag.vue'
import StatCard from './components/StatCard.vue'
import FilterBar from './components/FilterBar.vue'
import FallbackImage from './components/FallbackImage.vue'

const app = createApp(App)
for (const [key, component] of Object.entries(ElementPlusIconsVue)) {
  app.component(key, component)
}
app.use(createPinia())
app.use(router)
app.component('ProductCard', ProductCard)
app.component('StatusTag', StatusTag)
app.component('StatCard', StatCard)
app.component('FilterBar', FilterBar)
app.component('FallbackImage', FallbackImage)
app.use(ElementPlus, { locale: zhCn })
app.mount('#app')
