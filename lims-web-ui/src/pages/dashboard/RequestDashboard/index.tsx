import { PageContainer } from '@ant-design/pro-components';
import { Card, Row, Col, Statistic } from 'antd';
import ReactECharts from 'echarts-for-react';
import { useRequest } from 'ahooks';
import { request, useIntl, history } from '@umijs/max';
import { EmptyState, LoadingState } from '@/components/AsyncState';
import { designTokens } from '@/theme';
import {
  formatStatusLabel,
  getRequestStatusDefinition,
} from '@/theme/status';

const RequestDashboard: React.FC = () => {
  const intl = useIntl();
  const { data, loading } = useRequest(() => request('/api/v1/dashboard/request-stats'));

  const payload = data?.data;
  const byStatus = payload?.byStatus ?? {};
  const byBrand = payload?.byBrand ?? {};
  const total = payload?.total ?? 0;
  const hasData = Boolean(
    payload && (Object.keys(byStatus).length > 0 || Object.keys(byBrand).length > 0 || total > 0),
  );

  const statusPieOption = {
    color: [designTokens.color.primary, designTokens.color.secondary, designTokens.color.accent],
    tooltip: { trigger: 'item' },
    legend: { bottom: 0 },
    series: [{
      type: 'pie',
      radius: ['40%', '70%'],
      avoidLabelOverlap: false,
      itemStyle: {
        borderRadius: designTokens.borderRadius.lg,
        borderColor: designTokens.color.background,
        borderWidth: 2,
      },
      label: { show: true, formatter: '{b}: {c}' },
      data: Object.entries(byStatus).map(([key, value]) => {
        const status = getRequestStatusDefinition(key);
        return {
          name: formatStatusLabel(intl, status),
          value,
          itemStyle: { color: status.color },
        };
      }),
    }],
  };

  const brandBarOption = {
    color: [designTokens.color.secondary],
    tooltip: { trigger: 'axis' },
    xAxis: { type: 'category', data: Object.keys(byBrand) },
    yAxis: { type: 'value' },
    series: [{
      type: 'bar',
      data: Object.values(byBrand),
      itemStyle: { color: designTokens.color.secondary, borderRadius: [4, 4, 0, 0] },
    }],
  };

  const loadingCards = Array.from({ length: 4 }, (_, index) => (
    <Col xs={24} sm={12} md={6} key={index}>
      <Card><LoadingState /></Card>
    </Col>
  ));

  return (
    <PageContainer title={intl.formatMessage({ id: 'dashboard.requestDashboard' })}>
      <Row gutter={[16, 16]}>
        {loading ? (
          loadingCards
        ) : hasData ? (
          <>
            <Col xs={24} sm={12} md={6}>
              <Card><Statistic title={intl.formatMessage({ id: 'dashboard.totalRequests' })} value={total} /></Card>
            </Col>
            <Col xs={24} sm={12} md={6}>
              <Card><Statistic title={intl.formatMessage({ id: 'dashboard.active' })} value={Object.entries(byStatus).filter(([k]) => k !== 'COMPLETED' && k !== 'REJECTED').reduce((s, [, v]) => s + (v as number), 0)} /></Card>
            </Col>
            <Col xs={24} sm={12} md={6}>
              <Card><Statistic title={intl.formatMessage({ id: 'dashboard.completed' })} value={byStatus.COMPLETED || 0} valueStyle={{ color: getRequestStatusDefinition('COMPLETED').color }} /></Card>
            </Col>
            <Col xs={24} sm={12} md={6}>
              <Card><Statistic title={intl.formatMessage({ id: 'dashboard.rejected' })} value={byStatus.REJECTED || 0} valueStyle={{ color: getRequestStatusDefinition('REJECTED').color }} /></Card>
            </Col>
          </>
        ) : (
          <Col xs={24}>
            <Card>
              <EmptyState
                description={intl.formatMessage({ id: 'dashboard.noDataHint' })}
                actionText={intl.formatMessage({ id: 'dashboard.viewRequests' })}
                onAction={() => history.push('/request/list')}
              />
            </Card>
          </Col>
        )}
      </Row>
      {hasData && (
        <Row gutter={[16, 16]} style={{ marginTop: 16 }}>
          <Col xs={24} md={12}>
            <Card title={intl.formatMessage({ id: 'dashboard.requestsByStatus' })}>
              {loading ? <LoadingState /> : <ReactECharts option={statusPieOption} style={{ height: 300 }} />}
            </Card>
          </Col>
          <Col xs={24} md={12}>
            <Card title={intl.formatMessage({ id: 'dashboard.requestsByBrand' })}>
              {loading ? <LoadingState /> : <ReactECharts option={brandBarOption} style={{ height: 300 }} />}
            </Card>
          </Col>
        </Row>
      )}
    </PageContainer>
  );
};

export default RequestDashboard;
