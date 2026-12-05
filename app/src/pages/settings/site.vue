<script setup lang="ts">
import { computed, ref } from 'vue'
import { onPageScroll } from '@dcloudio/uni-app'
import AppIcon from '@/components/AppIcon.vue'
import NavBar from '@/components/NavBar.vue'
import { fetchConfig } from '@/api/site'
import { usePageChrome } from '@/composables/usePageChrome'
import { APP_VERSION, baseUrl, defaultBaseUrl, setBaseUrl } from '@/core/config'
import { openLogin, openUser, routes } from '@/core/navigate'
import { platformName } from '@/core/platform'
import { actionSheet, confirm, toast, toastError, withLoading } from '@/core/ui'
import type { ThemeMode } from '@/core/theme'
import { useFeedStore } from '@/stores/feed'
import { useNotificationStore } from '@/stores/notifications'
import { useSessionStore } from '@/stores/session'
import { useSiteStore } from '@/stores/site'
import { useUiStore } from '@/stores/ui'

/**
 * 设置。
 *
 * 站点地址可以改：自建站、内网调试、或者站点换域名都用得上。
 * 改完之后必须清掉所有缓存并重启到首页 —— 列表、配置、会话都是按旧域名拉的，
 * 留着只会显示上一个站点的内容。
 */

const { ui, scrolled, onScroll, contentTop } = usePageChrome()
const site = useSiteStore()
const feed = useFeedStore()
const notifications = useNotificationStore()
const session = useSessionStore()

/**
 * 输入框里的草稿，以及**已经生效**的地址。两个分开存是因为 baseUrl() 是个普通函数
 * （模块级缓存，不是响应式），拿它做 computed 的依赖不会跟着变 —— 应用完地址依赖不刷新，
 * 「应用」按钮和「恢复默认」那一行就会停在旧状态上。
 */
const hostDraft = ref(baseUrl())
const applied = ref(baseUrl())
const checking = ref(false)

const THEMES: { key: ThemeMode; label: string }[] = [
  { key: 'system', label: '跟随系统' },
  { key: 'light', label: '浅色' },
  { key: 'dark', label: '深色' },
]

const hostChanged = computed(() => hostDraft.value.trim().replace(/\/+$/, '') !== applied.value)

const themeLabel = computed(() => {
  const hit = THEMES.find((item) => item.key === ui.mode)
  return hit ? hit.label : '跟随系统'
})

const accountText = computed(() => {
  if (!session.user) return '游客模式'
  return session.user.group?.name ? session.user.username + ' · ' + session.user.group.name : session.user.username
})

/** 兜底地址。当前不是它的时候才露出「恢复默认」——点了也是原地打转就没必要占一行。 */
const defaultHost = computed(() => defaultBaseUrl())
const canRestore = computed(() => applied.value !== defaultHost.value)

/**
 * 上传上限只在登录后才由服务端给出 —— 未登录时 max_mb 是 0（故意的，不向游客透露）。
 * 直接拼出来会显示成「≤0MB」，像坏了，所以拿不到具体数字就只说开没开。
 */
const uploadText = computed(() => {
  const upload = site.config?.upload
  if (!upload || !upload.enabled) return '未开启'
  return upload.max_mb > 0 ? `已开启（≤${upload.max_mb}MB）` : '已开启'
})

onPageScroll(onScroll)

function goAccount(): void {
  if (session.user) openUser(session.user.id)
  else openLogin()
}

async function pickThemeRow(): Promise<void> {
  const index = await actionSheet(
    THEMES.map((item) => item.label + (item.key === ui.mode ? '  ✓' : '')),
    '外观',
  )
  if (index >= 0 && index < THEMES.length) pickTheme(THEMES[index].key)
}

function pickTheme(mode: ThemeMode): void {
  ui.setMode(mode)
}

async function checkConnection(): Promise<void> {
  if (checking.value) return
  checking.value = true
  try {
    const config = await withLoading(() => fetchConfig(), '连接中')
    toast('连接正常：' + (config.site_name || '站点'))
  } catch (error) {
    toastError(error, '连接失败')
  } finally {
    checking.value = false
  }
}

