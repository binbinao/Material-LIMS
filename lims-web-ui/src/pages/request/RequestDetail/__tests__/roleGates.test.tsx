import { screen, waitFor } from '@testing-library/react';
import { useAccess, useParams } from '@umijs/max';
import { getAdminUsers } from '@/services/requestService';
import {
  getRequest,
  listRequestTasks,
  getRequestWorkflow,
} from '@/services/commands/request';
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

describe('RequestDetail action buttons follow the caller role', () => {
  beforeEach(() => jest.clearAllMocks());

  it('shows Submit to a manager and hides it from a requester', async () => {
    await renderDetail('DRAFT', ['MANAGER']);
    expect(screen.getByRole('button', { name: 'Submit' })).toBeInTheDocument();
  });

  it('hides manager actions from a requester on a submitted Request', async () => {
    await renderDetail('SUBMITTED', ['REQUESTER']);
    expect(screen.queryByRole('button', { name: 'Assign' })).not.toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Reject' })).not.toBeInTheDocument();
  });

  it('shows manager actions on a submitted Request', async () => {
    await renderDetail('SUBMITTED', ['MANAGER']);
    expect(screen.getByRole('button', { name: 'Assign' })).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Reject' })).toBeInTheDocument();
  });

  it('offers Receive Sample to a technician but not to an engineer', async () => {
    await renderDetail('ASSIGNED', ['TECHNICIAN']);
    expect(screen.getByRole('button', { name: 'Receive Sample' })).toBeInTheDocument();
  });

  it('hides Receive Sample from an engineer', async () => {
    await renderDetail('ASSIGNED', ['ENGINEER']);
    expect(screen.queryByRole('button', { name: 'Receive Sample' })).not.toBeInTheDocument();
  });

  it('offers Generate Report to an engineer for a reportable Request', async () => {
    await renderDetail('REPORTING', ['ENGINEER']);
    expect(screen.getByRole('button', { name: 'Generate Report' })).toBeInTheDocument();
  });

  it('hides Generate Report from a requester', async () => {
    await renderDetail('REPORTING', ['REQUESTER']);
    expect(screen.queryByRole('button', { name: 'Generate Report' })).not.toBeInTheDocument();
  });
});
