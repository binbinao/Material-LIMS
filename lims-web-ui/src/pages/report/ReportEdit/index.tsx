import React from 'react';
import { PageContainer } from '@ant-design/pro-components';
import { Card, Spin, Empty, App } from 'antd';
import { useParams, history, useIntl } from '@umijs/max';
import { useRequest } from 'ahooks';
import { getReportCapabilities, getReport } from '@/services/commands/report';

const ReportEdit: React.FC = () => {
  const params = useParams<{ id: string }>();
  const { message: _message } = App.useApp();
  const intl = useIntl();

  const { data: reportData } = useRequest(() => getReport(params.id));
  const { data: capabilityData, loading } = useRequest(
    () => getReportCapabilities(params.id),
  );

  const report = reportData;
  const editUrl = capabilityData?.editCapability.enabled
    ? capabilityData.editCapability.editUrl
    : undefined;

  return (
    <PageContainer
      title={`${intl.formatMessage({ id: 'report.edit.title' })} ${report?.versionNumber || ''}`}
      onBack={() => history.push(`/report/${params.id}`)}
    >
      <Card>
        {loading ? (
          <Spin tip={intl.formatMessage({ id: 'common.search' })} />
        ) : !editUrl ? (
          <Empty
            description={intl.formatMessage({ id: 'report.edit.unavailable' })}
            image={Empty.PRESENTED_IMAGE_SIMPLE}
          />
        ) : (
          <iframe
            src={editUrl}
            style={{ width: '100%', height: 'calc(100vh - 240px)', border: 'none' }}
            title={intl.formatMessage({ id: 'report.edit.title' })}
          />
        )}
      </Card>
    </PageContainer>
  );
};

export default ReportEdit;