import { screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { useAccess, useParams } from '@umijs/max';
import { getAdminUsers } from '@/services/requestService';
import {
  getRequest,
  listRequestTasks,
  getRequestWorkflow,
} from '@/services/commands/request';
import { createReport } from '@/services/commands/report';
import { renderWithProviders } from '@/tests/helpers/render';
import RequestDetail from '../index';

const baseRequest = {
  id: 'req-001',
  requestNo: 'REQ-2026-0001',
  status: 'DRAFT',
  priority: 'NORMAL',
  brandId: 'brand-001',
  typeId: 'type-001',
  requestReason: 'test',
};

const accessFor = (roles: string[]) => ({
  canAdmin: roles.includes('ADMIN'),
  canManager: roles.includes('MANAGER'),
  canEngineer: roles.includes('ENGINEER'),
  canTechnician: roles.includes('TECHNICIAN'),
  canRequester: roles.includes('REQUESTER'),
});

async function renderDetail(status: string, roles: string[]) {
  (useParams as jest.Mock).mockReturnValue({ id: 'req-001' });
  (useAccess as jest.Mock).mockReturnValue(accessFor(roles));
  (getRequest as jest.Mock).mockResolvedValue({ ...baseRequest, status });
  (listRequestTasks as jest.Mock).mockResolvedValue([]);
  (getRequestWorkflow as jest.Mock).mockResolvedValue({ tasks: [] });
  (getAdminUsers as jest.Mock).mockResolvedValue({
    code: 200,
    data: { records: [{ id: 'eng-1', displayName: 'Eng One', roles: 'ENGINEER' }] },
  });
  renderWithProviders(<RequestDetail />);
  await waitFor(() =>
    expect(screen.getAllByText('REQ-2026-0001').length).toBeGreaterThan(0),
  );
}

describe('RequestDetail Generate Report button', () => {
  beforeEach(() => {
    jest.clearAllMocks();
    (createReport as jest.Mock).mockResolvedValue({ id: 'rep-001' });
  });

  it.each(['REPORTING', 'APPROVING', 'COMPLETED'])(
    'offers Generate Report to an engineer in %s',
    async (status) => {
      await renderDetail(status, ['ENGINEER']);
      expect(screen.getByRole('button', { name: 'Generate Report' })).toBeInTheDocument();
    },
  );

  it('calls createReport with the request id when clicked', async () => {
    const user = userEvent.setup();
    await renderDetail('REPORTING', ['ENGINEER']);

    await user.click(screen.getByRole('button', { name: 'Generate Report' }));

    await waitFor(() => expect(createReport).toHaveBeenCalledWith('req-001'));
  });

  it('hides Generate Report from a requester', async () => {
    await renderDetail('REPORTING', ['REQUESTER']);
    expect(screen.queryByRole('button', { name: 'Generate Report' })).not.toBeInTheDocument();
  });

  it('hides Generate Report before the Request is reportable', async () => {
    await renderDetail('SAMPLING', ['ENGINEER']);
    expect(screen.queryByRole('button', { name: 'Generate Report' })).not.toBeInTheDocument();
  });
});
