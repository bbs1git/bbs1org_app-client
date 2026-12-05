<script setup lang="ts">
import { computed, getCurrentInstance, nextTick, ref, watch } from 'vue'
import { onLoad, onPageScroll, onPullDownRefresh, onReachBottom } from '@dcloudio/uni-app'
import AppIcon from '@/components/AppIcon.vue'
import Avatar from '@/components/Avatar.vue'
import Composer from '@/components/Composer.vue'
import EmptyState from '@/components/EmptyState.vue'
import LoadMore from '@/components/LoadMore.vue'
import NavBar from '@/components/NavBar.vue'
import ReplyList from '@/components/ReplyList.vue'
import ReplyRow from '@/components/ReplyRow.vue'
import RichContent from '@/components/RichContent.vue'
import { createReply, fetchTopic, toggleLike, toggleTopicFavorite } from '@/api/topics'
import { usePageChrome } from '@/composables/usePageChrome'
import { highlightColor, highlightLarge, readableHighlight } from '@/core/color'
import { ApiError, ErrCode } from '@/core/errors'
import { compactNumber, fullTime, relativeTime } from '@/core/format'
import { recordHistory } from '@/core/history'
import { openLogin, openUser, pageQuery } from '@/core/navigate'
import { copyText } from '@/core/platform'
import { loadPluginAssets } from '@/core/pluginAssets'
import { haptic, toast, toastError, toastSuccess, withLoading } from '@/core/ui'
import { useSessionStore } from '@/stores/session'
import { useSiteStore } from '@/stores/site'
import type { Reply, TopicDetail } from '@/core/types'

/**
 * 主题详情。
 *
 * 浏览量是「每请求一次详情 +1」，所以只在 onLoad 拉一次，onShow 不重拉 ——
 * 否则每次从回复页返回都会多算一次浏览。
 */

const { ui, scrolled, onScroll, contentTop } = usePageChrome()
const session = useSessionStore()
const site = useSiteStore()

const topicId = ref(0)
const topic = ref<TopicDetail | null>(null)
const replies = ref<Reply[]>([])
const order = ref<'asc' | 'desc'>('asc')
const cursor = ref('')
const hasMore = ref(false)
const loading = ref(false)
const refreshing = ref(false)
const error = ref('')
const loaded = ref(false)
const composerOpen = ref(false)
const composerInitial = ref('')
const composerPlaceholder = ref('写下你的回复…支持 Markdown')
const sending = ref(false)
const favoriteBusy = ref(false)
const topicLikeBusy = ref(false)
const replyLikeBusy = ref<Record<number, boolean>>({})
const pagerOpen = ref(false)
const jumpLoading = ref(false)
const jumpInput = ref('')
const currentPage = ref(1)
const pageTops = ref<number[]>([])
const lastScrollTop = ref(0)
const instance = getCurrentInstance()

const titleStyle = computed(() => {
  if (!topic.value) return {}
  const raw = highlightColor(topic.value.highlight_style)
  const color = raw ? readableHighlight(raw, ui.theme) : ''
  const style: Record<string, string> = {}
  if (color) style.color = color
  if (highlightLarge(topic.value.highlight_style)) style.fontSize = '22px'
  return style
})

const canReply = computed(() => {
  if (!session.loggedIn) return false
  const permissions = session.user?.permissions
  return !!(permissions && permissions.can_speak) && !session.isMuted
})

const replyHint = computed(() => {
  if (!session.loggedIn) return '登录后回复'
  if (session.isMuted) return '你目前处于禁言状态'
  if (!canReply.value) return '当前用户组不能回复'
  return '写下你的回复…'
})

