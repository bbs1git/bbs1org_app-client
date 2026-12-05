<script setup lang="ts">
import { computed, nextTick, ref, watch } from 'vue'
import AppIcon from './AppIcon.vue'
import BottomSheet from './BottomSheet.vue'
import type { SearchField } from '@/api/search'
import { openSearch } from '@/core/navigate'
import { readStore, writeStore } from '@/core/storage'
import { confirm } from '@/core/ui'
import { useSiteStore } from '@/stores/site'

const props = defineProps<{ open: boolean }>()

const emit = defineEmits<{
  (event: 'close'): void
}>()

const FIELDS: { key: SearchField; label: string }[] = [
  { key: 'title', label: '标题' },
  { key: 'body', label: '正文' },
  { key: 'reply', label: '回复' },
]

const HISTORY_KEY = 'searchHistory'
const FIELD_KEY = 'searchField'
const HISTORY_MAX = 12
const HISTORY_SHOWN = 6
const FALLBACK_MIN_CHARS = 2

const site = useSiteStore()

const keyword = ref('')
const field = ref<SearchField>('title')
const focused = ref(false)
const inputFocused = ref(false)
const history = ref<string[]>([])

const minChars = computed(() => {
  const value = Number(site.config?.limits?.search_min_chars)
  return Number.isFinite(value) && value > 1 ? value : FALLBACK_MIN_CHARS
})

const typedChars = computed(() => Array.from(keyword.value.trim()).length)
const canSearch = computed(() => typedChars.value >= minChars.value)
const recent = computed(() => history.value.slice(0, HISTORY_SHOWN))

function normalizeField(value: unknown): SearchField {
  return value === 'body' || value === 'reply' ? value : 'title'
}

function loadHistory(): void {
  const stored = readStore<string[]>(HISTORY_KEY, [])
  history.value = Array.isArray(stored) ? stored.filter((item) => typeof item === 'string') : []
}

function close(): void {
  inputFocused.value = false
  focused.value = false
  emit('close')
}

function pickField(next: SearchField): void {
  if (field.value === next) return
  field.value = next
  writeStore(FIELD_KEY, next)
}

function remember(text: string): void {
  const next = [text].concat(history.value.filter((item) => item !== text)).slice(0, HISTORY_MAX)
  history.value = next
  writeStore(HISTORY_KEY, next)
}

async function clearHistory(): Promise<void> {
  if (!history.value.length) return
  if (!(await confirm('清空全部搜索记录？', '清空记录'))) return
  history.value = []
  writeStore(HISTORY_KEY, [])
}

function submit(term?: string): void {
  const text = (term !== undefined ? term : keyword.value).trim()
  if (!text) {
    inputFocused.value = true
    return
  }
  if (Array.from(text).length < minChars.value) return

  keyword.value = text
  remember(text)
  writeStore(FIELD_KEY, field.value)
  close()
  openSearch({ q: text, field: field.value })
}

watch(
  () => props.open,
  (open) => {
    if (!open) {
      inputFocused.value = false
      focused.value = false
      return
    }

    keyword.value = ''
    field.value = normalizeField(readStore<string>(FIELD_KEY, 'title'))
    loadHistory()
    inputFocused.value = false
    // 等浮层动画落定再聚焦，避免键盘抢在 sheet 升起前把页面顶起来
    nextTick(() => {
      setTimeout(() => {
        if (props.open) inputFocused.value = true
      }, 180)
    })
  },
  { immediate: true },
)
</script>

