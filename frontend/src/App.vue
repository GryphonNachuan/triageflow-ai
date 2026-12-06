<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import { useRoute } from 'vue-router'
import { useLocaleStore } from '@/stores/locale'
import RoleSwitcher from '@/components/RoleSwitcher.vue'

const { t } = useI18n()
const route = useRoute()
const localeStore = useLocaleStore()
</script>

<template>
  <div class="min-h-screen bg-slate-50">
    <!-- Top Navbar -->
    <header class="sticky top-0 z-30 border-b border-slate-200 bg-white/95 backdrop-blur">
      <div class="mx-auto flex h-14 max-w-7xl items-center justify-between px-4 sm:px-6">
        <div class="flex items-center gap-6">
          <router-link to="/" class="flex items-center gap-2 text-base font-bold tracking-tight text-slate-900">
            <span class="inline-flex h-7 w-7 items-center justify-center rounded-lg bg-indigo-600 text-xs font-extrabold text-white">
              TF
            </span>
            <span>TriageFlow <span class="text-indigo-600">AI</span></span>
          </router-link>

          <nav class="flex items-center gap-1">
            <router-link
              to="/"
              class="rounded-lg px-3 py-1.5 text-sm font-medium transition"
              :class="route.name === 'workspace' ? 'bg-indigo-50 text-indigo-700' : 'text-slate-600 hover:bg-slate-100'"
            >
              {{ t('nav.workspace') }}
            </router-link>
            <router-link
              to="/kb"
              class="rounded-lg px-3 py-1.5 text-sm font-medium transition"
              :class="route.name === 'kb' ? 'bg-indigo-50 text-indigo-700' : 'text-slate-600 hover:bg-slate-100'"
            >
              {{ t('nav.kb') }}
            </router-link>
            <router-link
              to="/history"
              class="rounded-lg px-3 py-1.5 text-sm font-medium transition"
              :class="route.name === 'history' ? 'bg-indigo-50 text-indigo-700' : 'text-slate-600 hover:bg-slate-100'"
            >
              {{ t('nav.history') }}
            </router-link>
          </nav>
        </div>

        <div class="flex items-center gap-3">
          <button
            type="button"
            @click="localeStore.toggle()"
            class="rounded-lg border border-slate-200 bg-white px-2.5 py-1 text-xs font-semibold text-slate-700 hover:bg-slate-100"
          >
            {{ localeStore.current === 'en-US' ? 'EN / 中文' : '中文 / EN' }}
          </button>
          <RoleSwitcher />
        </div>
      </div>
    </header>

    <main class="mx-auto max-w-7xl px-4 py-6 sm:px-6">
      <router-view />
    </main>
  </div>
</template>
