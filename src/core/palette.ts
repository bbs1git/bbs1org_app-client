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
    bg: '#f4f5f9',
    surface: '#ffffff',
    surface2: '#f8f8fc',
    ink: '#1c1d23',
    ink2: '#5e606d',
    muted: '#8f919e',
    line: '#ececf2',
    accent: '#6557d9',
    accentInk: '#ffffff',
    danger: '#d64a4a',
    warn: '#b26a00',
    white: '#ffffff',
  },
  dark: {
    bg: '#101116',
    surface: '#181920',
    surface2: '#1e1f27',
    ink: '#f1f1f5',
    ink2: '#b9bac6',
    muted: '#8c8e9d',
    line: '#292b35',
    accent: '#a79bff',
    accentInk: '#1a1630',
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
