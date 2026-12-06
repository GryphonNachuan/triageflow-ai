import { defineStore } from 'pinia'
import { ref } from 'vue'
import { createI18n } from 'vue-i18n'
import enUS from '@/locales/en-US'
import zhCN from '@/locales/zh-CN'

export type SupportedLocale = 'en-US' | 'zh-CN'

const savedLocale = (localStorage.getItem('tf_locale') as SupportedLocale) || 'en-US'

export const i18n = createI18n({
  legacy: false,
  locale: savedLocale,
  fallbackLocale: 'en-US',
  messages: {
    'en-US': enUS,
    'zh-CN': zhCN
  }
})

export const useLocaleStore = defineStore('locale', () => {
  const current = ref<SupportedLocale>(savedLocale)

  function toggle() {
    current.value = current.value === 'en-US' ? 'zh-CN' : 'en-US'
    i18n.global.locale.value = current.value
    localStorage.setItem('tf_locale', current.value)
  }

  return { current, toggle }
})
