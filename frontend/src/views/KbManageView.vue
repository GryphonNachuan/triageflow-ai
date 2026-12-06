<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { ElMessage, ElMessageBox } from 'element-plus'
import { kbApi } from '@/api'
import { useAuthStore } from '@/stores/auth'
import type { KbDocument, KbSearchResult } from '@/types'

const { t } = useI18n()
const auth = useAuthStore()

const docs = ref<KbDocument[]>([])
const total = ref(0)
const page = ref(1)
const keyword = ref('')
const loading = ref(false)

// RAG semantic search tester
const ragQuery = ref('')
const ragLoading = ref(false)
const ragResults = ref<KbSearchResult[]>([])

// Create / Edit modal
const dialogVisible = ref(false)
const editingId = ref<number | null>(null)
const saving = ref(false)
const form = ref({ title: '', category: 'General', tags: '', contentMd: '' })

async function fetchDocs() {
  loading.value = true
  try {
    const { data } = await kbApi.list({ keyword: keyword.value || undefined, page: page.value, size: 10 })
    docs.value = data.data.records
    total.value = data.data.total
  } finally {
    loading.value = false
  }
}

async function runRagSearch() {
  if (!ragQuery.value.trim()) return
  ragLoading.value = true
  try {
    const { data } = await kbApi.search(ragQuery.value.trim(), 3, 0.55)
    ragResults.value = data.data || []
  } finally {
    ragLoading.value = false
  }
}

function openCreate() {
  editingId.value = null
  form.value = { title: '', category: 'General', tags: '', contentMd: '# RCA Title\n\n## Symptoms\n\n## Root Cause\n\n## Resolution\n' }
  dialogVisible.value = true
}

function openEdit(doc: KbDocument) {
  editingId.value = doc.id
  form.value = { title: doc.title, category: doc.category, tags: doc.tags || '', contentMd: doc.contentMd }
  dialogVisible.value = true
}

async function saveDoc() {
  saving.value = true
  try {
    if (editingId.value) {
      await kbApi.update(editingId.value, form.value)
      ElMessage.success('Updated & re-indexed')
    } else {
      await kbApi.create(form.value)
      ElMessage.success('Created & indexed into pgvector')
    }
    dialogVisible.value = false
    fetchDocs()
  } catch (err: any) {
    ElMessage.error(err?.response?.data?.message || 'Operation failed')
  } finally {
    saving.value = false
  }
}

async function handleReindex(id: number) {
  try {
    await kbApi.reindex(id)
    ElMessage.success('Re-indexed successfully')
    fetchDocs()
  } catch (err: any) {
    ElMessage.error(err?.response?.data?.message || 'Reindex failed')
  }
}

async function handleDelete(doc: KbDocument) {
  await ElMessageBox.confirm(`Delete "${doc.title}" and remove its vectors?`, 'Confirm Delete', { type: 'warning' })
  try {
    await kbApi.delete(doc.id)
    ElMessage.success('Deleted document & vectors')
    fetchDocs()
  } catch (err: any) {
    ElMessage.error(err?.response?.data?.message || 'Delete failed')
  }
}

onMounted(fetchDocs)
</script>

