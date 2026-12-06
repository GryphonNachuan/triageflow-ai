<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { ElMessage } from 'element-plus'
import { useTriageStore } from '@/stores/triage'
import SseStepper from '@/components/SseStepper.vue'
import RdBriefCard from '@/components/RdBriefCard.vue'
import EmailDraftCard from '@/components/EmailDraftCard.vue'
import type { TicketDetail, TriagePreset } from '@/types'

const { t } = useI18n()
const triage = useTriageStore()

const customerIssue = ref('')
const logText = ref('')
const selectedFile = ref<File | null>(null)
const tone = ref<'FORMAL' | 'APOLOGETIC' | 'CONCISE'>('FORMAL')
const activePresetKey = ref('')
const fileInputRef = ref<HTMLInputElement | null>(null)

onMounted(() => {
  triage.loadPresets()
})

function applyPreset(preset: TriagePreset) {
  activePresetKey.value = preset.presetKey
  customerIssue.value = preset.customerIssue
  logText.value = preset.sampleLog.trim()
  tone.value = preset.defaultTone
  selectedFile.value = null
}

function handleFileChange(ev: Event) {
  const input = ev.target as HTMLInputElement
  const file = input.files?.[0]
  if (!file) return
  if (file.size > 5 * 1024 * 1024) {
    ElMessage.error('Log file exceeds 5MB limit')
    return
  }
  selectedFile.value = file
}

function clearFile() {
  selectedFile.value = null
  if (fileInputRef.value) fileInputRef.value.value = ''
}

async function startDiagnosis() {
  if (!customerIssue.value.trim()) {
    ElMessage.warning('Please enter a customer issue description')
    return
  }
  const fd = new FormData()
  fd.append('customerIssue', customerIssue.value.trim())
  if (logText.value.trim()) {
    fd.append('logText', logText.value.trim())
  }
  if (selectedFile.value) {
    fd.append('logFile', selectedFile.value)
  }
  fd.append('tone', tone.value)
  if (activePresetKey.value) {
    fd.append('presetKey', activePresetKey.value)
  }

  try {
    await triage.runDiagnosis(fd)
  } catch (err: any) {
    ElMessage.error(err?.message || 'Diagnosis failed')
  }
}

function onTicketUpdated(updated: TicketDetail) {
  triage.currentTicket = updated
}
</script>

<template>
  <div>
    <div class="mb-5">
      <h1 class="text-xl font-bold text-slate-900">{{ t('workspace.title') }}</h1>
      <p class="mt-1 text-sm text-slate-500">{{ t('workspace.subtitle') }}</p>
    </div>

    <div class="grid grid-cols-1 gap-6 lg:grid-cols-12">
      <!-- Left Column: Input & Presets -->
      <section class="space-y-4 lg:col-span-5">
        <!-- Demo Presets -->
        <div class="rounded-xl border border-slate-200 bg-white p-4 shadow-sm">
          <div class="mb-2.5 text-xs font-semibold uppercase tracking-wide text-slate-500">
            ⚡ {{ t('workspace.presets') }}
          </div>
          <div class="grid grid-cols-1 gap-2">
            <button
              v-for="p in triage.presets"
              :key="p.presetKey"
              type="button"
              @click="applyPreset(p)"
              class="flex items-center justify-between rounded-lg border px-3 py-2 text-left text-xs transition"
              :class="
                activePresetKey === p.presetKey
                  ? 'border-indigo-400 bg-indigo-50 text-indigo-900'
                  : 'border-slate-200 bg-slate-50/70 text-slate-700 hover:border-indigo-300 hover:bg-indigo-50/40'
              "
            >
              <span class="font-medium">{{ p.title }}</span>
              <span class="ml-2 shrink-0 rounded bg-white px-1.5 py-0.5 text-[10px] font-semibold text-slate-600 shadow-sm">
                {{ p.category }}
              </span>
            </button>
          </div>
        </div>

        <!-- Issue & Log Form -->
        <div class="space-y-4 rounded-xl border border-slate-200 bg-white p-5 shadow-sm">
          <div>
            <label class="mb-1.5 block text-xs font-semibold text-slate-700">
              {{ t('workspace.customerIssue') }}
            </label>
            <el-input
              v-model="customerIssue"
              type="textarea"
              :rows="4"
              :placeholder="t('workspace.customerIssuePlaceholder')"
            />
          </div>

          <div>
            <label class="mb-1.5 block text-xs font-semibold text-slate-700">
              {{ t('workspace.rawLogs') }}
            </label>
            <el-input
              v-model="logText"
              type="textarea"
              :rows="8"
              class="font-mono text-xs"
              :placeholder="t('workspace.rawLogsPlaceholder')"
            />

            <!-- File Attachment -->
            <div class="mt-2 flex items-center justify-between rounded-lg border border-dashed border-slate-300 bg-slate-50 px-3 py-2 text-xs">
              <label class="cursor-pointer text-indigo-600 hover:underline">
                <input
                  ref="fileInputRef"
                  type="file"
                  accept=".log,.txt"
                  class="hidden"
                  @change="handleFileChange"
                />
                {{ selectedFile ? `📎 ${selectedFile.name}` : `📎 ${t('workspace.uploadLog')}` }}
              </label>
              <button
                v-if="selectedFile"
                type="button"
                class="text-rose-600 hover:underline"
                @click="clearFile"
              >
                {{ t('workspace.clearFile') }}
              </button>
            </div>
          </div>

          <!-- Tone & Submit -->
          <div class="flex flex-wrap items-center justify-between gap-3 pt-1">
            <div class="flex items-center gap-2">
              <span class="text-xs font-semibold text-slate-600">{{ t('workspace.tone') }}:</span>
              <el-radio-group v-model="tone" size="small">
                <el-radio-button value="FORMAL">{{ t('workspace.tones.FORMAL') }}</el-radio-button>
                <el-radio-button value="APOLOGETIC">{{ t('workspace.tones.APOLOGETIC') }}</el-radio-button>
                <el-radio-button value="CONCISE">{{ t('workspace.tones.CONCISE') }}</el-radio-button>
              </el-radio-group>
            </div>

            <el-button
              type="primary"
              size="large"
              :loading="triage.analyzing"
              class="w-full sm:w-auto"
              @click="startDiagnosis"
            >
              {{ triage.analyzing ? t('workspace.analyzing') : t('workspace.startBtn') }}
            </el-button>
          </div>
        </div>
      </section>

      <!-- Right Column: Real-Time SSE Stepper + Dual Perspective Cards -->
      <section class="space-y-4 lg:col-span-7">
        <SseStepper :steps="triage.steps" />

        <el-alert
          v-if="triage.errorMsg"
          type="error"
          :title="triage.errorMsg"
          show-icon
          :closable="false"
        />

        <template v-if="triage.currentTicket">
          <RdBriefCard :ticket="triage.currentTicket" />
          <EmailDraftCard :ticket="triage.currentTicket" @updated="onTicketUpdated" />
        </template>

        <div
          v-else-if="!triage.analyzing"
          class="flex flex-col items-center justify-center rounded-xl border border-dashed border-slate-300 bg-white px-6 py-16 text-center"
        >
          <div class="flex h-12 w-12 items-center justify-center rounded-2xl bg-indigo-50 text-xl">
            🔍
          </div>
          <h3 class="mt-3 text-base font-semibold text-slate-800">{{ t('workspace.emptyResultTitle') }}</h3>
          <p class="mt-1 max-w-md text-sm text-slate-500">{{ t('workspace.emptyResultDesc') }}</p>
        </div>
      </section>
    </div>
  </div>
</template>
