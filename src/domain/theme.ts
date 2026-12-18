import { ACCENT_PRESETS, AccentPreset, ThemeMode } from './models';

interface Rgb {
  r: number;
  g: number;
  b: number;
}

export function argbToHex(argb: number): string {
  const rgb = argb & 0xffffff;
  return `#${rgb.toString(16).padStart(6, '0')}`;
}

export function hexToRgb(hex: string): Rgb {
  const clean = hex.replace('#', '').trim();
  const full = clean.length === 3 ? clean.split('').map((c) => c + c).join('') : clean.padStart(6, '0');
  const num = parseInt(full.slice(0, 6), 16);
  return {
    r: (num >> 16) & 255,
    g: (num >> 8) & 255,
    b: num & 255,
  };
}

export function rgbToHex({ r, g, b }: Rgb): string {
  const clamp = (v: number) => Math.max(0, Math.min(255, Math.round(v)));
  return `#${[clamp(r), clamp(g), clamp(b)].map((v) => v.toString(16).padStart(2, '0')).join('')}`;
}

export function rgba(hex: string, alpha: number): string {
  const { r, g, b } = hexToRgb(hex);
  return `rgba(${r}, ${g}, ${b}, ${alpha})`;
}

export function lerpHex(a: string, b: string, t: number): string {
  const ca = hexToRgb(a);
  const cb = hexToRgb(b);
  return rgbToHex({
    r: ca.r + (cb.r - ca.r) * t,
    g: ca.g + (cb.g - ca.g) * t,
    b: ca.b + (cb.b - ca.b) * t,
  });
}

export function relativeLuminance(hex: string): number {
  const { r, g, b } = hexToRgb(hex);
  const toLinear = (c: number) => {
    const s = c / 255;
    return s <= 0.03928 ? s / 12.92 : Math.pow((s + 0.055) / 1.055, 2.4);
  };
  return 0.2126 * toLinear(r) + 0.7152 * toLinear(g) + 0.0722 * toLinear(b);
}

export function contrastingForeground(hex: string): string {
  return relativeLuminance(hex) > 0.48 ? '#0D111A' : '#FFFFFF';
}

export function readableOnSurface(argbOrHex: number | string, isDark: boolean): string {
  const hex = typeof argbOrHex === 'number' ? argbToHex(argbOrHex) : argbOrHex;
  const lum = relativeLuminance(hex);
  if (isDark) {
    return lum < 0.46 ? lerpHex(hex, '#FFFFFF', 0.56) : hex;
  }
  return lum > 0.44 ? lerpHex(hex, '#000000', 0.44) : hex;
}

export function resolveIsDark(mode: ThemeMode, systemDark: boolean): boolean {
  if (mode === ThemeMode.SYSTEM) return systemDark;
  if (mode === ThemeMode.LIGHT) return false;
  return true;
}

