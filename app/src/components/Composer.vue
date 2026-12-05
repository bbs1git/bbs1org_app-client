<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import AppIcon from './AppIcon.vue'
import BottomSheet from './BottomSheet.vue'
import { fetchEmojiPacks, type EmojiItem, type EmojiPack } from '@/api/emoji'
import { chooseImage } from '@/core/platform'
import { uploadFile } from '@/api/upload'
import { charCount } from '@/core/format'
import { haptic, toastError, withLoading } from '@/core/ui'

/**
 * 回复输入面板。
 *
 * 正文是 Markdown，所以图片插进去是 ![](url) 而不是 HTML 片段，
 * 和网页端编辑器产出的东西一致。
 *
 * 光标位置在小程序里拿不到，所以插入一律追加到末尾 —— 与其猜错位置，
 * 不如行为可预期。
 */
const props = withDefaults(
  defineProps<{
    visible: boolean
    placeholder?: string
    max?: number
    min?: number
    sending?: boolean
    uploadEnabled?: boolean
    maxMb?: number
    initial?: string
  }>(),
  {
    placeholder: '写下你的回复…',
    max: 5000,
    min: 1,
    sending: false,
    uploadEnabled: false,
    maxMb: 0,
    initial: '',
  },
)

const emit = defineEmits<{
  (event: 'update:visible', value: boolean): void
  (event: 'submit', body: string): void
}>()

const draft = ref('')
const uploading = ref(false)
const emojiOpen = ref(false)
const emojiLoading = ref(false)
const emojiLoaded = ref(false)
const emojiPacks = ref<EmojiPack[]>([])
const emojiPackId = ref('')

const count = computed(() => charCount(draft.value))
const overLimit = computed(() => count.value > props.max)
const tooShort = computed(() => count.value < props.min)
const canSend = computed(() => !props.sending && !uploading.value && !overLimit.value && !tooShort.value)
const activeEmojiPack = computed(
  () => emojiPacks.value.find((pack) => pack.id === emojiPackId.value) || emojiPacks.value[0] || null,
)

const FALLBACK_EMOJIS = ['👍', '😂', '🔥', '❤️', '🎉', '👏', '🤔', '😅', '😭', '🥳', '🌹', '💯', '🍉', '☕', '🤝', '🙏', '😎', '🤣']

function fallbackEmojiPack(): EmojiPack {
  return {
    id: 'native',
    label: '常用',
    items: FALLBACK_EMOJIS.map((emoji, index) => ({
      id: 'native-' + index,
      label: emoji,
      token: emoji,
      url: '',
    })),
  }
}

watch(
  () => props.visible,
  (open) => {
    if (open) {
      draft.value = props.initial || ''
      emojiOpen.value = false
    } else {
      draft.value = ''
      emojiOpen.value = false
    }
  },
)

function close(): void {
  if (props.sending) return
  emojiOpen.value = false
  emit('update:visible', false)
}

async function toggleEmoji(): Promise<void> {
  if (emojiLoading.value) return
  haptic()
  emojiOpen.value = !emojiOpen.value
  if (!emojiOpen.value || emojiLoaded.value) return
  emojiLoading.value = true
  try {
    const packs = (await fetchEmojiPacks()).filter((pack) => pack.items.length > 0)
    emojiPacks.value = packs.length ? packs : [fallbackEmojiPack()]
    emojiPackId.value = emojiPacks.value[0].id
    emojiLoaded.value = true
  } catch {
    emojiPacks.value = [fallbackEmojiPack()]
    emojiPackId.value = 'native'
    emojiLoaded.value = true
  } finally {
    emojiLoading.value = false
  }
}

function selectEmojiPack(pack: EmojiPack): void {
  if (emojiPackId.value === pack.id) return
  haptic()
  emojiPackId.value = pack.id
}

function insertEmoji(item: EmojiItem): void {
  haptic()
  draft.value += item.token
}

