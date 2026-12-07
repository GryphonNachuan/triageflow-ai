import axios from 'axios'
import { fetchEventSource } from '@microsoft/fetch-event-source'
import type {
  ApiResponse,
  KbDocument,
  KbSearchResult,
  PageResult,
  SseStepEvent,
  TicketDetail,
  TriagePreset,
  TriageTicketSummary
} from '@/types'

export const http = axios.create({
  baseURL: '/api/v1',
  timeout: 60000
})

http.interceptors.request.use((config) => {
  const token = localStorage.getItem('tf_token')
  if (token) {
    config.headers.Authorization = `Bearer ${token}`
  }
  return config
})

export const authApi = {
  demoSwitch: (role: 'ADMIN' | 'TSE') =>
    http.post<ApiResponse<{ token: string; username: string; role: 'ADMIN' | 'TSE'; displayName: string }>>(
      '/auth/demo-switch',
      { role }
    ),
  me: () => http.get<ApiResponse<{ authenticated: boolean; username: string; role: 'ADMIN' | 'TSE' }>>('/auth/me')
}

export const triageApi = {
  getPresets: () => http.get<ApiResponse<TriagePreset[]>>('/triage/presets'),
  listTickets: (page = 1, size = 10, keyword?: string, feedbackStatus?: string) =>
    http.get<ApiResponse<PageResult<TriageTicketSummary>>>('/triage/tickets', {
      params: { page, size, keyword: keyword || undefined, feedbackStatus: feedbackStatus || undefined }
    }),
  getTicket: (id: number) => http.get<ApiResponse<TicketDetail>>(`/triage/tickets/${id}`),
  regenerateEmail: (id: number, tone: string, language?: 'EN' | 'ZH') =>
    http.post<ApiResponse<TicketDetail>>(`/triage/tickets/${id}/regenerate-email`, { tone, language }),
  submitFeedback: (id: number, status: 'ACCURATE' | 'INACCURATE') =>
    http.post<ApiResponse<TicketDetail>>(`/triage/tickets/${id}/feedback`, { status }),
  promoteToKb: (
    id: number,
    payload: { title?: string; category?: string; tags?: string; contentMd?: string; previewOnly?: boolean } = {}
  ) =>
    http.post<
      ApiResponse<{
        ticketId: number
        previewOnly: boolean
        draft: { title: string; category: string; tags: string; contentMd: string } | null
        kbDocument: KbDocument | null
      }>
    >(`/triage/tickets/${id}/promote-kb`, payload),

  analyzeSse: async (
    formData: FormData,
    handlers: {
      onStep: (ev: SseStepEvent) => void
      onResult: (detail: TicketDetail) => void
      onDone: () => void
      onError: (msg: string) => void
    },
    signal?: AbortSignal
  ) => {
    const token = localStorage.getItem('tf_token')
    const headers: Record<string, string> = {}
    if (token) {
      headers.Authorization = `Bearer ${token}`
    }

    await fetchEventSource('/api/v1/triage/analyze', {
      method: 'POST',
      headers,
      body: formData,
      signal,
      openWhenHidden: true,
      async onopen(response) {
        if (!response.ok) {
          const text = await response.text()
          throw new Error(text || `HTTP ${response.status}`)
        }
      },
      onmessage(msg) {
        if (!msg.data) return
        if (msg.event === 'step') {
          handlers.onStep(JSON.parse(msg.data))
        } else if (msg.event === 'result') {
          handlers.onResult(JSON.parse(msg.data))
        } else if (msg.event === 'done') {
          handlers.onDone()
        } else if (msg.event === 'error') {
          const parsed = JSON.parse(msg.data)
          handlers.onError(parsed.message || 'Diagnosis failed')
        }
      },
      onerror(err) {
        handlers.onError(err instanceof Error ? err.message : 'SSE connection error')
        throw err
      }
    })
  }
}

export const kbApi = {
  list: (params: { category?: string; keyword?: string; page?: number; size?: number }) =>
    http.get<ApiResponse<PageResult<KbDocument>>>('/kb/documents', { params }),
  get: (id: number) => http.get<ApiResponse<KbDocument>>(`/kb/documents/${id}`),
  create: (payload: { title: string; category: string; tags: string; contentMd: string }) =>
    http.post<ApiResponse<KbDocument>>('/kb/documents', payload),
  update: (id: number, payload: { title: string; category: string; tags: string; contentMd: string }) =>
    http.put<ApiResponse<KbDocument>>(`/kb/documents/${id}`, payload),
  upload: (formData: FormData) =>
    http.post<ApiResponse<KbDocument>>('/kb/documents/upload', formData),
  reindex: (id: number) => http.post<ApiResponse<KbDocument>>(`/kb/documents/${id}/reindex`),
  delete: (id: number) => http.delete<ApiResponse<void>>(`/kb/documents/${id}`),
  search: (query: string, topK = 3, threshold = 0.55) =>
    http.get<ApiResponse<KbSearchResult[]>>('/kb/search', { params: { query, topK, threshold } })
}
