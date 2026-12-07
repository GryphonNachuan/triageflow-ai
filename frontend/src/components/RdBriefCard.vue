<script setup lang="ts">
import { computed, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { ElMessage } from 'element-plus'
import { kbApi } from '@/api'
import type { KbDocument, TicketDetail } from '@/types'

const props = defineProps<{
  ticket: TicketDetail
}>()

const { t } = useI18n()

const showSanitizedLog = ref(false)
const kbDrawerVisible = ref(false)
const kbLoading = ref(false)
const activeKbDoc = ref<KbDocument | null>(null)

const severityClass = computed(() => {
  const sev = props.ticket.rdBrief?.severity || 'P2'
  switch (sev) {
    case 'P0':
      return 'bg-rose-600 text-white'
    case 'P1':
      return 'bg-orange-500 text-white'
    case 'P2':
      return 'bg-amber-500 text-white'
    default:
      return 'bg-slate-600 text-white'
  }
})

// Safely tokenize sanitized log lines to highlight [REDACTED_*] markers without v-html
const highlightedLogSegments = computed(() => {
  const raw = props.ticket.rawLogSummary || ''
  if (!raw) return []
  const regex = /(\[REDACTED_[A-Z_]+\])/g
  return raw.split(regex).map((part) => ({
    text: part,
    redacted: /^\[REDACTED_[A-Z_]+\]$/.test(part)
  }))
})

async function copyText(text: string) {
  try {
    await navigator.clipboard.writeText(text)
    ElMessage.success(t('rdBrief.copied'))
  } catch {
    ElMessage.warning(t('common.clipboardUnavailable'))
  }
}

async function openKbArticle(docId: number) {
  kbDrawerVisible.value = true
  kbLoading.value = true
  activeKbDoc.value = null
  try {
    const { data } = await kbApi.get(docId)
    activeKbDoc.value = data.data
  } catch (err: any) {
    ElMessage.error(err?.response?.data?.message || 'Failed to load article')
    kbDrawerVisible.value = false
  } finally {
    kbLoading.value = false
  }
}

function copyJiraMarkdown() {
  const b = props.ticket.rdBrief
  if (!b) return
  const lines = [
    `## [${props.ticket.ticketNo}] ${b.severity} 研发排查交接单`,
    `- **置信度**: ${b.confidenceScore}%`,
    `- **Trace / Request-ID**: ${props.ticket.extractedTraceIds.join(', ') || 'N/A'}`,
    `- **已脱敏 PII 项**: ${props.ticket.piiMaskedCount}`,
    '',
    `### 核心问题摘要`,
    b.issueSummaryZh,
    '',
    `### 疑似根因分析`,
    b.suspectedRootCauseZh,
    '',
    `### 关键报错证据`,
    ...(b.keyErrorEvidence || []).map((e) => `- \`${e}\``),
    '',
    `### 建议排查命令`,
    '```bash',
    ...(b.nextDebugCommands || []),
    '```',
    '',
    `### 命中知识库`,
    ...(props.ticket.matchedKbDocs || []).map(
      (k) => `- [${k.category}] ${k.title} (score: ${(k.score * 100).toFixed(1)}%)`
    )
  ]
  copyText(lines.join('\n'))
}
</script>

<template>
  <div v-if="ticket.rdBrief" class="rounded-xl border border-slate-200 bg-white p-5 shadow-sm">
    <div class="flex flex-wrap items-center justify-between gap-2 border-b border-slate-100 pb-3">
      <div class="flex items-center gap-2.5">
        <span class="rounded-md px-2 py-0.5 text-xs font-bold" :class="severityClass">
          {{ ticket.rdBrief.severity }}
        </span>
        <h3 class="text-base font-semibold text-slate-900">{{ t('rdBrief.title') }}</h3>
        <span class="rounded bg-slate-100 px-2 py-0.5 font-mono text-xs text-slate-600">
          {{ ticket.ticketNo }}
        </span>
      </div>
      <div class="flex items-center gap-2">
        <el-button
          v-if="ticket.rawLogSummary"
          size="small"
          plain
          @click="showSanitizedLog = !showSanitizedLog"
        >
          🛡️ {{ showSanitizedLog ? t('rdBrief.hideSanitizedLog') : t('rdBrief.showSanitizedLog') }}
        </el-button>
        <el-button size="small" type="primary" plain @click="copyJiraMarkdown">
          {{ t('rdBrief.copyJira') }}
        </el-button>
      </div>
    </div>

    <!-- Low Confidence Warning -->
    <el-alert
      v-if="ticket.rdBrief.confidenceScore < 60"
      type="warning"
      :title="t('rdBrief.lowConfidenceWarning')"
      show-icon
      :closable="false"
      class="mt-3"
    />

    <!-- Metrics bar -->
    <div class="mt-3 flex flex-wrap items-center gap-4 text-xs text-slate-600">
      <div class="flex items-center gap-2">
        <span>{{ t('rdBrief.confidence') }}:</span>
        <div class="h-2 w-28 overflow-hidden rounded-full bg-slate-200">
          <div
            class="h-full rounded-full transition-all"
            :class="ticket.rdBrief.confidenceScore < 60 ? 'bg-amber-500' : 'bg-indigo-600'"
            :style="{ width: `${Math.min(100, Math.max(0, ticket.rdBrief.confidenceScore))}%` }"
          />
        </div>
        <span class="font-semibold text-slate-800">{{ ticket.rdBrief.confidenceScore }}%</span>
      </div>
      <div>
        {{ t('rdBrief.piiMasked') }}:
        <span class="font-semibold text-emerald-700">{{ ticket.piiMaskedCount }}</span>
      </div>
      <div v-if="ticket.extractedTraceIds.length > 0" class="flex flex-wrap items-center gap-1">
        <span>{{ t('rdBrief.traceIds') }}:</span>
        <span
          v-for="tid in ticket.extractedTraceIds"
          :key="tid"
          class="rounded bg-indigo-50 px-1.5 py-0.5 font-mono text-[11px] text-indigo-700"
        >
          {{ tid }}
        </span>
      </div>
    </div>

    <!-- Collapsible Sanitized Log Preview -->
    <div
      v-if="showSanitizedLog && ticket.rawLogSummary"
      class="mt-3 rounded-lg border border-emerald-200 bg-slate-950 p-3"
    >
      <div class="mb-1.5 flex items-center justify-between text-[11px] font-semibold text-emerald-400">
        <span>🛡️ {{ t('rdBrief.sanitizedLogTitle') }}</span>
      </div>
      <pre class="max-h-56 overflow-auto whitespace-pre-wrap break-all font-mono text-[11px] leading-relaxed text-slate-200"><template v-for="(seg, idx) in highlightedLogSegments" :key="idx"><span v-if="seg.redacted" class="rounded bg-emerald-500/25 px-1 font-semibold text-emerald-300">{{ seg.text }}</span><template v-else>{{ seg.text }}</template></template></pre>
    </div>

    <!-- Summary & Root Cause -->
    <div class="mt-4 space-y-3 text-sm leading-relaxed">
      <div>
        <div class="text-xs font-semibold uppercase tracking-wide text-slate-500">
          {{ t('rdBrief.issueSummary') }}
        </div>
        <p class="mt-1 text-slate-800">{{ ticket.rdBrief.issueSummaryZh }}</p>
      </div>

      <div>
        <div class="text-xs font-semibold uppercase tracking-wide text-slate-500">
          {{ t('rdBrief.rootCause') }}
        </div>
        <p class="mt-1 whitespace-pre-line text-slate-800">{{ ticket.rdBrief.suspectedRootCauseZh }}</p>
      </div>

      <!-- Evidence -->
      <div v-if="ticket.rdBrief.keyErrorEvidence?.length">
        <div class="text-xs font-semibold uppercase tracking-wide text-slate-500">
          {{ t('rdBrief.evidence') }}
        </div>
        <ul class="mt-1.5 space-y-1">
          <li
            v-for="(ev, i) in ticket.rdBrief.keyErrorEvidence"
            :key="i"
            class="rounded bg-rose-50/70 px-2.5 py-1.5 font-mono text-xs text-rose-900"
          >
            {{ ev }}
          </li>
        </ul>
      </div>

      <!-- Debug commands -->
      <div v-if="ticket.rdBrief.nextDebugCommands?.length">
        <div class="text-xs font-semibold uppercase tracking-wide text-slate-500">
          {{ t('rdBrief.debugCommands') }}
        </div>
        <div class="mt-1.5 space-y-1.5">
          <div
            v-for="(cmd, i) in ticket.rdBrief.nextDebugCommands"
            :key="i"
            class="group flex items-start justify-between gap-2 rounded-lg bg-slate-900 px-3 py-2 font-mono text-xs text-slate-100"
          >
            <code class="break-all">{{ cmd }}</code>
            <button
              type="button"
              class="shrink-0 rounded bg-slate-700 px-2 py-0.5 text-[11px] text-slate-200 hover:bg-slate-600"
              @click="copyText(cmd)"
            >
              {{ t('common.copy') }}
            </button>
          </div>
        </div>
      </div>

      <!-- Referenced KB (clickable to open full RCA article) -->
      <div v-if="ticket.matchedKbDocs?.length">
        <div class="text-xs font-semibold uppercase tracking-wide text-slate-500">
          {{ t('rdBrief.referencedKb') }}
        </div>
        <div class="mt-1.5 flex flex-wrap gap-2">
          <button
            v-for="kb in ticket.matchedKbDocs"
            :key="kb.docId"
            type="button"
            @click="openKbArticle(kb.docId)"
            class="inline-flex items-center gap-1.5 rounded-lg border border-indigo-200 bg-indigo-50/60 px-2.5 py-1 text-xs text-indigo-900 transition hover:border-indigo-400 hover:bg-indigo-100"
          >
            <span class="rounded bg-indigo-600 px-1.5 py-0.5 text-[10px] font-semibold text-white">
              {{ kb.category }}
            </span>
            <span class="font-medium underline-offset-2 hover:underline">{{ kb.title }}</span>
            <span class="font-mono text-[11px] text-indigo-700">
              {{ (kb.score * 100).toFixed(1) }}%
            </span>
          </button>
        </div>
      </div>
    </div>

    <!-- KB Article Preview Drawer -->
    <el-drawer v-model="kbDrawerVisible" :title="activeKbDoc?.title || t('rdBrief.kbArticlePreview')" size="52%">
      <div v-if="kbLoading" class="py-10 text-center text-sm text-slate-500">{{ t('common.loading') }}</div>
      <div v-else-if="activeKbDoc" class="space-y-3">
        <div class="flex flex-wrap items-center gap-2 text-xs text-slate-600">
          <el-tag size="small">{{ activeKbDoc.category }}</el-tag>
          <span v-if="activeKbDoc.tags" class="font-mono text-slate-500">{{ activeKbDoc.tags }}</span>
          <span class="ml-auto text-slate-400">{{ t('kb.chunks') }}: {{ activeKbDoc.chunkCount }}</span>
        </div>
        <pre class="whitespace-pre-wrap rounded-lg border border-slate-200 bg-slate-50 p-4 font-mono text-xs leading-relaxed text-slate-800">{{ activeKbDoc.contentMd }}</pre>
      </div>
    </el-drawer>
  </div>
</template>