const maxReply = computed(() => site.config?.limits.reply_body_max_length || 5000)
const minReply = computed(() => site.config?.limits.reply_body_min_length || 1)
const uploadEnabled = computed(() => !!site.config?.upload.enabled)
const uploadMaxMb = computed(() => Number(site.config?.upload.max_mb) || 0)
const pageSize = computed(() => {
  const configured = Number(site.config?.limits?.replies_per_page)
  return Math.min(50, Math.max(1, configured || 20))
})
const totalPages = computed(() => {
  const total = Number(topic.value?.reply_count) || 0
  return Math.max(1, Math.ceil(total / pageSize.value))
})
const hasPager = computed(() => !!topic.value && replies.value.length > 0 && totalPages.value > 1)
const pagerPages = computed(() => {
  const total = totalPages.value
  const count = Math.min(15, total)
  const start = Math.min(
    Math.max(1, currentPage.value - Math.floor(count / 2)),
    Math.max(1, total - count + 1),
  )
  return Array.from({ length: count }, (_, index) => start + index)
})
const pageRange = computed(() => {
  const total = Number(topic.value?.reply_count) || 0
  const start = (currentPage.value - 1) * pageSize.value + 1
  const end = Math.min(total, currentPage.value * pageSize.value)
  return start + '–' + end + ' 条回复'
})

onLoad(async (options: Record<string, string> | undefined) => {
  const query = options || pageQuery<{ id?: string }>()
  topicId.value = Number(query.id || 0)
  if (topicId.value < 1) {
    error.value = '主题不存在'
    loaded.value = true
    return
  }
  await site.ensureConfig()
  await load(true)
})

onPageScroll((event) => {
  lastScrollTop.value = event.scrollTop
  onScroll(event)
  syncCurrentPage(event.scrollTop)
})

watch(
  () => replies.value.length,
  () => schedulePageMeasure(),
)

onReachBottom(() => {
  if (hasMore.value && !loading.value && !refreshing.value) void load(false)
})

onPullDownRefresh(async () => {
  try {
    await reload()
  } finally {
    uni.stopPullDownRefresh()
  }
})

async function load(first: boolean): Promise<void> {
  if (loading.value) return
  loading.value = true
  if (first) error.value = ''
  try {
    const payload = await fetchTopic(topicId.value, {
      cursor: first ? undefined : cursor.value || undefined,
      order: order.value,
      limit: pageSize.value,
    })
    loadPluginAssets(payload.assets)
    topic.value = payload.topic
    if (first) recordHistory(payload.topic)
    replies.value = first ? payload.replies : replies.value.concat(payload.replies)
    order.value = payload.reply_order
    cursor.value = payload.next_cursor || ''
    hasMore.value = !!payload.has_more && !!payload.next_cursor
    loaded.value = true
    if (first) currentPage.value = 1
    schedulePageMeasure()
  } catch (error_) {
    if (first) error.value = error_ instanceof Error ? error_.message : '加载失败'
    else toastError(error_)
  } finally {
    loading.value = false
  }
}

/** 换排序、发完回复都走这里：清空重来，避免新旧顺序的数据混在一起。 */
async function reload(): Promise<void> {
  refreshing.value = true
  pagerOpen.value = false
  currentPage.value = 1
  pageTops.value = []
  cursor.value = ''
  hasMore.value = false
  replies.value = []
  try {
    await load(true)
  } finally {
    refreshing.value = false
  }
}

function toggleOrder(): void {
  pagerOpen.value = false
  order.value = order.value === 'asc' ? 'desc' : 'asc'
  uni.pageScrollTo({ scrollTop: 0, duration: 200 })
  void reload()
}

function schedulePageMeasure(): void {
  nextTick(() => {
    void measurePageTops()
    setTimeout(() => {
      void measurePageTops()
    }, 360)
  })
}

function measurePageTops(): Promise<void> {
  return new Promise((resolve) => {
    const query = uni.createSelectorQuery()
    if (instance?.proxy) query.in(instance.proxy as never)
    query
      .selectAll('.page-anchor')
      .boundingClientRect((result) => {
        const rects = Array.isArray(result) ? result : []
        pageTops.value = rects.map((rect) => {
          const top = Number((rect as { top?: number }).top) || 0
          return Math.max(0, top + lastScrollTop.value)
        })
        syncCurrentPage(lastScrollTop.value)
        resolve()
      })
      .exec()
  })
}

function syncCurrentPage(scrollTop: number): void {
  if (!hasPager.value || !pageTops.value.length) return
  const threshold = scrollTop + ui.navHeight + 26
  let page = 1
  for (let index = 0; index < pageTops.value.length; index += 1) {
    if (pageTops.value[index] <= threshold) page = index + 1
  }
  currentPage.value = Math.min(page, totalPages.value)
}

