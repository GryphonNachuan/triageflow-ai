export default {
  nav: {
    workspace: 'Workspace',
    kb: 'Knowledge Base',
    history: 'History',
    role: 'Role',
    switchToAdmin: 'Switch to Admin',
    switchToTse: 'Switch to TSE'
  },
  workspace: {
    title: 'Ticket Triage & Log Diagnostics',
    subtitle: 'Paste customer issues and raw logs — automatic PII redaction, RAG lookup, and dual-perspective output.',
    presets: 'Quick Demo Presets',
    customerIssue: 'Customer Issue (EN / ZH)',
    customerIssuePlaceholder: 'Describe the customer issue or paste the ticket message (English or Chinese)...',
    rawLogs: 'Raw Logs (Text or .log file, max 5MB)',
    rawLogsPlaceholder: 'Paste raw application / Nginx / browser logs here (PII will be automatically masked)...',
    uploadLog: 'Drop or click to attach .log / .txt file',
    clearFile: 'Remove file',
    tone: 'Reply Tone',
    replyLanguage: 'Reply Language',
    languages: {
      EN: 'English',
      ZH: '中文'
    },
    tones: {
      FORMAL: 'Formal',
      APOLOGETIC: 'Apologetic',
      CONCISE: 'Concise'
    },
    startBtn: 'Start Diagnosis',
    analyzing: 'Diagnosing...',
    emptyResultTitle: 'Ready for Triage',
    emptyResultDesc: 'Select one of the 3 demo presets on the left or enter your own logs to run the 4-step AI diagnosis pipeline.',
    steps: {
      PII_MASKING: 'PII Redaction',
      LOG_DENOISING: 'Log Denoising',
      RAG_RETRIEVAL: 'RAG Retrieval',
      LLM_GENERATION: 'AI Generation'
    }
  },
  rdBrief: {
    title: 'Internal R&D Brief (Chinese)',
    copyJira: 'Copy for Jira (Markdown)',
    copied: 'Copied to clipboard!',
    confidence: 'Confidence',
    piiMasked: 'PII Masked',
    issueSummary: 'Issue Summary',
    rootCause: 'Suspected Root Cause',
    evidence: 'Key Error Evidence',
    debugCommands: 'Recommended Debug Commands',
    referencedKb: 'Referenced Knowledge Base',
    traceIds: 'Extracted Trace / Request IDs'
  },
  emailCard: {
    title: 'Customer Reply Draft (EN / 中文)',
    copyEmail: 'Copy Email',
    regenerateTone: 'Switch Tone:',
    regenerateLang: 'Reply Language:',
    regenerating: 'Regenerating...',
    subject: 'Subject',
    infoNeeded: 'Information Needed from Customer',
    feedback: 'Diagnosis Quality:',
    accurate: 'Accurate',
    inaccurate: 'Inaccurate',
    promoteKb: 'Promote to KB',
    promoted: 'Promoted to KB',
    adminOnlyHint: 'Switch role to Admin in the top bar to promote tickets to KB'
  },
  kb: {
    title: 'RCA Knowledge Base',
    subtitle: 'Markdown articles chunked and indexed into PostgreSQL pgvector (1024-dim BAAI/bge-m3).',
    addDoc: 'New RCA Article',
    uploadMd: 'Upload .md',
    searchPlaceholder: 'Filter by title, tags, or content...',
    ragTestTitle: 'Semantic RAG Retrieval Tester',
    ragTestPlaceholder: 'Test a log error or question against pgvector...',
    ragSearchBtn: 'Search Vectors',
    category: 'Category',
    tags: 'Tags',
    chunks: 'Chunks',
    updatedAt: 'Updated',
    actions: 'Actions',
    edit: 'Edit',
    reindex: 'Reindex',
    delete: 'Delete',
    adminHint: 'Read-only in TSE role. Switch to Admin in the top bar to create, edit, or delete articles.'
  },
  history: {
    title: 'Diagnosis History',
    subtitle: 'All tickets are stored with sanitized logs only (zero raw PII persisted).',
    ticketNo: 'Ticket No',
    issue: 'Customer Issue',
    piiMasked: 'PII Masked',
    tone: 'Tone',
    feedback: 'Feedback',
    kbStatus: 'KB Status',
    createdAt: 'Created At',
    viewDetail: 'Inspect'
  }
}
