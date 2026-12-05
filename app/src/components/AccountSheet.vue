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
  type ProfileTab,
  userRoute,
} from '@/core/navigate'
import { openExternalUrl } from '@/core/platform'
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

interface SheetTile {
  key: string
  label: string
  icon: string
  from: string
  to: string
  action: () => void
  badge?: number
  danger?: boolean
}

interface SheetGroup {
  title: string
  items: SheetTile[]
}

const displayName = computed(() => session.user?.username || '游客')
const subtitle = computed(() => {
  const mode = session.user ? session.user.group?.name || '已登录' : '游客模式'
  return `${site.siteName} · ${mode}`
})
const unread = computed(() => notifications.unread || session.unread)

function close(): void {
  emit('close')
}

function needLogin(redirect?: string): boolean {
  if (session.loggedIn) return false
  close()
  openLogin({ redirect })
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
  if (needLogin(routes.notifications)) return
  close()
  openNotifications()
}

function goTopics(): void {
  if (needLogin(profileRedirect('topics'))) return
  close()
  openUser(session.user!.id, 'topics')
}

function goProfile(tab: ProfileTab): void {
  if (needLogin(profileRedirect(tab))) return
  close()
  openUser(session.user!.id, tab)
}

function goProfileSettings(): void {
  if (needLogin(routes.profile)) return
  close()
  openExternalUrl(baseUrl() + '/profile')
}

function goAdmin(): void {
  if (needLogin(routes.profile)) return
  if (!session.user?.permissions?.can_admin) {
    toast('当前账号没有后台权限')
    return
  }
  close()
  openExternalUrl(baseUrl() + '/admin')
}

function goSearch(): void {
  close()
  emit('search')
}

function profileRedirect(tab?: ProfileTab): string {
  const id = session.user?.id || 0
  return id > 0 ? userRoute(id, tab) : routes.profile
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

const groups = computed<SheetGroup[]>(() => {
  const common: SheetTile[] = [
    {
      key: 'notifications',
      label: '通知',
      icon: 'bell',
      from: '#FF7A70',
      to: '#F23A31',
      action: goNotifications,
      badge: unread.value,
    },
    {
      key: 'search',
      label: '搜索',
      icon: 'search',
      from: '#5AB2FF',
      to: '#007AFF',
      action: goSearch,
    },
    {
      key: 'compose',
      label: '发帖',
      icon: 'edit',
      from: '#65D77E',
      to: '#23A94A',
      action: goCompose,
    },
    {
      key: 'topics',
      label: '我的主题',
      icon: 'list',
      from: '#8A88FF',
      to: '#5452D8',
      action: goTopics,
    },
    {
      key: 'history',
      label: '浏览记录',
      icon: 'clock',
      from: '#B8B8C0',
      to: '#7A7A83',
      action: goHistory,
    },
    {
      key: 'theme',
      label: ui.isDark ? '浅色模式' : '深色模式',
      icon: ui.isDark ? 'sun' : 'moon',
      from: ui.isDark ? '#FFC75A' : '#4E4E56',
      to: ui.isDark ? '#F09A00' : '#1C1C1E',
      action: toggleTheme,
    },
  ]

  const content: SheetTile[] = [
    {
      key: 'replies',
      label: '我的回帖',
      icon: 'comment',
      from: '#FFC05C',
      to: '#F08A00',
      action: () => goProfile('replies'),
    },
    {
      key: 'favorites',
      label: '我的收藏',
      icon: 'bookmark',
      from: '#FFE066',
      to: '#D99B00',
      action: () => goProfile('favorites'),
    },
    {
      key: 'collections',
      label: '我的淘帖',
      icon: 'grid',
      from: '#61E1D8',
      to: '#00B3AA',
      action: () => goProfile('collections'),
    },
    {
      key: 'likes',
      label: '我的点赞',
      icon: 'heart',
      from: '#FF7A9B',
      to: '#FF2D55',
      action: () => goProfile('likes'),
    },
    {
      key: 'activity',
      label: '我的动态',
      icon: 'activity',
      from: '#C68AF0',
      to: '#9B3FD1',
      action: () => goProfile('activity'),
    },
    {
      key: 'checkin',
      label: '签到日历',
      icon: 'check',
      from: '#6FD8E8',
      to: '#18A9BF',
      action: () => goProfile('checkin'),
    },
  ]

  const account: SheetTile[] = [
    {
      key: 'points',
      label: '我的积分',
      icon: 'flame',
      from: '#FFB657',
      to: '#F28C00',
      action: () => goProfile('points'),
    },
    {
      key: 'level',
      label: '我的等级',
      icon: 'medal',
      from: '#7BD2FF',
      to: '#2C9DE0',
      action: () => goProfile('level'),
    },
    {
      key: 'badges',
      label: '我的徽章',
      icon: 'smile',
      from: '#FFD84D',
      to: '#D89F00',
      action: () => goProfile('badges'),
    },
    {
      key: 'titles',
      label: '我的称号',
      icon: 'crown',
      from: '#D29CF5',
      to: '#A855D8',
      action: () => goProfile('titles'),
    },
    {
      key: 'privacy',
      label: '我的隐私',
      icon: 'lock',
      from: '#9AA0AA',
      to: '#646B75',
      action: () => goProfile('privacy'),
    },
    {
      key: 'orders',
      label: '我的订单',
      icon: 'bag',
      from: '#FF9F6B',
      to: '#F26B2D',
      action: () => goProfile('orders'),
    },
    {
      key: 'assets',
      label: '我的资产',
      icon: 'wallet',
      from: '#7FE0D1',
      to: '#14AFA2',
      action: () => goProfile('assets'),
    },
    {
      key: 'accounts',
      label: '账号切换',
      icon: 'users',
      from: '#8A88FF',
      to: '#5452D8',
      action: () => goProfile('accounts'),
    },
  ]

  const settings: SheetTile[] = [
    {
      key: 'profile-settings',
      label: '个人设置',
      icon: 'settings',
      from: '#8994A8',
      to: '#5A6578',
      action: goProfileSettings,
    },
    {
      key: 'client-settings',
      label: '客户端设置',
      icon: 'sliders',
      from: '#58585F',
      to: '#252528',
      action: goSettings,
    },
    {
      key: 'about',
      label: '关于',
      icon: 'info',
      from: '#7BD2FF',
      to: '#2C9DE0',
      action: showAbout,
    },
    {
      key: 'session',
      label: session.loggedIn ? '退出登录' : '登录注册',
      icon: session.loggedIn ? 'logout' : 'user',
      from: session.loggedIn ? '#FF7A70' : '#65D77E',
      to: session.loggedIn ? '#F23A31' : '#23A94A',
      action: () => {
        void toggleLogin()
      },
      danger: session.loggedIn,
    },
  ]

  if (session.user?.permissions?.can_admin) {
    settings.splice(2, 0, {
      key: 'admin',
      label: '后台面板',
      icon: 'shield',
      from: '#5AB2FF',
      to: '#007AFF',
      action: goAdmin,
    })
  }

  return [
    { title: '常用', items: common },
    { title: '内容', items: content },
    { title: '账户', items: account },
    { title: '设置', items: settings },
  ]
})

function tileStyle(item: SheetTile): Record<string, string> {
  return {
    '--tile-from': item.from,
    '--tile-to': item.to,
  }
}
</script>

<template>
  <BottomSheet :open="props.open" :z-index="90" padding="8px 18px 22px" @close="close">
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
          <AppIcon name="user" :size="24" color="ink2" :weight="1.7" />
        </view>

        <view class="account-main">
          <text class="account-name">{{ displayName }}</text>
          <view class="account-meta">
            <view class="meta-dot" />
            <text class="account-sub">{{ subtitle }}</text>
          </view>
        </view>

        <AppIcon name="chevron-right" :size="18" color="muted" :weight="1.9" />
      </view>

      <view class="sections">
        <view v-for="group in groups" :key="group.title" class="section">
          <text class="section-title">{{ group.title }}</text>
          <view class="tile-grid">
            <view
              v-for="item in group.items"
              :key="item.key"
              class="tile"
              :class="{ 'is-busy': item.key === 'session' && busy }"
              hover-class="tile-hover"
              @click="item.action"
            >
              <view class="tile-icon" :style="tileStyle(item)">
                <AppIcon :name="item.icon" :size="24" color="#ffffff" :weight="1.9" />
                <text v-if="item.badge" class="tile-badge">{{ item.badge > 99 ? '99+' : item.badge }}</text>
              </view>
              <text class="tile-label" :class="{ 'is-danger': item.danger }">{{ item.label }}</text>
            </view>
          </view>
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
  gap: 12px;
  padding: 4px 0 15px;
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
  background: var(--surface-3);
  color: var(--ink-2);
}

