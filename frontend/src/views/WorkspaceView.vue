<script setup lang="ts">
import { onMounted, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { ElMessage } from 'element-plus'
import { useTriageStore } from '@/stores/triage'
import { useLocaleStore } from '@/stores/locale'
import SseStepper from '@/components/SseStepper.vue'
import RdBriefCard from '@/components/RdBriefCard.vue'
import EmailDraftCard from '@/components/EmailDraftCard.vue'
import type { TicketDetail, TriagePreset } from '@/types'

const { t } = useI18n()
const triage = useTriageStore()
const localeStore = useLocaleStore()

const customerIssue = ref('')
const logText = ref('')
const selectedFile = ref<File | null>(null)
const isDragging = ref(false)
const tone = ref<'FORMAL' | 'APOLOGETIC' | 'CONCISE'>('FORMAL')
const replyLanguage = ref<'EN' | 'ZH'>(localeStore.current === 'zh-CN' ? 'ZH' : 'EN')
const activePresetKey = ref('')
const fileInputRef = ref<HTMLInputElement | null>(null)

onMounted(() => {
  triage.loadPresets()
})

function isZhLocale() {
  return localeStore.current === 'zh-CN'
}

function getPresetTitle(p: TriagePreset) {
  return isZhLocale() && p.titleZh ? p.titleZh : p.title
}

function getPresetIssue(p: TriagePreset) {
  return isZhLocale() && p.customerIssueZh ? p.customerIssueZh : p.customerIssue
}

watch(
  () => localeStore.current,
  (newLocale) => {
    replyLanguage.value = newLocale === 'zh-CN' ? 'ZH' : 'EN'
    if (activePresetKey.value) {
      const matched = triage.presets.find((p) => p.presetKey === activePresetKey.value)
      if (matched) {
        customerIssue.value = getPresetIssue(matched)
      }
    }
  }
)

function applyPreset(preset: TriagePreset) {
  activePresetKey.value = preset.presetKey
  customerIssue.value = getPresetIssue(preset)
  logText.value = preset.sampleLog.trim()
  tone.value = preset.defaultTone
  selectedFile.value = null
}

function attachFile(file: File | undefined) {
  if (!file) return
  if (file.size > 5 * 1024 * 1024) {
    ElMessage.error(t('workspace.fileTooLarge'))
    return
  }
  selectedFile.value = file
}

function handleFileChange(ev: Event) {
  const input = ev.target as HTMLInputElement
  attachFile(input.files?.[0])
}

function handleDrop(ev: DragEvent) {
  isDragging.value = false
  attachFile(ev.dataTransfer?.files?.[0])
}

function clearFile() {
  selectedFile.value = null
  if (fileInputRef.value) fileInputRef.value.value = ''
}

async function startDiagnosis() {
  if (!customerIssue.value.trim()) {
    ElMessage.warning(t('workspace.issueRequired'))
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
  fd.append('replyLanguage', replyLanguage.value)
  fd.append('uiLocale', localeStore.current)
  if (activePresetKey.value) {
    fd.append('presetKey', activePresetKey.value)
  }

  try {
    await triage.runDiagnosis(fd)
  } catch (err: any) {
    ElMessage.error(err?.message || 'Diagnosis failed')
  }
}

function handleCancel() {
  triage.cancelDiagnosis(t('workspace.cancelledMsg'))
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
        <!-- Demo Presets (Bilingual) -->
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
              <span class="font-medium">{{ getPresetTitle(p) }}</span>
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

            <!-- Real Drag & Drop File Zone -->
            <div
              class="mt-2 flex items-center justify-between rounded-lg border-2 border-dashed px-3 py-2.5 text-xs transition"
              :class="
                isDragging
                  ? 'border-indigo-500 bg-indigo-50 text-indigo-800'
                  : 'border-slate-300 bg-slate-50 text-slate-600 hover:border-indigo-300'
              "
              @dragover.prevent="isDragging = true"
              @dragleave.prevent="isDragging = false"
              @drop.prevent="handleDrop"
            >
              <label class="flex-1 cursor-pointer text-indigo-600 hover:underline">
                <input
                  ref="fileInputRef"
                  type="file"
                  accept=".log,.txt"
                  class="hidden"
                  @change="handleFileChange"
                />
                <span v-if="isDragging">📥 {{ t('workspace.dropActive') }}</span>
                <span v-else-if="selectedFile">📎 {{ selectedFile.name }}</span>
                <span v-else>📎 {{ t('workspace.uploadLog') }}</span>
              </label>
              <button
                v-if="selectedFile"
                type="button"
                class="ml-2 shrink-0 text-rose-600 hover:underline"
                @click="clearFile"
              >
                {{ t('workspace.clearFile') }}
              </button>
            </div>
          </div>

          <!-- Tone, Reply Language & Submit -->
          <div class="space-y-3 pt-1">
            <div class="flex flex-wrap items-center justify-between gap-2">
              <div class="flex items-center gap-2">
                <span class="text-xs font-semibold text-slate-600">{{ t('workspace.tone') }}:</span>
                <el-radio-group v-model="tone" size="small">
                  <el-radio-button value="FORMAL">{{ t('workspace.tones.FORMAL') }}</el-radio-button>
                  <el-radio-button value="APOLOGETIC">{{ t('workspace.tones.APOLOGETIC') }}</el-radio-button>
                  <el-radio-button value="CONCISE">{{ t('workspace.tones.CONCISE') }}</el-radio-button>
                </el-radio-group>
              </div>

              <div class="flex items-center gap-2">
                <span class="text-xs font-semibold text-slate-600">{{ t('workspace.replyLanguage') }}:</span>
                <el-radio-group v-model="replyLanguage" size="small">
                  <el-radio-button value="EN">{{ t('workspace.languages.EN') }}</el-radio-button>
                  <el-radio-button value="ZH">{{ t('workspace.languages.ZH') }}</el-radio-button>
                </el-radio-group>
              </div>
            </div>

            <div class="flex gap-2">
              <el-button
                type="primary"
                size="large"
                :loading="triage.analyzing"
                class="flex-1"
                @click="startDiagnosis"
              >
                {{ triage.analyzing ? t('workspace.analyzing') : t('workspace.startBtn') }}
              </el-button>
              <el-button
                v-if="triage.analyzing"
                type="danger"
                size="large"
                plain
                @click="handleCancel"
              >
                {{ t('workspace.cancelBtn') }}
              </el-button>
            </div>
          </div>
        </div>
      </section>

      <!-- Right Column: Real-Time SSE Stepper + Dual Perspective Cards -->
      <section class="space-y-4 lg:col-span-7">
        <SseStepper
          :steps="triage.steps"
          :analyzing="triage.analyzing"
          :elapsed-seconds="triage.elapsedSeconds"
          @cancel="handleCancel"
        />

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
