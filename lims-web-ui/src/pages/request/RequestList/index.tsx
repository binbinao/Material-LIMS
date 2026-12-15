import type { ProColumns } from '@ant-design/pro-components';
import { ProTable } from '@ant-design/pro-components';
import { Button, Tag, App, Typography } from 'antd';
import { PlusOutlined } from '@ant-design/icons';
import { useRef } from 'react';
import { history, useIntl } from '@umijs/max';
import { getRequests } from '@/services/requestService';
import {
  formatStatusLabel,
  getRequestPriorityDefinition,
  getRequestStatusDefinition,
  requestPriorityCodes,
  requestStatusCodes,
} from '@/theme/status';

const RequestList: React.FC = () => {
  const actionRef = useRef<any>();
  const intl = useIntl();
  const { message } = App.useApp();

  const columns: ProColumns<any>[] = [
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
      valueEnum: Object.fromEntries(
        requestPriorityCodes.map((code) => {
          const definition = getRequestPriorityDefinition(code);
          return [
            code,
            { text: formatStatusLabel(intl, definition), status: definition.tagSemantic },
          ];
        }),
      ),
      render: (_, record) => {
        const definition = getRequestPriorityDefinition(record.priority);
        return <Tag color={definition.color}>{formatStatusLabel(intl, definition)}</Tag>;
      },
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
    <>
      <Typography.Text type="secondary" style={{ display: 'block', marginBottom: 8 }}>
        {intl.formatMessage({ id: 'request.list.scrollHint' })}
      </Typography.Text>
      <ProTable
        columns={columns}
        actionRef={actionRef}
        request={async (params) => {
          try {
            const result = await getRequests({
              page: params.current,
              size: params.pageSize,
              status: params.status,
              brandId: params.brandId,
              keyword: params.keyword,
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
        scroll={{ x: 1100 }}
        search={{ labelWidth: 'auto' }}
        toolBarRender={() => [
          <Button key="create" type="primary" icon={<PlusOutlined />} onClick={() => history.push('/request/create')}>
            {intl.formatMessage({ id: 'common.create' })}
          </Button>,
        ]}
      />
    </>
  );
};

export default RequestList;