.account-main {
  flex: 1;
  min-width: 0;
}

.account-name {
  display: block;
  font-size: 19px;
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

.sections {
  padding: 2px 0 8px;
}

.section + .section {
  margin-top: 22px;
}

.section-title {
  display: block;
  margin: 0 2px 11px;
  color: var(--muted);
  font-size: 12px;
  font-weight: 600;
  line-height: 1.25;
  letter-spacing: 0.02em;
}

.tile-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  column-gap: 8px;
  row-gap: 17px;
}

.tile {
  display: flex;
  flex-direction: column;
  align-items: center;
  min-width: 0;
  transition: opacity 0.13s ease, transform 0.13s ease;

  &.is-busy {
    opacity: 0.45;
  }
}

.tile-hover {
  opacity: 0.7;
  transform: scale(0.94);
}

.tile-icon {
  position: relative;
  width: 52px;
  height: 52px;
  display: flex;
  align-items: center;
  justify-content: center;
  border-radius: 15px;
  background: linear-gradient(145deg, var(--tile-from), var(--tile-to));
  box-shadow:
    inset 0 1px 0 rgba(255, 255, 255, 0.24),
    0 4px 10px rgba(20, 20, 35, 0.12);
}

.tile-badge {
  position: absolute;
  top: -5px;
  right: -6px;
  min-width: 18px;
  height: 18px;
  padding: 0 4px;
  border-radius: 10px;
  background: var(--surface);
  color: var(--danger);
  font-size: 9.5px;
  font-weight: 700;
  line-height: 18px;
  text-align: center;
  font-family: $font-mono;
  box-shadow:
    0 0 0 2px var(--surface),
    0 2px 6px rgba(20, 20, 35, 0.16);
}

.tile-label {
  display: block;
  max-width: 100%;
  margin-top: 7px;
  color: var(--ink);
  font-size: 11.5px;
  line-height: 1.25;
  text-align: center;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.tile-label.is-danger {
  color: var(--danger);
}
</style>
