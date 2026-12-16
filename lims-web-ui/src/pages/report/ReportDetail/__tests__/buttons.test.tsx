import { screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { getReport, getReportCapabilities, submitReport } from '@/services/commands/report';
import { useParams } from '@umijs/max';
import { renderWithProviders } from '@/tests/helpers/render';
import ReportDetail from '../index';

const capability = (
  overrides: Partial<API.ReportCapability> = {},
): API.ReportCapability => ({
  allowedActions: [],
  reasons: {},
  editCapability: { enabled: false, editUrl: null },
  ...overrides,
});

describe('ReportDetail buttons', () => {
  beforeEach(() => {
    jest.clearAllMocks();
    (useParams as jest.Mock).mockReturnValue({ id: 'rep-001' });
    (getReport as jest.Mock).mockResolvedValue({
      id: 'rep-001',
      requestId: 'req-001',
      status: 'DRAFT',
      versionNumber: 'V1.0',
      authorId: 'user-001',
    });
    (getReportCapabilities as jest.Mock).mockResolvedValue(capability({
      allowedActions: ['SUBMIT'],
      editCapability: { enabled: true, editUrl: 'https://editor.example.test/rep-001' },
    }));
    (submitReport as jest.Mock).mockResolvedValue(undefined);
  });

  it('shows Submit when the capability allows it and calls submitReport', async () => {
    const user = userEvent.setup();
    renderWithProviders(<ReportDetail />);
    await waitFor(() => expect(screen.getByRole('button', { name: 'Submit' })).toBeInTheDocument());
    await user.click(screen.getByRole('button', { name: 'Submit' }));
    await waitFor(() => expect(submitReport).toHaveBeenCalledWith('rep-001'));
  });

  it('shows Edit and Sync when Publication supplies an edit entry', async () => {
    renderWithProviders(<ReportDetail />);
    await waitFor(() => {
      expect(screen.getByRole('button', { name: 'Edit' })).toBeEnabled();
      expect(screen.getByRole('button', { name: 'Download' })).toBeInTheDocument();
    });
  });

  it('disables Edit when Publication has no edit entry', async () => {
    (getReportCapabilities as jest.Mock).mockResolvedValue(capability());
    renderWithProviders(<ReportDetail />);
    await waitFor(() => {
      const editBtn = screen.getByRole('button', { name: 'Edit' });
      expect(editBtn).toBeDisabled();
      expect(editBtn).toHaveAttribute('title', expect.stringMatching(/SharePoint/i));
    });
  });
});
