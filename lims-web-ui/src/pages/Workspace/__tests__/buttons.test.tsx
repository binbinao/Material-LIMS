import { screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { getMyDashboard } from '@/services/requestService';
import { getMyPendingTasks } from '@/services/commands/request';
import { mockHistory } from '@/tests/setup';
import { renderWithProviders } from '@/tests/helpers/render';
import Workspace from '../index';

describe('Workspace buttons', () => {
  beforeEach(() => {
    jest.clearAllMocks();
    (getMyDashboard as jest.Mock).mockResolvedValue({
      code: 200,
      data: { requestStats: { DRAFT: 1, SUBMITTED: 2 }, pendingTasks: 1, overdue: 0 },
    });
    (getMyPendingTasks as jest.Mock).mockResolvedValue([
      { taskName: 'Review', requestId: 'req-001' },
    ]);
  });

  it('navigates to request list when Draft card clicked', async () => {
    const user = userEvent.setup();
    renderWithProviders(<Workspace />);
    await waitFor(() => expect(screen.getByText('Draft Requests')).toBeInTheDocument());
    await user.click(screen.getByText('Draft Requests').closest('.ant-card')!);
    expect(mockHistory.push).toHaveBeenCalledWith('/request/list');
  });

  it('navigates to kanban when View All clicked', async () => {
    const user = userEvent.setup();
    renderWithProviders(<Workspace />);
    await waitFor(() => expect(screen.getByRole('button', { name: 'View All' })).toBeInTheDocument());
    await user.click(screen.getByRole('button', { name: 'View All' }));
    expect(mockHistory.push).toHaveBeenCalledWith('/request/kanban');
  });

  it('navigates to request detail when View link clicked', async () => {
    const user = userEvent.setup();
    renderWithProviders(<Workspace />);
    await waitFor(() => expect(screen.getByText('View')).toBeInTheDocument());
    await user.click(screen.getByText('View'));
    expect(mockHistory.push).toHaveBeenCalledWith('/request/req-001');
  });

  it('supports focusing a statistics card with Tab and activating it with Enter', async () => {
    const user = userEvent.setup();
    renderWithProviders(<Workspace />);
    const card = await screen.findByRole('button', { name: /Draft Requests/ });

    await user.tab();
    expect(card).toHaveFocus();

    await user.keyboard('{Enter}');
    expect(mockHistory.push).toHaveBeenCalledWith('/request/list');
  });

  it('activates a focused statistics card with Space', async () => {
    const user = userEvent.setup();
    renderWithProviders(<Workspace />);
    const card = await screen.findByRole('button', { name: /Active Requests/ });

    card.focus();
    await user.keyboard(' ');
    expect(mockHistory.push).toHaveBeenCalledWith('/request/kanban');
  });
});

describe('Workspace loading and empty states', () => {
  beforeEach(() => {
    jest.clearAllMocks();
    (getMyPendingTasks as jest.Mock).mockResolvedValue({ code: 200, data: [] });
  });

  it('shows loading indicators instead of zero while dashboard data is loading', () => {
    (getMyDashboard as jest.Mock).mockReturnValue(new Promise(() => {}));

    renderWithProviders(<Workspace />);

    expect(screen.getAllByRole('status', { name: 'Loading...' }).length).toBeGreaterThan(0);
    expect(screen.queryByText('0')).not.toBeInTheDocument();
  });

  it('guides the user to create a request when there is no dashboard data', async () => {
    (getMyDashboard as jest.Mock).mockResolvedValue({
      code: 200,
      data: { requestStats: {}, pendingTasks: 0, overdue: 0 },
    });

    renderWithProviders(<Workspace />);

    expect(await screen.findByText(/No request data yet/i)).toBeInTheDocument();
    expect(screen.getByRole('button', { name: /Create Request/i })).toBeInTheDocument();
  });
});
