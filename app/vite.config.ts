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
      // 插件正文卡片按需加载 /app/assets/plugins/*.css，预览时也要走同一站。
      '/app': {
        target: proxyTarget,
        changeOrigin: true,
        secure: true,
      },
    },
  },
})
