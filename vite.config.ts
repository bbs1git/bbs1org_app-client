import { defineConfig } from 'vite'
import uni from '@dcloudio/vite-plugin-uni'

const proxyTarget = process.env.VITE_PROXY_TARGET || 'https://bbs1.org'

export default defineConfig({
  plugins: [uni()],
  server: {
    proxy: {
      '/api': {
        target: proxyTarget,
        changeOrigin: true,
        secure: true,
      },
      '/login': {
        target: proxyTarget,
        changeOrigin: true,
        secure: true,
      },
    },
  },
})
