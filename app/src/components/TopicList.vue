<script setup lang="ts">
/**
 * 主题列表的统一容器。
 *
 * 首页、用户主页、搜索、浏览记录都用它包住 TopicCard，
 * 只在这里维护列表底色与纵向结构，页面不要再各自加左右留白或卡片间距。
 */
</script>

<template>
  <view class="topic-list">
    <slot />
  </view>
</template>

<style lang="scss" scoped>
.topic-list {
  background: var(--surface);
  display: flex;
  flex-direction: column;
}
</style>
