import { get, post } from '@/core/http'
import { deviceInfo } from '@/core/device'
import type {
  Account,
  Author,
  LoginPayload,
  Topic,
} from '@/core/types'

export interface ProfilePage {
  next_cursor: string | null
  has_more: boolean
  empty?: string
  available?: boolean
}

export interface ProfileReplyItem {
  id: number
  floor: number
  excerpt: string
  created_at: string
  author: Author
  topic: Topic
  url: string
}

export interface ProfileReplyPage extends ProfilePage {
  items: ProfileReplyItem[]
  user?: Account
}

export interface ProfileFavoritePage extends ProfilePage {
  topics: Topic[]
}

export interface ProfileLikeItem {
  kind: 'topic' | 'reply'
  created_at: string
  topic: Topic
  reply?: {
    id: number
    excerpt: string
    author: Author | null
    url: string
  }
}

export interface ProfileLikePage extends ProfilePage {
  items: ProfileLikeItem[]
}

export interface ProfilePointItem {
  id: number
  action: string
  delta: number
  reason: string
  created_at: string
  topic: Topic | null
  reply_id: number
}

export interface ProfilePointPage extends ProfilePage {
  items: ProfilePointItem[]
}

export interface ProfileCollectionItem {
  id: number
  name: string
  description: string
  visibility: string
  item_count: number
  created_at: string
  updated_at: string
  owned: boolean
  url: string
}

export interface ProfileCollectionPage extends ProfilePage {
  items: ProfileCollectionItem[]
}

export interface ProfileLevel {
  available: boolean
  level: number
  level_name: string
  next_level: number | null
  metrics: {
    visit_days: number
    read_topics: number
    reply_topics: number
    topic_count: number
    recv_likes: number
    given_likes: number
  }
  updated_at: string
  empty?: string
}

export interface ProfileActivityItem {
  id: number
  type: string
  label: string
  ref_id: number
  reply_id: number
  created_at: string
  topic: Topic | null
}

export interface ProfileActivityPage extends ProfilePage {
  items: ProfileActivityItem[]
}

export interface ProfileCheckin {
  available: boolean
  today: string
  signed: boolean
  streak: number
  month: string
  month_label: string
  days: string[]
  month_visits: number
  first_weekday: number
  days_in_month: number
  user?: Account
  empty?: string
}

export interface ProfileBadgeItem {
  key: string
  name: string
  description: string
  emoji: string
  points: number
  daily: boolean
  group: string
  progress: number
  target: number
  claimed: boolean
  claimable: boolean
}

export interface ProfileBadgePage extends ProfilePage {
  items: ProfileBadgeItem[]
  today?: string
}

export interface ProfileTitleItem {
  id: number
  name: string
  rarity: string
  icon: string
  quantity: number
  equipped: boolean
  obtained_at: string
}

export interface ProfileTitlePage extends ProfilePage {
  items: ProfileTitleItem[]
}

export interface ProfileOrderItem {
  id: number
  order_no: string
  total_price: number
  status: string
  financial_status: string
  product_name: string
  fulfillment_status: string
  created_at: string
  paid_at: string
  shipped_at: string
}

export interface ProfileOrderPage extends ProfilePage {
  items: ProfileOrderItem[]
}

export interface ProfileAssetItem {
  id: number
  type_key: string
  name: string
  provider: string
  tags: string
  status: number
  has_expiry: boolean
  expiry_at: string
  auto_renew: boolean
  currency: string
  updated_at: string
}

export interface ProfileAssetPage extends ProfilePage {
  items: ProfileAssetItem[]
}

export interface ProfilePrivacyTab {
  key: string
  label: string
  public: boolean
}

export interface ProfilePrivacyPage {
  available: boolean
  tabs: ProfilePrivacyTab[]
  message?: string
}

export interface ProfileAccountItem {
  user: Account
  label: string
  current: boolean
  last_used_at: string
}

export interface ProfileAccountPage extends ProfilePage {
  items: ProfileAccountItem[]
  can_switch: boolean
  current?: Account
}

export async function fetchProfileReplies(
  userId: number,
  cursor?: string,
): Promise<ProfileReplyPage> {
  return get<ProfileReplyPage>('/users/' + userId + '/replies', { cursor })
}

export async function fetchProfileFavorites(
  userId: number,
  cursor?: string,
): Promise<ProfileFavoritePage> {
  return get<ProfileFavoritePage>('/users/' + userId + '/favorites', { cursor })
}

export async function fetchProfileLikes(
  userId: number,
  cursor?: string,
): Promise<ProfileLikePage> {
  return get<ProfileLikePage>('/users/' + userId + '/likes', { cursor })
}

export async function fetchProfilePoints(
  userId: number,
  cursor?: string,
): Promise<ProfilePointPage> {
  return get<ProfilePointPage>('/users/' + userId + '/points', { cursor })
}

export async function fetchProfileCollections(userId: number): Promise<ProfileCollectionPage> {
  return get<ProfileCollectionPage>('/users/' + userId + '/collections')
}

export async function fetchProfileLevel(userId: number): Promise<ProfileLevel> {
  return get<ProfileLevel>('/users/' + userId + '/level')
}

export async function fetchProfileActivity(
  userId: number,
  cursor?: string,
): Promise<ProfileActivityPage> {
  return get<ProfileActivityPage>('/users/' + userId + '/activity', { cursor })
}

export async function fetchProfileCheckin(
  userId: number,
  month?: string,
): Promise<ProfileCheckin> {
  return get<ProfileCheckin>('/users/' + userId + '/checkin', { m: month })
}

export async function fetchProfileBadges(userId: number): Promise<ProfileBadgePage> {
  return get<ProfileBadgePage>('/users/' + userId + '/badges')
}

export async function claimProfileBadge(
  userId: number,
  taskKey?: string,
): Promise<{ message: string; points: number }> {
  return post<{ message: string; points: number }>('/users/' + userId + '/badges', {
    action: taskKey ? 'claim' : 'claim_all',
    task_key: taskKey || '',
  })
}

export async function fetchProfileTitles(userId: number): Promise<ProfileTitlePage> {
  return get<ProfileTitlePage>('/users/' + userId + '/titles')
}

export async function setProfileTitle(
  userId: number,
  action: 'equip' | 'unequip',
  titleId = 0,
): Promise<{ message: string }> {
  return post<{ message: string }>('/users/' + userId + '/titles', { action, title_id: titleId })
}

export async function fetchProfileOrders(userId: number): Promise<ProfileOrderPage> {
  return get<ProfileOrderPage>('/users/' + userId + '/orders')
}

export async function fetchProfileAssets(userId: number): Promise<ProfileAssetPage> {
  return get<ProfileAssetPage>('/users/' + userId + '/assets')
}

export async function fetchProfilePrivacy(userId: number): Promise<ProfilePrivacyPage> {
  return get<ProfilePrivacyPage>('/users/' + userId + '/privacy')
}

export async function saveProfilePrivacy(
  userId: number,
  publicTabs: string[],
): Promise<ProfilePrivacyPage> {
  return post<ProfilePrivacyPage>('/users/' + userId + '/privacy', { public: publicTabs })
}

export async function fetchProfileAccounts(userId: number): Promise<ProfileAccountPage> {
  return get<ProfileAccountPage>('/users/' + userId + '/accounts')
}

export async function switchProfileAccount(
  userId: number,
  targetUid: number,
): Promise<LoginPayload> {
  return post<LoginPayload>('/users/' + userId + '/accounts/switch', {
    target_uid: targetUid,
    ...deviceInfo(),
  })
}
