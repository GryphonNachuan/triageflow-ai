<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { triageApi } from '@/api'
import RdBriefCard from '@/components/RdBriefCard.vue'
import EmailDraftCard from '@/components/EmailDraftCard.vue'
import type { TicketDetail, TriageTicketSummary } from '@/types'

const { t } = useI18n()

const tickets = ref<TriageTicketSummary[]>([])
const total = ref(0)
const page = ref(1)
const loading = ref(false)

const drawerVisible = ref(false)
const activeDetail = ref<TicketDetail | null>(null)

async function fetchTickets() {
  loading.value = true
  try {
    const { data } = await triageApi.listTickets(page.value, 10)
    tickets.value = data.data.records
    total.value = data.data.total
  } finally {
    loading.value = false
  }
}

async function openDetail(id: number) {
  const { data } = await triageApi.getTicket(id)
  activeDetail.value = data.data
  drawerVisible.value = true
}

function onUpdated(updated: TicketDetail) {
  activeDetail.value = updated
  fetchTickets()
}

onMounted(fetchTickets)
</script>

<template>
  <div class="space-y-5">
    <div>
      <h1 class="text-xl font-bold text-slate-900">{{ t('history.title') }}</h1>
      <p class="mt-1 text-sm text-slate-500">{{ t('history.subtitle') }}</p>
    </div>

    <div class="rounded-xl border border-slate-200 bg-white p-4 shadow-sm">
      <el-table :data="tickets" v-loading="loading" stripe>
        <el-table-column prop="ticketNo" :label="t('history.ticketNo')" width="170">
          <template #default="{ row }">
            <span class="font-mono text-xs font-semibold text-indigo-700">{{ row.ticketNo }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="customerIssue" :label="t('history.issue')" min-width="260" show-overflow-tooltip />
        <el-table-column prop="piiMaskedCount" :label="t('history.piiMasked')" width="100" align="center" />
        <el-table-column prop="emailTone" :label="t('history.tone')" width="110" />
        <el-table-column prop="feedbackStatus" :label="t('history.feedback')" width="110">
          <template #default="{ row }">
            <el-tag
              size="small"
              :type="row.feedbackStatus === 'ACCURATE' ? 'success' : row.feedbackStatus === 'INACCURATE' ? 'danger' : 'info'"
            >
              {{ row.feedbackStatus }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="promotedToKb" :label="t('history.kbStatus')" width="110" align="center">
          <template #default="{ row }">
            <el-tag size="small" :type="row.promotedToKb ? 'warning' : 'info'">
              {{ row.promotedToKb ? 'Promoted' : '—' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="" width="100" fixed="right">
          <template #default="{ row }">
            <el-button size="small" type="primary" link @click="openDetail(row.id)">
              {{ t('history.viewDetail') }}
            </el-button>
          </template>
        </el-table-column>
      </el-table>

      <div class="mt-4 flex justify-end">
        <el-pagination
          v-model:current-page="page"
          :page-size="10"
          :total="total"
          layout="total, prev, pager, next"
          @current-change="fetchTickets"
        />
      </div>
    </div>

    <el-drawer v-model="drawerVisible" :title="activeDetail?.ticketNo || 'Ticket Detail'" size="65%">
      <div v-if="activeDetail" class="space-y-4">
        <RdBriefCard :ticket="activeDetail" />
        <EmailDraftCard :ticket="activeDetail" @updated="onUpdated" />
      </div>
    </el-drawer>
  </div>
</template>
