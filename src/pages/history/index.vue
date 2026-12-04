<script setup lang="ts">
import { computed, ref } from 'vue'
import { onPageScroll, onShow } from '@dcloudio/uni-app'
import EmptyState from '@/components/EmptyState.vue'
import NavBar from '@/components/NavBar.vue'
import TopicCard from '@/components/TopicCard.vue'
import { usePageChrome } from '@/composables/usePageChrome'
import { clearHistory, readHistory } from '@/core/history'
import { confirm, haptic, toast } from '@/core/ui'
import type { Topic } from '@/core/types'

const { ui, scrolled, onScroll, contentTop } = usePageChrome()
const rows = ref(readHistory())

const topics = computed<Topic[]>(() => rows.value.map((row) => row.topic))

onShow(() => {
  rows.value = readHistory()
})

onPageScroll(onScroll)

async function clear(): Promise<void> {
  if (!rows.value.length) return
  if (!(await confirm('清空本机的浏览记录？', '浏览记录'))) return
  clearHistory()
  rows.value = []
  haptic()
  toast('浏览记录已清空')
}
</script>

<template>
  <view class="page-shell" :class="ui.themeClass">
    <NavBar :scrolled="scrolled" title="浏览记录">
      <template #right>
        <view v-if="rows.length" class="clear" hover-class="clear-hover" @click="clear">
          <text class="clear-text">清空</text>
        </view>
      </template>
    </NavBar>

    <view class="body" :style="{ paddingTop: contentTop() }">
      <EmptyState
        v-if="!rows.length"
        icon="clock"
        title="还没有浏览记录"
        description="看过的主题会出现在这里，只保存在本机"
      />

      <view v-else class="list">
        <TopicCard v-for="topic in topics" :key="topic.id" :topic="topic" show-forum />
      </view>
    </view>
  </view>
</template>

<style lang="scss" scoped>
.body {
  flex: 1;
  padding-bottom: 28px;
}

.list {
  background: var(--surface);
}

.clear {
  height: 30px;
  padding: 0 12px;
  display: flex;
  align-items: center;
  border-radius: $r-full;
  background: var(--surface-2);
}

.clear-hover {
  opacity: 0.66;
}

.clear-text {
  font-size: $fs-sm;
  color: var(--ink-2);
}
</style>
