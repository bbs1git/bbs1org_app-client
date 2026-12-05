import { get } from '@/core/http'

export interface EmojiItem {
  id: string
  label: string
  token: string
  url: string
  effect?: string
}

export interface EmojiPack {
  id: string
  label: string
  items: EmojiItem[]
}

export async function fetchEmojiPacks(): Promise<EmojiPack[]> {
  const data = await get<{ packs: EmojiPack[] }>('/emoji/packs')
  return Array.isArray(data.packs) ? data.packs : []
}
