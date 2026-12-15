import React from 'react';
import { render, screen } from '@testing-library/react';
import { Empty as AntEmpty } from 'antd';
import { AppThemeProvider } from '../AppThemeProvider';

/**
 * antd locale 由 Umi 的 locale 插件在 rootContainer 内层注入；
 * 共享测试 Provider 只负责 Design Token 与 App.useApp()，不再模拟 locale 注入。
 */
describe('antd locale 归属', () => {
  it('AppThemeProvider 不注入 antd locale，空状态使用 antd 默认文案', () => {
    render(
      <AppThemeProvider>
        <AntEmpty image={AntEmpty.PRESENTED_IMAGE_SIMPLE} />
      </AppThemeProvider>,
    );

    expect(screen.getAllByText('No data').length).toBeGreaterThan(0);
    expect(screen.queryByText('暂无数据')).not.toBeInTheDocument();
  });
});
