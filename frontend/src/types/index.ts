export interface ApiResponse<T> {
  code: number
  message: string
  data: T
}

export interface PageResult<T> {
  records: T[]
  total: number
  size: number
  current: number
}

export interface TriagePreset {
  presetKey: string
  title: string
  titleZh: string
  category: string
  customerIssue: string
  customerIssueZh: string
  sampleLog: string
  defaultTone: 'FORMAL' | 'APOLOGETIC' | 'CONCISE'
}

export interface SseStepEvent {
  step: number
  code: 'PII_MASKING' | 'LOG_DENOISING' | 'RAG_RETRIEVAL' | 'LLM_GENERATION'
  status: 'PENDING' | 'RUNNING' | 'DONE'
  message: string
}

export interface KbRef {
  docId: number
  title: string
  category: string
  score: number
}

export interface RdBrief {
  issueSummaryZh: string
  suspectedRootCauseZh: string
  severity: 'P0' | 'P1' | 'P2' | 'P3' | string
  confidenceScore: number
  keyErrorEvidence: string[]
  nextDebugCommands: string[]
  referencedKbTitles: string[]
}

export interface CustomerReply {
  subjectEn: string
  emailBodyEn: string
  infoNeededFromCustomerEn: string[]
}

export interface TicketDetail {
  id: number
  ticketNo: string
  customerIssue: string
  rawLogSummary: string
  piiMaskedCount: number
  extractedTraceIds: string[]
  matchedKbDocs: KbRef[]
  rdBrief: RdBrief | null
  customerReply: CustomerReply | null
  emailTone: string
  replyLanguage?: 'EN' | 'ZH'
  feedbackStatus: 'NONE' | 'ACCURATE' | 'INACCURATE'
  promotedToKb: boolean
  rateLimited: boolean
  createdBy: string
  createdAt: string
}

export interface TriageTicketSummary {
  id: number
  ticketNo: string
  customerIssue: string
  piiMaskedCount: number
  emailTone: string
  feedbackStatus: string
  promotedToKb: boolean
  createdBy: string
  createdAt: string
}

export interface KbDocument {
  id: number
  title: string
  category: string
  tags: string
  contentMd: string
  chunkCount: number
  sourceTicketId?: number | null
  createdBy: string
  createdAt: string
  updatedAt: string
}

export interface KbSearchResult {
  docId: number
  title: string
  category: string
  score: number
  snippet: string
}
