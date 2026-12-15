import fs from 'fs';
import path from 'path';
import React from 'react';
import { render, screen } from '@testing-library/react';
import { rootContainer } from '@/app';

/**
 * 线上 rootContainer 把 AppThemeProvider 放在最外层，早于 Umi 的 IntlProvider。
 * 这里不额外 mock useIntl：若 Provider 读取 IntlContext，源码契约检查与下方
 * 无 IntlProvider 的渲染会直接暴露问题（react-intl 在 context 缺失时会抛错）。
 */
describe('AppThemeProvider 与 rootContainer 组合', () => {
  it('源码不调用 useIntl，也不导入 antd locale', () => {
    const source = fs.readFileSync(path.resolve(__dirname, '../AppThemeProvider.tsx'), 'utf8');

    expect(source).not.toMatch(/\buseIntl\b/);
    expect(source).not.toMatch(/antd\/locale/);
  });

  it('在没有 IntlProvider 的情况下渲染 rootContainer 不抛错', () => {
    expect(() =>
      render(rootContainer(<div data-testid="nested-content">nested content</div>)),
    ).not.toThrow();

    expect(screen.getByTestId('nested-content')).toHaveTextContent('nested content');
  });
});
