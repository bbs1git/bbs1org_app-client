<script setup lang="ts">
import { computed, ref } from 'vue'
import AppIcon from './AppIcon.vue'
import Avatar from './Avatar.vue'
import BottomSheet from './BottomSheet.vue'
import { APP_VERSION, baseUrl } from '@/core/config'
import {
  openCreate,
  openHistory,
  openLogin,
  openNotifications,
  openSiteSettings,
  openUser,
  routes,
} from '@/core/navigate'
import { confirm, haptic, toast, toastError, withLoading } from '@/core/ui'
import { useNotificationStore } from '@/stores/notifications'
import { useSessionStore } from '@/stores/session'
import { useSiteStore } from '@/stores/site'
import { useUiStore } from '@/stores/ui'

const props = defineProps<{ open: boolean }>()

const emit = defineEmits<{
  (event: 'close'): void
  (event: 'search'): void
}>()

const session = useSessionStore()
const notifications = useNotificationStore()
const site = useSiteStore()
const ui = useUiStore()

const busy = ref(false)

const displayName = computed(() => session.user?.username || '游客')
const subtitle = computed(() => {
  const mode = session.user ? session.user.group?.name || '已登录' : '游客模式'
  return `${site.siteName} · ${mode}`
})
const unread = computed(() => notifications.unread || session.unread)

function close(): void {
  emit('close')
}

function needLogin(): boolean {
  if (session.loggedIn) return false
  close()
  openLogin()
  return true
}

function goAccount(): void {
  if (!session.user) {
    close()
    openLogin()
    return
  }
  close()
  openUser(session.user.id)
}

function goNotifications(): void {
  if (needLogin()) return
  close()
  openNotifications()
}

function goTopics(): void {
  if (needLogin()) return
  close()
  openUser(session.user!.id)
}

function goSearch(): void {
  close()
  emit('search')
}

function goCompose(): void {
  close()
  if (!session.loggedIn) {
    openLogin({ redirect: routes.create })
    return
  }
  openCreate()
}

function goHistory(): void {
  close()
  openHistory()
}

function goSettings(): void {
  close()
  openSiteSettings()
}

function toggleTheme(): void {
  haptic()
  ui.setMode(ui.isDark ? 'light' : 'dark')
}

function showAbout(): void {
  close()
  uni.showModal({
    title: site.siteName,
    content:
      '客户端 v' +
      APP_VERSION +
      '\n接口地址 ' +
      baseUrl() +
      '\n\n内容版权归原作者所有。',
    showCancel: false,
    confirmText: '知道了',
  })
}

async function toggleLogin(): Promise<void> {
  if (!session.loggedIn) {
    close()
    openLogin()
    return
  }
  if (busy.value) return
  if (!(await confirm('确定要退出登录吗？', '退出登录'))) return
  busy.value = true
  try {
    await withLoading(() => session.logout(), '退出中')
    notifications.reset()
    toast('已退出登录')
    close()
  } catch (error) {
    toastError(error, '退出失败')
  } finally {
    busy.value = false
  }
}
</script>