async function pickImage(): Promise<void> {
  if (uploading.value) return
  let paths: string[]
  try {
    paths = await chooseImage(1)
  } catch {
    return
  }
  if (!paths.length) return

  uploading.value = true
  try {
    const result = await withLoading(() => uploadFile(paths[0]), '上传中')
    draft.value = draft.value + (draft.value && !draft.value.endsWith('\n') ? '\n' : '') + '![](' + result.url + ')\n'
  } catch (error) {
    toastError(error, '上传失败')
  } finally {
    uploading.value = false
  }
}

function send(): void {
  if (!canSend.value) return
  emojiOpen.value = false
  emit('submit', draft.value.trim())
}
</script>

<template>
  <BottomSheet :open="visible" :z-index="200" padding="10px 16px 14px" @close="close">
    <view class="composer">
      <view class="composer-head">
        <text class="composer-title">写回复</text>
        <view class="composer-close" hover-class="composer-close-hover" @click="close">
          <AppIcon name="close" :size="17" color="muted" :weight="1.9" />
        </view>
      </view>

      <textarea
        v-model="draft"
        class="composer-input"
        :placeholder="placeholder"
        placeholder-class="composer-placeholder"
        :maxlength="max + 200"
        auto-height
        :focus="visible"
        :show-confirm-bar="false"
        :cursor-spacing="16"
        :disable-default-padding="true"
      />

      <view v-if="emojiOpen" class="emoji-panel">
        <view class="emoji-panel-head">
          <scroll-view class="emoji-tabs" scroll-x :show-scrollbar="false">
            <view class="emoji-tabs-inner">
              <view
                v-for="pack in emojiPacks"
                :key="pack.id"
                class="emoji-tab"
                :class="{ 'is-active': activeEmojiPack?.id === pack.id }"
                @click="selectEmojiPack(pack)"
              >
                <text class="emoji-tab-text">{{ pack.label }}</text>
              </view>
            </view>
          </scroll-view>
          <view class="emoji-close" hover-class="emoji-close-hover" @click="emojiOpen = false">
            <AppIcon name="close" :size="15" color="muted" :weight="1.9" />
          </view>
        </view>

        <scroll-view class="emoji-scroll" scroll-y>
          <view v-if="emojiLoading" class="emoji-state">正在读取表情…</view>
          <view v-else-if="!activeEmojiPack" class="emoji-state">暂无可用表情</view>
          <view v-else class="emoji-grid">
            <view
              v-for="item in activeEmojiPack.items"
              :key="item.id"
              class="emoji-item"
              hover-class="emoji-item-hover"
              :title="item.label"
              @click="insertEmoji(item)"
            >
              <image
                v-if="item.url"
                class="emoji-image"
                :src="item.url"
                mode="aspectFit"
              />
              <text v-else class="emoji-native">{{ item.token }}</text>
            </view>
          </view>
        </scroll-view>
      </view>

      <view class="composer-tools">
        <view
          class="tool"
          :class="{ 'is-active': emojiOpen }"
          hover-class="tool-hover"
          @click="toggleEmoji"
        >
          <AppIcon name="smile" :size="19" :color="emojiOpen ? 'accent' : 'ink2'" :weight="1.7" />
          <text class="tool-hint">表情</text>
        </view>

        <view
          v-if="uploadEnabled"
          class="tool"
          :class="{ 'is-busy': uploading }"
          hover-class="tool-hover"
          @click="pickImage"
        >
          <AppIcon :name="uploading ? 'refresh' : 'image'" :size="19" color="ink2" :weight="1.7" />
          <text v-if="maxMb > 0" class="tool-hint">图片 ≤ {{ maxMb }}MB</text>
        </view>

        <view class="grow" />

        <text class="counter" :class="{ 'is-over': overLimit }">{{ count }}/{{ max }}</text>
        <view class="btn btn-primary send" :class="{ 'is-disabled': !canSend }" @click="send">
          <text class="send-text">{{ sending ? '发送中' : '发送' }}</text>
        </view>
      </view>
    </view>
  </BottomSheet>
</template>

<style lang="scss" scoped>
.composer {
  min-width: 0;
}

