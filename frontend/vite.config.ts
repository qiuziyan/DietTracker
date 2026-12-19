import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'

export default defineConfig({
  base: '/diet/',
  plugins: [vue()],
  server: {
    port: 5173,
    proxy: {
      '/diet/api': {
        target: 'http://127.0.0.1:8081',
        changeOrigin: true,
        rewrite: (p) => p.replace(/^\/diet/, '')
      }
    }
  },
  build: {
    outDir: 'dist'
  }
})
