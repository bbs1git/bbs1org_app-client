<script setup lang="ts">
/**
 * 首屏骨架。只在「一次都没加载成功过」时出现 —— 之后再进入都有 Pinia 缓存，
 * 直接渲染内容，不会闪骨架。
 */
withDefaults(defineProps<{ count?: number }>(), { count: 5 })
</script>

<template>
  <view class="skeleton-list">
    <view v-for="n in count" :key="n" class="skeleton-row">
      <view class="skeleton skeleton-avatar" />
      <view class="skeleton-main">
        <view class="skeleton skeleton-title" />
        <view class="skeleton-foot">
          <view class="skeleton skeleton-meta" />
          <view class="skeleton skeleton-time" />
        </view>
      </view>
    </view>
  </view>
</template>

<style lang="scss" scoped>
.skeleton-list {
  background: var(--surface);
}

.skeleton-row {
  display: flex;
  flex-direction: row;
  align-items: flex-start;
  gap: 12px;
  padding: 12px 15px 13px;
  position: relative;

  & + .skeleton-row::before {
    content: '';
    position: absolute;
    left: 15px;
    right: 15px;
    top: 0;
    height: 1px;
    background: var(--line-list);
    transform: scaleY(0.5);
    transform-origin: 0 0;
  }
}

.skeleton-avatar {
  width: 40px;
  height: 40px;
  border-radius: 50%;
  flex: none;
}

.skeleton-main {
  flex: 1;
  min-width: 0;
}

.skeleton-title {
  height: 17px;
  width: 92%;
  margin-bottom: 7px;
}

.skeleton-foot {
  display: flex;
  flex-direction: row;
  align-items: center;
  justify-content: space-between;
  margin-top: 3px;
}

.skeleton-meta {
  height: 11px;
  width: 92px;
}

.skeleton-time {
  height: 11px;
  width: 44px;
}
</style>