.composer-head {
  display: flex;
  flex-direction: row;
  align-items: center;
  justify-content: space-between;
  padding-bottom: $sp-2;
}

.composer-title {
  font-size: $fs-sm;
  font-weight: 600;
  color: var(--muted);
}

.composer-close {
  width: 28px;
  height: 28px;
  display: flex;
  align-items: center;
  justify-content: center;
  border-radius: $r-full;
}

.composer-close-hover {
  background: var(--surface-2);
}

.composer-input {
  width: 100%;
  min-height: 96px;
  max-height: 220px;
  font-size: $fs-base;
  line-height: 1.65;
  color: var(--ink);
  background: transparent;
}

.composer-placeholder {
  color: var(--muted);
}

.emoji-panel {
  margin-top: $sp-2;
  border: 1px solid var(--line);
  border-radius: 16px;
  background: var(--surface-2);
  overflow: hidden;
}

.emoji-panel-head {
  display: flex;
  flex-direction: row;
  align-items: center;
  gap: 4px;
  padding: 4px 6px 0 8px;
  border-bottom: 1px solid var(--line);
}

.emoji-tabs {
  flex: 1;
  min-width: 0;
  white-space: nowrap;
}

.emoji-tabs-inner {
  display: flex;
  flex-direction: row;
  align-items: center;
  gap: 2px;
}

.emoji-tab {
  position: relative;
  flex: none;
  padding: 7px 9px 9px;
}

.emoji-tab-text {
  font-size: 12px;
  line-height: 1;
  color: var(--muted);
}

.emoji-tab.is-active .emoji-tab-text {
  color: var(--accent);
  font-weight: 600;
}

.emoji-tab.is-active::after {
  content: '';
  position: absolute;
  left: 9px;
  right: 9px;
  bottom: 0;
  height: 2px;
  border-radius: 2px;
  background: var(--accent);
}

.emoji-close {
  width: 28px;
  height: 28px;
  flex: none;
  display: flex;
  align-items: center;
  justify-content: center;
  border-radius: $r-full;
}

.emoji-close-hover {
  background: var(--surface-3);
}

.emoji-scroll {
  height: 168px;
}

.emoji-grid {
  display: flex;
  flex-direction: row;
  flex-wrap: wrap;
  gap: 4px;
  padding: 8px;
}

.emoji-item {
  width: calc((100% - 20px) / 6);
  height: 44px;
  display: flex;
  align-items: center;
  justify-content: center;
  border-radius: 10px;
  background: var(--surface);
}

.emoji-item-hover {
  background: var(--surface-3);
}

.emoji-image {
  width: 34px;
  height: 34px;
}

.emoji-native {
  font-size: 24px;
  line-height: 1;
}

.emoji-state {
  padding: 48px 16px;
  text-align: center;
  font-size: 12.5px;
  color: var(--muted);
}

.composer-tools {
  display: flex;
  flex-direction: row;
  align-items: center;
  gap: $sp-2;
  padding: $sp-2 0 $sp-3;
  border-top: 1px solid var(--line);
  margin-top: $sp-2;
}

.tool {
  display: flex;
  flex-direction: row;
  align-items: center;
  gap: 5px;
  height: 32px;
  padding: 0 $sp-3;
  border-radius: $r-full;
  background: var(--surface-2);

  &.is-busy {
    opacity: 0.6;
  }
}

.tool-hover {
  opacity: 0.75;
}

.tool.is-active {
  background: var(--accent-soft);
}

.tool.is-active .tool-hint {
  color: var(--accent);
}

.tool-hint {
  font-size: $fs-xs;
  color: var(--muted);
}

.counter {
  font-size: $fs-xs;
  color: var(--muted);
  font-family: $font-mono;

  &.is-over {
    color: var(--danger);
  }
}

.send {
  height: 34px;
  padding: 0 $sp-4;
  border-radius: $r-full;
}

.send-text {
  font-size: $fs-sm;
  font-weight: 600;
  color: var(--accent-ink);
}
</style>
