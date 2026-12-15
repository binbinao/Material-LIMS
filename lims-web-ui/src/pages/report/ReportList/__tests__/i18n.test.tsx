import React from 'react';
import { screen, waitFor } from '@testing-library/react';
import enUS from '@/locales/en-US';
import zhCN from '@/locales/zh-CN';
import { getReports } from '@/services/requestService';
import { renderWithProviders } from '@/tests/helpers/render';
import ReportList from '../index';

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

describe('ReportList column headers locale switching', () => {
  beforeEach(() => {
    jest.clearAllMocks();
    (getReports as jest.Mock).mockResolvedValue({
      code: 200,
      data: {
        records: [{ id: 'rep-001', requestId: 'req-001', status: 'DRAFT', versionNumber: 'V1.0' }],
        total: 1,
      },
    });
  });

  it('中文环境下报告列表列名全部本地化', async () => {
    useLocale('zh-CN');
    renderWithProviders(<ReportList />);

    await waitFor(() =>
      expect(columnHeaders()).toEqual(
        expect.arrayContaining([
          '报告编号',
          '委托编号',
          '版本',
          '作者',
          '状态',
          '提交时间',
          '批准时间',
          '创建时间',
          '下载',
        ]),
      ),
    );
  });

  it('英文环境下报告列表列名保持英文', async () => {
    useLocale('en-US');
    renderWithProviders(<ReportList />);

    await waitFor(() =>
      expect(columnHeaders()).toEqual(
        expect.arrayContaining([
          'Report ID',
          'Request ID',
          'Version',
          'Author',
          'Status',
          'Submitted',
          'Approved',
          'Created',
          'Download',
        ]),
      ),
    );
    await waitFor(() =>
      expect(screen.getByRole('link', { name: 'Word' })).toBeInTheDocument(),
    );
  });
});
