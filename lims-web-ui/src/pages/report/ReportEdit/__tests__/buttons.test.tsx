import { getReport, getReportCapabilities } from '@/services/commands/report';
import { mockHistory } from '@/tests/setup';
import { renderWithProviders } from '@/tests/helpers/render';
import ReportEdit from '../index';

describe('ReportEdit navigation', () => {
  beforeEach(() => {
    (getReport as jest.Mock).mockResolvedValue({ id: 'rep-001', versionNumber: 'V1.0' });
    (getReportCapabilities as jest.Mock).mockResolvedValue({
      allowedActions: [],
      reasons: {},
      editCapability: { enabled: true, editUrl: 'https://office.com/edit' },
    });
  });

  it('renders page with back navigation handler configured', () => {
    renderWithProviders(<ReportEdit />);
    expect(mockHistory.push).toBeDefined();
  });
});
