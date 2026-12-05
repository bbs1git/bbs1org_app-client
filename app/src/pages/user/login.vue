<script setup lang="ts">
import { computed, nextTick, onUnmounted, ref, watch } from 'vue'
import { onLoad, onPageScroll, onReady } from '@dcloudio/uni-app'
import AppIcon from '@/components/AppIcon.vue'
import NavBar from '@/components/NavBar.vue'
import { isRegisterPending, register, sendRegisterCode, wechatBind, wechatLogin } from '@/api/auth'
import { usePageChrome } from '@/composables/usePageChrome'
import { brandIconUrl } from '@/core/config'
import { ApiError, ErrCode } from '@/core/errors'
import { routes } from '@/core/navigate'
import { isWeixinMiniProgram, wechatLogin as requestWechatCode } from '@/core/platform'
import { toast, toastError } from '@/core/ui'
import { useSessionStore } from '@/stores/session'
import { useSiteStore } from '@/stores/site'
import type { BindTicket } from '@/core/types'

/**
 * 登录 / 注册 / 微信绑定三合一。
 *
 * 微信授权回来但没绑过账号时，服务端返回 40104 并带上 bind_ticket，
 * 页面切到绑定表单；票根十分钟有效，中途输错密码不会被作废（服务端只在绑定成功后才消费）。
 */

type Mode = 'login' | 'register' | 'bind'

interface TurnstileOptions {
  sitekey: string
  theme?: 'auto' | 'light' | 'dark'
  callback?: (token: string) => void
  'expired-callback'?: () => void
  'error-callback'?: () => void
}

interface TurnstileApi {
  render: (target: HTMLElement, options: TurnstileOptions) => string
  reset: (widget?: string) => void
  remove: (widget?: string) => void
}

type TurnstileWindow = Window & { turnstile?: TurnstileApi }

const { ui, scrolled, onScroll, contentTop } = usePageChrome()
const session = useSessionStore()
const site = useSiteStore()

const mode = ref<Mode>('login')
const username = ref('')
const password = ref('')
const confirm = ref('')
const emailLocal = ref('')
const emailCode = ref('')
const emailSuffixIndex = ref(0)
const emailCodeSending = ref(false)
const emailCodeSent = ref(false)
const emailCodeSentTo = ref('')
const emailCodeCooldown = ref(0)
const redirect = ref('')
const busy = ref(false)
const bindTicket = ref('')
const registerCaptcha = ref<{ siteKey: string; field: string; provider: string } | null>(null)
const registerCaptchaToken = ref('')
const registerCaptchaError = ref('')
const registerCaptchaLoading = ref(false)
const registerCaptchaWidget = ref('')
let turnstileScript: Promise<void> | null = null
let emailCodeTimer: ReturnType<typeof setInterval> | null = null

const allowRegister = computed(() => !!site.config?.allow_register)
const wechatAvailable = computed(() => isWeixinMiniProgram() && !!site.config?.login.wechat)
const wechatAutoRegister = computed(() => !!site.config?.login.wechat_auto_register)
const registration = computed(() => site.config?.registration)
const emailCodeRequired = computed(() => registration.value?.email_code_required ?? true)
const emailCodeLength = computed(() => Math.max(4, Number(registration.value?.email_code_length) || 6))
const emailCodeTtl = computed(() => Math.max(60, Number(registration.value?.email_code_ttl) || 600))
const emailLocalMode = computed(() => registration.value?.email_local_mode || 'digits')
const emailSuffixes = computed(() => {
  const suffixes = registration.value?.email_suffixes || []
  return suffixes.length ? suffixes : ['qq.com']
})
const emailDomain = computed(() => emailSuffixes.value[emailSuffixIndex.value] || emailSuffixes.value[0] || 'qq.com')
const emailFull = computed(() => (emailLocal.value ? emailLocal.value + '@' + emailDomain.value : ''))
const emailHint = computed(() => {
  if (emailLocalMode.value === 'digits') return '仅支持 QQ 数字邮箱，邮箱名只能使用数字'
  if (emailLocalMode.value === 'alnum') return '邮箱名只能使用英文字母和数字'
  return '注册后需要完成邮箱验证'
})
const registerCaptchaRequired = computed(() => !!registration.value?.captcha?.required)
const emailCodeTip = computed(() => {
  if (emailCodeSentTo.value && emailFull.value !== emailCodeSentTo.value) return '邮箱已更改，请重新获取验证码'
  if (emailCodeCooldown.value > 0) return emailCodeCooldown.value + ' 秒后可重新发送'
  if (emailCodeSent.value) return '验证码已发送至 ' + emailFull.value
  return '验证码 ' + Math.round(emailCodeTtl.value / 60) + ' 分钟内有效'
})
const emailCodeButtonText = computed(() => {
  if (emailCodeCooldown.value > 0) return emailCodeCooldown.value + 's'
  if (emailCodeSending.value) return '发送中'
  if (emailCodeSent.value) return '重新发送'
  return '发送验证码'
})

