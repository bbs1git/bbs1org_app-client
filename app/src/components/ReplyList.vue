<script setup lang="ts">
/**
 * 回帖列表的统一容器。
 *
 * 主题详情的回复和消息中心都走这一套：38px 头像、左侧对齐、
 * 全宽分割线。页面只负责把数据映射成 ReplyRow，不再复制行样式。
 */
</script>

<template>
  <view class="reply-list">
    <slot />
  </view>
</template>

<style lang="scss" scoped>
.reply-list {
  background: var(--surface);
  display: flex;
  flex-direction: column;
}
</style>
