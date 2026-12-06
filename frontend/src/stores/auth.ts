import { defineStore } from 'pinia'
import { ref, computed } from 'vue'
import { authApi } from '@/api'

export const useAuthStore = defineStore('auth', () => {
  const token = ref<string>(localStorage.getItem('tf_token') || '')
  const role = ref<'ADMIN' | 'TSE'>((localStorage.getItem('tf_role') as 'ADMIN' | 'TSE') || 'TSE')
  const username = ref<string>(localStorage.getItem('tf_username') || 'guest')
  const displayName = ref<string>(localStorage.getItem('tf_displayName') || 'Guest TSE')

  const isAdmin = computed(() => role.value === 'ADMIN')

  async function switchRole(targetRole: 'ADMIN' | 'TSE') {
    const { data } = await authApi.demoSwitch(targetRole)
    token.value = data.data.token
    role.value = data.data.role
    username.value = data.data.username
    displayName.value = data.data.displayName
    localStorage.setItem('tf_token', token.value)
    localStorage.setItem('tf_role', role.value)
    localStorage.setItem('tf_username', username.value)
    localStorage.setItem('tf_displayName', displayName.value)
  }

  return { token, role, username, displayName, isAdmin, switchRole }
})
