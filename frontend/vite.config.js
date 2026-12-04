import { fileURLToPath, URL } from 'node:url'
import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'

// 开发端口 5577、后端 5757，见 docs/IMPLEMENTATION.md 第 1 节。
export default defineConfig({
  plugins: [vue()],
  resolve: {
    alias: {
      '@': fileURLToPath(new URL('./src', import.meta.url)),
    },
  },
  server: {
    port: 5577,
    proxy: {
      '/api': {
        target: 'http://localhost:5757',
        changeOrigin: true,
      },
    },
  },
})
