import { fileURLToPath, URL } from 'node:url'
import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'
import Components from 'unplugin-vue-components/vite'
import { ElementPlusResolver } from 'unplugin-vue-components/resolvers'

// 开发端口 5577、后端 5757，见 docs/IMPLEMENTATION.md 第 1 节。
export default defineConfig({
  build: {
    target: 'chrome88',
  },
  plugins: [
    vue(),
    // 管理端照搬老项目的 Element Plus 写法（<el-table> 直接用），组件按需引入，不整包注册
    Components({
      resolvers: [ElementPlusResolver()],
      dts: false,
    }),
  ],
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
      '/uploads': {
        target: 'http://localhost:5757',
        changeOrigin: true,
      },
    },
  },
})