<template>
  <div class="space-y-5">
    <div class="flex flex-wrap items-center justify-between gap-3">
      <div>
        <h1 class="text-xl font-bold text-slate-900">{{ t('kb.title') }}</h1>
        <p class="mt-1 text-sm text-slate-500">{{ t('kb.subtitle') }}</p>
      </div>
      <div class="flex items-center gap-2">
        <el-button type="primary" :disabled="!auth.isAdmin" @click="openCreate">
          + {{ t('kb.addDoc') }}
        </el-button>
      </div>
    </div>

    <el-alert v-if="!auth.isAdmin" type="info" :title="t('kb.adminHint')" show-icon :closable="false" />

    <!-- Semantic RAG Tester -->
    <div class="rounded-xl border border-slate-200 bg-white p-4 shadow-sm">
      <div class="mb-2 text-xs font-semibold uppercase tracking-wide text-slate-500">
        🔎 {{ t('kb.ragTestTitle') }}
      </div>
      <div class="flex gap-2">
        <el-input
          v-model="ragQuery"
          :placeholder="t('kb.ragTestPlaceholder')"
          @keyup.enter="runRagSearch"
        />
        <el-button type="primary" plain :loading="ragLoading" @click="runRagSearch">
          {{ t('kb.ragSearchBtn') }}
        </el-button>
      </div>
      <div v-if="ragResults.length > 0" class="mt-3 space-y-2">
        <div
          v-for="(hit, idx) in ragResults"
          :key="idx"
          class="rounded-lg border border-indigo-100 bg-indigo-50/50 p-3 text-xs"
        >
          <div class="flex items-center justify-between font-semibold text-indigo-900">
            <span>[{{ hit.category }}] {{ hit.title }}</span>
            <span class="rounded bg-indigo-600 px-2 py-0.5 font-mono text-[11px] text-white">
              score: {{ (hit.score * 100).toFixed(1) }}%
            </span>
          </div>
          <p class="mt-1 line-clamp-2 text-slate-600">{{ hit.snippet }}</p>
        </div>
      </div>
    </div>

    <!-- Documents Table -->
    <div class="rounded-xl border border-slate-200 bg-white p-4 shadow-sm">
      <div class="mb-3 flex gap-2">
        <el-input
          v-model="keyword"
          :placeholder="t('kb.searchPlaceholder')"
          clearable
          class="max-w-sm"
          @keyup.enter="fetchDocs"
          @clear="fetchDocs"
        />
        <el-button @click="fetchDocs">Filter</el-button>
      </div>

      <el-table :data="docs" v-loading="loading" stripe>
        <el-table-column prop="id" label="ID" width="70" />
        <el-table-column prop="title" label="Title" min-width="260" />
        <el-table-column prop="category" :label="t('kb.category')" width="120">
          <template #default="{ row }">
            <el-tag size="small">{{ row.category }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="chunkCount" :label="t('kb.chunks')" width="90" align="center" />
        <el-table-column prop="tags" :label="t('kb.tags')" min-width="180" />
        <el-table-column :label="t('kb.actions')" width="220" fixed="right">
          <template #default="{ row }">
            <el-button size="small" link type="primary" :disabled="!auth.isAdmin" @click="openEdit(row)">
              {{ t('kb.edit') }}
            </el-button>
            <el-button size="small" link type="warning" :disabled="!auth.isAdmin" @click="handleReindex(row.id)">
              {{ t('kb.reindex') }}
            </el-button>
            <el-button size="small" link type="danger" :disabled="!auth.isAdmin" @click="handleDelete(row)">
              {{ t('kb.delete') }}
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
          @current-change="fetchDocs"
        />
      </div>
    </div>

    <!-- Create / Edit Dialog -->
    <el-dialog v-model="dialogVisible" :title="editingId ? 'Edit RCA Article' : 'New RCA Article'" width="680px">
      <el-form label-position="top">
        <el-form-item label="Title">
          <el-input v-model="form.title" />
        </el-form-item>
        <div class="grid grid-cols-2 gap-3">
          <el-form-item label="Category">
            <el-input v-model="form.category" placeholder="Nginx / Webhook / Mobile / Database" />
          </el-form-item>
          <el-form-item label="Tags">
            <el-input v-model="form.tags" placeholder="comma,separated,tags" />
          </el-form-item>
        </div>
        <el-form-item label="Markdown Content">
          <el-input v-model="form.contentMd" type="textarea" :rows="10" class="font-mono text-xs" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">Cancel</el-button>
        <el-button type="primary" :loading="saving" @click="saveDoc">Save & Vectorize</el-button>
      </template>
    </el-dialog>
  </div>
</template>
