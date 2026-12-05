<script setup lang="ts">
import { computed, ref } from 'vue'
import { onLoad, onPageScroll, onPullDownRefresh, onReachBottom } from '@dcloudio/uni-app'
import AppIcon from '@/components/AppIcon.vue'
import Avatar from '@/components/Avatar.vue'
import EmptyState from '@/components/EmptyState.vue'
import LoadMore from '@/components/LoadMore.vue'
import NavBar from '@/components/NavBar.vue'
import ReplyList from '@/components/ReplyList.vue'
import ReplyRow from '@/components/ReplyRow.vue'
import TopicCard from '@/components/TopicCard.vue'
import TopicList from '@/components/TopicList.vue'
import {
  claimProfileBadge,
  fetchProfileAccounts,
  fetchProfileActivity,
  fetchProfileAssets,
  fetchProfileBadges,
  fetchProfileCheckin,
  fetchProfileCollections,
  fetchProfileFavorites,
  fetchProfileLevel,
  fetchProfileLikes,
  fetchProfileOrders,
  fetchProfilePoints,
  fetchProfilePrivacy,
  fetchProfileReplies,
  fetchProfileTitles,
  saveProfilePrivacy,
  setProfileTitle,
  switchProfileAccount,
  type ProfileAccountItem,
  type ProfileActivityItem,
  type ProfileAssetItem,
  type ProfileBadgeItem,
  type ProfileCheckin,
  type ProfileCollectionItem,
  type ProfileLevel,
  type ProfileLikeItem,
  type ProfileOrderItem,
  type ProfilePointItem,
  type ProfilePrivacyPage,
  type ProfileReplyItem,
  type ProfileTitleItem,
} from '@/api/profile'
import { fetchTopics } from '@/api/topics'
import { fetchUser } from '@/api/users'
import { usePageChrome } from '@/composables/usePageChrome'
import { compactNumber, parseTime, relativeTime, shortDate } from '@/core/format'
import {
  openTopic,
  openUser,
  pageQuery,
  userRoute,
  type ProfileTab,
} from '@/core/navigate'
import { openExternalUrl } from '@/core/platform'
import { saveSession, toTokenPair } from '@/core/tokens'
import { confirm, toast, toastError } from '@/core/ui'
import { useNotificationStore } from '@/stores/notifications'
import { useSessionStore } from '@/stores/session'
import type { Account, Topic } from '@/core/types'

const PROFILE_TABS: ProfileTab[] = [
  'topics',
  'replies',
  'favorites',
  'likes',
  'points',
  'collections',
  'level',
  'activity',
  'checkin',
  'badges',
  'titles',
  'orders',
  'assets',
  'privacy',
  'accounts',
]
const PAGED_TABS: ProfileTab[] = ['topics', 'replies', 'favorites', 'likes', 'points', 'activity']
const WEEK_LABELS = ['一', '二', '三', '四', '五', '六', '日']

const SECTION_META: Record<ProfileTab, { title: string; icon: string }> = {
  topics: { title: '主题', icon: 'list' },
  replies: { title: '回帖', icon: 'comment' },
  favorites: { title: '我的收藏', icon: 'bookmark' },
  likes: { title: '我的点赞', icon: 'heart' },
  points: { title: '我的积分', icon: 'flame' },
  collections: { title: '我的淘帖', icon: 'grid' },
  level: { title: '我的等级', icon: 'shield' },
  activity: { title: '我的动态', icon: 'clock' },
  checkin: { title: '签到日历', icon: 'check' },
  badges: { title: '我的徽章', icon: 'smile' },
  titles: { title: '我的称号', icon: 'tag' },
  orders: { title: '我的订单', icon: 'list' },
  assets: { title: '我的资产', icon: 'shield' },
  privacy: { title: '我的隐私', icon: 'lock' },
  accounts: { title: '账号切换', icon: 'user' },
}

const { ui, scrolled, onScroll, contentTop } = usePageChrome()
const session = useSessionStore()
const notifications = useNotificationStore()

const userId = ref(0)
const user = ref<Account | null>(null)
const tab = ref<ProfileTab>('topics')
const topics = ref<Topic[]>([])
const favoriteTopics = ref<Topic[]>([])
const replyItems = ref<ProfileReplyItem[]>([])
const likeItems = ref<ProfileLikeItem[]>([])
const pointItems = ref<ProfilePointItem[]>([])
const collectionItems = ref<ProfileCollectionItem[]>([])
const activityItems = ref<ProfileActivityItem[]>([])
const badgeItems = ref<ProfileBadgeItem[]>([])
const titleItems = ref<ProfileTitleItem[]>([])
const orderItems = ref<ProfileOrderItem[]>([])
const assetItems = ref<ProfileAssetItem[]>([])
const accountItems = ref<ProfileAccountItem[]>([])
const level = ref<ProfileLevel | null>(null)
const checkin = ref<ProfileCheckin | null>(null)
const privacy = ref<ProfilePrivacyPage | null>(null)
const checkinMonth = ref('')
const cursor = ref('')
const hasMore = ref(true)
const loading = ref(false)
const error = ref('')
const profileError = ref('')
const emptyMessage = ref('')
const available = ref(true)
const actionBusy = ref('')

const isSelf = computed(() => !!user.value && !!session.user && user.value.id === session.user.id)
const privateTab = computed(() => tab.value !== 'topics' && tab.value !== 'replies')
const denied = computed(() => privateTab.value && !!user.value && !isSelf.value)

