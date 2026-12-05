import { absoluteUrl } from './config'
import type { PluginAssets } from './types'

/**
 * 插件正文钩子会往 HTML 里塞卡片、签名和扩展块，这些结构依赖插件自己的 CSS。
 * 网页端由内核把 assets 输出成 <link>；App 没有这层模板，只能在拿到详情后
 * 自己把 CSS 挂进文档头。小程序没有 document，交给 rich-text 内联样式兜底。
 */
const loaded = new Set<string>()

export function loadPluginAssets(assets?: PluginAssets): void {
  if (!assets || typeof document === 'undefined' || !document.head) return
  const sheets = Array.isArray(assets.css) ? assets.css : []
  sheets.forEach((item) => {
    const url = absoluteUrl(item && item.url ? item.url : '')
    if (!url || loaded.has(url)) return
    loaded.add(url)
    const link = document.createElement('link')
    link.rel = 'stylesheet'
    link.href = url
    link.setAttribute('data-plugin-asset', item.id || '')
    document.head.appendChild(link)
  })
}
