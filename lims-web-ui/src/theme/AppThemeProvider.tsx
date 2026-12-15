import { App, ConfigProvider } from 'antd';
import React from 'react';
import { antdTheme } from './index';

/**
 * 应用与组件测试共用的主题 Provider：
 * ConfigProvider 只注入全局 Design Token，App 提供 message/modal/notification。
 *
 * antd locale 由 Umi 的 locale 插件（开启 `antd: {}` 后自带的 ConfigProvider）
 * 在 rootContainer 内层注入。此 Provider 位于 rootContainer 最外层，不能读取
 * 内层 IntlContext，因此这个最外层 Provider 不读取 locale，也不设置 locale。
 */
export function AppThemeProvider({ children }: { children: React.ReactNode }) {
  return (
    <ConfigProvider theme={antdTheme}>
      <App style={{ height: '100%' }}>{children}</App>
    </ConfigProvider>
  );
}