export function applyThemeTokens(preset: AccentPreset, isDark: boolean, isAmoled: boolean): void {
  const meta = ACCENT_PRESETS.find((p) => p.value === preset) ?? ACCENT_PRESETS[0];
  const root = document.documentElement;
  root.classList.toggle('dark', isDark);

  const vars: Record<string, string> = {};

  if (!isDark) {
    const primary = meta.primaryHex;
    const secondary = meta.secondaryHex;
    const tertiary = '#00897B';
    vars['--c-primary'] = primary;
    vars['--c-on-primary'] = contrastingForeground(primary);
    vars['--c-primary-container'] = lerpHex('#FFFFFF', primary, 0.16);
    vars['--c-on-primary-container'] = lerpHex(primary, '#000000', 0.56);
    vars['--c-secondary'] = secondary;
    vars['--c-on-secondary'] = contrastingForeground(secondary);
    vars['--c-secondary-container'] = lerpHex('#FFFFFF', secondary, 0.16);
    vars['--c-on-secondary-container'] = lerpHex(secondary, '#000000', 0.56);
    vars['--c-tertiary'] = tertiary;
    vars['--c-on-tertiary'] = contrastingForeground(tertiary);
    vars['--c-tertiary-container'] = lerpHex('#FFFFFF', tertiary, 0.16);
    vars['--c-on-tertiary-container'] = lerpHex(tertiary, '#000000', 0.56);
    vars['--c-background'] = '#F6F8FC';
    vars['--c-on-background'] = '#10131C';
    vars['--c-surface'] = '#FFFFFF';
    vars['--c-on-surface'] = '#10131C';
    vars['--c-surface-variant'] = '#EAEEF6';
    vars['--c-on-surface-variant'] = '#3E4659';
    vars['--c-surface-lowest'] = '#FFFFFF';
    vars['--c-surface-low'] = '#F3F6FB';
    vars['--c-surface-container'] = '#ECEFF7';
    vars['--c-surface-high'] = '#E4E8F2';
    vars['--c-surface-highest'] = '#DCE1EE';
    vars['--c-outline'] = '#CBD2E0';
    vars['--c-outline-variant'] = '#DFE4EE';
    vars['--c-error'] = '#D32F2F';
    vars['--c-on-error'] = '#FFFFFF';
    vars['--c-error-container'] = '#FFDAD6';
    vars['--c-on-error-container'] = '#410002';
    vars['--c-orb-1'] = rgba(primary, 0.14);
    vars['--c-orb-2'] = rgba(secondary, 0.11);
    vars['--c-orb-3'] = rgba(tertiary, 0.09);
  } else {
    const basePrimary = meta.primaryHex;
    const primary = lerpHex(basePrimary, '#FFFFFF', 0.48);
    const baseSecondary = meta.secondaryHex;
    const secondary = lerpHex(baseSecondary, '#FFFFFF', 0.40);
    const tertiary = '#4DB6AC';
    const surfaceBase = isAmoled ? '#0A0C12' : '#141923';
    vars['--c-primary'] = primary;
    vars['--c-on-primary'] = '#091022';
    vars['--c-primary-container'] = lerpHex(surfaceBase, basePrimary, 0.42);
    vars['--c-on-primary-container'] = lerpHex(basePrimary, '#FFFFFF', 0.86);
    vars['--c-secondary'] = secondary;
    vars['--c-on-secondary'] = '#1E0B05';
    vars['--c-secondary-container'] = lerpHex(surfaceBase, baseSecondary, 0.34);
    vars['--c-on-secondary-container'] = lerpHex(baseSecondary, '#FFFFFF', 0.86);
    vars['--c-tertiary'] = tertiary;
    vars['--c-on-tertiary'] = '#00201C';
    vars['--c-tertiary-container'] = lerpHex(surfaceBase, tertiary, 0.28);
    vars['--c-on-tertiary-container'] = '#D9FBF7';
    vars['--c-background'] = isAmoled ? '#000000' : '#0D1118';
    vars['--c-on-background'] = '#F4F6FC';
    vars['--c-surface'] = surfaceBase;
    vars['--c-on-surface'] = '#F4F6FC';
    vars['--c-surface-variant'] = isAmoled ? '#151923' : '#202635';
    vars['--c-on-surface-variant'] = '#C5CEE3';
    vars['--c-surface-lowest'] = isAmoled ? '#000000' : '#0A0D13';
    vars['--c-surface-low'] = surfaceBase;
    vars['--c-surface-container'] = isAmoled ? '#11151E' : '#1A202D';
    vars['--c-surface-high'] = isAmoled ? '#1B202C' : '#232A3A';
    vars['--c-surface-highest'] = isAmoled ? '#222838' : '#2B3347';
    vars['--c-outline'] = '#424C63';
    vars['--c-outline-variant'] = isAmoled ? '#283042' : '#272E3F';
    vars['--c-error'] = '#FF6B6B';
    vars['--c-on-error'] = '#2B0001';
    vars['--c-error-container'] = '#5C1518';
    vars['--c-on-error-container'] = '#FFDAD6';
    vars['--c-orb-1'] = rgba(primary, isAmoled ? 0.08 : 0.14);
    vars['--c-orb-2'] = isAmoled ? 'transparent' : rgba(secondary, 0.11);
    vars['--c-orb-3'] = isAmoled ? 'transparent' : rgba(tertiary, 0.09);
  }

  for (const [k, v] of Object.entries(vars)) {
    root.style.setProperty(k, v);
  }
}
