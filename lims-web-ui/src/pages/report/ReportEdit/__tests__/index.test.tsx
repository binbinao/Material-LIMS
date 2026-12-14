import React from 'react';
import { render, screen } from '@testing-library/react';
import { useParams } from '@umijs/max';
import { useRequest } from 'ahooks';
import { getReportEditUrl } from '@/services/commands/report';
import ReportEdit from '../index';

jest.mock('@umijs/max', () => ({
  PageContainer: ({ children }: { children?: React.ReactNode }) => <div>{children}</div>,
  useParams: jest.fn(),
  history: { push: jest.fn() },
  useIntl: () => ({ formatMessage: ({ id }: { id: string }) => id }),
  useAccess: () => ({}),
  App: { useApp: () => ({ message: { error: jest.fn() }, modal: { confirm: jest.fn() } }) },
}));
jest.mock('ahooks', () => ({
  useRequest: jest.fn(),
}));
jest.mock('@/services/commands/report', () => ({
  getReportCapabilities: jest.fn(),
  getReportEditUrl: jest.fn(),
  getReport: jest.fn(),
}));

type MockFn = jest.Mock;

const capability = (
  editCapability: API.ReportCapability['editCapability'],
): API.ReportCapability => ({
  allowedActions: [],
  reasons: {},
  editCapability,
});

describe('<ReportEdit />', () => {
  beforeEach(() => jest.clearAllMocks());

  it('renders empty-state when Publication supplies no edit entry', () => {
    (useParams as unknown as MockFn).mockReturnValue({ id: 'rpt-1' });
    (useRequest as unknown as MockFn)
      .mockReturnValueOnce({ data: {} })                                   // getReport
      .mockReturnValueOnce({ data: capability({ enabled: false, editUrl: null }), loading: false });
    render(<ReportEdit />);
    expect(screen.getByText('report.edit.unavailable')).toBeInTheDocument();
    expect(getReportEditUrl).not.toHaveBeenCalled();
  });

  it('renders iframe from the capability edit URL, with no second fetch', () => {
    (useParams as unknown as MockFn).mockReturnValue({ id: 'rpt-2' });
    const editUrl = 'https://editor.example.test/report-2';
    (useRequest as unknown as MockFn)
      .mockReturnValueOnce({ data: { versionNumber: 'V1.0' } })
      .mockReturnValueOnce({ data: capability({ enabled: true, editUrl }), loading: false });
    render(<ReportEdit />);
    expect(screen.getByTitle('report.edit.title')).toHaveAttribute('src', editUrl);
    expect(getReportEditUrl).not.toHaveBeenCalled();
  });
});