/**
 * 换站点之后的善后。地址已经写进本地存储，剩下的都是清场：列表、配置、会话
 * 全是按旧地址拉的，留着只会显示上一个站点的内容，所以一并丢掉并重启到首页。
 */
function switchTo(next: string): void {
  setBaseUrl(next)
  applied.value = baseUrl()
  hostDraft.value = applied.value
  site.reset()
  feed.reset()
  notifications.reset()
  session.setUser(null)
  setTimeout(() => uni.reLaunch({ url: routes.home }), 400)
}

async function applyHost(): Promise<void> {
  const next = hostDraft.value.trim()
  if (!/^https?:\/\//i.test(next)) {
    toast('地址要以 http:// 或 https:// 开头')
    return
  }
  if (!(await confirm('切换站点后需要重新登录，确定吗？', '切换站点'))) return

  switchTo(next)
  toast('已切换站点')
}

/**
 * 回到兜底地址。地址填错了这是唯一的出路 —— 输入框清空会被当成格式错误拒绝，
 * 而存下来的地址又盖着编译期注入的那个，所以只能从这儿回去。
 */
async function restoreHost(): Promise<void> {
  const target = defaultHost.value
  if (target === applied.value) return
  if (!(await confirm(`把站点地址改回 ${target}？切换站点后需要重新登录。`, '恢复默认'))) return

  switchTo(target)
  toast('已恢复默认地址')
}

async function clearCache(): Promise<void> {
  if (!(await confirm('会清掉本地的列表缓存和搜索历史，不影响登录状态。', '清除缓存'))) return
  feed.reset()
  try {
    uni.removeStorageSync('searchHistory')
    uni.removeStorageSync('announcementClosed')
  } catch {
    // 清不掉也不影响使用
  }
  toast('缓存已清除')
}

function showAbout(): void {
  uni.showModal({
    title: '关于',
    content:
      site.siteName +
      '\n客户端 v' +
      APP_VERSION +
      '\n接口地址 ' +
      baseUrl() +
      '\n\n内容版权归原作者所有。',
    showCancel: false,
    confirmText: '知道了',
  })
}

