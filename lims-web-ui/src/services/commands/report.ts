/**
 * Report aggregate commands (ticket #117 / spec #105).
 *
 * One intent per action; Publication details (edit URL, sync) stay inside
 * the Report command module so pages never assemble those URLs themselves.
 */

import { apiRequest } from '@/services/transport';
import { jsonRequest, withQuery } from './http';

const BASE = '/api/v1/reports';

export interface ReportListParams {
  page?: number;
  size?: number;
  status?: string;
  requestId?: string;
}

export interface RevisionNote {
  revisionNote: string;
}

export function listReports(
  params?: ReportListParams,
): Promise<API.IPageResult<API.Report>> {
  return apiRequest<API.IPageResult<API.Report>>(withQuery(BASE, params));
}

export function getReport(id: string): Promise<API.Report> {
  return apiRequest<API.Report>(`${BASE}/${id}`);
}

export function createReport(requestId: string): Promise<API.Report> {
  return apiRequest<API.Report>(
    `${BASE}/requests/${requestId}/reports`,
    jsonRequest('POST'),
  );
}

export function submitReport(id: string): Promise<void> {
  return apiRequest<void>(`${BASE}/${id}/submit`, jsonRequest('POST'));
}

export function approveReport(id: string): Promise<void> {
  return apiRequest<void>(`${BASE}/${id}/approve`, jsonRequest('POST'));
}

export function rejectReport(id: string): Promise<void> {
  return apiRequest<void>(`${BASE}/${id}/reject`, jsonRequest('POST'));
}

export function reviseReport(id: string, data: RevisionNote): Promise<API.Report> {
  return apiRequest<API.Report>(`${BASE}/${id}/revise`, jsonRequest('POST', data));
}

export function listReportRevisions(id: string): Promise<API.Report[]> {
  return apiRequest<API.Report[]>(`${BASE}/${id}/revisions`);
}

/** The one capability result a Report page renders: actions, reasons and edit entry. */
export function getReportCapabilities(id: string): Promise<API.ReportCapability> {
  return apiRequest<API.ReportCapability>(`${BASE}/${id}/capabilities`);
}

/** Legacy Publication edit-URL command, kept for existing clients. */
export function getReportEditUrl(id: string): Promise<string> {
  return apiRequest<string>(`${BASE}/${id}/edit-url`);
}

/** Download link for the sample Word document (rendered as an anchor). */
export function getReportSampleWordUrl(id: string): string {
  return `${BASE}/${id}/sample-word`;
}

export function syncReportFromSharePoint(id: string): Promise<void> {
  return apiRequest<void>(`${BASE}/${id}/sync`, jsonRequest('POST'));
}
