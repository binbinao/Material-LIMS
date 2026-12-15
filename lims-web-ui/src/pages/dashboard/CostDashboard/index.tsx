import { PageContainer } from '@ant-design/pro-components';
import { Card, Row, Col, Statistic, Table } from 'antd';
import ReactECharts from 'echarts-for-react';
import { useRequest } from 'ahooks';
import { useMemo } from 'react';
import { history, useIntl } from '@umijs/max';
import { EmptyState, LoadingState } from '@/components/AsyncState';
import { getCostStats } from '@/services/requestService';
import { designTokens } from '@/theme';

const toNumber = (value: unknown): number => {
  const n = Number(value);
  return Number.isFinite(n) ? n : 0;
};

const CostDashboard: React.FC = () => {
  const intl = useIntl();
  const { data, loading } = useRequest(() => getCostStats());

  const payload = data?.data;
  const totalCost = toNumber(payload?.totalCost);
  const requestCount = toNumber(payload?.requestCount);
  const costByBrand = (payload?.costByBrand ?? payload?.data ?? {}) as Record<string, unknown>;
  const hasData = Boolean(payload && (totalCost > 0 || requestCount > 0 || Object.keys(costByBrand).length > 0));

  const breakdown = useMemo(
    () =>
      Object.entries(costByBrand).map(([brand, cost]) => ({
        brand,
        cost: toNumber(cost),
      })),
    [costByBrand],
  );

  const barOption = useMemo(
    () => ({
      color: [designTokens.color.accent],
      tooltip: { trigger: 'axis', formatter: '{b}: ¥{c}' },
      xAxis: { type: 'category', data: breakdown.map((item) => item.brand) },
      yAxis: { type: 'value', axisLabel: { formatter: '¥{value}' } },
      series: [{
        type: 'bar',
        data: breakdown.map((item) => item.cost),
        itemStyle: { color: designTokens.color.accent, borderRadius: [4, 4, 0, 0] },
      }],
    }),
    [breakdown],
  );

  const tableData = breakdown.map((item, idx) => ({
    key: idx,
    brand: item.brand,
    cost: item.cost,
    percentage: totalCost > 0 ? ((item.cost / totalCost) * 100).toFixed(1) : '0',
  }));

  const columns = [
    { title: intl.formatMessage({ id: 'dashboard.costByBrand' }), dataIndex: 'brand' },
    { title: intl.formatMessage({ id: 'dashboard.totalCost' }) + ' (¥)', dataIndex: 'cost', render: (v: number) => v?.toFixed(2) },
    { title: intl.formatMessage({ id: 'dashboard.avgCostPerRequest' }), dataIndex: 'percentage', render: (v: string) => `${v}%` },
  ];

  const loadingCards = Array.from({ length: 3 }, (_, index) => (
    <Col xs={24} sm={12} md={8} key={index}>
      <Card><LoadingState /></Card>
    </Col>
  ));

  return (
    <PageContainer title={intl.formatMessage({ id: 'dashboard.costDashboard' })}>
      <Row gutter={[16, 16]}>
        {loading ? (
          loadingCards
        ) : hasData ? (
          <>
            <Col xs={24} sm={12} md={8}>
              <Card><Statistic title={intl.formatMessage({ id: 'dashboard.totalCost' })} value={totalCost} precision={2} prefix="¥" valueStyle={{ color: designTokens.color.accent }} /></Card>
            </Col>
            <Col xs={24} sm={12} md={8}>
              <Card><Statistic title={intl.formatMessage({ id: 'dashboard.totalRequests' })} value={requestCount} /></Card>
            </Col>
            <Col xs={24} sm={12} md={8}>
              <Card><Statistic title={intl.formatMessage({ id: 'dashboard.avgCostPerRequest' })} value={requestCount > 0 ? totalCost / requestCount : 0} precision={2} prefix="¥" /></Card>
            </Col>
          </>
        ) : (
          <Col xs={24}>
            <Card>
              <EmptyState
                description={intl.formatMessage({ id: 'dashboard.costNoDataHint' })}
                actionText={intl.formatMessage({ id: 'dashboard.viewRequests' })}
                onAction={() => history.push('/request/list')}
              />
            </Card>
          </Col>
        )}
      </Row>
      {hasData && (
        <Row gutter={[16, 16]} style={{ marginTop: 16 }}>
          <Col xs={24} md={14}>
            <Card title={intl.formatMessage({ id: 'dashboard.costByBrand' })}>
              {loading ? <LoadingState /> : <ReactECharts option={barOption} notMerge style={{ height: 350 }} />}
            </Card>
          </Col>
          <Col xs={24} md={10}>
            <Card title={intl.formatMessage({ id: 'dashboard.costBreakdown' })}>
              {loading ? (
                <LoadingState />
              ) : (
                <Table
                  dataSource={tableData}
                  columns={columns}
                  pagination={false}
                  size="small"
                  scroll={{ x: 720 }}
                />
              )}
            </Card>
          </Col>
        </Row>
      )}
    </PageContainer>
  );
};

export default CostDashboard;
