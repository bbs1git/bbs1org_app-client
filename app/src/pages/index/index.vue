<script setup lang="ts">
import { computed, ref } from 'vue'
import {
  onHide,
  onLoad,
  onPageScroll,
  onPullDownRefresh,
  onReachBottom,
  onShow,
  onUnload,
} from '@dcloudio/uni-app'
import AccountSheet from '@/components/AccountSheet.vue'
import AppIcon from '@/components/AppIcon.vue'
import Avatar from '@/components/Avatar.vue'
import EmptyState from '@/components/EmptyState.vue'
import FloatingDock from '@/components/FloatingDock.vue'
import LoadMore from '@/components/LoadMore.vue'
import SearchSheet from '@/components/SearchSheet.vue'
import TopicCard from '@/components/TopicCard.vue'
import TopicList from '@/components/TopicList.vue'
import TopicSkeleton from '@/components/TopicSkeleton.vue'
import { usePageChrome } from '@/composables/usePageChrome'
import { openCreate, openLogin, routes } from '@/core/navigate'
import { readStore, writeStore } from '@/core/storage'
import { actionSheet, haptic, toastError } from '@/core/ui'
import { useFeedStore } from '@/stores/feed'
import { useNotificationStore } from '@/stores/notifications'
import { useSiteStore } from '@/stores/site'
import { useSessionStore } from '@/stores/session'
import type { TopicSort } from '@/core/types'

const HEADER_CONTENT_HEIGHT = 68

const { ui, scrolled, onScroll, scrollTo } = usePageChrome()
const feed = useFeedStore()
const site = useSiteStore()
const session = useSessionStore()
const notifications = useNotificationStore()

const forumId = ref(0)
const sort = ref<TopicSort>('comment')
const lastScrollTop = ref(0)
const announcementClosed = ref(false)
const accountOpen = ref(false)
const searchOpen = ref(false)

const SORTS: { key: TopicSort; label: string }[] = [
  { key: 'comment', label: '最新回复' },
  { key: 'post', label: '最新发表' },
]

feed.touch(forumId.value, sort.value)

const state = computed(() => feed.stateOf(forumId.value, sort.value))
const forums = computed(() => site.forums.filter((forum) => forum.can_view))

const currentForum = computed(() => forums.value.find((forum) => forum.id === forumId.value))
const headerTitle = computed(() => currentForum.value?.name || site.siteName)
const headerSubtitle = computed(() => {
  const scope = currentForum.value ? site.siteName : '全部版块'
  const sortText = sort.value === 'post' ? '最新发表' : '最新回复'
  return scope + ' · ' + sortText
})

const headerHeight = computed(() => ui.statusBarHeight + HEADER_CONTENT_HEIGHT)

const announcement = computed(() => {
  if (announcementClosed.value) return ''
  return site.announcement
})

const showRefreshTip = computed(() => state.value.refreshing && state.value.topics.length > 0)
const showSkeleton = computed(() => !state.value.loaded && state.value.loading && !state.value.error)
const isEmpty = computed(() => state.value.loaded && state.value.topics.length === 0 && !state.value.error)

onLoad(async (options: Record<string, string> | undefined) => {
  const requested = Number((options && options.forum_id) || 0)
  if (requested > 0) forumId.value = requested
  await Promise.all([site.ensureConfig(), site.ensureForums()])
  if (forumId.value > 0 && !forums.value.some((forum) => forum.id === forumId.value)) forumId.value = 0
  announcementClosed.value = !!site.announcement && readStore<string>('announcementClosed', '') === site.announcement
  await feed.ensure(forumId.value, sort.value)
})

onShow(() => {
  notifications.refreshBadge()
  const cached = state.value.loaded ? state.value.scrollTop : 0
  if (cached > 0) setTimeout(() => scrollTo(cached), 30)
})

onHide(() => saveScroll())
onUnload(() => saveScroll())

onPageScroll((event) => {
  lastScrollTop.value = event.scrollTop
  onScroll(event)
})

onReachBottom(() => {
  if (state.value.hasMore && !state.value.loading) feed.loadMore(forumId.value, sort.value)
})

onPullDownRefresh(async () => {
  try {
    await Promise.all([feed.refresh(forumId.value, sort.value), site.ensureForums(true)])
  } finally {
    uni.stopPullDownRefresh()
  }
})

function saveScroll(id = forumId.value, order: TopicSort = sort.value): void {
  if (!feed.stateOf(id, order).loaded) return
  feed.touch(id, order).scrollTop = lastScrollTop.value
}

