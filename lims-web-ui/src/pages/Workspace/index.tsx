import { PageContainer } from '@ant-design/pro-components';
import { Card, Row, Col, Statistic, Typography, List, Button } from 'antd';
import { useModel, history, useIntl } from '@umijs/max';
import { useRequest } from 'ahooks';
import { EmptyState, LoadingState } from '@/components/AsyncState';
import { getMyDashboard } from '@/services/requestService';
import { getMyPendingTasks, PendingRequestTask } from '@/services/commands/request';
import { designTokens } from '@/theme';
import { formatStatusLabel, getRequestStatusDefinition } from '@/theme/status';

const FOCUSABLE_CARD_CLASS = 'keyboard-card';

const focusableCardStyle = `
.${FOCUSABLE_CARD_CLASS}:focus-visible {
  outline: 3px solid ${designTokens.color.secondary};
  outline-offset: 2px;
}
`;

const Workspace: React.FC = () => {
  const { initialState } = useModel('@@initialState');
  const currentUser = initialState?.currentUser;
  const intl = useIntl();

  const { data: dashboardData, loading } = useRequest(
    () => getMyDashboard(currentUser?.id || ''),
    { refreshDeps: [currentUser?.id] },
  );
  const { data: tasksData, loading: tasksLoading } = useRequest(() => getMyPendingTasks());

  const stats = dashboardData?.data;
  const requestStats = stats?.requestStats ?? {};
  // Typed commands return the unwrapped array; tolerate an R<T> envelope
  // from legacy callers while the UI design migration settles.
  const pendingTasks: PendingRequestTask[] = Array.isArray(tasksData)
    ? tasksData
    : ((tasksData as { data?: PendingRequestTask[] } | undefined)?.data ?? []);
  const hasDashboardStats = Boolean(
    stats && (Object.keys(requestStats).length > 0 || stats.pendingTasks > 0 || stats.overdue > 0),
  );
  const dashboardEmpty = !loading && !hasDashboardStats;

  const statsCards = [
    {
      label: intl.formatMessage({ id: 'workspace.draftRequests' }),
      value: requestStats.DRAFT || 0,
      path: '/request/list',
    },
    {
      label: intl.formatMessage({ id: 'workspace.activeRequests' }),
      value: (requestStats.SUBMITTED || 0) + (requestStats.ASSIGNED || 0),
      path: '/request/kanban',
    },
    {
      label: intl.formatMessage({ id: 'workspace.pendingTasks' }),
      value: stats?.pendingTasks || 0,
      path: '/request/kanban',
    },
    {
      label: intl.formatMessage({ id: 'workspace.overdue' }),
      value: stats?.overdue || 0,
      path: '/request/kanban',
      valueStyle: { color: designTokens.color.destructive },
    },
  ];

  const loadingCards = Array.from({ length: 4 }, (_, index) => (
    <Col xs={24} sm={12} md={6} key={index}>
      <Card>
        <LoadingState />
      </Card>
    </Col>
  ));

  return (
    <PageContainer>
      <style>{focusableCardStyle}</style>
      <Row gutter={[16, 16]}>
        <Col xs={24}>
          <Card>
            <Typography.Title level={4}>
              {intl.formatMessage({ id: 'workspace.welcome' }, { name: currentUser?.displayName || 'User' })}
            </Typography.Title>
          </Card>
        </Col>
        {loading ? (
          loadingCards
        ) : dashboardEmpty ? (
          <Col xs={24}>
            <Card>
              <EmptyState
                description={intl.formatMessage({ id: 'workspace.noDataHint' })}
                actionText={intl.formatMessage({ id: 'menu.request.create' })}
                onAction={() => history.push('/request/create')}
              />
            </Card>
          </Col>
        ) : (
          statsCards.map((card) => (
            <Col xs={24} sm={12} md={6} key={card.label}>
              <Card
                hoverable
                role="button"
                tabIndex={0}
                aria-label={card.label}
                className={FOCUSABLE_CARD_CLASS}
                onClick={() => history.push(card.path)}
                onKeyDown={(event) => {
                  if (event.key === 'Enter' || event.key === ' ') {
                    event.preventDefault();
                    history.push(card.path);
                  }
                }}
              >
                <Statistic title={card.label} value={card.value} valueStyle={card.valueStyle} />
              </Card>
            </Col>
          ))
        )}
        <Col xs={24} md={12}>
          <Card title={intl.formatMessage({ id: 'workspace.myPendingWorkflowTasks' })} extra={<Button size="small" onClick={() => history.push('/request/kanban')}>{intl.formatMessage({ id: 'workspace.viewAll' })}</Button>}>
            {tasksLoading ? (
              <LoadingState />
            ) : (
              <List
                dataSource={pendingTasks.slice(0, 5)}
                locale={{ emptyText: intl.formatMessage({ id: 'workspace.noPendingTasks' }) }}
                renderItem={(item: PendingRequestTask) => (
                  <List.Item
                    actions={[<a key="go" onClick={() => history.push(`/request/${item.requestId}`)}>{intl.formatMessage({ id: 'workspace.view' })}</a>]}
                  >
                    <List.Item.Meta
                      title={<span>{item.taskName}</span>}
                      description={<span style={{ fontSize: 12, color: designTokens.color.textSecondary }}>Request: {item.requestId?.substring(0, 8)}...</span>}
                    />
                  </List.Item>
                )}
              />
            )}
          </Card>
        </Col>
        <Col xs={24} md={12}>
          <Card title={intl.formatMessage({ id: 'workspace.requestStatusSummary' })}>
            {loading ? (
              <LoadingState />
            ) : hasDashboardStats ? (
              <Row gutter={[8, 8]}>
                {Object.entries(requestStats).map(([status, count]) => (
                  <Col xs={12} sm={8} key={status} style={{ marginBottom: 8 }}>
                    <Statistic
                      title={formatStatusLabel(intl, getRequestStatusDefinition(status))}
                      value={count as number}
                    />
                  </Col>
                ))}
              </Row>
            ) : null}
          </Card>
        </Col>
      </Row>
    </PageContainer>
  );
};

export default Workspace;