const sectionTitle = computed(() => {
  if (tab.value === 'topics') return isSelf.value ? '我的主题' : 'TA 的主题'
  if (tab.value === 'replies') return isSelf.value ? '我的回帖' : 'TA 的回帖'
  return SECTION_META[tab.value].title
})

const sectionIcon = computed(() => SECTION_META[tab.value].icon)

const likedTopics = computed(() =>
  likeItems.value
    .filter((item) => item.kind === 'topic')
    .map((item) => item.topic),
)

const likedReplies = computed(() => likeItems.value.filter((item) => item.kind === 'reply'))

const activeCount = computed(() => {
  switch (tab.value) {
    case 'topics':
      return topics.value.length
    case 'favorites':
      return favoriteTopics.value.length
    case 'replies':
      return replyItems.value.length
    case 'likes':
      return likeItems.value.length
    case 'points':
      return pointItems.value.length
    case 'collections':
      return collectionItems.value.length
    case 'activity':
      return activityItems.value.length
    case 'badges':
      return badgeItems.value.length
    case 'titles':
      return titleItems.value.length
    case 'orders':
      return orderItems.value.length
    case 'assets':
      return assetItems.value.length
    case 'accounts':
      return accountItems.value.length
    case 'level':
      return level.value ? 1 : 0
    case 'checkin':
      return checkin.value ? 1 : 0
    case 'privacy':
      return privacy.value?.tabs.length || 0
    default:
      return 0
  }
})

const emptyTitle = computed(() => (available.value ? '这里还是空的' : '暂不可用'))

const joined = computed(() => {
  if (!user.value) return ''
  const date = parseTime(user.value.created_at)
  return date ? shortDate(date) + '加入' : ''
})

const calendarCells = computed(() => {
  if (!checkin.value) return []
  const marked = new Set(checkin.value.days)
  const cells: { key: string; day: number; marked: boolean; today: boolean }[] = []
  for (let i = 1; i < checkin.value.first_weekday; i += 1) {
    cells.push({ key: 'lead-' + i, day: 0, marked: false, today: false })
  }
  for (let day = 1; day <= checkin.value.days_in_month; day += 1) {
    const date = checkin.value.month + '-' + String(day).padStart(2, '0')
    cells.push({
      key: date,
      day,
      marked: marked.has(date),
      today: date === checkin.value.today,
    })
  }
  return cells
})

function normalizeTab(value?: string): ProfileTab {
  const aliases: Record<string, ProfileTab> = {
    points_rewards: 'points',
    topic_collections: 'collections',
    user_level: 'level',
    user_level_activity: 'activity',
    user_level_checkin: 'checkin',
    user_level_tasks: 'badges',
    gacha_pro_profile: 'titles',
    points_mall_orders: 'orders',
    asset_vault: 'assets',
    user_privacy: 'privacy',
    multi_account: 'accounts',
  }
  const key = String(value || '')
  if (PROFILE_TABS.includes(key as ProfileTab)) return key as ProfileTab
  return aliases[key] || 'topics'
}

onLoad(async (options: Record<string, string> | undefined) => {
  const query = options || pageQuery<{ id?: string; tab?: string }>()
  userId.value = Number(query.id || 0)
  tab.value = normalizeTab(query.tab)
  if (userId.value < 1) {
    profileError.value = '用户不存在'
    return
  }
  await loadProfile()
  if (!denied.value) await loadActive(true)
})

onPageScroll(onScroll)

onReachBottom(() => {
  if (PAGED_TABS.includes(tab.value) && hasMore.value && !loading.value && !denied.value) {
    void loadActive(false)
  }
})

onPullDownRefresh(async () => {
  try {
    await loadProfile()
    if (!denied.value) await loadActive(true)
  } finally {
    uni.stopPullDownRefresh()
  }
})

async function loadProfile(): Promise<void> {
  try {
    user.value = await fetchUser(userId.value)
  } catch (error_) {
    profileError.value = error_ instanceof Error ? error_.message : '加载失败'
  }
}

