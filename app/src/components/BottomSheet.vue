<script setup lang="ts">
import { computed } from 'vue'

/**
 * 底部弹层统一模板。
 *
 * 负责遮罩、浮层几何、拖拽条、入场动画和底部安全区；内容布局留给各业务组件。
 * 账号面板、搜索、回复编辑器都走这一层，避免每个浮层各抄一套圆角和动画。
 */
const props = withDefaults(
  defineProps<{
    open: boolean
    zIndex?: number
    maxWidth?: number
    padding?: string
    grabber?: boolean
    closeOnMask?: boolean
  }>(),
  {
    zIndex: 90,
    maxWidth: 520,
    padding: '8px 20px 16px',
    grabber: true,
    closeOnMask: true,
  },
)

const emit = defineEmits<{
  (event: 'close'): void
}>()

const layerStyle = computed(() => ({ zIndex: props.zIndex }))
const sheetStyle = computed(() => ({
  maxWidth: props.maxWidth + 'px',
  padding: props.padding,
}))

function onMask(): void {
  if (props.closeOnMask) emit('close')
}
</script>

<template>
  <view v-if="open" class="sheet-layer" :style="layerStyle">
    <view class="sheet-mask" @click="onMask" @touchmove.stop.prevent />

    <view class="sheet" :style="sheetStyle" @click.stop>
      <view v-if="grabber" class="sheet-grabber" />
      <slot />
    </view>
  </view>
</template>

<style lang="scss" scoped>
.sheet-layer {
  position: fixed;
  left: 0;
  right: 0;
  top: 0;
  bottom: 0;
}

.sheet-mask {
  position: absolute;
  left: 0;
  right: 0;
  top: 0;
  bottom: 0;
  background: var(--backdrop);
  animation: sheet-mask-in 0.2s ease both;
}

.sheet {
  position: absolute;
  left: 15px;
  right: 15px;
  bottom: calc(10px + constant(safe-area-inset-bottom));
  bottom: calc(10px + env(safe-area-inset-bottom));
  margin: 0 auto;
  border-radius: 22px;
  background: var(--surface);
  box-shadow: 0 24px 70px rgba(20, 18, 40, 0.24);
  overflow: hidden;
  animation: sheet-up 0.26s cubic-bezier(0.2, 0.85, 0.25, 1) both;
}

.sheet-grabber {
  width: 40px;
  height: 4px;
  margin: 0 auto 10px;
  border-radius: 2px;
  background: var(--line-strong);
}

@keyframes sheet-mask-in {
  from {
    opacity: 0;
  }
  to {
    opacity: 1;
  }
}

@keyframes sheet-up {
  from {
    transform: translateY(calc(100% + 18px));
  }
  to {
    transform: translateY(0);
  }
}
</style>
