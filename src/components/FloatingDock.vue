<script setup lang="ts">
import { computed } from 'vue'
import AppIcon from './AppIcon.vue'
import Avatar from './Avatar.vue'
import { useNotificationStore } from '@/stores/notifications'
import { useSessionStore } from '@/stores/session'
import { haptic } from '@/core/ui'

const props = withDefaults(
  defineProps<{
    refreshing?: boolean
  }>(),
  { refreshing: false },
)

const emit = defineEmits<{
  (event: 'refresh'): void
  (event: 'account'): void
}>()

const notifications = useNotificationStore()
const session = useSessionStore()

const badge = computed(() => {
  const count = notifications.unread
  if (count <= 0) return ''
  return count > 99 ? '99+' : String(count)
})

function goHome(): void {
  haptic()
  uni.pageScrollTo({ scrollTop: 0, duration: 220 })
}

function refresh(): void {
  if (props.refreshing) return
  haptic()
  emit('refresh')
}

function account(): void {
  haptic()
  emit('account')
}
</script>

<template>
  <view class="dock-wrap">
    <view class="dock">
      <view class="dock-item dock-home" hover-class="dock-hover" @click="goHome">
        <view class="home-pill">
          <AppIcon name="home" :size="20" color="accent" :weight="2" filled />
        </view>
        <text v-if="badge" class="dock-badge">{{ badge }}</text>
      </view>

      <view class="dock-item" hover-class="dock-hover" @click="refresh">
        <view class="dock-icon" :class="{ 'is-spinning': refreshing }">
          <AppIcon name="refresh" :size="21" color="ink2" :weight="1.9" />
        </view>
      </view>

      <view class="dock-item" hover-class="dock-hover" @click="account">
        <Avatar
          v-if="session.user"
          :src="session.user.avatar_url"
          :name="session.user.username"
          :seed="session.user.id"
          :size="29"
        />
        <view v-else class="dock-guest">
          <AppIcon name="user" :size="18" color="ink2" :weight="1.9" />
        </view>
      </view>
    </view>
  </view>
</template>

<style lang="scss" scoped>
.dock-wrap {
  position: fixed;
  left: 0;
  right: 0;
  bottom: calc(12px + constant(safe-area-inset-bottom));
  bottom: calc(12px + env(safe-area-inset-bottom));
  z-index: 62;
  display: flex;
  justify-content: center;
  pointer-events: none;
}

.dock {
  height: 54px;
  padding: 0 9px;
  display: flex;
  flex-direction: row;
  align-items: center;
  gap: 6px;
  border-radius: 28px;
  background: var(--surface-2);
  border: 1px solid var(--line);
  box-shadow: var(--shadow-float);
  pointer-events: auto;
  -webkit-backdrop-filter: blur(18px);
  backdrop-filter: blur(18px);
}

.dock-item {
  position: relative;
  min-width: 44px;
  height: 44px;
  display: flex;
  align-items: center;
  justify-content: center;
  border-radius: 22px;
}

.dock-hover {
  opacity: 0.68;
}

.dock-home {
  gap: 3px;
}

.home-pill {
  width: 48px;
  height: 32px;
  display: flex;
  align-items: center;
  justify-content: center;
  border-radius: 17px;
  background: var(--accent-soft);
}

.dock-badge {
  min-width: 18px;
  height: 20px;
  padding: 0 5px;
  border-radius: 10px;
  background: var(--accent-soft);
  color: var(--accent);
  font-size: 10px;
  font-weight: 700;
  line-height: 20px;
  text-align: center;
  font-family: $font-mono;
}

.dock-icon {
  width: 34px;
  height: 34px;
  display: flex;
  align-items: center;
  justify-content: center;

  &.is-spinning {
    animation: dock-spin 0.8s linear infinite;
  }
}

.dock-guest {
  width: 29px;
  height: 29px;
  display: flex;
  align-items: center;
  justify-content: center;
  border-radius: 50%;
  background: var(--surface-3);
}

@keyframes dock-spin {
  to {
    transform: rotate(360deg);
  }
}

</style>