async function loadActive(first: boolean): Promise<void> {
  if (loading.value) return
  loading.value = true
  if (first) {
    error.value = ''
    emptyMessage.value = ''
    available.value = true
    cursor.value = ''
    hasMore.value = false
  }
  try {
    switch (tab.value) {
      case 'topics': {
        const page = await fetchTopics({
          user_id: userId.value,
          sort: 'post',
          cursor: first ? undefined : cursor.value || undefined,
        })
        topics.value = first ? page.topics : topics.value.concat(page.topics)
        cursor.value = page.next_cursor || ''
        hasMore.value = !!page.has_more && !!page.next_cursor
        emptyMessage.value = '暂时没有找到 TA 的主题'
        break
      }
      case 'replies': {
        const page = await fetchProfileReplies(userId.value, first ? undefined : cursor.value || undefined)
        replyItems.value = first ? page.items : replyItems.value.concat(page.items)
        cursor.value = page.next_cursor || ''
        hasMore.value = !!page.has_more && !!page.next_cursor
        emptyMessage.value = page.empty || '还没有回帖'
        break
      }
      case 'favorites': {
        const page = await fetchProfileFavorites(userId.value, first ? undefined : cursor.value || undefined)
        available.value = page.available !== false
        favoriteTopics.value = first ? page.topics || [] : favoriteTopics.value.concat(page.topics || [])
        cursor.value = page.next_cursor || ''
        hasMore.value = !!page.has_more && !!page.next_cursor
        emptyMessage.value = page.empty || '还没有收藏主题'
        break
      }
      case 'likes': {
        const page = await fetchProfileLikes(userId.value, first ? undefined : cursor.value || undefined)
        available.value = page.available !== false
        likeItems.value = first ? page.items : likeItems.value.concat(page.items)
        cursor.value = page.next_cursor || ''
        hasMore.value = !!page.has_more && !!page.next_cursor
        emptyMessage.value = page.empty || '还没有点赞过任何内容'
        break
      }
      case 'points': {
        const page = await fetchProfilePoints(userId.value, first ? undefined : cursor.value || undefined)
        available.value = page.available !== false
        pointItems.value = first ? page.items : pointItems.value.concat(page.items)
        cursor.value = page.next_cursor || ''
        hasMore.value = !!page.has_more && !!page.next_cursor
        emptyMessage.value = page.empty || '还没有积分记录'
        break
      }
      case 'collections': {
        const page = await fetchProfileCollections(userId.value)
        available.value = page.available !== false
        collectionItems.value = page.items
        emptyMessage.value = page.empty || '还没有淘帖专辑'
        break
      }
      case 'level': {
        const data = await fetchProfileLevel(userId.value)
        available.value = data.available
        level.value = data.available ? data : null
        emptyMessage.value = data.empty || '等级功能暂未启用'
        break
      }
      case 'activity': {
        const page = await fetchProfileActivity(userId.value, first ? undefined : cursor.value || undefined)
        available.value = page.available !== false
        activityItems.value = first ? page.items : activityItems.value.concat(page.items)
        cursor.value = page.next_cursor || ''
        hasMore.value = !!page.has_more && !!page.next_cursor
        emptyMessage.value = page.empty || '还没有动态'
        break
      }
      case 'checkin': {
        const data = await fetchProfileCheckin(userId.value, checkinMonth.value || undefined)
        available.value = data.available
        checkin.value = data.available ? data : null
        if (data.month) checkinMonth.value = data.month
        emptyMessage.value = data.empty || '签到功能暂未启用'
        break
      }
      case 'badges': {
        const page = await fetchProfileBadges(userId.value)
        available.value = page.available !== false
        badgeItems.value = page.items || []
        emptyMessage.value = page.empty || '暂无可领取的徽章'
        break
      }
      case 'titles': {
        const page = await fetchProfileTitles(userId.value)
        available.value = page.available !== false
        titleItems.value = page.items || []
        emptyMessage.value = page.empty || '还没有称号'
        break
      }
      case 'orders': {
        const page = await fetchProfileOrders(userId.value)
        available.value = page.available !== false
        orderItems.value = page.items || []
        emptyMessage.value = page.empty || '还没有订单'
        break
      }
      case 'assets': {
        const page = await fetchProfileAssets(userId.value)
        available.value = page.available !== false
        assetItems.value = page.items || []
        emptyMessage.value = page.empty || '资产库还是空的'
        break
      }
      case 'privacy': {
        const page = await fetchProfilePrivacy(userId.value)
        available.value = page.available !== false
        privacy.value = page.available ? page : null
        emptyMessage.value = page.available ? '没有可控制的页面' : '隐私功能暂未启用'
        break
      }
      case 'accounts': {
        const page = await fetchProfileAccounts(userId.value)
        available.value = page.available !== false
        accountItems.value = page.items || []
        emptyMessage.value = page.empty || '暂无其他账号'
        break
      }
    }
  } catch (error_) {
    const message = error_ instanceof Error ? error_.message : '加载失败'
    if (first) error.value = message
    else toastError(error_)
  } finally {
    loading.value = false
  }
}

function retry(): void {
  if (!user.value) void loadProfile()
  void loadActive(true)
}

function goAuthor(id: number): void {
  if (id > 0) openUser(id)
}

function openCollection(item: ProfileCollectionItem): void {
  if (item.url) openExternalUrl(item.url)
}

async function claimBadge(key = ''): Promise<void> {
  if (actionBusy.value) return
  actionBusy.value = key || 'all'
  try {
    const result = await claimProfileBadge(userId.value, key || undefined)
    toast(result.message || '操作成功')
    await loadActive(true)
  } catch (error_) {
    toastError(error_)
  } finally {
    actionBusy.value = ''
  }
}

async function equipTitle(item: ProfileTitleItem): Promise<void> {
  if (actionBusy.value) return
  actionBusy.value = 'title-' + item.id
  try {
    const result = await setProfileTitle(
      userId.value,
      item.equipped ? 'unequip' : 'equip',
      item.id,
    )
    toast(result.message || '操作成功')
    await loadActive(true)
  } catch (error_) {
    toastError(error_)
  } finally {
    actionBusy.value = ''
  }
}

function togglePrivacy(key: string, event: unknown): void {
  const value = !!(event as { detail?: { value?: boolean } }).detail?.value
  const item = privacy.value?.tabs.find((entry) => entry.key === key)
  if (item) item.public = value
}

async function savePrivacy(): Promise<void> {
  if (!privacy.value || actionBusy.value) return
  actionBusy.value = 'privacy'
  try {
    const result = await saveProfilePrivacy(
      userId.value,
      privacy.value.tabs.filter((item) => item.public).map((item) => item.key),
    )
    privacy.value = result
    toast(result.message || '隐私设置已保存')
  } catch (error_) {
    toastError(error_)
  } finally {
    actionBusy.value = ''
  }
}

