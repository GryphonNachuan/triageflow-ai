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
  const elapsedSeconds = ref(0)
  const currentTicket = ref<TicketDetail | null>(null)
  const errorMsg = ref('')

  let abortController: AbortController | null = null
  let timerId: ReturnType<typeof setInterval> | null = null

  function startTimer() {
    stopTimer()
    const startedAt = Date.now()
    elapsedSeconds.value = 0
    timerId = setInterval(() => {
      elapsedSeconds.value = Math.round(((Date.now() - startedAt) / 1000) * 10) / 10
    }, 200)
  }

  function stopTimer() {
    if (timerId !== null) {
      clearInterval(timerId)
      timerId = null
    }
  }

  async function loadPresets() {
    if (presets.value.length > 0) return
    const { data } = await triageApi.getPresets()
    presets.value = data.data || []
  }

  function resetSteps() {
    steps.value = INITIAL_STEPS.map((s) => ({ ...s }))
    errorMsg.value = ''
    elapsedSeconds.value = 0
  }

  function cancelDiagnosis(cancelledText = 'Cancelled') {
    if (abortController) {
      abortController.abort()
      abortController = null
    }
    stopTimer()
    analyzing.value = false
    errorMsg.value = cancelledText
  }

  async function runDiagnosis(formData: FormData) {
    resetSteps()
    analyzing.value = true
    currentTicket.value = null
    abortController = new AbortController()
    startTimer()
    try {
      await triageApi.analyzeSse(
        formData,
        {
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
            stopTimer()
          },
          onError(msg) {
            errorMsg.value = msg
            analyzing.value = false
            stopTimer()
          }
        },
        abortController.signal
      )
    } catch (err: any) {
      if (err?.name !== 'AbortError') {
        throw err
      }
    } finally {
      analyzing.value = false
      stopTimer()
      abortController = null
    }
  }

  return {
    presets,
    steps,
    analyzing,
    elapsedSeconds,
    currentTicket,
    errorMsg,
    loadPresets,
    resetSteps,
    cancelDiagnosis,
    runDiagnosis
  }
})
