<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { letterColor } from '@/core/color'

/**
 * 头像。站内的头像地址可能是外链，加载失败或为空时退化成「首字母 + 稳定底色」，
 * 不让列表里出现一排空框。底色由用户 ID 推出来，同一个人每次都一样。
 */
const props = withDefaults(
  defineProps<{
    src?: string
    name?: string
    /** 用来推底色，一般传用户 id */
    seed?: number | string
    size?: number
    /** 圆角：默认圆形，方形用于列表小尺寸 */
    shape?: 'circle' | 'square'
  }>(),
  { src: '', name: '', seed: 0, size: 36, shape: 'circle' },
)

const failed = ref(false)
const loaded = ref(false)

/**
 * 服务端曾把 data: 头像当成相对路径拼上了站点域名，变成
 * https://bbs1.org/data:image/svg+xml;base64,...，浏览器会直接加载失败。
 * 这里把误拼的 origin 去掉，头像就能正常显示，也不用等站点更新接口。
 */
function normalizeSrc(value: string): string {
  return (value || '').trim().replace(/^https?:\/\/[^/]+\/(?=data:image\/)/i, '')
}

const source = computed(() => normalizeSrc(props.src))

watch(
  () => props.src,
  () => {
    failed.value = false
    loaded.value = false
  },
)

const showImage = computed(() => !!source.value && !failed.value)
const showLetter = computed(() => !showImage.value || !loaded.value)
const letter = computed(() => {
  const text = (props.name || '').trim()
  return text ? Array.from(text)[0].toUpperCase() : '?'
})

const style = computed(() => {
  const size = props.size + 'px'
  const box: Record<string, string> = { width: size, height: size }
  // 图片加载完成前也先铺字母底色：慢网、外链被墙、SVG 解析失败都不会出现空白圆圈。
  if (!showImage.value || !loaded.value) box.background = letterColor(props.seed || props.name || '?')
  return box
})

const radius = computed(() => (props.shape === 'square' ? Math.round(props.size * 0.28) + 'px' : '50%'))
</script>

<template>
  <view class="avatar" :class="{ 'is-loaded': showImage && loaded }" :style="{ ...style, borderRadius: radius }">
    <text v-if="showLetter" class="avatar-letter" :style="{ fontSize: Math.round(size * 0.42) + 'px' }">{{ letter }}</text>
    <image
      v-if="showImage"
      class="avatar-img"
      :class="{ 'is-visible': loaded }"
      :src="source"
      mode="aspectFill"
      :style="{ borderRadius: radius }"
      @load="loaded = true"
      @error="failed = true"
    />
  </view>
</template>

<style lang="scss" scoped>
.avatar {
  position: relative;
  flex: none;
  display: flex;
  align-items: center;
  justify-content: center;
  overflow: hidden;
  background: var(--surface-3);
}

.avatar.is-loaded {
  background: var(--surface-3);
}

.avatar-img {
  position: absolute;
  top: 0;
  right: 0;
  bottom: 0;
  left: 0;
  z-index: 1;
  width: 100%;
  height: 100%;
  opacity: 0;
  transition: opacity 0.16s ease;
}

.avatar-img.is-visible {
  opacity: 1;
}

.avatar-letter {
  position: relative;
  z-index: 0;
  color: #fff;
  font-weight: 600;
  line-height: 1;
}
</style>