const title = computed(() => {
  if (mode.value === 'register') return '注册账号'
  if (mode.value === 'bind') return '绑定已有账号'
  return '登录'
})

const primaryText = computed(() => {
  if (busy.value) return '请稍候…'
  if (mode.value === 'register') return '注册并登录'
  if (mode.value === 'bind') return '绑定并登录'
  return '登录'
})

/** 客户端只挡明显填漏的，长度和字符合法性由服务端判 —— 两边规则不同步会互相打架。 */
const canSendCode = computed(() => {
  if (busy.value || emailCodeSending.value || emailCodeCooldown.value > 0) return false
  if (!emailLocal.value) return false
  if (emailLocalMode.value === 'digits' && !/^\d+$/.test(emailLocal.value)) return false
  if (emailLocalMode.value === 'alnum' && !/^[A-Za-z0-9]+$/.test(emailLocal.value)) return false
  return true
})

const canSubmit = computed(() => {
  if (busy.value) return false
  if (username.value.trim() === '' || password.value === '') return false
  if (mode.value === 'register' && !emailLocal.value) return false
  if (mode.value === 'register' && emailLocalMode.value === 'digits' && !/^\d+$/.test(emailLocal.value)) return false
  if (mode.value === 'register' && confirm.value === '') return false
  if (mode.value === 'register' && emailCodeRequired.value && !new RegExp('^\\d{' + emailCodeLength.value + '}$').test(emailCode.value)) return false
  if (mode.value === 'register' && registerCaptchaRequired.value && !registerCaptchaToken.value) return false
  return true
})

onLoad(async (options: Record<string, string> | undefined) => {
  await site.ensureConfig()
  const query = options || {}
  if (query.redirect) redirect.value = query.redirect
  if (query.mode === 'register' && allowRegister.value) mode.value = 'register'
})

onReady(() => {
  if (mode.value === 'register') void prepareRegisterCaptcha()
})

watch(mode, (next) => {
  if (next === 'register') void nextTick().then(() => prepareRegisterCaptcha())
})

watch(emailLocal, (value) => {
  let next = value
  if (emailLocalMode.value === 'digits') next = value.replace(/\D+/g, '')
  else if (emailLocalMode.value === 'alnum') next = value.replace(/[^0-9A-Za-z]+/g, '')
  if (next !== value) emailLocal.value = next
})

watch(emailSuffixes, () => {
  if (emailSuffixIndex.value >= emailSuffixes.value.length) emailSuffixIndex.value = 0
})

watch(emailCode, (value) => {
  const next = value.replace(/\D+/g, '').slice(0, emailCodeLength.value)
  if (next !== value) emailCode.value = next
})

watch(emailFull, (value) => {
  if (emailCodeSent.value && emailCodeSentTo.value && value !== emailCodeSentTo.value) {
    emailCode.value = ''
    emailCodeSent.value = false
  }
})

