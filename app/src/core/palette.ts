import type { ResolvedTheme } from './theme'

/**
 * 调色板的 JS 副本，只服务于「必须由 JS 给出颜色」的地方 —— 目前就是图标
 * （颜色烘焙进 SVG，没法用 CSS 变量）。
 * 值和 styles/global.scss 里的令牌一一对应，改一处要改两处，别只改一边。
 */

interface Palette {
  bg: string
  surface: string
  surface2: string
  ink: string
  ink2: string
  muted: string
  line: string
  accent: string
  accentInk: string
  danger: string
  warn: string
  white: string
}

const PALETTES: Record<ResolvedTheme, Palette> = {
  light: {
    bg: '#f5f6f8',
    surface: '#ffffff',
    surface2: '#f6f7f9',
    ink: '#17181d',
    ink2: '#52555e',
    muted: '#747781',
    line: '#eaecf0',
    accent: '#1f883d',
    accentInk: '#ffffff',
    danger: '#d64a4a',
    warn: '#b26a00',
    white: '#ffffff',
  },
  dark: {
    bg: '#0f1014',
    surface: '#17181e',
    surface2: '#1d1e25',
    ink: '#f2f2f5',
    ink2: '#c2c4cc',
    muted: '#9b9daa',
    line: '#282a32',
    accent: '#6dd58c',
    accentInk: '#0b2613',
    danger: '#ff8a8a',
    warn: '#f2b35f',
    white: '#ffffff',
  },
}

/** 传令牌名（'accent'）或任意 CSS 颜色（'#fff'、'rgba(...)'）都行。 */
export function resolveColor(value: string, theme: ResolvedTheme): string {
  const palette = PALETTES[theme] as unknown as Record<string, string>
  return Object.prototype.hasOwnProperty.call(palette, value) ? palette[value] : value
}