function compactHost(value: string): string {
  return value.replace(/^https?:\/\//i, '').replace(/\/+$/, '')
}
</script>

<template>
  <view class="page-shell" :class="ui.themeClass">
    <NavBar :scrolled="scrolled" title="设置" align="start" />

    <view class="body" :style="{ paddingTop: contentTop(8) }">
      <view class="hero" hover-class="hero-hover" @click="goAccount">
        <view class="hero-mark">
          <text class="hero-letter">B1</text>
        </view>
        <view class="hero-main">
          <view class="hero-title-row">
            <text class="hero-title">{{ site.siteName }} 客户端</text>
            <text class="hero-chip">ANDROID</text>
          </view>
          <text class="hero-sub">
            {{ session.user ? '账号已连接 · 点击查看资料' : '游客模式 · 登录后同步账号数据' }}
          </text>
        </view>
        <AppIcon name="chevron-right" :size="18" color="muted" :weight="1.9" />
      </view>

      <text class="section">通用</text>
      <view class="card">
        <view class="row" hover-class="row-hover" @click="goAccount">
          <view class="row-icon">
            <AppIcon name="user" :size="20" color="muted" :weight="1.7" />
          </view>
          <view class="row-main">
            <text class="row-label">账号</text>
            <text class="row-sub">{{ accountText }}</text>
          </view>
          <AppIcon name="chevron-right" :size="16" color="muted" :weight="1.9" />
        </view>

        <view class="row">
          <view class="row-icon">
            <AppIcon name="globe" :size="20" color="muted" :weight="1.7" />
          </view>
          <view class="row-main">
            <text class="row-label">站点地址</text>
            <input
              v-model="hostDraft"
              class="row-input"
              type="text"
              placeholder="https://example.com"
              placeholder-class="input-placeholder"
              :confirm-type="'done'"
              @confirm="applyHost"
            />
          </view>
          <view v-if="hostChanged" class="row-action" hover-class="row-action-hover" @click="applyHost">
            <text class="row-action-text">应用</text>
          </view>
          <AppIcon v-else name="edit" :size="16" color="muted" :weight="1.8" />
        </view>

        <view class="row" hover-class="row-hover" @click="checkConnection">
          <view class="row-icon">
            <AppIcon name="wifi" :size="20" color="muted" :weight="1.7" />
          </view>
          <view class="row-main">
            <text class="row-label">测试连接</text>
            <text class="row-sub">接口连通性</text>
          </view>
          <view class="grow" />
          <view class="row-test" hover-class="row-test-hover" @click.stop="checkConnection">
            <text class="row-test-text">{{ checking ? '连接中…' : '检测' }}</text>
          </view>
        </view>

        <view v-if="canRestore" class="row" hover-class="row-hover" @click="restoreHost">
          <view class="row-icon">
            <AppIcon name="refresh" :size="20" color="muted" :weight="1.7" />
          </view>
          <view class="row-main">
            <text class="row-label">恢复默认</text>
            <text class="row-sub">{{ compactHost(defaultHost) }}</text>
          </view>
        </view>
      </view>

      <text class="section">外观</text>
      <view class="card">
        <view class="row" hover-class="row-hover" @click="pickThemeRow">
          <view class="row-icon">
            <AppIcon name="palette" :size="20" color="muted" :weight="1.7" />
          </view>
          <view class="row-main">
            <text class="row-label">个性化</text>
            <text class="row-sub">主题与界面外观</text>
          </view>
          <text class="row-value">{{ themeLabel }}</text>
          <AppIcon name="chevron-right" :size="16" color="muted" :weight="1.9" />
        </view>
      </view>

      <text class="section">本站</text>
      <view class="card">
        <view class="row">
          <view class="row-icon">
            <AppIcon name="info" :size="20" color="muted" :weight="1.7" />
          </view>
          <view class="row-main">
            <text class="row-label">站点名称</text>
            <text class="row-sub">{{ site.config?.site_url || baseUrl() }}</text>
          </view>
          <text class="row-value">{{ site.siteName }}</text>
        </view>

        <view class="row">
          <view class="row-icon">
            <AppIcon name="tag" :size="20" color="muted" :weight="1.7" />
          </view>
          <view class="row-main">
            <text class="row-label">接口版本</text>
            <text class="row-sub">app_api</text>
          </view>
          <text class="row-value mono">{{ site.config?.api_version || '—' }}</text>
        </view>

        <view class="row">
          <view class="row-icon">
            <AppIcon name="user" :size="20" color="muted" :weight="1.7" />
          </view>
          <view class="row-main">
            <text class="row-label">注册</text>
            <text class="row-sub">新用户是否可以注册</text>
          </view>
          <text class="row-value">{{ site.config?.allow_register ? '开放' : '已关闭' }}</text>
        </view>

        <view class="row">
          <view class="row-icon">
            <AppIcon name="upload" :size="20" color="muted" :weight="1.7" />
          </view>
          <view class="row-main">
            <text class="row-label">附件上传</text>
            <text class="row-sub">发帖时可上传图片</text>
          </view>
          <text class="row-value">{{ uploadText }}</text>
        </view>
      </view>

      <text class="section">本地</text>
      <view class="card">
        <view class="row" hover-class="row-hover" @click="clearCache">
          <view class="row-icon">
            <AppIcon name="trash" :size="20" color="muted" :weight="1.7" />
          </view>
          <view class="row-main">
            <text class="row-label">清除缓存</text>
            <text class="row-sub">列表、搜索历史和公告状态</text>
          </view>
          <AppIcon name="chevron-right" :size="16" color="muted" :weight="1.9" />
        </view>

        <view class="row" hover-class="row-hover" @click="showAbout">
          <view class="row-icon">
            <AppIcon name="external" :size="20" color="muted" :weight="1.7" />
          </view>
          <view class="row-main">
            <text class="row-label">关于</text>
            <text class="row-sub">客户端 v{{ APP_VERSION }} · {{ platformName() }}</text>
          </view>
          <AppIcon name="chevron-right" :size="16" color="muted" :weight="1.9" />
        </view>
      </view>

      <view class="foot">
        <text class="foot-text">客户端 v{{ APP_VERSION }} · {{ platformName() }}</text>
        <text class="foot-text">接口地址 {{ baseUrl() }}</text>
      </view>
    </view>
  </view>
</template>

<style lang="scss" scoped>
.body {
  flex: 1;
  padding: 0 16px 44px;
}

.hero {
  display: flex;
  flex-direction: row;
  align-items: center;
  gap: 13px;
  padding: 17px 16px;
  border-radius: 18px;
  background: var(--surface);
  box-shadow: var(--shadow-card);
}

.hero-hover {
  opacity: 0.74;
}

.hero-mark {
  width: 52px;
  height: 52px;
  flex: none;
  display: flex;
  align-items: center;
  justify-content: center;
  border-radius: 50%;
  background: var(--accent-soft);
}

.hero-letter {
  color: var(--accent);
  font-size: 17px;
  font-weight: 800;
  letter-spacing: -0.04em;
}

.hero-main {
  flex: 1;
  min-width: 0;
}

.hero-title-row {
  display: flex;
  flex-direction: row;
  align-items: center;
  gap: 8px;
}

.hero-title {
  font-size: 17.5px;
  font-weight: 700;
  color: var(--ink);
  max-width: 190px;
  @include ellipsis;
}

.hero-chip {
  height: 18px;
  padding: 0 6px;
  border-radius: 5px;
  border: 1px solid var(--line-strong);
  color: var(--muted);
  font-size: 8.5px;
  font-weight: 700;
  line-height: 18px;
  letter-spacing: 0.04em;
}

.hero-sub {
  display: block;
  margin-top: 5px;
  font-size: 12.5px;
  color: var(--ink-2);
  @include ellipsis;
}

.section {
  display: block;
  padding: 22px 4px 8px;
  font-size: 13.5px;
  font-weight: 600;
  color: var(--ink-2);
}

.card {
  border-radius: $r-lg;
  background: var(--surface);
  box-shadow: var(--shadow-card);
}

.row {
  display: flex;
  flex-direction: row;
  align-items: center;
  gap: 12px;
  min-height: 68px;
  padding: 12px 15px;
  position: relative;

  & + .row::before {
    content: '';
    position: absolute;
    left: 69px;
    right: 15px;
    top: 0;
    height: 1px;
    background: var(--line);
    transform: scaleY(0.5);
  }
}

.row-hover {
  background: var(--surface-2);
}

.row-icon {
  width: 42px;
  height: 42px;
  flex: none;
  display: flex;
  align-items: center;
  justify-content: center;
  border-radius: 50%;
  background: var(--surface-3);
}

.row-main {
  flex: 1;
  min-width: 0;
}

.row-label {
  display: block;
  font-size: 15.5px;
  line-height: 1.35;
  font-weight: 500;
  color: var(--ink);
}

.row-sub {
  display: block;
  margin-top: 3px;
  font-size: 12.5px;
  line-height: 1.35;
  color: var(--muted);
  @include ellipsis;
}

.row-value {
  flex: none;
  font-size: 13px;
  color: var(--muted);
  max-width: 150px;
  @include ellipsis;
}

.row-input {
  width: 100%;
  height: 22px;
  margin-top: 2px;
  font-size: 12.5px;
  line-height: 22px;
  color: var(--muted);
}

.input-placeholder {
  color: var(--muted);
}

.row-action {
  flex: none;
  height: 30px;
  padding: 0 13px;
  border-radius: $r-full;
  background: var(--accent);
  display: flex;
  align-items: center;
}

.row-action-hover {
  opacity: 0.8;
}

.row-action-text {
  font-size: $fs-xs;
  font-weight: 600;
  color: var(--accent-ink);
}

.row-test {
  flex: none;
  height: 30px;
  padding: 0 12px;
  border-radius: $r-full;
  background: var(--surface-2);
  display: flex;
  align-items: center;
}

.row-test-hover {
  background: var(--surface-3);
}

.row-test-text {
  font-size: $fs-xs;
  font-weight: 600;
  color: var(--ink-2);
}

.foot {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 4px;
  padding: 30px 0 8px;
}

.foot-text {
  font-size: $fs-xs;
  color: var(--muted);
}
</style>