onUnmounted(() => {
  const api = typeof window === 'undefined' ? null : (window as TurnstileWindow).turnstile
  if (api && registerCaptchaWidget.value) {
    try {
      api.remove(registerCaptchaWidget.value)
    } catch {
      // 同上。
    }
  }
  stopEmailCodeTimer()
})

onPageScroll(onScroll)

function switchMode(next: Mode): void {
  if (busy.value) return
  mode.value = next
  confirm.value = ''
  if (next === 'login') {
    emailCode.value = ''
    emailCodeSent.value = false
    emailCodeSentTo.value = ''
    emailCodeCooldown.value = 0
    stopEmailCodeTimer()
  }
}

async function submit(): Promise<void> {
  if (!canSubmit.value) {
    toast('请把信息填写完整')
    return
  }
  if (mode.value === 'register' && password.value !== confirm.value) {
    toast('两次输入的密码不一致')
    return
  }
  busy.value = true
  try {
    if (mode.value === 'register') {
      const result = await register({
        username: username.value.trim(),
        email: emailFull.value,
        email_code: emailCodeRequired.value ? emailCode.value : '',
        password: password.value,
        password_confirm: confirm.value,
        challenge: registerChallenge(),
      })
      if (isRegisterPending(result)) {
        resetRegisterCaptcha()
        uni.showModal({
          title: result.pending ? '注册申请已提交' : '注册已完成',
          content: result.message || '请等待管理员审核通过后再登录。',
          showCancel: false,
          success: () => switchMode('login'),
        })
        return
      }
    } else if (mode.value === 'bind') {
      await wechatBind({
        bind_ticket: bindTicket.value,
        username: username.value.trim(),
        password: password.value,
      })
    } else {
      await session.login(username.value.trim(), password.value)
    }
    finish()
  } catch (error) {
    toastError(error, '操作失败')
    if (mode.value === 'register') resetRegisterCaptcha()
  } finally {
    busy.value = false
  }
}

function registerChallenge(): { field: string; token: string } | undefined {
  if (!registerCaptchaRequired.value || !registerCaptchaToken.value) return undefined
  return {
    field: registerCaptcha.value?.field || registration.value?.captcha?.token_field || 'cf-turnstile-response',
    token: registerCaptchaToken.value,
  }
}

function onEmailSuffixChange(event: { detail?: { value?: number | string } }): void {
  const next = Number(event.detail?.value || 0)
  emailSuffixIndex.value = Number.isFinite(next) && next >= 0 ? next : 0
}

async function sendEmailCode(): Promise<void> {
  if (!canSendCode.value) {
    if (emailCodeCooldown.value > 0) return
    if (!emailLocal.value) {
      toast(emailLocalMode.value === 'digits' ? '请输入 QQ 号' : '请输入邮箱名')
      return
    }
    toast(emailLocalMode.value === 'digits' ? 'QQ 邮箱名只能是数字' : '邮箱名格式不正确')
    return
  }
  if (registerCaptchaRequired.value && !registerCaptchaToken.value) {
    toast('请先完成人机验证')
    return
  }
  emailCodeSending.value = true
  try {
    const result = await sendRegisterCode(emailFull.value, registerChallenge())
    emailCodeSent.value = true
    emailCodeSentTo.value = emailFull.value
    startEmailCodeCooldown(Math.max(30, Number(result.cooldown) || 300))
    if (result.mail_preview?.body) {
      uni.showModal({
        title: '测试邮件内容',
        content: result.mail_preview.body,
        showCancel: false,
      })
    } else {
      toast(result.message || '验证码已发送')
    }
    resetRegisterCaptcha()
  } catch (error) {
    toastError(error, '验证码发送失败')
    resetRegisterCaptcha()
  } finally {
    emailCodeSending.value = false
  }
}

function startEmailCodeCooldown(seconds: number): void {
  stopEmailCodeTimer()
  emailCodeCooldown.value = Math.max(0, Math.floor(seconds))
  emailCodeTimer = setInterval(() => {
    emailCodeCooldown.value = Math.max(0, emailCodeCooldown.value - 1)
    if (emailCodeCooldown.value <= 0) stopEmailCodeTimer()
  }, 1000)
}

