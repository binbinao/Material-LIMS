import { App, ConfigProvider } from 'antd';
import React from 'react';
import { antdTheme } from './index';

/**
 * 应用与组件测试共用的主题 Provider：
 * ConfigProvider 注入全局 Design Token，App 提供 message/modal/notification。
 * 共用同一个 Provider 保证测试环境与线上主题始终一致。
 */
export function AppThemeProvider({ children }: { children: React.ReactNode }) {
  return (
    <ConfigProvider theme={antdTheme}>
      <App style={{ height: '100%' }}>{children}</App>
    </ConfigProvider>
  );
}
