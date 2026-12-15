import React from 'react';
import { screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import enUS from '@/locales/en-US';
import zhCN from '@/locales/zh-CN';
import { renderWithProviders } from '@/tests/helpers/render';
import UserMenu from '../index';

jest.mock('../../../utils/auth', () => ({
  logout: jest.fn(),
}));

let mockLocale = 'en-US';
let mockMessages: Record<string, string> = enUS as Record<string, string>;

jest.mock('@umijs/max', () => ({
  useIntl: () => ({
    locale: mockLocale,
    formatMessage: ({ id, defaultMessage }: { id: string; defaultMessage?: string }) =>
      mockMessages[id] ?? defaultMessage ?? id,
  }),
}));

function useLocale(locale: 'en-US' | 'zh-CN') {
  mockLocale = locale;
  mockMessages = (locale === 'zh-CN' ? zhCN : enUS) as Record<string, string>;
}

describe('<UserMenu /> locale switching', () => {
  beforeEach(() => {
    useLocale('en-US');
  });

  it('用户切换为中文后，下拉菜单显示本地化的退出文案', async () => {
    const user = userEvent.setup();
    useLocale('zh-CN');
    renderWithProviders(<UserMenu initialState={{ currentUser: { displayName: '张三' } }} />);

    await user.click(screen.getByRole('button', { name: /张三/ }));

    expect(await screen.findByText('退出登录')).toBeInTheDocument();
  });

  it('用户切换为中文后，未登录态显示本地化的访客与未知用户文案', async () => {
    const user = userEvent.setup();
    useLocale('zh-CN');
    renderWithProviders(<UserMenu />);

    expect(screen.getByRole('button', { name: /访客/ })).toBeInTheDocument();
    await user.click(screen.getByRole('button', { name: /访客/ }));

    expect(await screen.findByText('未知用户')).toBeInTheDocument();
  });

  it('切换回英文后，用户菜单恢复英文文案', async () => {
    const user = userEvent.setup();
    useLocale('zh-CN');
    const { unmount } = renderWithProviders(<UserMenu />);
    unmount();

    useLocale('en-US');
    renderWithProviders(<UserMenu />);

    expect(screen.getByRole('button', { name: /Guest/ })).toBeInTheDocument();
    await user.click(screen.getByRole('button', { name: /Guest/ }));
    expect(await screen.findByText('Unknown')).toBeInTheDocument();
    expect(screen.getByText('Logout')).toBeInTheDocument();
  });
});