function stopEmailCodeTimer(): void {
  if (emailCodeTimer !== null) {
    clearInterval(emailCodeTimer)
    emailCodeTimer = null
  }
}

async function prepareRegisterCaptcha(): Promise<void> {
  if (mode.value !== 'register') return
  const config = registration.value?.captcha
  if (!config?.required || !config.site_key) {
    registerCaptcha.value = null
    registerCaptchaError.value = ''
    return
  }
  if (config.provider !== 'turnstile') {
    registerCaptcha.value = null
    registerCaptchaError.value = '当前站点的人机验证方式暂不支持客户端，请先在网页端注册'
    return
  }
  if (
    typeof window === 'undefined' ||
    typeof document === 'undefined'
  ) {
    return
  }
  registerCaptcha.value = {
    siteKey: config.site_key,
    field: config.token_field || 'cf-turnstile-response',
    provider: config.provider,
  }
  await nextTick()
  await renderRegisterCaptcha()
}

async function renderRegisterCaptcha(): Promise<void> {
  if (!registerCaptcha.value || typeof document === 'undefined') return
  registerCaptchaLoading.value = true
  registerCaptchaError.value = ''
  try {
    const api = await ensureTurnstile()
    const target = document.getElementById('register-turnstile')
    if (!target) return
    if (registerCaptchaWidget.value) {
      try {
        api.remove(registerCaptchaWidget.value)
      } catch {
        // 旧的 iframe 已经不在 DOM 里时忽略即可。
      }
      registerCaptchaWidget.value = ''
    }
    target.innerHTML = ''
    registerCaptchaToken.value = ''
    registerCaptchaWidget.value = api.render(target, {
      sitekey: registerCaptcha.value.siteKey,
      theme: ui.isDark ? 'dark' : 'light',
      callback: (token) => {
        registerCaptchaToken.value = token
        registerCaptchaError.value = ''
      },
      'expired-callback': () => {
        registerCaptchaToken.value = ''
        registerCaptchaError.value = '验证已过期，请重新完成'
      },
      'error-callback': () => {
        registerCaptchaToken.value = ''
        registerCaptchaError.value = '人机验证失败，请重试'
      },
    })
  } catch {
    registerCaptchaError.value = '人机验证加载失败，请刷新页面重试'
  } finally {
    registerCaptchaLoading.value = false
  }
}

function resetRegisterCaptcha(): void {
  registerCaptchaToken.value = ''
  if (typeof window === 'undefined') return
  const api = (window as TurnstileWindow).turnstile
  if (!api || !registerCaptchaWidget.value) return
  try {
    api.reset(registerCaptchaWidget.value)
  } catch {
    // 组件已被移除时无需处理。
  }
}

function ensureTurnstile(): Promise<TurnstileApi> {
  const target = window as TurnstileWindow
  if (target.turnstile) return Promise.resolve(target.turnstile)
  if (!turnstileScript) {
    turnstileScript = new Promise((resolve, reject) => {
      const script = document.createElement('script')
      script.src = 'https://challenges.cloudflare.com/turnstile/v0/api.js?render=explicit'
      script.async = true
      script.defer = true
      script.onload = () => resolve()
      script.onerror = () => {
        turnstileScript = null
        reject(new Error('turnstile script failed'))
      }
      document.head.appendChild(script)
    })
  }
  return turnstileScript.then(() => {
    const api = (window as TurnstileWindow).turnstile
    if (!api) throw new Error('turnstile unavailable')
    return api
  })
}

/** 密码框的回车只在登录模式下直接提交；注册模式下面还有一个确认框。 */
function onPasswordConfirm(): void {
  if (mode.value === 'login') void submit()
}

