import { screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { listReports, listReportRevisions } from '@/services/commands/report';
import { renderWithProviders } from '@/tests/helpers/render';
import ReportList from '../ReportList';
import ReportRevisions from '../ReportRevisions';

const reportFixture = (id: string, status: string, versionNumber: string) => ({
  id,
  requestId: 'req-001',
  versionNumber,
  status,
  authorId: 'engineer-1',
  createdAt: '2026-01-01T00:00:00Z',
});

describe('Report status options exclude ARCHIVED', () => {
  beforeEach(() => {
    jest.clearAllMocks();
    (listReports as jest.Mock).mockResolvedValue({
      records: [reportFixture('rep-001', 'DRAFT', 'V1.0')],
      total: 1,
    });
    (listReportRevisions as jest.Mock).mockResolvedValue([
      reportFixture('rep-001', 'DRAFT', 'V1.0'),
      reportFixture('rep-002', 'IN_REVIEW', 'V1.1'),
      reportFixture('rep-003', 'APPROVED', 'V1.2'),
      reportFixture('rep-004', 'REVISING', 'V2.0'),
    ]);
  });

  it('ReportList status filter offers only supported statuses', async () => {
    const user = userEvent.setup();
    renderWithProviders(<ReportList />);

    await waitFor(() => expect(screen.getByText('rep-001...')).toBeInTheDocument());

    // UI design final leaves antd locale to Umi; under Jest the collapse
    // toggle may use the zh-CN label, so accept either locale.
    await user.click(screen.queryByText('Expand') ?? screen.getByText('展开'));

    const statusFilter = screen.getByRole('combobox', { name: 'Status' });
    await user.click(statusFilter);
    const dropdown = await waitFor(() => {
      const element = document.querySelector('.ant-select-dropdown:not(.ant-select-dropdown-hidden)');
      expect(element).not.toBeNull();
      return element as HTMLElement;
    });
    const options = Array.from(dropdown.querySelectorAll('.ant-select-item-option'))
      .map((option) => option.textContent?.trim() ?? '');

    expect(options).toEqual(['Draft', 'In Review', 'Approved', 'Revising']);
    expect(options).not.toContain('Archived');
    expect(options).not.toContain('ARCHIVED');
  });

  it('ReportRevisions renders only supported statuses', async () => {
    renderWithProviders(<ReportRevisions />);

    await waitFor(() => expect(screen.getByText('V1.0')).toBeInTheDocument());

    const statusCells = ['V1.0', 'V1.1', 'V1.2', 'V2.0'].map((version) => {
      const row = screen.getByText(version).closest('tr');
      expect(row).not.toBeNull();
      return within(row as HTMLElement).getAllByRole('cell')[1].textContent;
    });

    expect(statusCells).toEqual(['Draft', 'In Review', 'Approved', 'Revising']);
    expect(screen.queryByText('Archived')).not.toBeInTheDocument();
    expect(screen.queryByText('ARCHIVED')).not.toBeInTheDocument();
  });
});
