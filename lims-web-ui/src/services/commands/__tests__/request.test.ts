import { apiRequest } from '@/services/transport';
import {
  listRequests,
  getRequest,
  submitRequest,
  assignRequest,
  listRequestTasks,
  getMyPendingTasks,
} from '../request';

/**
 * Ticket #117: Request commands are the seam pages call. They own the URL,
 * the HTTP verb and the typed result; the R envelope and auth errors stay
 * in the shared transport seam.
 */
// The global setup mocks the command seam for page tests; these unit tests
// exercise the real commands and only mock the transport boundary.
jest.unmock('@/services/commands/request');
jest.mock('@/services/transport', () => ({ apiRequest: jest.fn() }));

const apiRequestMock = apiRequest as jest.Mock;

describe('Request typed commands', () => {
  beforeEach(() => jest.clearAllMocks());

  it('lists Requests as a typed page without leaking the R envelope', async () => {
    const page: API.IPageResult<API.Request> = {
      records: [{ id: 'req-1', requestNo: 'REQ-1' } as API.Request],
      total: 1,
      size: 20,
      current: 1,
    };
    apiRequestMock.mockResolvedValue(page);

    const result = await listRequests({ page: 1, size: 20, status: 'DRAFT' });

    expect(result).toEqual(page);
    expect(apiRequestMock).toHaveBeenCalledWith(
      '/api/v1/requests?page=1&size=20&status=DRAFT',
    );
  });

  it('gets one Request by id', async () => {
    const request = { id: 'req-1', requestNo: 'REQ-1' } as API.Request;
    apiRequestMock.mockResolvedValue(request);

    await expect(getRequest('req-1')).resolves.toEqual(request);
    expect(apiRequestMock).toHaveBeenCalledWith('/api/v1/requests/req-1');
  });

  it('submits a Request through an intent command with no body', async () => {
    apiRequestMock.mockResolvedValue(undefined);

    await expect(submitRequest('req-1')).resolves.toBeUndefined();
    expect(apiRequestMock).toHaveBeenCalledWith(
      '/api/v1/requests/req-1/submit',
      expect.objectContaining({ method: 'POST' }),
    );
  });

  it('assigns engineers as a JSON body and keeps priority as a query option', async () => {
    apiRequestMock.mockResolvedValue(undefined);
    const assignments = [{ taskId: 'task-1', engineerId: 'eng-1' }];

    await assignRequest('req-1', assignments, 'HIGH');

    expect(apiRequestMock).toHaveBeenCalledWith(
      '/api/v1/requests/req-1/assign?priority=HIGH',
      expect.objectContaining({
        method: 'POST',
        body: JSON.stringify(assignments),
      }),
    );
  });

  it('returns analysis tasks as a typed array, not an envelope', async () => {
    const tasks = [{ id: 'task-1', status: 'PENDING' }] as API.AnalysisTask[];
    apiRequestMock.mockResolvedValue(tasks);

    await expect(listRequestTasks('req-1')).resolves.toEqual(tasks);
    expect(apiRequestMock).toHaveBeenCalledWith('/api/v1/requests/req-1/tasks');
  });

  it('returns my pending tasks as a typed array', async () => {
    const tasks = [{ requestId: 'req-1', taskName: 'Approve' }];
    apiRequestMock.mockResolvedValue(tasks);

    await expect(getMyPendingTasks()).resolves.toEqual(tasks);
    expect(apiRequestMock).toHaveBeenCalledWith('/api/v1/requests/my-tasks');
  });

  it('propagates a normalized auth error from the seam unchanged', async () => {
    const error = Object.assign(new Error('expired'), { kind: 'unauthorized' });
    apiRequestMock.mockRejectedValue(error);

    await expect(getRequest('req-1')).rejects.toBe(error);
  });
});