async function switchAccount(item: ProfileAccountItem): Promise<void> {
  if (item.current || actionBusy.value) return
  if (!(await confirm('切换到 ' + item.user.username + '？', '切换账号'))) return
  actionBusy.value = 'switch-' + item.user.id
  try {
    const result = await switchProfileAccount(userId.value, item.user.id)
    saveSession(toTokenPair(result), result.user)
    notifications.reset()
    toast('已切换到 ' + result.user.username)
    setTimeout(() => {
      uni.redirectTo({ url: userRoute(result.user.id, 'accounts') })
    }, 260)
  } catch (error_) {
    toastError(error_)
  } finally {
    actionBusy.value = ''
  }
}

async function shiftCheckinMonth(delta: number): Promise<void> {
  if (!checkin.value || loading.value) return
  const date = new Date(checkin.value.month + '-01T00:00:00')
  date.setMonth(date.getMonth() + delta)
  checkinMonth.value =
    date.getFullYear() + '-' + String(date.getMonth() + 1).padStart(2, '0')
  await loadActive(true)
}

function pointsText(delta: number): string {
  return (delta > 0 ? '+' : '') + delta
}

function orderStatus(status: string): string {
  const map: Record<string, string> = {
    pending: '待付款',
    paid: '已付款',
    shipped: '已发货',
    finished: '已完成',
    cancelled: '已取消',
    disputed: '有争议',
  }
  return map[status] || status
}

function assetStatus(status: number): string {
  return status === 1 ? '正常' : '已停用'
}
</script>

