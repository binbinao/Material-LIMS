import type { ActionType, ProColumns } from '@ant-design/pro-components';
import { ProTable } from '@ant-design/pro-components';
import { Button, Tag, App } from 'antd';
import { PlusOutlined } from '@ant-design/icons';
import { useRef } from 'react';
import { history, useIntl } from '@umijs/max';
import { listRequests } from '@/services/commands/request';
import {
  formatStatusLabel,
  getRequestStatusDefinition,
  requestStatusCodes,
} from '@/theme/status';

const priorityColorMap: Record<string, string> = {
  LOW: 'default',
  NORMAL: 'blue',
  HIGH: 'orange',
  URGENT: 'red',
};

const RequestList: React.FC = () => {
  const actionRef = useRef<ActionType>();
  const intl = useIntl();
  const { message } = App.useApp();

  const columns: ProColumns<API.Request>[] = [
    {
      title: intl.formatMessage({ id: 'request.list.requestNo' }),
      dataIndex: 'requestNo',
      width: 150,
      render: (_, record) => <a onClick={() => history.push(`/request/${record.id}`)}>{record.requestNo}</a>,
    },
    { title: intl.formatMessage({ id: 'request.list.brand' }), dataIndex: 'brandId', width: 100, search: false },
    { title: intl.formatMessage({ id: 'request.list.partNumber' }), dataIndex: 'partNumber', width: 130, ellipsis: true },
    { title: intl.formatMessage({ id: 'request.list.partName' }), dataIndex: 'partName', width: 180, ellipsis: true, search: false },
    {
      title: intl.formatMessage({ id: 'request.list.priority' }),
      dataIndex: 'priority',
      width: 90,
      valueType: 'select',
      valueEnum: {
        LOW: { text: 'Low', status: 'Default' },
        NORMAL: { text: 'Normal', status: 'Processing' },
        HIGH: { text: 'High', status: 'Warning' },
        URGENT: { text: 'Urgent', status: 'Error' },
      },
      render: (_, record) => <Tag color={priorityColorMap[record.priority]}>{record.priority}</Tag>,
    },
    {
      title: intl.formatMessage({ id: 'request.list.status' }),
      dataIndex: 'status',
      width: 110,
      valueType: 'select',
      valueEnum: Object.fromEntries(
        requestStatusCodes.map((code) => {
          const definition = getRequestStatusDefinition(code);
          return [
            code,
            { text: formatStatusLabel(intl, definition), status: definition.tagSemantic },
          ];
        }),
      ),
      render: (_, record) => {
        const definition = getRequestStatusDefinition(record.status);
        return <Tag color={definition.color}>{formatStatusLabel(intl, definition)}</Tag>;
      },
    },
    { title: intl.formatMessage({ id: 'request.list.dueDate' }), dataIndex: 'dueDate', width: 110, valueType: 'date', search: false },
    { title: intl.formatMessage({ id: 'request.list.totalCost' }), dataIndex: 'totalCost', width: 100, valueType: 'money', search: false },
    { title: intl.formatMessage({ id: 'request.list.created' }), dataIndex: 'createdAt', width: 150, valueType: 'dateTime', search: false, sorter: true },
  ];

  return (
    <ProTable
      columns={columns}
      actionRef={actionRef}
      request={async (params) => {
        try {
          const result = await listRequests({
            page: params.current,
            size: params.pageSize,
            status: params.status,
            brandId: params.brandId,
            keyword: params.keyword,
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
      toolBarRender={() => [
        <Button key="create" type="primary" icon={<PlusOutlined />} onClick={() => history.push('/request/create')}>
          {intl.formatMessage({ id: 'common.create' })}
        </Button>,
      ]}
    />
  );
};

export default RequestList;