async function onWechat(): Promise<void> {
  if (busy.value) return
  busy.value = true
  try {
    const code = await requestWechatCode()
    await wechatLogin(code)
    finish()
  } catch (error) {
    if (error instanceof ApiError && error.code === ErrCode.NEED_BIND) {
      const ticket = (error.data || {}) as BindTicket
      bindTicket.value = String(ticket.bind_ticket || '')
      if (!bindTicket.value) {
        toast('微信授权信息已失效，请重新授权')
        return
      }
      mode.value = 'bind'
      confirm.value = ''
      password.value = ''
      return
    }
    toastError(error, '微信登录失败')
  } finally {
    busy.value = false
  }
}

function finish(): void {
  toast('登录成功')
  const target = redirect.value
  if (target && target.startsWith('/pages/')) {
    setTimeout(() => uni.redirectTo({ url: target }), 260)
    return
  }
  setTimeout(() => {
    const pages = getCurrentPages()
    if (pages.length > 1) uni.navigateBack()
    else uni.reLaunch({ url: routes.home })
  }, 260)
}
</script>

<template>
  <view class="page-shell" :class="ui.themeClass">
    <NavBar :scrolled="scrolled" :title="title" />

    <view class="body" :style="{ paddingTop: contentTop() }">
      <view class="brand">
        <view class="brand-mark">
          <image class="brand-logo" :src="brandIconUrl()" mode="aspectFit" />
        </view>
        <text class="brand-name">{{ site.siteName }}</text>
        <text class="brand-sub">
          {{ mode === 'bind' ? '这个微信号还没绑定账号，用已有账号登录一次即可完成绑定' : mode === 'register' ? '注册后即可发帖、回复和收到提醒' : '登录后即可发帖、回复和收到提醒' }}
        </text>
      </view>

      <view class="form">
        <view class="field">
          <AppIcon name="user" :size="18" color="muted" :weight="1.7" />
          <input
            v-model="username"
            class="input"
            type="text"
            placeholder="用户名"
            placeholder-class="input-placeholder"
            :disabled="busy"
            :confirm-type="'next'"
          />
        </view>

        <view v-if="mode === 'register'" class="field field-email">
          <AppIcon name="mail" :size="18" color="muted" :weight="1.7" />
          <view class="field-stack">
            <view class="email-line">
              <input
                v-model="emailLocal"
                class="input email-input"
                type="text"
                :inputmode="emailLocalMode === 'digits' ? 'numeric' : 'email'"
                :placeholder="emailLocalMode === 'digits' ? 'QQ 号' : '邮箱名'"
                placeholder-class="input-placeholder"
                :disabled="busy"
                :maxlength="64"
                :confirm-type="'next'"
              />
              <picker
                v-if="emailSuffixes.length > 1"
                :range="emailSuffixes"
                :value="emailSuffixIndex"
                @change="onEmailSuffixChange"
              >
                <view class="email-domain is-picker">
                  <text>@{{ emailDomain }}</text>
                  <AppIcon name="chevron-down" :size="14" color="muted" :weight="1.8" />
                </view>
              </picker>
              <text v-else class="email-domain">@{{ emailDomain }}</text>
            </view>
            <text class="field-hint">{{ emailHint }}</text>
          </view>
        </view>

        <view v-if="mode === 'register' && emailCodeRequired" class="field field-code">
          <AppIcon name="shield" :size="18" color="muted" :weight="1.7" />
          <view class="field-stack">
            <view class="code-line">
              <input
                v-model="emailCode"
                class="input code-input"
                type="text"
                inputmode="numeric"
                :placeholder="emailCodeLength + ' 位邮箱验证码'"
                placeholder-class="input-placeholder"
                :disabled="busy"
                :maxlength="emailCodeLength"
                confirm-type="next"
              />
              <view
                class="code-send"
                :class="{ 'is-disabled': !canSendCode }"
                hover-class="code-send-hover"
                @click="sendEmailCode"
              >
                <text class="code-send-text">{{ emailCodeButtonText }}</text>
              </view>
            </view>
            <text class="field-hint">{{ emailCodeTip }}</text>
          </view>
        </view>

        <view class="field">
          <AppIcon name="lock" :size="18" color="muted" :weight="1.7" />
          <input
            v-model="password"
            class="input"
            password
            placeholder="密码"
            placeholder-class="input-placeholder"
            :disabled="busy"
            :confirm-type="mode === 'login' ? 'done' : 'next'"
            @confirm="onPasswordConfirm"
          />
        </view>

        <view v-if="mode !== 'login'" class="field">
          <AppIcon name="lock" :size="18" color="muted" :weight="1.7" />
          <input
            v-model="confirm"
            class="input"
            password
            placeholder="确认密码"
            placeholder-class="input-placeholder"
            :disabled="busy"
            confirm-type="done"
            @confirm="submit"
          />
        </view>
      </view>

      <view
        v-if="mode === 'register' && (registerCaptcha || registerCaptchaError)"
        class="captcha"
      >
        <view class="captcha-head">
          <AppIcon name="shield" :size="15" color="muted" :weight="1.7" />
          <text class="captcha-title">人机验证</text>
        </view>
        <view
          v-if="registerCaptcha && !registerCaptchaError"
          id="register-turnstile"
          class="captcha-box register-captcha-box"
        />
        <text v-if="registerCaptchaLoading" class="captcha-tip">正在加载验证组件…</text>
        <text v-else-if="registerCaptchaError" class="captcha-tip is-error">{{ registerCaptchaError }}</text>
        <text v-else class="captcha-tip">发送验证码和注册前各需要完成一次</text>
      </view>

      <view class="actions">
        <view class="btn btn-primary" :class="{ 'is-disabled': !canSubmit }" @click="submit">
          <text class="btn-text">{{ primaryText }}</text>
        </view>

        <view v-if="wechatAvailable && mode !== 'bind'" class="wechat" hover-class="wechat-hover" @click="onWechat">
          <AppIcon name="wechat" :size="20" color="accent" :weight="1.6" />
          <text class="wechat-text">微信一键登录</text>
        </view>

        <view v-if="mode === 'login' && allowRegister" class="switch" @click="switchMode('register')">
          <text class="switch-text">还没有账号？<text class="switch-link">注册一个</text></text>
        </view>

        <view v-if="mode !== 'login'" class="switch" @click="switchMode('login')">
          <text class="switch-text">已经有账号了？<text class="switch-link">去登录</text></text>
        </view>
      </view>

      <view v-if="mode === 'bind' && !wechatAutoRegister" class="tip">
        <AppIcon name="info" :size="14" color="muted" :weight="1.7" />
        <text class="tip-text">绑定后，用微信或账号密码都能登进同一个账号</text>
      </view>
    </view>
  </view>
