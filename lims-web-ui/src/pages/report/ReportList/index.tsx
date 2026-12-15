import type { ProColumns } from '@ant-design/pro-components';
import { ProTable } from '@ant-design/pro-components';
import { Tag, Button, App } from 'antd';
import { useRef } from 'react';
import { history, useIntl } from '@umijs/max';
import { getReports } from '@/services/requestService';
import {
  formatStatusLabel,
  getReportStatusDefinition,
  reportStatusCodes,
} from '@/theme/status';

const ReportList: React.FC = () => {
  const actionRef = useRef<any>();
  const intl = useIntl();
  const { message } = App.useApp();

  const columns: ProColumns<API.Report>[] = [
    {
      title: intl.formatMessage({ id: 'report.label.reportId' }),
      dataIndex: 'id',
      width: 180,
      render: (_, record) => <a onClick={() => history.push(`/report/${record.id}`)}>{record.id.substring(0, 8)}...</a>,
    },
    {
      title: intl.formatMessage({ id: 'report.label.requestId' }),
      dataIndex: 'requestId',
      width: 180,
      search: false,
      render: (v: string) => v?.substring(0, 8) + '...',
    },
    { title: intl.formatMessage({ id: 'report.label.version' }), dataIndex: 'versionNumber', width: 90 },
    { title: intl.formatMessage({ id: 'report.label.author' }), dataIndex: 'authorId', width: 120, search: false },
    {
      title: intl.formatMessage({ id: 'report.label.status' }),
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
    { title: intl.formatMessage({ id: 'report.label.submitted' }), dataIndex: 'submittedAt', width: 150, valueType: 'dateTime', search: false },
    { title: intl.formatMessage({ id: 'report.label.approved' }), dataIndex: 'approvedAt', width: 150, valueType: 'dateTime', search: false },
    { title: intl.formatMessage({ id: 'report.label.created' }), dataIndex: 'createdAt', width: 150, valueType: 'dateTime', search: false, sorter: true },
    {
      title: intl.formatMessage({ id: 'report.label.download' }),
      dataIndex: 'id',
      width: 120,
      search: false,
      render: (_, record) => (
        <a href={`/api/v1/reports/${record.id}/sample-word`} target="_blank" rel="noopener">
          {intl.formatMessage({ id: 'report.label.word' })}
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
          const result = await getReports({
            page: params.current,
            size: params.pageSize,
            status: params.status,
            requestId: params.requestId,
          });
          return {
            data: result?.data?.records ?? [],
            total: result?.data?.total ?? 0,
            success: result?.code === 200,
          };
        } catch (e: any) {
          message.error(e?.message || intl.formatMessage({ id: 'common.loadFailed' }));
          return { data: [], total: 0, success: false };
        }
      }}
      rowKey="id"
      search={{ labelWidth: 'auto' }}
    />
  );
};

export default ReportList;