<template>
  <view class="page-shell" :class="ui.themeClass">
    <NavBar :scrolled="scrolled" :title="user ? user.username : '用户'" />

    <view class="body" :style="{ paddingTop: contentTop() }">
      <EmptyState
        v-if="profileError && !user"
        icon="user"
        title="找不到这个用户"
        :description="profileError"
      />

      <template v-else>
        <view class="head">
          <Avatar
            :src="user?.avatar_url"
            :name="user?.username"
            :seed="userId"
            :size="66"
          />
          <view class="head-main">
            <view class="head-name-row">
              <text class="head-name">{{ user?.username || '加载中' }}</text>
              <text v-if="isSelf" class="head-self">我</text>
            </view>
            <view class="head-meta">
              <text v-if="user?.group && user.group.name" class="head-group">{{ user.group.name }}</text>
              <text v-if="user" class="head-points mono">积分 {{ compactNumber(user.points || 0) }}</text>
              <text v-if="joined" class="head-joined">{{ joined }}</text>
            </view>
          </view>
        </view>

        <view class="section-head">
          <AppIcon :name="sectionIcon" :size="16" color="ink2" :weight="1.8" />
          <text class="section-title">{{ sectionTitle }}</text>
        </view>

        <EmptyState
          v-if="denied"
          compact
          icon="lock"
          title="仅本人可见"
          description="该入口只对账号本人开放"
        />

        <template v-else>
          <view v-if="loading && activeCount === 0" class="loading-state">
            <view class="loading-spinner" />
            <text class="loading-text">加载中</text>
          </view>

          <template v-else>
            <TopicList v-if="tab === 'topics' && topics.length">
              <TopicCard v-for="topic in topics" :key="topic.id" :topic="topic" />
              <LoadMore
                :loading="loading"
                :has-more="hasMore"
                :error="error"
                filled
                @retry="retry"
              />
            </TopicList>

            <TopicList v-else-if="tab === 'favorites' && favoriteTopics.length">
              <TopicCard v-for="topic in favoriteTopics" :key="topic.id" :topic="topic" />
              <LoadMore
                :loading="loading"
                :has-more="hasMore"
                :error="error"
                filled
                @retry="retry"
              />
            </TopicList>

            <ReplyList v-else-if="tab === 'replies' && replyItems.length">
              <ReplyRow
                v-for="item in replyItems"
                :key="item.id"
                :author="item.author"
                :name="item.topic.title"
                :meta="'#' + item.floor"
                :time="relativeTime(item.created_at)"
                :body-text="item.excerpt || '图片或附件回帖'"
                clamp
                interactive
                @select="openTopic(item.topic.id)"
                @author="goAuthor(item.author.id)"
              />
              <LoadMore
                :loading="loading"
                :has-more="hasMore"
                :error="error"
                filled
                @retry="retry"
              />
            </ReplyList>

            <view v-else-if="tab === 'likes' && (likedTopics.length || likedReplies.length)" class="mixed-list">
              <TopicList v-if="likedTopics.length">
                <TopicCard v-for="topic in likedTopics" :key="'topic-' + topic.id" :topic="topic" />
              </TopicList>
              <ReplyList v-if="likedReplies.length">
                <ReplyRow
                  v-for="item in likedReplies"
                  :key="'reply-' + item.reply!.id"
                  :author="item.reply!.author || item.topic.author"
                  :name="item.topic.title"
                  meta="回复"
                  :time="relativeTime(item.created_at)"
                  :body-text="item.reply!.excerpt || '图片或附件回帖'"
                  clamp
                  interactive
                  @select="openTopic(item.topic.id)"
                  @author="goAuthor((item.reply!.author || item.topic.author).id)"
                />
              </ReplyList>
              <LoadMore
                :loading="loading"
                :has-more="hasMore"
                :error="error"
                filled
                @retry="retry"
              />
            </view>

            <ReplyList v-else-if="tab === 'points' && pointItems.length">
              <ReplyRow
                v-for="item in pointItems"
                :key="item.id"
                icon="flame"
                :name="item.reason"
                :meta="pointsText(item.delta)"
                :time="relativeTime(item.created_at)"
                :body-text="item.topic ? item.topic.title : ''"
                clamp
                :interactive="!!item.topic"
                :author-interactive="false"
                @select="item.topic && openTopic(item.topic.id)"
              />
              <LoadMore
                :loading="loading"
                :has-more="hasMore"
                :error="error"
                filled
                @retry="retry"
              />
            </ReplyList>

            <ReplyList v-else-if="tab === 'activity' && activityItems.length">
              <ReplyRow
                v-for="item in activityItems"
                :key="item.id"
                :icon="item.type === 'visit' ? 'check' : 'clock'"
                :name="item.label"
                :time="relativeTime(item.created_at)"
                :body-text="item.topic?.title || ''"
                clamp
                :interactive="!!item.topic"
                :author-interactive="false"
                @select="item.topic && openTopic(item.topic.id)"
              />
              <LoadMore
                :loading="loading"
                :has-more="hasMore"
                :error="error"
                filled
                @retry="retry"
              />
            </ReplyList>

            <view v-else-if="tab === 'collections' && collectionItems.length" class="profile-rows">
              <view
                v-for="item in collectionItems"
                :key="item.id"
                class="profile-row"
                hover-class="profile-row-hover"
                @click="openCollection(item)"
              >
                <view class="row-icon">
                  <AppIcon name="grid" :size="19" color="muted" :weight="1.75" />
                </view>
                <view class="row-main">
                  <view class="row-title-line">
                    <text class="row-title">{{ item.name }}</text>
                    <text class="row-tag">{{ item.visibility === 'private' ? '私密' : '公开' }}</text>
                    <text v-if="item.owned" class="row-tag is-accent">我的</text>
                  </view>
                  <text v-if="item.description" class="row-sub">{{ item.description }}</text>
                  <text class="row-sub">{{ item.item_count }} 篇文章 · 更新于 {{ relativeTime(item.updated_at) }}</text>
                </view>
                <AppIcon name="chevron-right" :size="16" color="muted" :weight="1.9" />
              </view>
            </view>

            <view v-else-if="tab === 'level' && level" class="level-card">
              <view class="level-hero">
                <view class="level-mark mono">TL{{ level.level }}</view>
                <view class="level-copy">
                  <text class="level-name">{{ level.level_name }}</text>
                  <text class="level-note">
                    {{ level.next_level === null ? '已达到最高等级' : '下一等级 TL' + level.next_level }}
                  </text>
                </view>
              </view>
              <view class="level-grid">
                <view class="level-item">
                  <text class="level-value mono">{{ level.metrics.visit_days }}</text>
                  <text class="level-label">访问天数</text>
                </view>
                <view class="level-item">
                  <text class="level-value mono">{{ level.metrics.read_topics }}</text>
                  <text class="level-label">阅读主题</text>
                </view>
                <view class="level-item">
                  <text class="level-value mono">{{ level.metrics.reply_topics }}</text>
                  <text class="level-label">回复主题</text>
                </view>
                <view class="level-item">
                  <text class="level-value mono">{{ level.metrics.topic_count }}</text>
                  <text class="level-label">发布主题</text>
                </view>
                <view class="level-item">
                  <text class="level-value mono">{{ level.metrics.recv_likes }}</text>
                  <text class="level-label">收到点赞</text>
                </view>
                <view class="level-item">
                  <text class="level-value mono">{{ level.metrics.given_likes }}</text>
                  <text class="level-label">送出点赞</text>
                </view>
              </view>
            </view>

            <view v-else-if="tab === 'checkin' && checkin" class="checkin-card">
              <view class="checkin-hero">
                <view class="checkin-state">
                  <AppIcon
                    :name="checkin.signed ? 'check' : 'clock'"
                    :size="20"
                    :color="checkin.signed ? 'accent' : 'muted'"
                    :weight="1.8"
                  />
                  <view class="checkin-copy">
                    <text class="checkin-title">今日{{ checkin.signed ? '已签到' : '未签到' }}</text>
                    <text class="checkin-sub">连续签到 {{ checkin.streak }} 天</text>
                  </view>
                </view>
                <text class="checkin-count">{{ checkin.month_visits }} 天</text>
              </view>
              <view class="calendar-head">
                <view class="calendar-nav" hover-class="calendar-nav-hover" @click="shiftCheckinMonth(-1)">
                  <AppIcon name="chevron-left" :size="16" color="muted" :weight="1.9" />
                </view>
                <text class="calendar-title">{{ checkin.month_label }}</text>
                <view class="calendar-nav" hover-class="calendar-nav-hover" @click="shiftCheckinMonth(1)">
                  <AppIcon name="chevron-right" :size="16" color="muted" :weight="1.9" />
                </view>
              </view>
              <view class="calendar">
                <text v-for="week in WEEK_LABELS" :key="week" class="calendar-week">{{ week }}</text>
                <view
                  v-for="cell in calendarCells"
                  :key="cell.key"
                  class="calendar-cell"
                  :class="{ 'is-marked': cell.marked, 'is-today': cell.today }"
                >
                  <text v-if="cell.day" class="calendar-day mono">{{ cell.day }}</text>
                </view>
              </view>
              <text class="calendar-foot">有底色的日期表示当天访问过站点</text>
            </view>

            <view v-else-if="tab === 'badges' && badgeItems.length" class="profile-rows">
              <view v-for="item in badgeItems" :key="item.key" class="profile-row badge-row">
                <view class="badge-icon">{{ item.emoji || '🏅' }}</view>
                <view class="row-main">
                  <view class="row-title-line">
                    <text class="row-title">{{ item.name }}</text>
                    <text v-if="item.daily" class="row-tag">每日</text>
                    <text v-if="item.points > 0" class="row-tag is-accent">+{{ item.points }}</text>
                  </view>
                  <text class="row-sub">{{ item.description }}</text>
                  <view class="badge-progress">
                    <view
                      class="badge-progress-bar"
                      :style="{ width: Math.min(100, (item.progress / item.target) * 100) + '%' }"
                    />
                  </view>
                  <text class="row-sub mono">{{ item.progress }} / {{ item.target }}</text>
                </view>
                <view
                  v-if="item.claimable"
                  class="mini-btn is-accent"
                  :class="{ 'is-busy': actionBusy === item.key }"
                  hover-class="mini-btn-hover"
                  @click.stop="claimBadge(item.key)"
                >
                  <text>领取</text>
                </view>
                <text v-else-if="item.claimed" class="row-state">已领取</text>
              </view>
            </view>

            <view v-else-if="tab === 'titles' && titleItems.length" class="profile-rows">
              <view v-for="item in titleItems" :key="item.id" class="profile-row title-row">
                <view class="badge-icon title-icon">{{ item.icon || '🏅' }}</view>
                <view class="row-main">
                  <view class="row-title-line">
                    <text class="row-title">{{ item.name }}</text>
                    <text class="row-tag is-accent">{{ item.rarity }}</text>
                    <text v-if="item.quantity > 1" class="row-tag">×{{ item.quantity }}</text>
                  </view>
                  <text class="row-sub">获得于 {{ relativeTime(item.obtained_at) }}</text>
                </view>
                <view
                  class="mini-btn"
                  :class="{ 'is-accent': !item.equipped, 'is-busy': actionBusy === 'title-' + item.id }"
                  hover-class="mini-btn-hover"
                  @click.stop="equipTitle(item)"
                >
                  <text>{{ item.equipped ? '卸下' : '佩戴' }}</text>
                </view>
              </view>
            </view>

            <view v-else-if="tab === 'orders' && orderItems.length" class="profile-rows">
              <view v-for="item in orderItems" :key="item.id" class="profile-row order-row">
                <view class="row-icon">
                  <AppIcon name="list" :size="19" color="muted" :weight="1.75" />
                </view>
                <view class="row-main">
                  <view class="row-title-line">
                    <text class="row-title">{{ item.product_name || '订单 ' + item.order_no }}</text>
                    <text class="row-tag">{{ orderStatus(item.status) }}</text>
                  </view>
                  <text class="row-sub mono">{{ item.order_no }}</text>
                  <text class="row-sub">{{ item.total_price }} 积分 · {{ relativeTime(item.created_at) }}</text>
                </view>
              </view>
            </view>

            <view v-else-if="tab === 'assets' && assetItems.length" class="profile-rows">
              <view v-for="item in assetItems" :key="item.id" class="profile-row asset-row">
                <view class="row-icon">
                  <AppIcon name="shield" :size="19" color="muted" :weight="1.75" />
                </view>
                <view class="row-main">
                  <view class="row-title-line">
                    <text class="row-title">{{ item.name || item.type_key }}</text>
                    <text class="row-tag" :class="{ 'is-accent': item.status === 1 }">{{ assetStatus(item.status) }}</text>
                  </view>
                  <text class="row-sub">{{ item.provider || item.type_key }}</text>
                  <text v-if="item.has_expiry" class="row-sub">到期 {{ shortDate(parseTime(item.expiry_at) || new Date()) }}</text>
                </view>
              </view>
            </view>

            <view v-else-if="tab === 'privacy' && privacy" class="privacy-card">
              <view class="privacy-note">
                控制个人主页的哪些标签页对其他人开放，你自己始终可以查看全部内容。
              </view>
              <view class="profile-rows">
                <view v-for="item in privacy.tabs" :key="item.key" class="profile-row privacy-row">
                  <view class="row-icon">
                    <AppIcon name="lock" :size="19" color="muted" :weight="1.75" />
                  </view>
                  <view class="row-main">
                    <text class="row-title">{{ item.label }}</text>
                    <text class="row-sub">{{ item.public ? '所有人可见' : '仅自己可见' }}</text>
                  </view>
                  <switch
                    :checked="item.public"
                    color="#2f9e44"
                    @change="togglePrivacy(item.key, $event)"
                  />
                </view>
              </view>
              <view class="privacy-actions">
                <view
                  class="btn btn-primary"
                  :class="{ 'is-busy': actionBusy === 'privacy' }"
                  hover-class="btn-hover"
                  @click="savePrivacy"
                >
                  <text class="btn-text">保存隐私设置</text>
                </view>
              </view>
            </view>

            <view v-else-if="tab === 'accounts' && accountItems.length" class="profile-rows">
              <view v-for="item in accountItems" :key="item.user.id" class="profile-row account-row">
                <Avatar
                  :src="item.user.avatar_url"
                  :name="item.user.username"
                  :seed="item.user.id"
                  :size="40"
                />
                <view class="row-main">
                  <view class="row-title-line">
                    <text class="row-title">{{ item.user.username }}</text>
                    <text v-if="item.current" class="row-tag is-accent">当前</text>
                  </view>
                  <text class="row-sub">
                    {{ item.label || item.user.group?.name || '普通账号' }}
                    <text v-if="!item.current"> · {{ relativeTime(item.last_used_at) }}使用</text>
                  </text>
                </view>
                <view
                  v-if="!item.current"
                  class="mini-btn is-accent"
                  :class="{ 'is-busy': actionBusy === 'switch-' + item.user.id }"
                  hover-class="mini-btn-hover"
                  @click.stop="switchAccount(item)"
                >
                  <text>切换</text>
                </view>
              </view>
            </view>

            <EmptyState
              v-if="error && activeCount === 0"
              icon="wifi"
              title="没能加载内容"
              :description="error"
              action="重试"
              @action="retry"
            />

            <EmptyState
              v-else-if="!loading && activeCount === 0"
              compact
              :icon="available ? sectionIcon : 'lock'"
              :title="emptyTitle"
              :description="emptyMessage"
            />
          </template>
        </template>
      </template>
    </view>
  </view>