<template>
  <BottomSheet :open="props.open" :z-index="92" padding="8px 20px 16px" @close="close">
    <view class="sheet-head">
        <text class="sheet-title">搜索</text>
        <view class="close" hover-class="close-hover" @click="close">
          <AppIcon name="close" :size="18" color="muted" :weight="2" />
        </view>
      </view>

      <view class="input-wrap" :class="{ 'is-focused': focused }">
        <AppIcon
          name="search"
          :size="18"
          :color="focused ? 'accent' : 'muted'"
          :weight="1.9"
        />
        <input
          v-model="keyword"
          class="input"
          type="text"
          placeholder="搜索主题"
          placeholder-class="input-placeholder"
          confirm-type="search"
          :focus="inputFocused"
          :adjust-position="true"
          :cursor-spacing="20"
          @focus="focused = true"
          @blur="focused = false"
          @confirm="submit()"
        />
        <view v-if="keyword" class="clear" @click="keyword = ''">
          <AppIcon name="close" :size="13" color="muted" :weight="2" />
        </view>
      </view>

      <text class="field-label">搜索范围</text>
      <view class="segments">
        <view
          v-for="item in FIELDS"
          :key="item.key"
          class="segment"
          :class="{ 'is-active': field === item.key }"
          @click="pickField(item.key)"
        >
          <text class="segment-text">{{ item.label }}</text>
        </view>
      </view>

      <view v-if="recent.length" class="recent">
        <view class="recent-head">
          <text class="recent-title">最近搜索</text>
          <view class="grow" />
          <text class="recent-clear" hover-class="recent-clear-hover" @click="clearHistory">
            清空
          </text>
        </view>
        <view class="chips">
          <view
            v-for="item in recent"
            :key="item"
            class="chip"
            hover-class="chip-hover"
            @click="submit(item)"
          >
            <text class="chip-text">{{ item }}</text>
          </view>
        </view>
      </view>

      <view
        class="submit"
        :class="{ 'is-disabled': !canSearch }"
        hover-class="submit-hover"
        @click="submit()"
      >
        <text class="submit-text">搜索</text>
      </view>
  </BottomSheet>
</template>

<style lang="scss" scoped>
.sheet-head {
  display: flex;
  flex-direction: row;
  align-items: center;
  height: 32px;
  margin-bottom: 12px;
}

.sheet-title {
  font-size: 17px;
  font-weight: 600;
  letter-spacing: -0.015em;
  color: var(--ink);
}

.close {
  width: 30px;
  height: 30px;
  margin-left: auto;
  margin-right: -6px;
  display: flex;
  align-items: center;
  justify-content: center;
  border-radius: 50%;
}

.close-hover {
  background: var(--surface-2);
}

.input-wrap {
  display: flex;
  flex-direction: row;
  align-items: center;
  gap: 9px;
  height: 46px;
  padding: 0 14px;
  border-radius: 14px;
  background: var(--surface-2);
  border: 1px solid transparent;
  transition: border-color 0.16s ease, background 0.16s ease;

  &.is-focused {
    background: var(--surface);
    border-color: var(--accent);
  }
}

.input {
  flex: 1;
  min-width: 0;
  height: 44px;
  font-size: 15px;
  color: var(--ink);
}

.input-placeholder {
  color: var(--muted);
}

.clear {
  width: 20px;
  height: 20px;
  flex: none;
  display: flex;
  align-items: center;
  justify-content: center;
  border-radius: 50%;
  background: var(--line-strong);
}

.field-label {
  display: block;
  margin: 16px 2px 8px;
  font-size: 12px;
  color: var(--muted);
}

.segments {
  display: flex;
  flex-direction: row;
  gap: 2px;
  padding: 3px;
  border-radius: 12px;
  background: var(--surface-2);
}

.segment {
  flex: 1;
  height: 34px;
  display: flex;
  align-items: center;
  justify-content: center;
  border-radius: 9px;
}

.segment.is-active {
  background: var(--surface);
  box-shadow: var(--shadow-card);
}

.segment-text {
  font-size: 13px;
  color: var(--ink-2);
}

.segment.is-active .segment-text {
  color: var(--ink);
  font-weight: 600;
}

.recent {
  margin-top: 16px;
}

.recent-head {
  display: flex;
  flex-direction: row;
  align-items: center;
  height: 20px;
}

.recent-title {
  font-size: 12px;
  color: var(--muted);
}

.recent-clear {
  font-size: 12px;
  color: var(--muted);
  padding: 2px 0 2px 8px;
}

.recent-clear-hover {
  color: var(--ink-2);
}

.chips {
  display: flex;
  flex-direction: row;
  flex-wrap: wrap;
  gap: 8px;
  margin-top: 9px;
}

.chip {
  max-width: 100%;
  height: 32px;
  padding: 0 12px;
  display: flex;
  align-items: center;
  border-radius: 16px;
  background: var(--surface-2);
}

.chip-hover {
  background: var(--surface-3);
}

.chip-text {
  font-size: 13px;
  color: var(--ink-2);
  @include ellipsis;
}

.submit {
  height: 46px;
  margin-top: 18px;
  display: flex;
  align-items: center;
  justify-content: center;
  border-radius: 14px;
  background: var(--accent);
  transition: background 0.16s ease;
}

.submit-hover {
  background: var(--accent-press);
}

.submit.is-disabled {
  background: var(--surface-3);
}

.submit-text {
  font-size: 15px;
  font-weight: 600;
  color: var(--accent-ink);
}

.submit.is-disabled .submit-text {
  color: var(--muted);
}
</style>
