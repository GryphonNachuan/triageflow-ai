import { createRouter, createWebHistory } from 'vue-router'
import WorkspaceView from '@/views/WorkspaceView.vue'
import KbManageView from '@/views/KbManageView.vue'
import HistoryView from '@/views/HistoryView.vue'

export const router = createRouter({
  history: createWebHistory(),
  routes: [
    { path: '/', name: 'workspace', component: WorkspaceView },
    { path: '/kb', name: 'kb', component: KbManageView },
    { path: '/history', name: 'history', component: HistoryView }
  ]
})
