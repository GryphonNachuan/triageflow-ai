<script setup lang="ts">
import { computed, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { ElMessage } from 'element-plus'
import { triageApi } from '@/api'
import { useAuthStore } from '@/stores/auth'
import type { TicketDetail } from '@/types'

const props = defineProps<{
  ticket: TicketDetail
}>()

const emit = defineEmits<{
  (e: 'updated', ticket: TicketDetail): void
}>()

const { t } = useI18n()
const auth = useAuthStore()

const regenerating = ref(false)
const feedbackLoading = ref(false)
const promoting = ref(false)

const tones = ['FORMAL', 'APOLOGETIC', 'CONCISE'] as const
const languages = ['EN', 'ZH'] as const

const currentLang = computed<'EN' | 'ZH'>(() => props.ticket.replyLanguage || 'EN')

async function copyEmail() {
  const r = props.ticket.customerReply
  if (!r) return
  const prefix = currentLang.value === 'ZH' ? '主题：' : 'Subject: '
  const full = `${prefix}${r.subjectEn}\n\n${r.emailBodyEn}`
  try {
    await navigator.clipboard.writeText(full)
    ElMessage.success(t('rdBrief.copied'))
  } catch {
    ElMessage.warning('Clipboard unavailable')
  }
}

async function handleRegenerate(tone: string, lang: 'EN' | 'ZH') {
  regenerating.value = true
  try {
    const { data } = await triageApi.regenerateEmail(props.ticket.id, tone, lang)
    emit('updated', data.data)
    ElMessage.success(`Updated (${lang} / ${tone})`)
  } catch (err: any) {
    ElMessage.error(err?.response?.data?.message || 'Failed to regenerate email')
  } finally {
    regenerating.value = false
  }
}

async function handleFeedback(status: 'ACCURATE' | 'INACCURATE') {
  feedbackLoading.value = true
  try {
    const { data } = await triageApi.submitFeedback(props.ticket.id, status)
    emit('updated', data.data)
    ElMessage.success(`Feedback saved: ${status}`)
  } catch (err: any) {
    ElMessage.error(err?.response?.data?.message || 'Failed to save feedback')
  } finally {
    feedbackLoading.value = false
  }
}

async function handlePromoteKb() {
  if (!auth.isAdmin) {
    ElMessage.warning(t('emailCard.adminOnlyHint'))
    return
  }
  promoting.value = true
  try {
    const { data } = await triageApi.promoteToKb(props.ticket.id, { previewOnly: false })
    emit('updated', { ...props.ticket, promotedToKb: true })
    ElMessage.success(`Promoted to KB: ${data.data.kbDocument?.title || 'Done'}`)
  } catch (err: any) {
    ElMessage.error(err?.response?.data?.message || 'Failed to promote to KB')
  } finally {
    promoting.value = false
  }
}
</script>

<template>
  <div v-if="ticket.customerReply" class="rounded-xl border border-slate-200 bg-white p-5 shadow-sm">
    <div class="flex flex-wrap items-center justify-between gap-2 border-b border-slate-100 pb-3">
      <div class="flex items-center gap-2">
        <h3 class="text-base font-semibold text-slate-900">{{ t('emailCard.title') }}</h3>
        <span class="rounded-full bg-indigo-100 px-2.5 py-0.5 text-xs font-semibold text-indigo-800">
          {{ currentLang === 'ZH' ? '中文' : 'EN' }}
        </span>
        <span class="rounded-full bg-sky-100 px-2.5 py-0.5 text-xs font-semibold text-sky-800">
          {{ ticket.emailTone }}
        </span>
      </div>
      <el-button size="small" type="success" plain @click="copyEmail">
        {{ t('emailCard.copyEmail') }}
      </el-button>
    </div>

    <!-- Tone & Language Switcher -->
    <div class="mt-3 flex flex-wrap items-center justify-between gap-3 text-xs">
      <div class="flex flex-wrap items-center gap-1.5">
        <span class="text-slate-500">{{ t('emailCard.regenerateTone') }}</span>
        <el-button
          v-for="tone in tones"
          :key="tone"
          size="small"
          :type="ticket.emailTone === tone ? 'primary' : 'default'"
          :loading="regenerating"
          @click="handleRegenerate(tone, currentLang)"
        >
          {{ t(`workspace.tones.${tone}`) }}
        </el-button>
      </div>

      <div class="flex items-center gap-1.5">
        <span class="text-slate-500">{{ t('emailCard.regenerateLang') }}</span>
        <el-button
          v-for="lang in languages"
          :key="lang"
          size="small"
          :type="currentLang === lang ? 'primary' : 'default'"
          :loading="regenerating"
          @click="handleRegenerate(ticket.emailTone, lang)"
        >
          {{ t(`workspace.languages.${lang}`) }}
        </el-button>
      </div>
    </div>

    <!-- Email Subject & Body -->
    <div class="mt-4 rounded-lg border border-slate-200 bg-slate-50/70 p-4 text-sm">
      <div class="border-b border-slate-200 pb-2 text-xs text-slate-600">
        <span class="font-semibold">{{ t('emailCard.subject') }}:</span>
        <span class="ml-1.5 font-medium text-slate-900">{{ ticket.customerReply.subjectEn }}</span>
      </div>
      <div class="mt-3 whitespace-pre-line leading-relaxed text-slate-800">
        {{ ticket.customerReply.emailBodyEn }}
      </div>
    </div>

    <!-- Missing Info Needed -->
    <div v-if="ticket.customerReply.infoNeededFromCustomerEn?.length" class="mt-3">
      <div class="text-xs font-semibold uppercase tracking-wide text-slate-500">
        {{ t('emailCard.infoNeeded') }}
      </div>
      <ul class="mt-1 list-disc space-y-0.5 pl-5 text-xs text-slate-700">
        <li v-for="(item, i) in ticket.customerReply.infoNeededFromCustomerEn" :key="i">
          {{ item }}
        </li>
      </ul>
    </div>

    <!-- Feedback & Promote to KB Flywheel -->
    <div class="mt-4 flex flex-wrap items-center justify-between gap-3 border-t border-slate-100 pt-3">
      <div class="flex items-center gap-2 text-xs">
        <span class="text-slate-500">{{ t('emailCard.feedback') }}</span>
        <el-button
          size="small"
          :type="ticket.feedbackStatus === 'ACCURATE' ? 'success' : 'default'"
          :loading="feedbackLoading"
          @click="handleFeedback('ACCURATE')"
        >
          👍 {{ t('emailCard.accurate') }}
        </el-button>
        <el-button
          size="small"
          :type="ticket.feedbackStatus === 'INACCURATE' ? 'danger' : 'default'"
          :loading="feedbackLoading"
          @click="handleFeedback('INACCURATE')"
        >
          👎 {{ t('emailCard.inaccurate') }}
        </el-button>
      </div>

      <el-button
        size="small"
        type="warning"
        :disabled="ticket.promotedToKb"
        :loading="promoting"
        @click="handlePromoteKb"
      >
        {{ ticket.promotedToKb ? `✓ ${t('emailCard.promoted')}` : `⚡ ${t('emailCard.promoteKb')}` }}
      </el-button>
    </div>
  </div>
</template>
