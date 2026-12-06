<script setup lang="ts">
import { computed } from 'vue'
import { useI18n } from 'vue-i18n'
import { ElMessage } from 'element-plus'
import type { TicketDetail } from '@/types'

const props = defineProps<{
  ticket: TicketDetail
}>()

const { t } = useI18n()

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

async function copyText(text: string) {
  try {
    await navigator.clipboard.writeText(text)
    ElMessage.success(t('rdBrief.copied'))
  } catch {
    ElMessage.warning('Clipboard unavailable')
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
      <el-button size="small" type="primary" plain @click="copyJiraMarkdown">
        {{ t('rdBrief.copyJira') }}
      </el-button>
    </div>

    <!-- Metrics bar -->
    <div class="mt-3 flex flex-wrap items-center gap-4 text-xs text-slate-600">
      <div class="flex items-center gap-2">
        <span>{{ t('rdBrief.confidence') }}:</span>
        <div class="h-2 w-28 overflow-hidden rounded-full bg-slate-200">
          <div
            class="h-full rounded-full bg-indigo-600 transition-all"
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
              Copy
            </button>
          </div>
        </div>
      </div>

      <!-- Referenced KB -->
      <div v-if="ticket.matchedKbDocs?.length">
        <div class="text-xs font-semibold uppercase tracking-wide text-slate-500">
          {{ t('rdBrief.referencedKb') }}
        </div>
        <div class="mt-1.5 flex flex-wrap gap-2">
          <div
            v-for="kb in ticket.matchedKbDocs"
            :key="kb.docId"
            class="inline-flex items-center gap-1.5 rounded-lg border border-indigo-200 bg-indigo-50/60 px-2.5 py-1 text-xs text-indigo-900"
          >
            <span class="rounded bg-indigo-600 px-1.5 py-0.5 text-[10px] font-semibold text-white">
              {{ kb.category }}
            </span>
            <span class="font-medium">{{ kb.title }}</span>
            <span class="font-mono text-[11px] text-indigo-700">
              {{ (kb.score * 100).toFixed(1) }}%
            </span>
          </div>
        </div>
      </div>
    </div>
  </div>
</template>