async function scrollToPage(page: number): Promise<boolean> {
  if (!pageTops.value[page - 1]) await measurePageTops()
  const top = pageTops.value[page - 1]
  if (typeof top !== 'number') return false
  uni.pageScrollTo({
    scrollTop: Math.max(0, top - ui.navHeight - 12),
    duration: 260,
  })
  currentPage.value = page
  return true
}

function togglePager(): void {
  if (jumpLoading.value) return
  haptic()
  pagerOpen.value = !pagerOpen.value
}

function stepPage(delta: number): void {
  if (jumpLoading.value) return
  const next = currentPage.value + delta
  if (next < 1 || next > totalPages.value) return
  void jumpToPage(next)
}

async function jumpToPage(page: number): Promise<void> {
  if (jumpLoading.value) return
  const target = Math.min(totalPages.value, Math.max(1, Math.floor(page)))
  pagerOpen.value = false
  jumpInput.value = ''
  haptic()

  const loadedEnough = replies.value.length >= target * pageSize.value || !hasMore.value
  if (loadedEnough) {
    schedulePageMeasure()
    await nextTick()
    if (!(await scrollToPage(target))) toast('这一页暂时没有内容')
    return
  }

  jumpLoading.value = true
  try {
    await withLoading(async () => {
      let guard = 0
      while (
        replies.value.length < target * pageSize.value &&
        hasMore.value &&
        guard < target + 2
      ) {
        const before = replies.value.length
        await load(false)
        guard += 1
        if (replies.value.length === before) break
      }
      schedulePageMeasure()
      await nextTick()
      await measurePageTops()
      if (!(await scrollToPage(target))) toast('这一页暂时没有内容')
      await new Promise((resolve) => setTimeout(resolve, 280))
    }, '载入第 ' + target + ' 页')
  } finally {
    jumpLoading.value = false
  }
}

function jumpToInput(): void {
  const page = Number(jumpInput.value)
  if (!Number.isFinite(page) || page < 1) {
    toast('请输入有效页码')
    return
  }
  if (page > totalPages.value) {
    toast('最多只有 ' + totalPages.value + ' 页')
    return
  }
  void jumpToPage(page)
}

function openComposer(): void {
  if (!session.loggedIn) {
    openLogin()
    return
  }
  if (!canReply.value) {
    toast(replyHint.value)
    return
  }
  composerInitial.value = ''
  composerPlaceholder.value = '写下你的回复…支持 Markdown'
  composerOpen.value = true
}

function replyTo(reply: Reply): void {
  if (!session.loggedIn) {
    openLogin()
    return
  }
  if (!canReply.value) {
    toast(replyHint.value)
    return
  }
  composerInitial.value = '@' + reply.author.username + ' #' + reply.floor + ' '
  composerPlaceholder.value = '回复 #' + reply.floor + ' · ' + reply.author.username
  composerOpen.value = true
}

async function toggleFavorite(): Promise<void> {
  if (!session.loggedIn) {
    openLogin()
    return
  }
  if (!topic.value || favoriteBusy.value) return
  haptic()
  favoriteBusy.value = true
  try {
    const result = await toggleTopicFavorite(topic.value.id)
    topic.value = { ...topic.value, favorited: result.favorited }
    toast(result.message)
  } catch (error) {
    actionError(error, '收藏失败', 'favorite')
  } finally {
    favoriteBusy.value = false
  }
}

async function likeTopic(): Promise<void> {
  if (!session.loggedIn) {
    openLogin()
    return
  }
  if (!topic.value || topicLikeBusy.value) return
  if (topic.value.author.id === session.user?.id) {
    toast('不能给自己的主题点赞')
    return
  }
  haptic()
  topicLikeBusy.value = true
  try {
    const result = await toggleLike('topic', topic.value.id)
    topic.value = { ...topic.value, liked: result.liked, like_count: result.count }
    toast(result.message)
  } catch (error) {
    actionError(error, '点赞失败', 'like')
  } finally {
    topicLikeBusy.value = false
  }
}

