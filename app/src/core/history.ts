import { readStore, removeStore, writeStore } from './storage'
import type { Topic } from './types'

export interface HistoryEntry {
  topic: Topic
  viewed_at: number
}

const KEY = 'topicHistory'
const MAX = 50

export function readHistory(): HistoryEntry[] {
  const rows = readStore<HistoryEntry[]>(KEY, [])
  if (!Array.isArray(rows)) return []
  return rows.filter((row) => row && row.topic && row.topic.id > 0)
}

export function recordHistory(topic: Topic): void {
  if (!topic || topic.id < 1) return
  const entry: HistoryEntry = {
    topic: {
      id: topic.id,
      title: topic.title,
      excerpt: '',
      forum: topic.forum,
      author: topic.author,
      reply_count: topic.reply_count,
      view_count: topic.view_count,
      is_pinned: topic.is_pinned,
      highlight_style: topic.highlight_style,
      created_at: topic.created_at,
      last_reply_at: topic.last_reply_at,
      url: topic.url,
    },
    viewed_at: Date.now(),
  }
  const next = [entry].concat(readHistory().filter((row) => row.topic.id !== topic.id)).slice(0, MAX)
  writeStore(KEY, next)
}

export function clearHistory(): void {
  removeStore(KEY)
}
