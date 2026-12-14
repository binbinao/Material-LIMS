import { screen, waitFor } from '@testing-library/react';
import { getRequests } from '@/services/requestService';
import { renderWithProviders } from '@/tests/helpers/render';
import RequestKanban from '../index';

describe('RequestKanban', () => {
  beforeEach(() => {
    (getRequests as jest.Mock).mockResolvedValue({ code: 200, data: { records: [], total: 0 } });
  });

  it('renders without buttons (kanban cards are not clickable)', () => {
    const { container } = renderWithProviders(<RequestKanban />);
    expect(container.querySelectorAll('button').length).toBe(0);
  });

  it('shows localized request status on both the column and its cards', async () => {
    (getRequests as jest.Mock).mockResolvedValue({
      code: 200,
      data: {
        records: [{ id: 'req-002', requestNo: 'REQ-2026-0002', status: 'SAMPLING' }],
        total: 1,
      },
    });

    renderWithProviders(<RequestKanban />);

    await waitFor(() => expect(screen.getAllByText('Sampling').length).toBeGreaterThanOrEqual(2));
    expect(screen.queryByText('SAMPLING')).not.toBeInTheDocument();
  });
});
