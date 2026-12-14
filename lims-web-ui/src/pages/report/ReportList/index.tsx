import type { ActionType, ProColumns } from '@ant-design/pro-components';
import { ProTable } from '@ant-design/pro-components';
import { Tag, App } from 'antd';
import { useRef } from 'react';
import { history, useIntl } from '@umijs/max';
import { listReports, getReportSampleWordUrl } from '@/services/commands/report';
import {
  formatStatusLabel,
  getReportStatusDefinition,
  reportStatusCodes,
} from '@/theme/status';

const ReportList: React.FC = () => {
  const actionRef = useRef<ActionType>();
  const intl = useIntl();
  const { message } = App.useApp();

  const columns: ProColumns<API.Report>[] = [
    {
      title: 'Report ID',
      dataIndex: 'id',
      width: 180,
      render: (_, record) => <a onClick={() => history.push(`/report/${record.id}`)}>{record.id.substring(0, 8)}...</a>,
    },
    { title: 'Request ID', dataIndex: 'requestId', width: 180, search: false, render: (v: string) => v?.substring(0, 8) + '...' },
    { title: 'Version', dataIndex: 'versionNumber', width: 90 },
    { title: 'Author', dataIndex: 'authorId', width: 120, search: false },
    {
      title: 'Status',
      dataIndex: 'status',
      width: 110,
      valueType: 'select',
      valueEnum: Object.fromEntries(
        reportStatusCodes.map((code) => {
          const definition = getReportStatusDefinition(code);
          return [
            code,
            { text: formatStatusLabel(intl, definition), status: definition.tagSemantic },
          ];
        }),
      ),
      render: (_, record) => {
        const definition = getReportStatusDefinition(record.status);
        return <Tag color={definition.color}>{formatStatusLabel(intl, definition)}</Tag>;
      },
    },
    { title: 'Submitted', dataIndex: 'submittedAt', width: 150, valueType: 'dateTime', search: false },
    { title: 'Approved', dataIndex: 'approvedAt', width: 150, valueType: 'dateTime', search: false },
    { title: 'Created', dataIndex: 'createdAt', width: 150, valueType: 'dateTime', search: false, sorter: true },
    {
      title: 'Download',
      dataIndex: 'id',
      width: 120,
      search: false,
      render: (_, record) => (
        <a href={getReportSampleWordUrl(record.id)} target="_blank" rel="noopener">
          Word
        </a>
      ),
    },
  ];

  return (
    <ProTable<API.Report>
      columns={columns}
      actionRef={actionRef}
      request={async (params) => {
        try {
          const result = await listReports({
            page: params.current,
            size: params.pageSize,
            status: params.status,
            requestId: params.requestId,
          });
          return {
            data: result.records,
            total: result.total,
            success: true,
          };
        } catch (error: unknown) {
          message.error(error instanceof Error ? error.message : 'Load failed');
          return { data: [], total: 0, success: false };
        }
      }}
      rowKey="id"
      search={{ labelWidth: 'auto' }}
    />
  );
};

export default ReportList;
