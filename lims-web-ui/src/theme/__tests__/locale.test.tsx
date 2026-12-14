import React from 'react';
import { screen } from '@testing-library/react';
import { Empty as AntEmpty } from 'antd';
import { renderWithProviders } from '@/tests/helpers/render';

let mockLocale = 'en-US';

jest.mock('@umijs/max', () => ({
  useIntl: () => ({
    locale: mockLocale,
    formatMessage: ({ id, defaultMessage }: { id: string; defaultMessage?: string }) =>
      defaultMessage ?? id,
  }),
}));

describe('空状态文案随 locale 切换', () => {
  it('中文环境下 antd 空状态默认文案为中文', () => {
    mockLocale = 'zh-CN';
    renderWithProviders(<AntEmpty image={AntEmpty.PRESENTED_IMAGE_SIMPLE} />);

    expect(screen.getAllByText('暂无数据').length).toBeGreaterThan(0);
  });

  it('英文环境下 antd 空状态默认文案为英文', () => {
    mockLocale = 'en-US';
    renderWithProviders(<AntEmpty image={AntEmpty.PRESENTED_IMAGE_SIMPLE} />);

    expect(screen.getAllByText('No data').length).toBeGreaterThan(0);
  });
});