</template>

<style lang="scss" scoped>
.body {
  flex: 1;
  padding-bottom: 32px;
}

.head {
  display: flex;
  flex-direction: row;
  align-items: center;
  gap: 14px;
  padding: 18px 15px;
  background: var(--surface);
}

.head-main {
  flex: 1;
  min-width: 0;
}

.head-name-row {
  display: flex;
  flex-direction: row;
  align-items: center;
  gap: $sp-2;
}

.head-name {
  font-size: $fs-xl;
  font-weight: 700;
  color: var(--ink);
  letter-spacing: -0.01em;
  max-width: 170px;
  @include ellipsis;
}

.head-self {
  display: inline-flex;
  align-items: center;
  height: 19px;
  padding: 0 7px;
  border-radius: 5px;
  background: var(--accent-soft);
  color: var(--accent);
  font-size: $fs-xs;
  font-weight: 600;
  line-height: 1;
}

.head-meta {
  display: flex;
  flex-direction: row;
  align-items: center;
  flex-wrap: wrap;
  gap: $sp-2;
  margin-top: 5px;
}

.head-group {
  display: inline-flex;
  align-items: center;
  height: 20px;
  padding: 0 7px;
  border-radius: 5px;
  background: var(--accent-soft);
  color: var(--accent);
  font-size: $fs-xs;
  font-weight: 600;
  line-height: 1;
}

