import { apiRequest } from '@/services/transport';
import {
  listReports,
  getReport,
  createReport,
  submitReport,
  reviseReport,
  listReportRevisions,
  getReportCapabilities,
  getReportEditUrl,
  getReportSampleWordUrl,
  syncReportFromSharePoint,
} from '../report';

// The global setup mocks the command seam for page tests; these unit tests
// exercise the real commands and only mock the transport boundary.
jest.unmock('@/services/commands/report');
jest.mock('@/services/transport', () => ({ apiRequest: jest.fn() }));

const apiRequestMock = apiRequest as jest.Mock;

describe('Report typed commands', () => {
  beforeEach(() => jest.clearAllMocks());

  it('lists Reports as a typed page', async () => {
    const page: API.IPageResult<API.Report> = {
      records: [{ id: 'rep-1', versionNumber: 'V1.0' } as API.Report],
      total: 1,
      size: 20,
      current: 1,
    };
    apiRequestMock.mockResolvedValue(page);

    const result = await listReports({ page: 1, size: 20, status: 'APPROVED' });

    expect(result).toEqual(page);
    expect(apiRequestMock).toHaveBeenCalledWith(
      '/api/v1/reports?page=1&size=20&status=APPROVED',
    );
  });

  it('gets one Report by id', async () => {
    const report = { id: 'rep-1', versionNumber: 'V1.0' } as API.Report;
    apiRequestMock.mockResolvedValue(report);

    await expect(getReport('rep-1')).resolves.toEqual(report);
    expect(apiRequestMock).toHaveBeenCalledWith('/api/v1/reports/rep-1');
  });

  it('creates a Report for a Request and returns the created Report', async () => {
    const report = { id: 'rep-1' } as API.Report;
    apiRequestMock.mockResolvedValue(report);

    await expect(createReport('req-1')).resolves.toEqual(report);
    expect(apiRequestMock).toHaveBeenCalledWith(
      '/api/v1/reports/requests/req-1/reports',
      expect.objectContaining({ method: 'POST' }),
    );
  });

  it('submits a Report without re-checking the response code', async () => {
    apiRequestMock.mockResolvedValue(undefined);

    await expect(submitReport('rep-1')).resolves.toBeUndefined();
    expect(apiRequestMock).toHaveBeenCalledWith(
      '/api/v1/reports/rep-1/submit',
      expect.objectContaining({ method: 'POST' }),
    );
  });

  it('revises an approved Report with a note and returns the new version', async () => {
    const report = { id: 'rep-2', versionNumber: 'V2.0' } as API.Report;
    apiRequestMock.mockResolvedValue(report);

    const result = await reviseReport('rep-1', { revisionNote: 'corrected' });

    expect(result).toEqual(report);
    expect(apiRequestMock).toHaveBeenCalledWith(
      '/api/v1/reports/rep-1/revise',
      expect.objectContaining({
        method: 'POST',
        body: JSON.stringify({ revisionNote: 'corrected' }),
      }),
    );
  });

  it('gets one Report capability result, including the Publication edit entry', async () => {
    const capability: API.ReportCapability = {
      allowedActions: ['SUBMIT'],
      reasons: { APPROVE: 'FOUR_EYES' },
      editCapability: { enabled: true, editUrl: 'https://editor.example.test/report-1' },
    };
    apiRequestMock.mockResolvedValue(capability);

    await expect(getReportCapabilities('rep-1')).resolves.toEqual(capability);
    expect(apiRequestMock).toHaveBeenCalledWith('/api/v1/reports/rep-1/capabilities');
  });

  it('returns revisions as a typed array and the edit URL as a string', async () => {
    apiRequestMock
      .mockResolvedValueOnce([{ id: 'rep-1' } as API.Report])
      .mockResolvedValueOnce('https://office.example/edit');

    await expect(listReportRevisions('rep-1')).resolves.toHaveLength(1);
    await expect(getReportEditUrl('rep-1')).resolves.toBe('https://office.example/edit');
    expect(apiRequestMock).toHaveBeenNthCalledWith(1, '/api/v1/reports/rep-1/revisions');
    expect(apiRequestMock).toHaveBeenNthCalledWith(2, '/api/v1/reports/rep-1/edit-url');
  });

  it('owns the sample-download URL so Report pages carry no URL literals', () => {
    expect(getReportSampleWordUrl('rep-1')).toBe(
      '/api/v1/reports/rep-1/sample-word',
    );
    expect(apiRequestMock).not.toHaveBeenCalled();
  });

  it('syncs Publication through the command without a second edit-URL fetch', async () => {
    apiRequestMock.mockResolvedValue(undefined);

    await expect(syncReportFromSharePoint('rep-1')).resolves.toBeUndefined();
    expect(apiRequestMock).toHaveBeenCalledWith(
      '/api/v1/reports/rep-1/sync',
      expect.objectContaining({ method: 'POST' }),
    );
  });
});