async function likeReply(reply: Reply): Promise<void> {
  if (!session.loggedIn) {
    openLogin()
    return
  }
  if (replyLikeBusy.value[reply.id]) return
  if (reply.author.id === session.user?.id) {
    toast('不能给自己的回帖点赞')
    return
  }
  haptic()
  replyLikeBusy.value = { ...replyLikeBusy.value, [reply.id]: true }
  try {
    const result = await toggleLike('reply', reply.id)
    replies.value = replies.value.map((item) =>
      item.id === reply.id ? { ...item, liked: result.liked, like_count: result.count } : item,
    )
    toast(result.message)
  } catch (error) {
    actionError(error, '点赞失败', 'like')
  } finally {
    replyLikeBusy.value = { ...replyLikeBusy.value, [reply.id]: false }
  }
}

/**
 * 升级站点后，旧版 app_api 仍然会把收藏/点赞判成 404 或 405。
 * 这两类错误不是用户操作问题，直接告诉他去升级插件，别只弹“接口不存在”。
 */
function actionError(error: unknown, fallback: string, feature: 'favorite' | 'like'): void {
  if (error instanceof ApiError) {
    if (error.code === ErrCode.NOT_FOUND || error.code === ErrCode.METHOD) {
      toast('站点 App 接口版本过旧，请更新并重新启用 app_api 插件')
      return
    }
    if (error.code === ErrCode.FORBIDDEN) {
      if (feature === 'like' && /点赞功能/.test(error.message)) {
        toast('点赞需要站点启用 like_coin 插件')
        return
      }
      if (feature === 'favorite' && /收藏功能/.test(error.message)) {
        toast('收藏需要站点启用 topic_favorites 插件')
        return
      }
    }
  }
  toastError(error, fallback)
}

async function submit(body: string): Promise<void> {
  if (sending.value) return
  if (!body) {
    toast('回复内容不能为空')
    return
  }
  sending.value = true
  try {
    const result = await createReply(topicId.value, body)
    composerOpen.value = false
    composerInitial.value = ''
    composerPlaceholder.value = '写下你的回复…支持 Markdown'
    if (result.handled || !result.reply_id) {
      toast(result.message || '回复已提交审核')
      await reload()
      return
    }
    toastSuccess('回复成功')
    // 新回复的楼层要服务端算过才准，所以整页重拉而不是本地插一条
    await reload()
    // 倒序时新回复在最上面，正序时要跳到底部去看
    if (order.value === 'asc') {
      setTimeout(() => uni.pageScrollTo({ scrollTop: 999999, duration: 220 }), 120)
    }
  } catch (error) {
    toastError(error, '回复失败')
  } finally {
    sending.value = false
  }
}

async function share(): Promise<void> {
  if (!topic.value) return
  const ok = await copyText(topic.value.url)
  toast(ok ? '链接已复制' : '复制失败，请手动复制地址栏')
}
</script>

