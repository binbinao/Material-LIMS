import type { ThemeConfig } from 'antd';

/**
 * 全局语义 Design Token —— 颜色、间距、圆角、字体的唯一定义源。
 * 应用根容器与测试 render helper 共用下方 antdTheme，修改这里即可全站生效。
 */
export const designTokens = {
  color: {
    primary: '#1E40AF',
    secondary: '#3B82F6',
    accent: '#D97706',
    background: '#F8FAFC',
    textSecondary: '#475569',
    border: '#DBEAFE',
    destructive: '#DC2626',
  },
  spacing: {
    xxs: 4,
    xs: 8,
    sm: 12,
    md: 16,
    lg: 24,
    xl: 32,
  },
  borderRadius: {
    sm: 4,
    md: 6,
    lg: 8,
    xl: 12,
  },
  shadow: {
    card: '0 8px 24px rgba(0, 0, 0, 0.15)',
  },
  font: {
    family:
      "-apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, 'Helvetica Neue', Arial, sans-serif",
    sizeSm: 12,
    sizeBase: 14,
    sizeLg: 16,
  },
} as const;

/** 由 designTokens 派生的 antd 主题配置；禁止在此硬编码具体色值。 */
export const antdTheme: ThemeConfig = {
  token: {
    // 语义色
    colorPrimary: designTokens.color.primary,
    colorInfo: designTokens.color.secondary,
    colorWarning: designTokens.color.accent,
    colorBgLayout: designTokens.color.background,
    colorTextSecondary: designTokens.color.textSecondary,
    colorBorder: designTokens.color.border,
    colorError: designTokens.color.destructive,
    // 圆角与字体
    borderRadius: designTokens.borderRadius.md,
    fontFamily: designTokens.font.family,
    fontSize: designTokens.font.sizeBase,
    fontSizeSM: designTokens.font.sizeSm,
    fontSizeLG: designTokens.font.sizeLg,
    // 间距（antd 以 padding* 别名 token 承载语义间距）
    paddingXXS: designTokens.spacing.xxs,
    paddingXS: designTokens.spacing.xs,
    paddingSM: designTokens.spacing.sm,
    padding: designTokens.spacing.md,
    paddingLG: designTokens.spacing.lg,
    paddingXL: designTokens.spacing.xl,
    controlHeight: designTokens.spacing.xl,
  },
};
