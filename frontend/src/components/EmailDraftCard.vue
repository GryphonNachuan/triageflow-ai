<script setup lang="ts">
import { computed, ref, watch } from 'vue'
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

// Inline draft editing state
const editingDraft = ref(false)
const editableSubject = ref('')
const editableBody = ref('')

// Promote-to-KB preview & edit modal
const promoteDialogVisible = ref(false)
const promoteSaving = ref(false)
const promoteForm = ref({ title: '', category: 'General', tags: '', contentMd: '' })

const tones = ['FORMAL', 'APOLOGETIC', 'CONCISE'] as const
const languages = ['EN', 'ZH'] as const

const currentLang = computed<'EN' | 'ZH'>(() => props.ticket.replyLanguage || 'EN')

watch(
  () => props.ticket.customerReply,
  (reply) => {
    editableSubject.value = reply?.subjectEn || ''
    editableBody.value = reply?.emailBodyEn || ''
  },
  { immediate: true }
)

async function copyEmail() {
  const prefix = currentLang.value === 'ZH' ? '主题：' : 'Subject: '
  const full = `${prefix}${editableSubject.value}\n\n${editableBody.value}`
  try {
    await navigator.clipboard.writeText(full)
    ElMessage.success(t('rdBrief.copied'))
  } catch {
    ElMessage.warning(t('common.clipboardUnavailable'))
  }
}

async function handleRegenerate(tone: string, lang: 'EN' | 'ZH') {
  regenerating.value = true
  try {
    const { data } = await triageApi.regenerateEmail(props.ticket.id, tone, lang)
    editingDraft.value = false
    emit('updated', data.data)
    ElMessage.success(t('emailCard.regeneratedMsg', { lang: lang === 'ZH' ? '中文' : 'EN', tone }))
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
    ElMessage.success(t('emailCard.feedbackSaved', { status }))
  } catch (err: any) {
    ElMessage.error(err?.response?.data?.message || 'Failed to save feedback')
  } finally {
    feedbackLoading.value = false
  }
}

async function openPromotePreview() {
  if (!auth.isAdmin) {
    ElMessage.warning(t('emailCard.adminOnlyHint'))
    return
  }
  promoting.value = true
  try {
    const { data } = await triageApi.promoteToKb(props.ticket.id, { previewOnly: true })
    const draft = data.data.draft
    promoteForm.value = {
      title: draft?.title || `RCA: ${props.ticket.ticketNo}`,
      category: draft?.category || 'General',
      tags: draft?.tags || '',
      contentMd: draft?.contentMd || ''
    }
    promoteDialogVisible.value = true
  } catch (err: any) {
    ElMessage.error(err?.response?.data?.message || 'Failed to generate RCA draft')
  } finally {
    promoting.value = false
  }
}

async function confirmPromoteKb() {
  promoteSaving.value = true
  try {
    const { data } = await triageApi.promoteToKb(props.ticket.id, {
      title: promoteForm.value.title,
      category: promoteForm.value.category,
      tags: promoteForm.value.tags,
      contentMd: promoteForm.value.contentMd,
      previewOnly: false
    })
    promoteDialogVisible.value = false
    emit('updated', { ...props.ticket, promotedToKb: true })
    ElMessage.success(t('emailCard.promoteSuccess', { title: data.data.kbDocument?.title || promoteForm.value.title }))
  } catch (err: any) {
    ElMessage.error(err?.response?.data?.message || 'Failed to promote to KB')
  } finally {
    promoteSaving.value = false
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
      <div class="flex items-center gap-2">
        <el-button size="small" plain @click="editingDraft = !editingDraft">
          ✏️ {{ editingDraft ? t('emailCard.doneEdit') : t('emailCard.editMode') }}
        </el-button>
        <el-button size="small" type="success" plain @click="copyEmail">
          {{ t('emailCard.copyEmail') }}
        </el-button>
      </div>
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

    <!-- Email Subject & Body (Read-only or Inline Editable) -->
    <div class="mt-4 rounded-lg border border-slate-200 bg-slate-50/70 p-4 text-sm">
      <template v-if="editingDraft">
        <div class="mb-2">
          <label class="mb-1 block text-xs font-semibold text-slate-600">{{ t('emailCard.subject') }}</label>
          <el-input v-model="editableSubject" size="small" />
        </div>
        <el-input v-model="editableBody" type="textarea" :rows="10" />
      </template>
      <template v-else>
        <div class="border-b border-slate-200 pb-2 text-xs text-slate-600">
          <span class="font-semibold">{{ t('emailCard.subject') }}:</span>
          <span class="ml-1.5 font-medium text-slate-900">{{ editableSubject }}</span>
        </div>
        <div class="mt-3 whitespace-pre-line leading-relaxed text-slate-800">
          {{ editableBody }}
        </div>
      </template>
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
        @click="openPromotePreview"
      >
        {{ ticket.promotedToKb ? `✓ ${t('emailCard.promoted')}` : `⚡ ${t('emailCard.promoteKb')}` }}
      </el-button>
    </div>

    <!-- Promote to KB Review & Edit Modal -->
    <el-dialog v-model="promoteDialogVisible" :title="t('emailCard.promoteDialogTitle')" width="700px">
      <el-form label-position="top">
        <el-form-item :label="t('kb.docTitle')">
          <el-input v-model="promoteForm.title" />
        </el-form-item>
        <div class="grid grid-cols-2 gap-3">
          <el-form-item :label="t('kb.category')">
            <el-input v-model="promoteForm.category" />
          </el-form-item>
          <el-form-item :label="t('kb.tags')">
            <el-input v-model="promoteForm.tags" />
          </el-form-item>
        </div>
        <el-form-item :label="t('kb.contentMd')">
          <el-input v-model="promoteForm.contentMd" type="textarea" :rows="12" class="font-mono text-xs" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="promoteDialogVisible = false">{{ t('common.cancel') }}</el-button>
        <el-button type="primary" :loading="promoteSaving" @click="confirmPromoteKb">
          {{ t('emailCard.promoteConfirmBtn') }}
        </el-button>
      </template>
    </el-dialog>
  </div>
</template>
