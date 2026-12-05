<script setup lang="ts">
import AppIcon from './AppIcon.vue'
import Avatar from './Avatar.vue'
import RichContent from './RichContent.vue'
import type { Author } from '@/core/types'

/**
 * 回帖列表的一行。主题详情与消息中心共用。
 *
 * 详情页传 bodyHtml/bodyText 走富文本；消息中心传 bodyText + notice，
 * 用同一套头像、姓名、时间和分割线，只是正文压到三行。
 */
const props = withDefaults(
  defineProps<{
    author?: Author | null
    name: string
    meta?: string
    time?: string
    bodyHtml?: string
    bodyText?: string
    icon?: string
    unread?: boolean
    notice?: boolean
    interactive?: boolean
    authorInteractive?: boolean
    actions?: boolean
    liked?: boolean
    likeCount?: number
    likeBusy?: boolean
    /** 个人主页类列表用：正文压到三行，主题详情不传，保持全文 */
    clamp?: boolean
    last?: boolean
  }>(),
  {
    author: null,
    meta: '',
    time: '',
    bodyHtml: '',
    bodyText: '',
    icon: 'comment',
    unread: false,
    notice: false,
    interactive: false,
    authorInteractive: true,
    actions: false,
    liked: false,
    likeCount: 0,
    likeBusy: false,
    clamp: false,
    last: false,
  },
)

const emit = defineEmits<{
  (event: 'select'): void
  (event: 'author'): void
  (event: 'reply'): void
  (event: 'like'): void
}>()

function onSelect(): void {
  if (props.interactive) emit('select')
}

function onAuthor(event: Event): void {
  if (!props.authorInteractive || !props.author) return
  event.stopPropagation()
  emit('author')
}
</script>

<template>
  <view
    class="reply-row"
    :class="{ 'is-unread': unread, 'is-interactive': interactive, 'is-last': last }"
    :hover-class="interactive ? 'reply-row-hover' : 'none'"
    @click="onSelect"
  >
    <view class="reply-avatar-wrap" @click="onAuthor">
      <Avatar
        v-if="author"
        :src="author.avatar_url"
        :name="author.username"
        :seed="author.id"
        :size="38"
      />
      <view v-else class="reply-icon">
        <AppIcon :name="icon" :size="18" color="muted" :weight="1.7" />
      </view>
      <text v-if="unread" class="reply-dot" />
    </view>

    <view class="reply-main">
      <view class="reply-head">
        <text class="reply-name" @click="onAuthor">{{ name }}</text>
        <text v-if="meta" class="reply-floor mono">{{ meta }}</text>
        <view class="grow" />
        <text v-if="time" class="reply-time">{{ time }}</text>
      </view>

      <view class="reply-body" :class="{ 'is-notice': notice, 'is-clamp': clamp }">
        <RichContent v-if="bodyHtml" :html="bodyHtml" :text="bodyText" />
        <text v-else class="reply-text">{{ bodyText }}</text>
      </view>

      <view v-if="actions && !notice" class="reply-actions">
        <view class="reply-action" hover-class="reply-action-hover" @click.stop="emit('reply')">
          <AppIcon name="comment" :size="14" color="muted" :weight="1.8" />
          <text class="reply-action-text">回复</text>
        </view>
        <view
          class="reply-action"
          :class="{ 'is-active': liked, 'is-busy': likeBusy }"
          hover-class="reply-action-hover"
          @click.stop="emit('like')"
        >
          <AppIcon
            name="heart"
            :size="14"
            :color="liked ? 'accent' : 'muted'"
            :filled="liked"
            :weight="1.8"
          />
          <text class="reply-action-text">{{ liked ? '已赞' : '点赞' }}</text>
          <text v-if="likeCount > 0" class="reply-action-count">{{ likeCount }}</text>
        </view>
      </view>
    </view>
  </view>
</template>

<style lang="scss" scoped>
.reply-row {
  display: flex;
  flex-direction: row;
  align-items: flex-start;
  gap: 11px;
  padding: 14px 15px 15px;
  position: relative;
  background: var(--surface);

  &::after {
    content: '';
    position: absolute;
    left: 15px;
    right: 15px;
    bottom: 0;
    height: 1px;
    background: var(--line-list);
    transform: scaleY(0.5);
    transform-origin: 0 100%;
  }

  &:last-child::after {
    display: none;
  }

  &.is-last::after {
    display: none;
  }
}

.reply-row-hover {
  background: var(--surface-2);
}

.reply-row.is-unread {
  background: var(--accent-soft);
}

.reply-avatar-wrap {
  position: relative;
  flex: none;
}

.reply-icon {
  width: 38px;
  height: 38px;
  border-radius: 50%;
  background: var(--surface-2);
  display: flex;
  align-items: center;
  justify-content: center;
}

.reply-dot {
  position: absolute;
  top: -1px;
  right: -1px;
  width: 9px;
  height: 9px;
  border-radius: 50%;
  background: var(--danger);
  border: 1.5px solid var(--surface);
}

.reply-main {
  flex: 1;
  min-width: 0;
}

.reply-head {
  display: flex;
  flex-direction: row;
  align-items: center;
  gap: 6px;
}

.reply-name {
  font-size: $fs-sm;
  font-weight: 600;
  color: var(--ink);
  max-width: 130px;
  @include ellipsis;
}

.reply-floor {
  font-size: $fs-xs;
  color: var(--muted);
}

.reply-time {
  font-size: 11.5px;
  color: var(--muted);
  flex: none;
}

.reply-body {
  margin-top: 6px;
  font-size: $fs-base;
}

.reply-text {
  display: block;
  font-size: $fs-sm;
  line-height: 1.55;
  color: var(--ink-2);
}

.reply-body.is-notice .reply-text {
  @include clamp-lines(3);
}

.reply-body.is-clamp .reply-text {
  @include clamp-lines(3);
}

.reply-actions {
  display: flex;
  flex-direction: row;
  align-items: center;
  gap: 6px;
  margin: 8px 0 -4px -7px;
}

.reply-action {
  display: flex;
  flex-direction: row;
  align-items: center;
  gap: 4px;
  height: 28px;
  padding: 0 7px;
  border-radius: $r-full;
  color: var(--muted);

  &.is-active {
    color: var(--accent);
    background: var(--accent-soft);
  }

  &.is-busy {
    opacity: 0.5;
  }
}

.reply-action-hover {
  background: var(--surface-2);
}

.reply-action-text {
  font-size: 12px;
  line-height: 1;
}

.reply-action-count {
  font-family: $font-mono;
  font-size: 11px;
  line-height: 1;
  color: var(--muted);
}

.reply-action.is-active .reply-action-count {
  color: var(--accent);
}
</style>
