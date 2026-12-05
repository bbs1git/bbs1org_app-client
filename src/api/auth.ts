import { get, post } from '@/core/http'
import { ApiError, ErrCode } from '@/core/errors'
import { clearSession, saveSession, toTokenPair } from '@/core/tokens'
import { deviceInfo } from '@/core/device'
import type { Account, BindTicket, LoginPayload } from '@/core/types'

/** 登录成功就把会话落到本地，调用方不用自己处理令牌。 */
function adopt(data: LoginPayload | null | undefined): Account {
  if (!data || !data.access_token || !data.user) {
    throw new ApiError(ErrCode.UNAUTHORIZED, '登录失败，请稍后重试')
  }
  saveSession(toTokenPair(data), data.user)
  return data.user
}

export interface LoginChallenge {
  field: string
  token: string
}

export async function login(
  username: string,
  password: string,
  challenge?: LoginChallenge,
): Promise<Account> {
  const body: Record<string, unknown> = { username, password, ...deviceInfo() }
  if (challenge && challenge.token) body[challenge.field] = challenge.token
  const data = await post<LoginPayload>(
    '/auth/login',
    body,
    { auth: false, form: true },
  )
  return adopt(data)
}

export interface RegisterForm {
  username: string
  email: string
  email_code: string
  password: string
  password_confirm: string
  challenge?: LoginChallenge
}

export interface RegisterPending {
  handled?: boolean
  pending?: boolean
  redirect?: string
  message?: string
}

export type RegisterResult = Account | RegisterPending

export function isRegisterPending(result: RegisterResult): result is RegisterPending {
  return !('id' in result) || !('username' in result)
}

export async function register(form: RegisterForm): Promise<RegisterResult> {
  const { challenge, ...fields } = form
  const body: Record<string, unknown> = { ...fields, ...deviceInfo() }
  if (challenge && challenge.token) body[challenge.field] = challenge.token
  const data = await post<LoginPayload | RegisterPending>('/auth/register', body, {
    auth: false,
    form: true,
  })
  if (!data || !('access_token' in data)) return (data || {}) as RegisterPending
  return adopt(data as LoginPayload)
}

export interface EmailCodeResult {
  message: string
  cooldown: number
  expires_in: number
  mail_preview?: { to?: string; subject?: string; body?: string }
}

export async function sendRegisterCode(
  email: string,
  challenge?: LoginChallenge,
): Promise<EmailCodeResult> {
  const body: Record<string, unknown> = { email }
  if (challenge && challenge.token) body[challenge.field] = challenge.token
  return post<EmailCodeResult>('/auth/register/code', body, { auth: false, form: true })
}

export async function logout(): Promise<void> {
  try {
    await post('/auth/logout')
  } finally {
    // 服务端失败也要把本地会话清掉，否则用户会卡在「看着像登录着但什么都做不了」。
    clearSession()
  }
}

export async function fetchMe(): Promise<Account> {
  const data = await get<{ user: Account }>('/me')
  return data.user
}

/**
 * 微信登录。凭据没绑过账号时服务端返回 40104，data 里带 bind_ticket，
 * 调用方接住这个异常去走绑定表单；其他错误照常抛。
 */
export async function wechatLogin(code: string): Promise<Account> {
  const data = await post<LoginPayload | BindTicket>(
    '/auth/wechat',
    { code, ...deviceInfo() },
    { auth: false },
  )
  return adopt(data as LoginPayload)
}

export interface WechatBindForm {
  bind_ticket: string
  username?: string
  password?: string
}

/** 已登录时只传 bind_ticket；未登录时再带上账号密码。 */
export async function wechatBind(form: WechatBindForm): Promise<Account> {
  const data = await post<LoginPayload>('/auth/wechat/bind', { ...form, ...deviceInfo() })
  return adopt(data)
}