<template>
  <view class="page-shell" :class="ui.themeClass">
    <NavBar :scrolled="scrolled" :title="topic ? topic.forum.name : '主题'">
      <template #right>
        <view class="icon-btn" hover-class="icon-btn-hover" @click="share">
          <AppIcon name="share" :size="19" color="ink" :weight="1.8" />
        </view>
      </template>
    </NavBar>

    <view class="body" :style="{ paddingTop: contentTop() }">
      <view v-if="!topic && !loaded" class="loading-block">
        <view class="skeleton" style="height: 20px; width: 70%" />
        <view class="skeleton" style="height: 13px; width: 40%; margin-top: 12px" />
        <view class="skeleton" style="height: 13px; width: 100%; margin-top: 20px" />
        <view class="skeleton" style="height: 13px; width: 92%; margin-top: 8px" />
      </view>

      <EmptyState
        v-else-if="!topic"
        icon="alert"
        title="打不开这个主题"
        :description="error || '它可能已经被删除，或者你没有查看权限'"
      />

      <template v-else>
        <view class="head">
          <view class="head-line">
            <text class="head-title" :style="titleStyle">{{ topic.title }}</text>
            <text v-if="topic.is_pinned" class="tag tag-pin">置顶</text>
          </view>

          <view class="head-author" @click="openUser(topic.author.id)">
            <Avatar
              :src="topic.author.avatar_url"
              :name="topic.author.username"
              :seed="topic.author.id"
              :size="38"
            />
            <view class="head-author-main">
              <text class="head-name">{{ topic.author.username }}</text>
              <text class="head-meta">
                {{ fullTime(topic.created_at) }} · {{ compactNumber(topic.view_count) }} 次浏览
              </text>
            </view>
          </view>

          <view class="head-content">
            <RichContent :html="topic.body_html" :text="topic.body" />
          </view>

          <view class="head-actions">
            <view
              class="head-action"
              :class="{ 'is-active': topic.favorited, 'is-busy': favoriteBusy }"
              hover-class="head-action-hover"
              @click="toggleFavorite"
            >
              <AppIcon
                name="bookmark"
                :size="16"
                :color="topic.favorited ? 'accent' : 'muted'"
                :filled="topic.favorited"
                :weight="1.8"
              />
              <text class="head-action-text">{{ topic.favorited ? '已收藏' : '收藏' }}</text>
            </view>

            <view
              class="head-action"
              :class="{ 'is-active': topic.liked, 'is-busy': topicLikeBusy }"
              hover-class="head-action-hover"
              @click="likeTopic"
            >
              <AppIcon
                name="heart"
                :size="16"
                :color="topic.liked ? 'accent' : 'muted'"
                :filled="topic.liked"
                :weight="1.8"
              />
              <text class="head-action-text">{{ topic.liked ? '已赞' : '点赞' }}</text>
              <text v-if="topic.like_count > 0" class="head-action-count">{{ topic.like_count }}</text>
            </view>
          </view>
        </view>

        <view class="replies-head">
          <text class="replies-title">全部回复</text>
          <text class="replies-count">{{ compactNumber(topic.reply_count) }}</text>
          <view class="grow" />
          <view class="order-btn" hover-class="order-btn-hover" @click="toggleOrder">
            <AppIcon name="list" :size="15" color="ink2" :weight="1.8" />
            <text class="order-text">{{ order === 'asc' ? '正序' : '倒序' }}</text>
          </view>
        </view>

        <EmptyState
          v-if="!replies.length && !loading"
          compact
          icon="comment"
          title="还没有人回复"
          description="来抢第一个沙发"
          :action="canReply || !session.loggedIn ? '写回复' : ''"
          @action="openComposer"
        />

        <ReplyList v-else>
          <view v-if="hasPager" class="page-anchor page-anchor-first" />
          <template v-for="(reply, index) in replies" :key="reply.id">
            <view v-if="index > 0 && index % pageSize === 0" class="page-anchor">
              <view class="page-anchor-line" />
              <text class="page-anchor-label">第 {{ index / pageSize + 1 }} 页</text>
              <view class="page-anchor-line" />
            </view>
            <ReplyRow
              :author="reply.author"
              :name="reply.author.username"
              :meta="'#' + reply.floor"
              :time="relativeTime(reply.created_at)"
              :body-html="reply.body_html"
              :body-text="reply.body"
              actions
              :liked="reply.liked"
              :like-count="reply.like_count"
              :like-busy="!!replyLikeBusy[reply.id]"
              @author="openUser(reply.author.id)"
              @reply="replyTo(reply)"
              @like="likeReply(reply)"
            />
          </template>
        </ReplyList>

        <LoadMore
          v-if="replies.length"
          :loading="loading && replies.length > 0"
          :has-more="hasMore"
          filled
          end-text="没有更多回复了"
          @retry="reload"
        />
      </template>
    </view>

    <view v-if="hasPager" class="pager-dock">
      <view
        v-if="pagerOpen"
        class="pager-backdrop"
        @click="pagerOpen = false"
        @touchmove.stop.prevent
      />

      <view v-if="pagerOpen" class="pager-panel">
        <view class="pager-panel-head">
          <text class="pager-panel-title">跳到页码</text>
          <text class="pager-panel-meta">共 {{ totalPages }} 页</text>
        </view>

        <view class="pager-step">
          <view
            class="pager-nav"
            :class="{ 'is-disabled': currentPage <= 1 }"
            hover-class="pager-nav-hover"
            @click="stepPage(-1)"
          >
            <AppIcon name="chevron-left" :size="17" color="ink2" :weight="1.9" />
          </view>
          <view class="pager-position">
            <text class="pager-position-main">第 {{ currentPage }} 页</text>
            <text class="pager-position-sub">{{ pageRange }}</text>
          </view>
          <view
            class="pager-nav"
            :class="{ 'is-disabled': currentPage >= totalPages }"
            hover-class="pager-nav-hover"
            @click="stepPage(1)"
          >
            <AppIcon name="chevron-right" :size="17" color="ink2" :weight="1.9" />
          </view>
        </view>

        <view class="pager-grid">
          <view
            v-for="page in pagerPages"
            :key="page"
            class="pager-cell"
            :class="{ 'is-current': page === currentPage }"
            hover-class="pager-cell-hover"
            @click="jumpToPage(page)"
          >
            <text class="pager-cell-text">{{ page }}</text>
          </view>
        </view>

        <view class="pager-jump">
          <input
            v-model="jumpInput"
            class="pager-input"
            type="number"
            :disabled="jumpLoading"
            placeholder="输入页码"
            confirm-type="go"
            @confirm="jumpToInput"
          />
          <view
            class="pager-go"
            :class="{ 'is-busy': jumpLoading }"
            hover-class="pager-go-hover"
            @click="jumpToInput"
          >
            <text class="pager-go-text">{{ jumpLoading ? '载入中' : '前往' }}</text>
          </view>
        </view>
      </view>

      <view
        class="pager-capsule"
        :class="{ 'is-open': pagerOpen }"
        hover-class="pager-capsule-hover"
        @click="togglePager"
      >
        <AppIcon name="grid" :size="15" color="accent" :weight="1.8" />
        <text class="pager-capsule-text">{{ currentPage }} / {{ totalPages }}</text>
        <AppIcon
          name="chevron-down"
          :size="12"
          color="muted"
          :weight="2"
          class="pager-caret"
        />
      </view>
    </view>

    <view class="reply-bar">
      <view
        class="reply-entry"
        :class="{ 'is-centered': !canReply }"
        hover-class="reply-entry-hover"
        @click="openComposer"
      >
        <AppIcon :name="canReply ? 'edit' : 'lock'" :size="17" color="muted" :weight="1.7" />
        <text class="reply-entry-text">{{ replyHint }}</text>
      </view>
    </view>

    <Composer
      v-model:visible="composerOpen"
      :sending="sending"
      :max="maxReply"
      :min="minReply"
      :upload-enabled="uploadEnabled"
      :max-mb="uploadMaxMb"
      :initial="composerInitial"
      :placeholder="composerPlaceholder"
      @submit="submit"
    />
  </view>