</template>

<style lang="scss" scoped>
.body {
  flex: 1;
  padding-bottom: 40px;
}

.brand {
  display: flex;
  flex-direction: column;
  align-items: center;
  // 真正的顶部间距由 contentTop() 给，这里只留品牌块内部的气口
  padding: 22px $sp-6 26px;
}

.brand-mark {
  width: 72px;
  height: 72px;
  border-radius: 20px;
  background: var(--surface);
  border: 1px solid var(--line);
  display: flex;
  align-items: center;
  justify-content: center;
  box-shadow: 0 8px 24px rgba(20, 20, 40, 0.08);
  margin-bottom: 14px;
}

.brand-logo {
  width: 46px;
  height: 46px;
}

.brand-name {
  font-size: $fs-2xl;
  font-weight: 700;
  color: var(--ink);
  letter-spacing: -0.02em;
}

.brand-sub {
  margin-top: 6px;
  font-size: $fs-sm;
  color: var(--muted);
  text-align: center;
  line-height: 1.55;
  max-width: 300px;
}

.form {
  background: var(--surface);
  border-radius: $r-lg;
  margin: 0 15px;
  padding: 0 15px;
  box-shadow: var(--shadow-card);
}

.captcha {
  margin: 12px 15px 0;
  padding: 12px 14px;
  border-radius: $r-md;
  background: var(--surface-2);
  border: 1px solid var(--line);
}

