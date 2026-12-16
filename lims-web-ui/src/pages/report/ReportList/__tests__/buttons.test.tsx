import { screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { listReports } from '@/services/commands/report';
import { mockHistory } from '@/tests/setup';
import { renderWithProviders } from '@/tests/helpers/render';
import ReportList from '../index';

describe('ReportList links', () => {
  beforeEach(() => {
    (listReports as jest.Mock).mockResolvedValue({
      records: [{ id: 'rep-001', requestId: 'req-001', status: 'DRAFT', versionNumber: 'V1.0' }],
      total: 1,
    });
  });

  it('report id link navigates to detail', async () => {
    const user = userEvent.setup();
    renderWithProviders(<ReportList />);
    await waitFor(() => expect(screen.getByText('rep-001...')).toBeInTheDocument());
    await user.click(screen.getByText('rep-001...'));
    expect(mockHistory.push).toHaveBeenCalledWith('/report/rep-001');
  });

  it('shows localized report status instead of the raw enum', async () => {
    renderWithProviders(<ReportList />);

    await waitFor(() => expect(screen.getAllByText('Draft').length).toBeGreaterThan(0));
    expect(screen.queryByText('DRAFT')).not.toBeInTheDocument();
  });
});