.head-points,
.head-joined {
  font-size: $fs-xs;
  color: var(--muted);
}

.section-head {
  display: flex;
  flex-direction: row;
  align-items: center;
  gap: 6px;
  padding: 18px 15px 8px;
}

.section-title {
  font-size: $fs-base;
  font-weight: 700;
  color: var(--ink);
}

.loading-state {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 8px;
  min-height: 120px;
}

.loading-spinner {
  width: 14px;
  height: 14px;
  border-radius: 50%;
  border: 1.7px solid var(--line-strong);
  border-top-color: var(--accent);
  animation: loading-spin 0.7s linear infinite;
}

.loading-text {
  font-size: $fs-xs;
  color: var(--muted);
}

@keyframes loading-spin {
  to {
    transform: rotate(360deg);
  }
}

.mixed-list {
  display: flex;
  flex-direction: column;
}

.profile-rows,
.privacy-card {
  background: var(--surface);
}

.profile-row {
  position: relative;
  display: flex;
  flex-direction: row;
  align-items: center;
  gap: 12px;
  min-height: 58px;
  padding: 12px 15px;

  & + .profile-row::before {
    content: '';
    position: absolute;
    left: 15px;
    right: 15px;
    top: 0;
    height: 1px;
    background: var(--line-list);
    transform: scaleY(0.5);
    transform-origin: 0 0;
  }
}

.profile-row-hover {
  background: var(--surface-2);
}

.row-icon {
  width: 38px;
  height: 38px;
  flex: none;
  display: flex;
  align-items: center;
  justify-content: center;
  border-radius: 50%;
  background: var(--surface-2);
}

.row-main {
  flex: 1;
  min-width: 0;
}

.row-title-line {
  display: flex;
  flex-direction: row;
  align-items: center;
  flex-wrap: wrap;
  gap: 5px;
}

.row-title {
  min-width: 0;
  font-size: 15px;
  font-weight: 600;
  line-height: 1.4;
  color: var(--ink);
  @include ellipsis;
}

.row-sub {
  display: block;
  margin-top: 3px;
  font-size: 12.5px;
  line-height: 1.45;
  color: var(--muted);
  @include clamp-lines(2);
}

.row-tag {
  display: inline-flex;
  align-items: center;
  height: 18px;
  padding: 0 6px;
  border-radius: 5px;
  background: var(--surface-2);
  color: var(--muted);
  font-size: 10.5px;
  font-weight: 600;
  line-height: 1;
  flex: none;
}

