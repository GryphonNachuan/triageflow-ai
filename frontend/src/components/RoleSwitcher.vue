<script setup lang="ts">
import { ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { ElMessage } from 'element-plus'
import { useAuthStore } from '@/stores/auth'

const { t } = useI18n()
const auth = useAuthStore()
const switching = ref(false)

async function handleSwitch() {
  switching.value = true
  try {
    const nextRole = auth.isAdmin ? 'TSE' : 'ADMIN'
    await auth.switchRole(nextRole)
    ElMessage.success(t('nav.switchedRole', { role: nextRole }))
  } catch (err: any) {
    ElMessage.error(err?.response?.data?.message || t('nav.switchFailed'))
  } finally {
    switching.value = false
  }
}
</script>

<template>
  <button
    type="button"
    :disabled="switching"
    @click="handleSwitch"
    class="inline-flex items-center gap-2 rounded-full border px-3 py-1 text-xs font-semibold transition"
    :class="
      auth.isAdmin
        ? 'border-amber-300 bg-amber-50 text-amber-800 hover:bg-amber-100'
        : 'border-sky-300 bg-sky-50 text-sky-800 hover:bg-sky-100'
    "
    :title="auth.isAdmin ? t('nav.switchToTse') : t('nav.switchToAdmin')"
  >
    <span
      class="h-2 w-2 rounded-full"
      :class="auth.isAdmin ? 'bg-amber-500' : 'bg-sky-500'"
    />
    <span>{{ t('nav.role') }}: {{ auth.role }}</span>
    <span class="text-[11px] opacity-70">⇄</span>
  </button>
</template>
