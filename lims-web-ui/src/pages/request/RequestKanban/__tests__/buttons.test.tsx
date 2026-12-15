import { screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { getRequests } from '@/services/requestService';
import { mockHistory } from '@/tests/setup';
import { renderWithProviders } from '@/tests/helpers/render';
import RequestKanban from '../index';

describe('RequestKanban', () => {
  const request = {
    id: 'req-002',
    requestNo: 'REQ-2026-0002',
    partName: 'Brake Disc',
    status: 'SAMPLING',
    priority: 'HIGH',
  };

  beforeEach(() => {
    jest.clearAllMocks();
    (getRequests as jest.Mock).mockResolvedValue({ code: 200, data: { records: [], total: 0 } });
  });

  it('shows localized request status on both the column and its cards', async () => {
    (getRequests as jest.Mock).mockResolvedValue({
      code: 200,
      data: { records: [request], total: 1 },
    });

    renderWithProviders(<RequestKanban />);

    await waitFor(() => expect(screen.getAllByText('Sampling').length).toBeGreaterThanOrEqual(2));
    expect(screen.queryByText('SAMPLING')).not.toBeInTheDocument();
  });

  it('supports focusing a kanban card with Tab and activating it with Enter', async () => {
    const user = userEvent.setup();
    (getRequests as jest.Mock).mockResolvedValue({ code: 200, data: { records: [request], total: 1 } });
    renderWithProviders(<RequestKanban />);
    const card = await screen.findByRole('button', { name: `${request.requestNo} - ${request.partName}` });

    // 横向滚动区域本身是可聚焦的 a11y 契约：第一次 Tab 必须落到 region，
    // 第二次 Tab 才进入卡片，随后可用 Enter 激活。
    const scrollRegion = screen.getByRole('region', { name: /Scroll horizontally to view all statuses/i });
    await user.tab();
    expect(scrollRegion).toHaveFocus();

    await user.tab();
    expect(card).toHaveFocus();

    await user.keyboard('{Enter}');
    expect(mockHistory.push).toHaveBeenCalledWith(`/request/${request.id}`);
  });

  it('activates a focused kanban card with Space', async () => {
    const user = userEvent.setup();
    (getRequests as jest.Mock).mockResolvedValue({ code: 200, data: { records: [request], total: 1 } });
    renderWithProviders(<RequestKanban />);
    const card = await screen.findByRole('button', { name: `${request.requestNo} - ${request.partName}` });

    card.focus();
    await user.keyboard(' ');
    expect(mockHistory.push).toHaveBeenCalledWith(`/request/${request.id}`);
  });

  it('tells users the board scrolls horizontally', async () => {
    renderWithProviders(<RequestKanban />);

    expect(await screen.findByText(/Scroll horizontally to view all statuses/i)).toBeInTheDocument();
  });

  it('guides the user to create a request when the board is empty', async () => {
    renderWithProviders(<RequestKanban />);

    expect(await screen.findByText(/No requests yet/i)).toBeInTheDocument();
    expect(screen.getByRole('link', { name: /Create Request/i })).toBeInTheDocument();
  });

  it('shows a loading indicator while requests are loading', () => {
    (getRequests as jest.Mock).mockReturnValue(new Promise(() => {}));

    renderWithProviders(<RequestKanban />);

    expect(screen.getAllByRole('status', { name: 'Loading...' }).length).toBeGreaterThan(0);
  });
});