<template>
  <BottomSheet :open="props.open" :z-index="90" padding="8px 22px 12px" @close="close">
    <scroll-view class="sheet-scroll" scroll-y>
        <view class="account" hover-class="account-hover" @click="goAccount">
          <Avatar
            v-if="session.user"
            :src="session.user.avatar_url"
            :name="session.user.username"
            :seed="session.user.id"
            :size="58"
          />
          <view v-else class="guest-avatar">
            <text class="guest-letter">游</text>
          </view>

          <view class="account-main">
            <text class="account-name">{{ displayName }}</text>
            <view class="account-meta">
              <view class="meta-dot" />
              <text class="account-sub">{{ subtitle }}</text>
            </view>
          </view>

          <AppIcon name="chevron-down" :size="18" color="muted" :weight="1.9" />
        </view>

        <view class="divider" />

        <view class="actions">
          <view class="action" hover-class="action-hover" @click="goNotifications">
            <view class="action-icon">
              <AppIcon name="bell" :size="21" color="muted" :weight="1.7" />
              <text v-if="unread > 0" class="action-badge">{{ unread > 99 ? '99+' : unread }}</text>
            </view>
            <text class="action-label">通知</text>
          </view>

          <view class="action" hover-class="action-hover" @click="goTopics">
            <view class="action-icon">
              <AppIcon name="list" :size="21" color="muted" :weight="1.7" />
            </view>
            <text class="action-label">主题</text>
          </view>

          <view class="action" hover-class="action-hover" @click="goSearch">
            <view class="action-icon">
              <AppIcon name="search" :size="21" color="muted" :weight="1.7" />
            </view>
            <text class="action-label">搜索</text>
          </view>

          <view class="action" hover-class="action-hover" @click="goCompose">
            <view class="action-icon">
              <AppIcon name="edit" :size="21" color="muted" :weight="1.7" />
            </view>
            <text class="action-label">发帖</text>
          </view>

          <view class="action" hover-class="action-hover" @click="goHistory">
            <view class="action-icon">
              <AppIcon name="clock" :size="21" color="muted" :weight="1.7" />
            </view>
            <text class="action-label">浏览记录</text>
          </view>

          <view class="action" hover-class="action-hover" @click="toggleTheme">
            <view class="action-icon">
              <AppIcon name="palette" :size="21" color="muted" :weight="1.7" />
            </view>
            <text class="action-label">{{ ui.isDark ? '浅色' : '暗黑' }}</text>
          </view>
        </view>

        <view class="divider" />

        <view class="rows">
          <view class="row" hover-class="row-hover" @click="goSettings">
            <view class="row-icon">
              <AppIcon name="settings" :size="20" color="muted" :weight="1.7" />
            </view>
            <text class="row-label">设置</text>
            <view class="grow" />
            <AppIcon name="chevron-right" :size="16" color="muted" :weight="1.9" />
          </view>

          <view class="row" hover-class="row-hover" @click="showAbout">
            <view class="row-icon">
              <AppIcon name="info" :size="20" color="muted" :weight="1.7" />
            </view>
            <text class="row-label">关于</text>
            <view class="grow" />
            <AppIcon name="chevron-right" :size="16" color="muted" :weight="1.9" />
          </view>

          <view class="row" :class="{ 'is-busy': busy }" hover-class="row-hover" @click="toggleLogin">
            <view class="row-icon">
              <AppIcon
                :name="session.loggedIn ? 'logout' : 'user'"
                :size="20"
                :color="session.loggedIn ? 'danger' : 'accent'"
                :weight="1.7"
              />
            </view>
            <text class="row-label" :class="{ 'is-danger': session.loggedIn }">
              {{ session.loggedIn ? '退出登录' : '登录 / 注册' }}
            </text>
            <view class="grow" />
            <AppIcon
              v-if="!session.loggedIn"
              name="chevron-right"
              :size="16"
              color="muted"
              :weight="1.9"
            />
          </view>
        </view>
      </scroll-view>
  </BottomSheet>
</template>

<style lang="scss" scoped>
.sheet-scroll {
  max-height: 72vh;
}

.account {
  display: flex;
  flex-direction: row;
  align-items: center;
  gap: 13px;
  padding: 4px 0 16px;
}

.account-hover {
  opacity: 0.72;
}

.guest-avatar {
  width: 56px;
  height: 56px;
  flex: none;
  display: flex;
  align-items: center;
  justify-content: center;
  border-radius: 50%;
  background: #b8ef9b;
}

.guest-letter {
  color: #2f5429;
  font-size: 22px;
  font-weight: 500;
}

.account-main {
  flex: 1;
  min-width: 0;
}

.account-name {
  display: block;
  font-size: 20px;
  font-weight: 600;
  line-height: 1.25;
  color: var(--ink);
  @include ellipsis;
}

.account-meta {
  display: flex;
  flex-direction: row;
  align-items: center;
  gap: 6px;
  margin-top: 4px;
}

.meta-dot {
  width: 5px;
  height: 5px;
  border-radius: 50%;
  background: var(--ink);
}

.account-sub {
  font-size: 12.5px;
  color: var(--ink-2);
  @include ellipsis;
}

.divider {
  height: 1px;
  margin: 0 2px;
  background: var(--line);
  transform: scaleY(0.6);
}

.actions {
  display: flex;
  flex-direction: row;
  flex-wrap: wrap;
  justify-content: space-between;
  row-gap: 20px;
  padding: 20px 0 18px;
}

.action {
  width: calc(100% / 3);
  display: flex;
  flex-direction: column;
  align-items: center;
}

.action-hover {
  opacity: 0.58;
}

.action-icon {
  position: relative;
  width: 48px;
  height: 48px;
  display: flex;
  align-items: center;
  justify-content: center;
  border-radius: 50%;
  background: var(--surface-3);
}

.action-badge {
  position: absolute;
  top: -3px;
  right: -5px;
  min-width: 17px;
  height: 17px;
  padding: 0 4px;
  border-radius: 9px;
  background: var(--accent);
  color: var(--accent-ink);
  font-size: 9px;
  font-weight: 700;
  line-height: 17px;
  text-align: center;
  font-family: $font-mono;
  border: 2px solid var(--surface);
}

.action-label {
  margin-top: 7px;
  font-size: 12px;
  color: var(--ink-2);
}

.rows {
  padding-top: 4px;
}

.row {
  display: flex;
  flex-direction: row;
  align-items: center;
  gap: 12px;
  height: 56px;

  & + .row {
    border-top: 1px solid var(--line);
  }

  &.is-busy {
    opacity: 0.45;
  }
}

.row-hover {
  opacity: 0.62;
}

.row-icon {
  width: 40px;
  height: 40px;
  flex: none;
  display: flex;
  align-items: center;
  justify-content: center;
  border-radius: 50%;
  background: var(--surface-3);
}

.row-label {
  font-size: 15.5px;
  color: var(--ink);
}

.row-label.is-danger {
  color: var(--danger);
}
</style>
