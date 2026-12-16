import { screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { useParams } from '@umijs/max';
import {
  getReport,
  getReportCapabilities,
  getReportEditUrl,
  submitReport,
} from '@/services/commands/report';
import { renderWithProviders } from '@/tests/helpers/render';
import ReportDetail from '../index';

const EDIT_URL = 'https://editor.example.test/report-1';

const capability = (
  overrides: Partial<API.ReportCapability> = {},
): API.ReportCapability => ({
  allowedActions: [],
  reasons: {},
  editCapability: { enabled: false, editUrl: null },
  ...overrides,
});

describe('ReportDetail renders Report capability', () => {
  beforeEach(() => {
    jest.clearAllMocks();
    (useParams as jest.Mock).mockReturnValue({ id: 'rpt-1' });
    // Status, author and current user would give a different answer from the
    // capability below; the page must not recompute any of those rules.
    (getReport as jest.Mock).mockResolvedValue({
      id: 'rpt-1',
      requestId: 'req-001',
      versionNumber: 'V1.0',
      status: 'IN_REVIEW',
      authorId: 'engineer-1',
    });
    (getReportCapabilities as jest.Mock).mockResolvedValue(capability());
    (submitReport as jest.Mock).mockResolvedValue(undefined);
  });

  it('renders allowed actions and unavailable-action reasons from one result', async () => {
    const user = userEvent.setup();
    (getReportCapabilities as jest.Mock).mockResolvedValue(capability({
      allowedActions: ['SUBMIT'],
      reasons: { APPROVE: 'FOUR_EYES' },
      editCapability: { enabled: true, editUrl: EDIT_URL },
    }));

    renderWithProviders(<ReportDetail />);

    await waitFor(() => expect(screen.getByRole('button', { name: 'Submit' })).toBeInTheDocument());
    expect(screen.queryByRole('button', { name: 'Confirm' })).not.toBeInTheDocument();
    expect(screen.getByText(/author cannot review/i)).toBeInTheDocument();

    await user.click(screen.getByRole('button', { name: 'Submit' }));
    await waitFor(() => expect(submitReport).toHaveBeenCalledWith('rpt-1'));
  });

  it('opens the online edit entry supplied by the capability, with no second fetch', async () => {
    const user = userEvent.setup();
    const openSpy = jest.spyOn(window, 'open').mockImplementation(() => null);
    (getReportCapabilities as jest.Mock).mockResolvedValue(capability({
      editCapability: { enabled: true, editUrl: EDIT_URL },
    }));

    renderWithProviders(<ReportDetail />);

    const editButton = await screen.findByRole('button', { name: 'Edit' });
    await waitFor(() => expect(editButton).toBeEnabled());
    await user.click(editButton);

    expect(openSpy).toHaveBeenCalledWith(EDIT_URL, '_blank');
    expect(getReportEditUrl).not.toHaveBeenCalled();
    openSpy.mockRestore();
  });

  it('disables online edit when Publication reports no edit entry', async () => {
    (getReportCapabilities as jest.Mock).mockResolvedValue(capability({
      allowedActions: ['SUBMIT'],
      editCapability: { enabled: false, editUrl: null },
    }));

    renderWithProviders(<ReportDetail />);

    const editButton = await screen.findByRole('button', { name: 'Edit' });
    expect(editButton).toBeDisabled();
    expect(editButton).toHaveAttribute('title', expect.stringMatching(/SharePoint/i));
  });
});