function switchFeed(id: number, order: TopicSort): void {
  saveScroll()
  forumId.value = id
  sort.value = order
  lastScrollTop.value = 0
  scrollTo(0)
  feed.ensure(id, order)
}

async function pickForum(): Promise<void> {
  const rows = [{ id: 0, name: '全部版块' }].concat(
    forums.value.map((forum) => ({ id: forum.id, name: forum.name })),
  )
  const names = rows.map((row) => row.name + (row.id === forumId.value ? '  ✓' : ''))
  const index = await actionSheet(names, '切换版块')
  if (index < 0 || index >= rows.length || rows[index].id === forumId.value) return
  switchFeed(rows[index].id, sort.value)
}

async function pickSort(): Promise<void> {
  const index = await actionSheet(SORTS.map((item) => item.label), '排序方式')
  if (index < 0 || index >= SORTS.length || SORTS[index].key === sort.value) return
  switchFeed(forumId.value, SORTS[index].key)
}

/**
 * 顶部信息条：滚动后点击先回顶部；已经在顶部时才执行原来的切版块/切排序。
 * 这样标题和副标题都能当“回顶部”入口，又不会把原来的选择入口弄丢。
 */
function headerTap(target: 'forum' | 'sort'): void {
  if (lastScrollTop.value > 8) {
    haptic()
    scrollTo(0)
    return
  }
  if (target === 'forum') {
    void pickForum()
    return
  }
  void pickSort()
}

function closeAnnouncement(): void {
  announcementClosed.value = true
  writeStore('announcementClosed', site.announcement)
}

function compose(): void {
  if (!session.loggedIn) {
    openLogin({ redirect: routes.create })
    return
  }
  openCreate(forumId.value > 0 ? forumId.value : undefined)
}

function openSearchSheet(): void {
  accountOpen.value = false
  searchOpen.value = true
}

async function refresh(): Promise<void> {
  try {
    await feed.refresh(forumId.value, sort.value)
  } catch (error) {
    toastError(error)
  }
}
</script>

<template>
  <view class="page-shell" :class="ui.themeClass">
    <view class="home-header" :class="{ 'is-scrolled': scrolled }">
      <view :style="{ height: ui.statusBarHeight + 'px' }" />

      <view class="header-row" :style="{ height: HEADER_CONTENT_HEIGHT + 'px' }">
        <view class="header-main" hover-class="header-main-hover" @click="headerTap('forum')">
          <view class="header-title-row">
            <text class="header-title">{{ headerTitle }}</text>
            <AppIcon
              v-if="forums.length"
              name="chevron-down"
              :size="15"
              color="muted"
              :weight="2"
            />
          </view>

          <view class="header-meta" @click.stop="headerTap('sort')">
            <view class="meta-dot" />
            <text class="meta-text">{{ headerSubtitle }}</text>
          </view>
        </view>

        <view class="header-actions">
          <view class="icon-btn" hover-class="icon-btn-hover" @click="searchOpen = true">
            <AppIcon name="search" :size="22" color="ink" :weight="1.8" />
          </view>

          <view class="avatar-btn" hover-class="avatar-btn-hover" @click="accountOpen = true">
            <Avatar
              v-if="session.user"
              :src="session.user.avatar_url"
              :name="session.user.username"
              :seed="session.user.id"
              :size="36"
            />
            <view v-else class="guest-avatar">
              <AppIcon name="user" :size="21" color="ink" :weight="1.8" />
            </view>
          </view>
        </view>
      </view>
    </view>

    <view class="refresh-tip" :class="{ 'is-visible': showRefreshTip }" :style="{ top: headerHeight + 8 + 'px' }">
      <view class="refresh-spinner" />
      <text class="refresh-text">正在刷新</text>
    </view>

    <view class="body" :style="{ paddingTop: headerHeight + 'px' }">
      <view v-if="announcement" class="notice">
        <AppIcon name="info" :size="16" color="accent" :weight="1.7" />
        <text class="notice-text">{{ announcement }}</text>
        <view class="notice-close" hover-class="notice-close-hover" @click="closeAnnouncement">
          <AppIcon name="close" :size="14" color="muted" :weight="1.9" />
        </view>
      </view>

      <TopicSkeleton v-if="showSkeleton" :count="6" />

      <EmptyState
        v-else-if="isEmpty"
        icon="comment"
        title="这里还没有主题"
        :description="forumId === 0 ? '整站都还没人发帖，来开第一帖吧' : '这个版块还空着，来开第一帖吧'"
        action="发新主题"
        @action="compose"
      />

      <EmptyState
        v-else-if="state.error && state.topics.length === 0"
        icon="wifi"
        title="没能连上服务器"
        :description="state.error"
        action="重试"
        @action="refresh"
      />

      <TopicList v-else>
        <TopicCard
          v-for="topic in state.topics"
          :key="topic.id"
          :topic="topic"
        />
        <LoadMore
          :loading="state.loading && state.topics.length > 0"
          :has-more="state.hasMore"
          :error="state.error"
          filled
          @retry="refresh"
        />
      </TopicList>
    </view>

    <FloatingDock :refreshing="state.refreshing" @refresh="refresh" @account="accountOpen = true" />
    <AccountSheet :open="accountOpen" @close="accountOpen = false" @search="openSearchSheet" />
    <SearchSheet :open="searchOpen" @close="searchOpen = false" />
  </view>