</template>

<style lang="scss" scoped>
.body {
  flex: 1;
  padding-bottom: 72px;
}

.icon-btn {
  width: 34px;
  height: 34px;
  display: flex;
  align-items: center;
  justify-content: center;
  border-radius: $r-full;
}

.icon-btn-hover {
  background: var(--surface-2);
}

.loading-block {
  padding: 22px $sp-4;
}

/* --------------------------------------------------------------- 主题 */

.head {
  background: var(--surface);
  padding: 18px 15px 16px;
}

.head-line {
  display: block;
}

.tag {
  display: inline-flex;
  align-items: center;
  height: 20px;
  margin-left: 6px;
  padding: 0 7px;
  border-radius: 5px;
  font-size: $fs-xs;
  line-height: 1;
  vertical-align: 2px;
}

.tag-pin {
  background: var(--surface-3);
  color: var(--warn);
  font-weight: 600;
}

.head-title {
  display: inline;
  font-size: 22px;
  font-weight: 700;
  line-height: 1.34;
  color: var(--ink);
  letter-spacing: -0.01em;
}

.head-author {
  display: flex;
  flex-direction: row;
  align-items: center;
  gap: 10px;
  margin-top: 15px;
}

.head-author-main {
  display: flex;
  flex-direction: column;
  min-width: 0;
}