.captcha-head {
  display: flex;
  flex-direction: row;
  align-items: center;
  gap: 6px;
  margin-bottom: 7px;
}

.captcha-title {
  color: var(--ink-2);
  font-size: $fs-sm;
  font-weight: 600;
}

.captcha-box {
  min-height: 65px;
}

.register-captcha-box {
  min-height: 62px;
}

.captcha-tip {
  display: block;
  margin-top: 6px;
  font-size: $fs-xs;
  line-height: 1.5;
  color: var(--muted);
}

.captcha-tip.is-error {
  color: var(--danger);
}

.field {
  display: flex;
  flex-direction: row;
  align-items: center;
  gap: $sp-3;
  height: 56px;
  position: relative;

  & + .field::before {
    content: '';
    position: absolute;
    left: 30px;
    right: 0;
    top: 0;
    height: 1px;
    background: var(--line);
    transform: scaleY(0.5);
  }
}

.input {
  flex: 1;
  min-width: 0;
  height: 56px;
  font-size: $fs-base;
  color: var(--ink);
}

.input-placeholder {
  color: var(--muted);
}

.field-email,
.field-code {
  height: 72px;
}

.field-stack {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  justify-content: center;
  gap: 3px;
}

.email-line,
.code-line {
  display: flex;
  flex-direction: row;
  align-items: center;
  gap: $sp-2;
  min-width: 0;
}

.email-input,
.code-input {
  height: 30px;
  line-height: 30px;
  font-size: $fs-base;
}

.email-domain {
  flex: 0 0 auto;
  font-size: $fs-sm;
  color: var(--muted);
  font-family: $font-mono;
  letter-spacing: -0.02em;
}

.email-domain.is-picker {
  display: flex;
  flex-direction: row;
  align-items: center;
  gap: 3px;
  padding-left: 2px;
}

.field-hint {
  display: block;
  overflow: hidden;
  color: var(--text-subtle);
  font-size: $fs-xs;
  line-height: 1.35;
  white-space: nowrap;
  text-overflow: ellipsis;
}

.code-send {
  flex: 0 0 auto;
  min-width: 86px;
  height: 32px;
  padding: 0 10px;
  display: flex;
  align-items: center;
  justify-content: center;
  border-radius: 10px;
  background: var(--accent-soft);
}

.code-send-hover {
  opacity: 0.7;
}

.code-send.is-disabled {
  opacity: 0.5;
}

.code-send-text {
  color: var(--accent);
  font-size: $fs-xs;
  font-weight: 600;
  line-height: 1;
  white-space: nowrap;
  font-variant-numeric: tabular-nums;
}

.actions {
  padding: $sp-5 15px 0;
  display: flex;
  flex-direction: column;
  gap: $sp-3;
}

.btn-text {
  font-size: $fs-md;
  font-weight: 600;
  color: var(--accent-ink);
}

.wechat {
  display: flex;
  flex-direction: row;
  align-items: center;
  justify-content: center;
  gap: $sp-2;
  height: 46px;
  border-radius: $r-md;
  background: var(--surface);
  border: 1px solid var(--line);
}

.wechat-hover {
  background: var(--surface-2);
}

.wechat-text {
  font-size: $fs-md;
  font-weight: 600;
  color: var(--ink);
}

.switch {
  display: flex;
  justify-content: center;
  padding: $sp-2 0;
}

.switch-text {
  font-size: $fs-sm;
  color: var(--muted);
}

.switch-link {
  color: var(--accent);
  font-weight: 600;
}

.tip {
  display: flex;
  flex-direction: row;
  align-items: flex-start;
  gap: 6px;
  padding: $sp-4 20px 0;
}

.tip-text {
  flex: 1;
  font-size: $fs-xs;
  color: var(--muted);
  line-height: 1.6;
}
</style>
