/**
 * Request aggregate commands (ticket #117 / spec #105).
 *
 * Pages call these intent-named commands instead of assembling URLs or
 * re-checking `res.code`. Every command returns the unwrapped, typed data;
 * the transport seam owns R<T>, dev headers and 401/403 normalization.
 */

import { apiRequest } from '@/services/transport';
import { jsonRequest, withQuery } from './http';

const BASE = '/api/v1/requests';

export interface RequestListParams {
  page?: number;
  size?: number;
  status?: string;
  brandId?: string;
  keyword?: string;
}

export interface RequestAssignment {
  taskId: string;
  engineerId: string;
}

export interface AnalysisTaskUpdate {
  status: string;
  delayReason?: string;
}

/** The workflow adapter's process/task view, not a business status. */
export interface RequestWorkflowStatus {
  taskName?: string;
  assignee?: string;
}

export interface PendingRequestTask {
  requestId: string;
  taskName?: string;
  assignee?: string;
}

export function listRequests(
  params?: RequestListParams,
): Promise<API.IPageResult<API.Request>> {
  return apiRequest<API.IPageResult<API.Request>>(withQuery(BASE, params));
}

export function getRequest(id: string): Promise<API.Request> {
  return apiRequest<API.Request>(`${BASE}/${id}`);
}

export function createRequest(data: API.RequestCreateDTO): Promise<API.Request> {
  return apiRequest<API.Request>(BASE, jsonRequest('POST', data));
}

export function submitRequest(id: string): Promise<void> {
  return apiRequest<void>(`${BASE}/${id}/submit`, jsonRequest('POST'));
}

export function assignRequest(
  id: string,
  assignments: RequestAssignment[],
  priority?: string,
): Promise<void> {
  return apiRequest<void>(
    withQuery(`${BASE}/${id}/assign`, { priority }),
    jsonRequest('POST', assignments),
  );
}

export function rejectRequest(id: string, data: { reason: string }): Promise<void> {
  return apiRequest<void>(`${BASE}/${id}/reject`, jsonRequest('POST', data));
}

export function receiveSample(
  id: string,
  data: { deliveryNote: string },
): Promise<void> {
  return apiRequest<void>(`${BASE}/${id}/receive-sample`, jsonRequest('POST', data));
}

export function startReporting(id: string): Promise<void> {
  return apiRequest<void>(`${BASE}/${id}/start-reporting`, jsonRequest('POST'));
}

export function completeRequest(id: string): Promise<void> {
  return apiRequest<void>(`${BASE}/${id}/complete`, jsonRequest('POST'));
}

export function listRequestTasks(id: string): Promise<API.AnalysisTask[]> {
  return apiRequest<API.AnalysisTask[]>(`${BASE}/${id}/tasks`);
}

export function updateAnalysisTask(
  taskId: string,
  data: AnalysisTaskUpdate,
): Promise<void> {
  return apiRequest<void>(`${BASE}/tasks/${taskId}`, jsonRequest('PUT', data));
}

export function getRequestWorkflow(id: string): Promise<RequestWorkflowStatus> {
  return apiRequest<RequestWorkflowStatus>(`${BASE}/${id}/workflow`);
}

export function getMyPendingTasks(): Promise<PendingRequestTask[]> {
  return apiRequest<PendingRequestTask[]>(`${BASE}/my-tasks`);
}
