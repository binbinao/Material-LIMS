import { screen } from '@testing-library/react';
import { theme } from 'antd';
import React from 'react';
import { renderWithProviders } from '@/tests/helpers/render';
import { designTokens } from '@/theme';

/** 把组件实际生效的主题 token 暴露为可见文案，以便从外部观察主题注入。 */
function ThemeProbe() {
  const { token } = theme.useToken();
  return (
    <dl>
      <dd data-testid="primary">{token.colorPrimary}</dd>
      <dd data-testid="secondary">{token.colorInfo}</dd>
      <dd data-testid="accent">{token.colorWarning}</dd>
      <dd data-testid="background">{token.colorBgLayout}</dd>
      <dd data-testid="text-secondary">{token.colorTextSecondary}</dd>
      <dd data-testid="border">{token.colorBorder}</dd>
      <dd data-testid="destructive">{token.colorError}</dd>
      <dd data-testid="radius">{token.borderRadius}</dd>
      <dd data-testid="font-size">{token.fontSize}</dd>
      <dd data-testid="font-family">{token.fontFamily}</dd>
      <dd data-testid="padding">{token.padding}</dd>
    </dl>
  );
}

/** antd 会把色值规范化为小写；期望值来自 token 定义而非硬编码 hex。 */
function expectColorToken(testId: string, expectedFromToken: string) {
  expect(screen.getByTestId(testId).textContent?.toLowerCase()).toBe(
    expectedFromToken.toLowerCase(),
  );
}

describe('全局 Design Token 注入', () => {
  it('经共享 render helper 渲染的组件获得全局主色 token', () => {
    renderWithProviders(<ThemeProbe />);

    expectColorToken('primary', designTokens.color.primary);
  });

  it('经共享 render helper 渲染的组件获得全部语义色 token', () => {
    renderWithProviders(<ThemeProbe />);

    const colorCases: Array<[string, string]> = [
      ['secondary', designTokens.color.secondary],
      ['accent', designTokens.color.accent],
      ['background', designTokens.color.background],
      ['text-secondary', designTokens.color.textSecondary],
      ['border', designTokens.color.border],
      ['destructive', designTokens.color.destructive],
    ];
    colorCases.forEach(([testId, expected]) => {
      expectColorToken(testId, expected);
    });
  });

  it('经共享 render helper 渲染的组件获得间距、圆角与字体 token', () => {
    renderWithProviders(<ThemeProbe />);

    expect(screen.getByTestId('padding')).toHaveTextContent(String(designTokens.spacing.md));
    expect(screen.getByTestId('radius')).toHaveTextContent(String(designTokens.borderRadius.md));
    expect(screen.getByTestId('font-size')).toHaveTextContent(String(designTokens.font.sizeBase));
    expect(screen.getByTestId('font-family')).toHaveTextContent(designTokens.font.family);
  });
});