.row-tag.is-accent {
  background: var(--accent-soft);
  color: var(--accent);
}

.row-state {
  flex: none;
  font-size: $fs-xs;
  color: var(--muted);
}

.mini-btn {
  height: 32px;
  min-width: 54px;
  padding: 0 12px;
  display: flex;
  align-items: center;
  justify-content: center;
  border-radius: 9px;
  background: var(--surface-2);
  color: var(--ink-2);
  font-size: $fs-xs;
  font-weight: 600;
  flex: none;

  &.is-accent {
    background: var(--accent);
    color: var(--accent-ink);
  }

  &.is-busy {
    opacity: 0.5;
  }
}

.mini-btn-hover {
  opacity: 0.78;
}

.badge-icon {
  width: 40px;
  height: 40px;
  flex: none;
  display: flex;
  align-items: center;
  justify-content: center;
  border-radius: 12px;
  background: var(--surface-2);
  font-size: 21px;
  line-height: 1;
}

.title-icon {
  background: var(--accent-soft);
}

.badge-progress {
  height: 4px;
  margin-top: 8px;
  border-radius: 99px;
  overflow: hidden;
  background: var(--surface-3);
}

.badge-progress-bar {
  height: 100%;
  border-radius: inherit;
  background: var(--accent);
}

.level-card {
  background: var(--surface);
  padding-bottom: 6px;
}

.level-hero {
  display: flex;
  flex-direction: row;
  align-items: center;
  gap: 14px;
  padding: 18px 15px 16px;
}

.level-mark {
  width: 58px;
  height: 58px;
  display: flex;
  align-items: center;
  justify-content: center;
  border-radius: 18px;
  background: var(--accent-soft);
  color: var(--accent);
  font-size: 16px;
  font-weight: 800;
  letter-spacing: -0.02em;
}

.level-copy {
  display: flex;
  flex-direction: column;
  min-width: 0;
}

.level-name {
  font-size: 18px;
  font-weight: 700;
  color: var(--ink);
}

.level-note {
  margin-top: 3px;
  font-size: $fs-xs;
  color: var(--muted);
}

.level-grid {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  border-top: 1px solid var(--line-list);
}

.level-item {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 3px;
  padding: 14px 8px;

  &:nth-child(n + 4) {
    border-top: 1px solid var(--line-list);
  }
}

.level-value {
  font-size: 17px;
  font-weight: 700;
  color: var(--ink);
}

.level-label {
  font-size: 11.5px;
  color: var(--muted);
}

.checkin-card {
  background: var(--surface);
  padding-bottom: 16px;
}

.checkin-hero {
  display: flex;
  flex-direction: row;
  align-items: center;
  padding: 16px 15px;
  border-bottom: 1px solid var(--line-list);
}

.checkin-state {
  display: flex;
  flex-direction: row;
  align-items: center;
  gap: 10px;
  flex: 1;
  min-width: 0;
}

.checkin-copy {
  display: flex;
  flex-direction: column;
}

.checkin-title {
  font-size: 15px;
  font-weight: 600;
  color: var(--ink);
}

.checkin-sub {
  margin-top: 2px;
  font-size: $fs-xs;
  color: var(--muted);
}

.checkin-count {
  font-size: $fs-xs;
  color: var(--accent);
  font-weight: 600;
}

.calendar-head {
  display: flex;
  flex-direction: row;
  align-items: center;
  justify-content: space-between;
  padding: 16px 15px 10px;
}

.calendar-title {
  font-size: 14px;
  font-weight: 600;
  color: var(--ink);
}

.calendar-nav {
  width: 30px;
  height: 30px;
  display: flex;
  align-items: center;
  justify-content: center;
  border-radius: 50%;
}

.calendar-nav-hover {
  background: var(--surface-2);
}

.calendar {
  display: grid;
  grid-template-columns: repeat(7, 1fr);
  gap: 4px 2px;
  padding: 0 12px;
}

.calendar-week {
  height: 24px;
  line-height: 24px;
  text-align: center;
  font-size: 11px;
  color: var(--muted);
}

.calendar-cell {
  height: 34px;
  display: flex;
  align-items: center;
  justify-content: center;
  border-radius: 10px;

  &.is-marked {
    background: var(--accent-soft);
  }

  &.is-today {
    border: 1px solid var(--accent);
  }
}

.calendar-day {
  font-size: 12.5px;
  color: var(--ink-2);
}

.calendar-cell.is-marked .calendar-day {
  color: var(--accent);
  font-weight: 700;
}

.calendar-foot {
  display: block;
  padding: 12px 15px 0;
  font-size: 11.5px;
  color: var(--muted);
}

.privacy-note {
  padding: 15px 15px 13px;
  font-size: 12.5px;
  line-height: 1.6;
  color: var(--muted);
  border-bottom: 1px solid var(--line-list);
}

.privacy-row {
  padding-right: 12px;
}

.privacy-actions {
  padding: 16px 15px 0;
}

.btn {
  height: 44px;
  display: flex;
  align-items: center;
  justify-content: center;
  border-radius: 12px;

  &.is-busy {
    opacity: 0.55;
  }
}

.btn-primary {
  background: var(--accent);
}

.btn-text {
  font-size: 14px;
  font-weight: 600;
  color: var(--accent-ink);
}

.btn-hover {
  opacity: 0.82;
}

.account-row {
  padding-top: 13px;
  padding-bottom: 13px;
}
</style>