.head-name {
  font-size: $fs-sm;
  font-weight: 600;
  color: var(--ink);
}

.head-meta {
  font-size: $fs-xs;
  color: var(--muted);
  margin-top: 1px;
}

.head-content {
  margin-top: 17px;
}

.head-actions {
  display: flex;
  flex-direction: row;
  align-items: center;
  gap: 4px;
  margin-top: 18px;
  padding-top: 12px;
  border-top: 1px solid var(--line);
}

.head-action {
  display: flex;
  flex-direction: row;
  align-items: center;
  gap: 5px;
  height: 34px;
  padding: 0 10px;
  border-radius: $r-full;
  color: var(--muted);

  &.is-active {
    color: var(--accent);
    background: var(--accent-soft);
  }

  &.is-busy {
    opacity: 0.5;
  }
}

.head-action-hover {
  background: var(--surface-2);
}

.head-action-text {
  font-size: 12.5px;
  line-height: 1;
}

.head-action-count {
  margin-left: -1px;
  font-family: $font-mono;
  font-size: 11px;
  line-height: 1;
  color: var(--muted);
}

.head-action.is-active .head-action-count {
  color: var(--accent);
}

/* --------------------------------------------------------------- 回复 */

.replies-head {
  display: flex;
  flex-direction: row;
  align-items: center;
  gap: 6px;
  padding: 18px 15px 11px;
}

.replies-title {
  font-size: 15px;
  font-weight: 700;
  color: var(--ink);
}

.replies-count {
  font-size: $fs-sm;
  color: var(--muted);
  font-family: $font-mono;
}

.order-btn {
  display: flex;
  flex-direction: row;
  align-items: center;
  gap: 4px;
  height: 30px;
  padding: 0 11px;
  border-radius: $r-full;
  background: var(--surface-2);
}

.order-btn-hover {
  opacity: 0.7;
}

.order-text {
  font-size: $fs-xs;
  color: var(--ink-2);
}

.page-anchor {
  display: flex;
  flex-direction: row;
  align-items: center;
  gap: 9px;
  height: 28px;
  padding: 7px 15px 3px;
  background: var(--surface);
}

.page-anchor-first {
  height: 1px;
  padding: 0;
}

.page-anchor-line {
  flex: 1;
  height: 1px;
  background: var(--line-list);
  transform: scaleY(0.5);
}

.page-anchor-label {
  flex: none;
  font-family: $font-mono;
  font-size: 10.5px;
  color: var(--muted);
  letter-spacing: 0.03em;
}

/* --------------------------------------------------------------- 页码器 */

.pager-dock {
  position: fixed;
  right: 12px;
  bottom: calc(64px + constant(safe-area-inset-bottom));
  bottom: calc(64px + env(safe-area-inset-bottom));
  z-index: 70;
  display: flex;
  justify-content: flex-end;
}

.pager-backdrop {
  position: fixed;
  left: 0;
  right: 0;
  top: 0;
  bottom: 0;
  z-index: 0;
  background: transparent;
}

.pager-capsule {
  position: relative;
  z-index: 3;
  display: flex;
  flex-direction: row;
  align-items: center;
  gap: 6px;
  height: 36px;
  padding: 0 11px 0 10px;
  border-radius: $r-full;
  background: var(--surface);
  border: 1px solid var(--line-strong);
  box-shadow: 0 6px 20px rgba(20, 20, 40, 0.1);
}

.pager-capsule-hover {
  opacity: 0.8;
}

.pager-capsule-text {
  font-family: $font-mono;
  font-size: 12px;
  font-weight: 600;
  line-height: 1;
  color: var(--ink);
}

.pager-caret {
  transition: transform 0.18s ease;
}

.pager-capsule.is-open .pager-caret {
  transform: rotate(180deg);
}

.pager-panel {
  position: absolute;
  right: 0;
  bottom: calc(100% + 10px);
  z-index: 2;
  width: min(316px, calc(100vw - 24px));
  padding: 14px;
  border-radius: 16px;
  background: var(--surface);
  box-shadow: var(--shadow-float);
  transform-origin: 100% 100%;
  animation: pager-pop 0.18s cubic-bezier(0.2, 0.8, 0.3, 1) both;
}