</template>

<style lang="scss" scoped>
.home-header {
  position: fixed;
  left: 0;
  right: 0;
  top: 0;
  z-index: 60;
  background: var(--surface);
  transition: box-shadow 0.18s ease;

  &::after {
    content: '';
    position: absolute;
    left: 0;
    right: 0;
    bottom: 0;
    height: 1px;
    background: var(--line);
    transform: scaleY(0.5);
    opacity: 0;
    transition: opacity 0.18s ease;
  }

  &.is-scrolled {
    box-shadow: 0 8px 26px rgba(25, 23, 52, 0.06);

    &::after {
      opacity: 1;
    }
  }
}

.header-row {
  display: flex;
  flex-direction: row;
  align-items: center;
  gap: 8px;
  padding: 0 14px 0 15px;
}

.header-main {
  flex: 1;
  min-width: 0;
  height: 100%;
  display: flex;
  flex-direction: column;
  justify-content: center;
}

.header-main-hover {
  opacity: 0.62;
}

.header-title-row {
  display: flex;
  flex-direction: row;
  align-items: center;
  gap: 4px;
}

.header-title {
  font-size: 22px;
  font-weight: 700;
  line-height: 1.2;
  color: var(--ink);
  letter-spacing: -0.025em;
  max-width: 240px;
  @include ellipsis;
}

.header-meta {
  display: flex;
  flex-direction: row;
  align-items: center;
  gap: 6px;
  margin-top: 4px;
}

.meta-dot {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: var(--accent);
}

.meta-text {
  font-size: 12px;
  color: var(--ink-2);
  @include ellipsis;
}

.header-actions {
  flex: none;
  display: flex;
  flex-direction: row;
  align-items: center;
  gap: 4px;
}

.icon-btn,
.avatar-btn {
  width: 36px;
  height: 36px;
  display: flex;
  align-items: center;
  justify-content: center;
  border-radius: 50%;
}

.icon-btn-hover,
.avatar-btn-hover {
  background: var(--surface-2);
}

.guest-avatar {
  width: 36px;
  height: 36px;
  display: flex;
  align-items: center;
  justify-content: center;
  border-radius: 50%;
}

.refresh-tip {
  position: fixed;
  left: 50%;
  z-index: 58;
  transform: translate(-50%, -14px);
  display: flex;
  flex-direction: row;
  align-items: center;
  gap: 6px;
  height: 30px;
  padding: 0 $sp-3;
  border-radius: $r-full;
  background: var(--surface);
  box-shadow: var(--shadow-float);
  opacity: 0;
  pointer-events: none;
  transition: opacity 0.2s ease, transform 0.2s ease;

  &.is-visible {
    opacity: 1;
    transform: translate(-50%, 0);
  }
}

.refresh-spinner {
  width: 13px;
  height: 13px;
  border-radius: 50%;
  border: 1.6px solid var(--line-strong);
  border-top-color: var(--accent);
  animation: home-spin 0.7s linear infinite;
}

@keyframes home-spin {
  to {
    transform: rotate(360deg);
  }
}

.refresh-text {
  font-size: $fs-xs;
  color: var(--ink-2);
}

.body {
  flex: 1;
  padding-bottom: 100px;
}

.notice {
  display: flex;
  flex-direction: row;
  align-items: flex-start;
  gap: $sp-2;
  margin: 12px 15px;
  padding: 11px 12px;
  border-radius: 12px;
  background: var(--surface);
  border: 1px solid var(--line);
}

.notice-text {
  flex: 1;
  min-width: 0;
  font-size: $fs-sm;
  line-height: 1.5;
  color: var(--ink-2);
}

.notice-close {
  width: 20px;
  height: 20px;
  margin-top: -1px;
  margin-right: -3px;
  display: flex;
  align-items: center;
  justify-content: center;
  border-radius: $r-full;
  flex: none;
}

.notice-close-hover {
  background: var(--surface-3);
}

</style>
