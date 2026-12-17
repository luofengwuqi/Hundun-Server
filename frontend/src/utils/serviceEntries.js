import { Cpu, EditPen, Folder, Link, Monitor, Setting } from '@element-plus/icons-vue'

export const SERVICE_ENTRY_LABELS = {
  INTERNAL: '站内路由',
  EXTERNAL: '独立应用',
}

export const SERVICE_ICONS = [
  { value: '', label: '分类字母' },
  { value: 'settings', label: '设置', component: Setting },
  { value: 'edit', label: '写作', component: EditPen },
  { value: 'monitor', label: '监控', component: Monitor },
  { value: 'cpu', label: '代理', component: Cpu },
  { value: 'link', label: '链接', component: Link },
  { value: 'folder', label: '文件', component: Folder },
]

export function serviceIcon(value) {
  return SERVICE_ICONS.find((icon) => icon.value === value)?.component
}