.pager-panel-head {
  display: flex;
  flex-direction: row;
  align-items: baseline;
  justify-content: space-between;
  padding: 0 2px 11px;
}

.pager-panel-title {
  font-size: 14px;
  font-weight: 700;
  color: var(--ink);
}

.pager-panel-meta {
  font-family: $font-mono;
  font-size: 11px;
  color: var(--muted);
}

.pager-step {
  display: flex;
  flex-direction: row;
  align-items: center;
  gap: 8px;
  padding: 6px;
  border-radius: 14px;
  background: var(--surface-2);
}

.pager-nav {
  width: 34px;
  height: 34px;
  flex: none;
  display: flex;
  align-items: center;
  justify-content: center;
  border-radius: $r-full;
}

.pager-nav-hover {
  background: var(--surface-3);
}

.pager-nav.is-disabled {
  opacity: 0.28;
}

.pager-position {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  align-items: center;
}

.pager-position-main {
  font-size: 14px;
  font-weight: 650;
  line-height: 1.2;
  color: var(--ink);
}

.pager-position-sub {
  margin-top: 2px;
  font-family: $font-mono;
  font-size: 10px;
  line-height: 1.2;
  color: var(--muted);
}

.pager-grid {
  display: flex;
  flex-direction: row;
  flex-wrap: wrap;
  justify-content: center;
  gap: 6px;
  margin-top: 12px;
}

.pager-cell {
  width: calc((100% - 24px) / 5);
  height: 38px;
  display: flex;
  align-items: center;
  justify-content: center;
  border-radius: 10px;
  background: var(--surface-2);
}

.pager-cell-hover {
  background: var(--surface-3);
}

.pager-cell-text {
  font-family: $font-mono;
  font-size: 13px;
  font-weight: 550;
  color: var(--ink-2);
}

.pager-cell.is-current {
  background: var(--accent);
}

.pager-cell.is-current .pager-cell-text {
  color: var(--accent-ink);
  font-weight: 700;
}

.pager-jump {
  display: flex;
  flex-direction: row;
  gap: 8px;
  margin-top: 10px;
}

.pager-input {
  flex: 1;
  min-width: 0;
  height: 38px;
  padding: 0 12px;
  border-radius: 10px;
  background: var(--surface-2);
  border: 1px solid var(--line);
  font-family: $font-mono;
  font-size: 13px;
  color: var(--ink);
}

.pager-go {
  width: 66px;
  height: 38px;
  flex: none;
  display: flex;
  align-items: center;
  justify-content: center;
  border-radius: 10px;
  background: var(--accent);
}

.pager-go-hover {
  background: var(--accent-press);
}

.pager-go.is-busy {
  opacity: 0.55;
}

.pager-go-text {
  font-size: 13px;
  font-weight: 650;
  color: var(--accent-ink);
}

@keyframes pager-pop {
  from {
    opacity: 0;
    transform: translateY(6px) scale(0.97);
  }
  to {
    opacity: 1;
    transform: translateY(0) scale(1);
  }
}

/* ----------------------------------------------------------- 回复入口 */

.reply-bar {
  position: fixed;
  left: 0;
  right: 0;
  bottom: 0;
  z-index: 60;
  background: var(--surface);
  padding: $sp-2 15px;
  padding-bottom: calc(#{$sp-2} + constant(safe-area-inset-bottom));
  padding-bottom: calc(#{$sp-2} + env(safe-area-inset-bottom));

  &::before {
    content: '';
    position: absolute;
    left: 0;
    right: 0;
    top: 0;
    height: 1px;
    background: var(--line);
    transform: scaleY(0.5);
  }
}

.reply-entry {
  display: flex;
  flex-direction: row;
  align-items: center;
  gap: $sp-2;
  height: 42px;
  padding: 0 14px;
  border-radius: $r-full;
  background: var(--surface-2);
  border: 1px solid var(--line);
}

.reply-entry.is-centered {
  justify-content: center;
}

.reply-entry-hover {
  opacity: 0.75;
}

.reply-entry-text {
  font-size: $fs-sm;
  color: var(--muted);
}
</style>
