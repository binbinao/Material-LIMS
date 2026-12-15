import React from 'react';
import { screen, waitFor } from '@testing-library/react';
import enUS from '@/locales/en-US';
import zhCN from '@/locales/zh-CN';
import { getRequests } from '@/services/requestService';
import { renderWithProviders } from '@/tests/helpers/render';
import RequestList from '../index';

let mockLocale = 'en-US';
let mockMessages: Record<string, string> = enUS as Record<string, string>;

jest.mock('@umijs/max', () => ({
  history: { push: jest.fn() },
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

function columnHeaders() {
  return Array.from(document.querySelectorAll('th')).map((cell) => cell.textContent?.trim() ?? '');
}

describe('RequestList column headers locale switching', () => {
  beforeEach(() => {
    jest.clearAllMocks();
    (getRequests as jest.Mock).mockResolvedValue({ code: 200, data: { records: [], total: 0 } });
  });

  it('中文环境下委托列表列名全部本地化', async () => {
    useLocale('zh-CN');
    renderWithProviders(<RequestList />);

    await waitFor(() =>
      expect(columnHeaders()).toEqual(
        expect.arrayContaining([
          '委托编号',
          '品牌',
          '部件号',
          '部件名称',
          '优先级',
          '状态',
          '到期日',
          '总费用',
          '创建时间',
        ]),
      ),
    );
  });

  it('英文环境下委托列表列名保持英文', async () => {
    useLocale('en-US');
    renderWithProviders(<RequestList />);

    await waitFor(() =>
      expect(columnHeaders()).toEqual(
        expect.arrayContaining([
          'Request No',
          'Brand',
          'Part Number',
          'Part Name',
          'Priority',
          'Status',
          'Due Date',
          'Total Cost',
          'Created',
        ]),
      ),
    );
    expect(screen.getByRole('button', { name: /Create/i })).toBeInTheDocument();
  });
});
