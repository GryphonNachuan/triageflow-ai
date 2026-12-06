import { defineStore } from 'pinia'
import { ref } from 'vue'
import { triageApi } from '@/api'
import type { SseStepEvent, TicketDetail, TriagePreset } from '@/types'

const INITIAL_STEPS: SseStepEvent[] = [
  { step: 1, code: 'PII_MASKING', status: 'PENDING', message: '' },
  { step: 2, code: 'LOG_DENOISING', status: 'PENDING', message: '' },
  { step: 3, code: 'RAG_RETRIEVAL', status: 'PENDING', message: '' },
  { step: 4, code: 'LLM_GENERATION', status: 'PENDING', message: '' }
]

export const useTriageStore = defineStore('triage', () => {
  const presets = ref<TriagePreset[]>([])
  const steps = ref<SseStepEvent[]>(INITIAL_STEPS.map((s) => ({ ...s })))
  const analyzing = ref(false)
  const currentTicket = ref<TicketDetail | null>(null)
  const errorMsg = ref('')

  async function loadPresets() {
    if (presets.value.length > 0) return
    const { data } = await triageApi.getPresets()
    presets.value = data.data || []
  }

  function resetSteps() {
    steps.value = INITIAL_STEPS.map((s) => ({ ...s }))
    errorMsg.value = ''
  }

  async function runDiagnosis(formData: FormData) {
    resetSteps()
    analyzing.value = true
    currentTicket.value = null
    try {
      await triageApi.analyzeSse(formData, {
        onStep(ev) {
          const idx = steps.value.findIndex((s) => s.step === ev.step)
          if (idx >= 0) {
            steps.value[idx] = ev
          }
        },
        onResult(detail) {
          currentTicket.value = detail
        },
        onDone() {
          analyzing.value = false
        },
        onError(msg) {
          errorMsg.value = msg
          analyzing.value = false
        }
      })
    } finally {
      analyzing.value = false
    }
  }

  return { presets, steps, analyzing, currentTicket, errorMsg, loadPresets, resetSteps, runDiagnosis }
})
