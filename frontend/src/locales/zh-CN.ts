export default {
  nav: {
    workspace: '诊断工作台',
    kb: '知识库管理',
    history: '历史工单',
    role: '当前角色',
    switchToAdmin: '切换为 Admin',
    switchToTse: '切换为 TSE'
  },
  workspace: {
    title: '智能工单分诊与日志诊断工作台',
    subtitle: '输入客户英文反馈与原始日志，自动完成 PII 脱敏、日志降噪、RAG 溯源与中英双视角输出。',
    presets: '一键填入演示场景',
    customerIssue: '客户问题描述（支持中/英文）',
    customerIssuePlaceholder: '输入客户工单描述或客户邮件内容（支持中文或英文）…',
    rawLogs: '原始日志（粘贴文本或上传 .log 文件，最大 5MB）',
    rawLogsPlaceholder: '粘贴原始应用 / Nginx / 浏览器日志（系统将自动脱敏 IP、邮箱、JWT 与密钥）…',
    uploadLog: '拖拽或点击上传 .log / .txt 日志文件',
    clearFile: '移除文件',
    tone: '回复语气',
    replyLanguage: '回复语言',
    languages: {
      EN: 'English',
      ZH: '中文'
    },
    tones: {
      FORMAL: '正式专业',
      APOLOGETIC: '诚恳致歉',
      CONCISE: '简洁直接'
    },
    startBtn: '开始智能诊断',
    analyzing: '诊断分析中…',
    emptyResultTitle: '等待开始诊断',
    emptyResultDesc: '点击左侧任意内置演示场景，或输入自定义日志，立即体验 4 步实时 SSE 诊断流水线。',
    steps: {
      PII_MASKING: 'PII 脱敏',
      LOG_DENOISING: '日志降噪',
      RAG_RETRIEVAL: '知识库检索',
      LLM_GENERATION: 'AI 双视角生成'
    }
  },
  rdBrief: {
    title: '内部研发中文简报 (R&D Brief)',
    copyJira: '复制 Jira Markdown',
    copied: '已复制到剪贴板！',
    confidence: '置信度',
    piiMasked: '已脱敏 PII',
    issueSummary: '核心问题摘要',
    rootCause: '疑似根因分析',
    evidence: '关键报错证据',
    debugCommands: '建议排查命令',
    referencedKb: '命中知识库引用',
    traceIds: '提取的 Trace / Request-ID'
  },
  emailCard: {
    title: '客户回复草稿（支持中/英双语）',
    copyEmail: '复制回复邮件',
    regenerateTone: '一键切换语气：',
    regenerateLang: '回复语言：',
    regenerating: '重生成中…',
    subject: '邮件主题',
    infoNeeded: '需客户补充的信息',
    feedback: '诊断准确度反馈：',
    accurate: '准确',
    inaccurate: '不准确',
    promoteKb: '沉淀至知识库',
    promoted: '已沉淀至知识库',
    adminOnlyHint: '请在右上角切换为 Admin 角色以将工单沉淀至知识库'
  },
  kb: {
    title: 'RCA 知识库管理',
    subtitle: 'Markdown 排障文档自动按标题切片并写入 PostgreSQL pgvector（1024 维 BAAI/bge-m3）。',
    addDoc: '新建 RCA 文档',
    uploadMd: '上传 .md 文件',
    searchPlaceholder: '按标题、标签或正文关键词筛选…',
    ragTestTitle: 'RAG 向量语义检索测试',
    ragTestPlaceholder: '输入报错信息或问题测试 pgvector 召回效果…',
    ragSearchBtn: '语义检索',
    category: '分类',
    tags: '标签',
    chunks: '切片数',
    updatedAt: '更新时间',
    actions: '操作',
    edit: '编辑',
    reindex: '重向量化',
    delete: '删除',
    adminHint: '当前为 TSE 只读角色，请在顶部切换为 Admin 以新增、编辑或删除知识库文档。'
  },
  history: {
    title: '历史诊断工单',
    subtitle: '所有工单均仅保存脱敏降噪后的日志摘要，严禁落库原始敏感信息。',
    ticketNo: '工单号',
    issue: '客户问题',
    piiMasked: '脱敏项',
    tone: '语气',
    feedback: '反馈',
    kbStatus: '知识库状态',
    createdAt: '创建时间',
    viewDetail: '查看详情'
  }
}
