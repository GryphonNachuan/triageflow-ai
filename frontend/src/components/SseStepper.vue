<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import type { SseStepEvent } from '@/types'

defineProps<{
  steps: SseStepEvent[]
  analyzing?: boolean
  elapsedSeconds?: number
}>()

const emit = defineEmits<{
  (e: 'cancel'): void
}>()

const { t } = useI18n()
</script>

<template>
  <div class="rounded-xl border border-slate-200 bg-white p-4 shadow-sm">
    <div v-if="analyzing || (elapsedSeconds && elapsedSeconds > 0)" class="mb-3 flex items-center justify-between text-xs">
      <div class="flex items-center gap-2 text-slate-600">
        <span
          v-if="analyzing"
          class="inline-block h-2.5 w-2.5 animate-pulse rounded-full bg-indigo-600"
        />
        <span class="font-mono font-medium">
          {{ t('workspace.elapsed', { sec: (elapsedSeconds || 0).toFixed(1) }) }}
        </span>
      </div>
      <el-button v-if="analyzing" size="small" type="danger" plain @click="emit('cancel')">
        {{ t('workspace.cancelBtn') }}
      </el-button>
    </div>

    <div class="grid grid-cols-1 gap-3 sm:grid-cols-4">
      <div
        v-for="s in steps"
        :key="s.step"
        class="rounded-lg border p-3 transition"
        :class="{
          'border-emerald-200 bg-emerald-50/70': s.status === 'DONE',
          'border-indigo-300 bg-indigo-50/70 ring-1 ring-indigo-200': s.status === 'RUNNING',
          'border-slate-200 bg-slate-50/50': s.status === 'PENDING'
        }"
      >
        <div class="flex items-center justify-between">
          <span class="text-xs font-semibold text-slate-700">
            {{ s.step }}. {{ t(`workspace.steps.${s.code}`) }}
          </span>
          <span
            v-if="s.status === 'DONE'"
            class="inline-flex h-5 w-5 items-center justify-center rounded-full bg-emerald-600 text-[11px] font-bold text-white"
          >
            ✓
          </span>
          <span
            v-else-if="s.status === 'RUNNING'"
            class="inline-block h-3.5 w-3.5 animate-spin rounded-full border-2 border-indigo-600 border-t-transparent"
          />
          <span v-else class="h-2.5 w-2.5 rounded-full bg-slate-300" />
        </div>
        <p class="mt-1.5 min-h-[32px] text-[11px] leading-snug text-slate-600">
          {{ s.message || '—' }}
        </p>
      </div>
    </div>
  </div>
</template>
