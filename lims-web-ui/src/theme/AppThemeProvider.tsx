import { App, ConfigProvider } from 'antd';
import enUSLocale from 'antd/locale/en_US';
import zhCNLocale from 'antd/locale/zh_CN';
import { useIntl } from '@umijs/max';
import React from 'react';
import { antdTheme } from './index';

/**
 * 应用与组件测试共用的主题 Provider：
 * ConfigProvider 注入全局 Design Token 与 antd locale，App 提供 message/modal/notification。
 * 共用同一个 Provider 保证测试环境与线上主题始终一致。
 */
export function AppThemeProvider({ children }: { children: React.ReactNode }) {
  const intl = useIntl?.();
  const antdLocale = intl?.locale === 'zh-CN' ? zhCNLocale : enUSLocale;

  return (
    <ConfigProvider locale={antdLocale} theme={antdTheme}>
      <App style={{ height: '100%' }}>{children}</App>
    </ConfigProvider>
  );
}
