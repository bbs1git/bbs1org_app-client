<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted } from 'vue'
import { baseUrl } from '@/core/config'
import { openSearch, openTopic, openUser } from '@/core/navigate'
import { prepareHtml, textToHtml } from '@/core/rich'
import { openExternalUrl, previewImage } from '@/core/platform'

/**
 * 帖子正文。服务端给了渲染好的 HTML 就直接用，没给就按纯文本排一下 ——
 * 退化的样子也比一片空白好。
 */
const props = defineProps<{
  html?: string
  text?: string
}>()

const nodes = computed(() => prepareHtml(props.html || '') || textToHtml(props.text || ''))
const routedEvents = new WeakSet<Event>()

/**
 * rich-text 内部的链接在 H5 / App 里不会自动走 uni 路由：
 * 标签页、相关主题、用户主页都是正文 HTML 里的 <a>，必须从点击事件里
 * 找到真实链接再转成客户端页面。H5 的 rich-text 可能渲染在 shadow DOM，
 * 所以优先看 composedPath，普通 DOM 再回落到 closest('a')。
 */
function anchorFromEvent(event: Event): HTMLElement | null {
  const path = typeof event.composedPath === 'function' ? event.composedPath() : []
  for (const node of path) {
    const element = node as HTMLElement | null
    if (element && element.tagName === 'A') return element
  }
  const target = event.target as HTMLElement | null
  if (target && typeof target.closest === 'function') return target.closest('a')
  return null
}

function insideRichText(event: Event): boolean {
  const path = typeof event.composedPath === 'function' ? event.composedPath() : []
  return path.some((node) => {
    const element = node as HTMLElement | null
    return !!element && !!element.classList && element.classList.contains('rich-text')
  })
}

function onContentClick(event: Event): void {
  if (routedEvents.has(event)) return
  if (!insideRichText(event)) return
  const anchor = anchorFromEvent(event)
  if (!anchor) return
  const href = (anchor.getAttribute('href') || '').trim()
  if (!href || href.startsWith('#') || /^javascript:/i.test(href)) return

  routedEvents.add(event)
  event.preventDefault()
  event.stopImmediatePropagation()

  let url: URL
  try {
    url = new URL(href, baseUrl())
  } catch {
    return
  }

  const topic = /^\/topic\/(\d+)(?:\/|$)/.exec(url.pathname)
  if (topic) {
    openTopic(Number(topic[1]))
    return
  }

  const user = /^\/user\/(\d+)(?:\/|$)/.exec(url.pathname)
  if (user) {
    openUser(Number(user[1]))
    return
  }

  if (url.pathname === '/tag') {
    const label = (anchor.textContent || '').trim() || url.searchParams.get('slug') || ''
    if (label) openSearch({ q: label, field: 'title' })
    return
  }

  openExternalUrl(url.href)
}

onMounted(() => {
  // #ifndef MP-WEIXIN
  document.addEventListener('click', onContentClick, true)
  // #endif
})

onBeforeUnmount(() => {
  // #ifndef MP-WEIXIN
  document.removeEventListener('click', onContentClick, true)
  // #endif
})

/** 小程序里 rich-text 内部的点击只能靠 itemclick 拿到节点，顺手把图片接上大图预览。 */
function onItemClick(event: unknown): void {
  const detail = (event as { detail?: { node?: { name?: string; attrs?: Record<string, string> } } }).detail
  const node = detail && detail.node
  if (!node || node.name !== 'img') return
  const src = node.attrs && node.attrs.src
  if (!src) return
  previewImage([src], src)
}
</script>

<template>
  <!-- #ifdef MP-WEIXIN -->
  <rich-text class="rich-text" :nodes="nodes" @itemclick="onItemClick" />
  <!-- #endif -->
  <!-- #ifndef MP-WEIXIN -->
  <view class="rich-text" v-html="nodes" />
  <!-- #endif -->
</template>
