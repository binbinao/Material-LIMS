import { PageContainer } from '@ant-design/pro-components';
import { Card, Col, Row, Tag, Typography, Badge, Empty } from 'antd';
import { useRequest } from 'ahooks';
import { history, useIntl } from '@umijs/max';
import { LoadingState } from '@/components/AsyncState';
import { getRequests } from '@/services/requestService';
import { designTokens } from '@/theme';
import {
  dueDateColors,
  formatStatusLabel,
  getRequestPriorityDefinition,
  getRequestStatusDefinition,
  requestStatusCodes,
} from '@/theme/status';
import dayjs from 'dayjs';

const { Text } = Typography;

const FOCUSABLE_CARD_CLASS = 'keyboard-card';

const focusableCardStyle = `
.${FOCUSABLE_CARD_CLASS}:focus-visible {
  outline: 3px solid ${designTokens.color.secondary};
  outline-offset: 2px;
}
`;

const RequestKanban: React.FC = () => {
  const intl = useIntl();
  const { data, loading } = useRequest(() => getRequests({ page: 0, size: 200 }));

  const requests = data?.data?.records ?? [];
  const scrollHint = intl.formatMessage({ id: 'kanban.scrollHint' });

  const getDueDateColor = (dueDate: string) => {
    if (!dueDate) return dueDateColors.none;
    const due = dayjs(dueDate);
    const now = dayjs();
    const diff = due.diff(now, 'day');
    if (diff < 0) return dueDateColors.overdue;
    if (diff <= 1) return dueDateColors.dueSoon;
    if (diff <= 3) return dueDateColors.upcoming;
    return dueDateColors.none;
  };

  return (
    <PageContainer title={intl.formatMessage({ id: 'menu.request.kanban' })}>
      <style>{focusableCardStyle}</style>
      <Text type="secondary" style={{ display: 'block', marginBottom: 8 }}>
        {scrollHint}
      </Text>
      {loading ? (
        <Card>
          <LoadingState />
        </Card>
      ) : (
        <>
          {requests.length === 0 && (
            <Card style={{ marginBottom: 12 }}>
              <Empty
                image={Empty.PRESENTED_IMAGE_SIMPLE}
                description={intl.formatMessage({ id: 'kanban.noRequests' })}
              >
                <a
                  href="/request/create"
                  onClick={(event) => {
                    event.preventDefault();
                    history.push('/request/create');
                  }}
                >
                  {intl.formatMessage({ id: 'menu.request.create' })}
                </a>
              </Empty>
            </Card>
          )}
          <div
            role="region"
            aria-label={scrollHint}
            tabIndex={0}
            style={{ overflowX: 'auto', paddingBottom: 8 }}
          >
            <Row gutter={[12, 12]} style={{ flexWrap: 'nowrap', minWidth: requestStatusCodes.length * 232 }}>
              {requestStatusCodes.map((key) => {
                const status = getRequestStatusDefinition(key);
                const statusLabel = formatStatusLabel(intl, status);
                const items = requests.filter((r: any) => r.status === key);
                return (
                  <Col flex="220px" key={key}>
                    <div style={{ marginBottom: 8 }}>
                      <Badge count={items.length} style={{ backgroundColor: status.color }}>
                        <Text strong style={{ fontSize: 14 }}>
                          {statusLabel}
                        </Text>
                      </Badge>
                    </div>
                    <div style={{ display: 'flex', flexDirection: 'column', gap: 8 }}>
                      {items.length === 0 && <Empty image={Empty.PRESENTED_IMAGE_SIMPLE} />}
                      {items.map((req: any) => (
                        <Card
                          key={req.id}
                          size="small"
                          hoverable
                          role="button"
                          tabIndex={0}
                          className={FOCUSABLE_CARD_CLASS}
                          aria-label={`${req.requestNo} - ${req.partName || req.partNumber || ''}`}
                          style={{ borderLeft: `3px solid ${status.color}`, cursor: 'pointer' }}
                          onClick={() => history.push(`/request/${req.id}`)}
                          onKeyDown={(e) => { if (e.key === 'Enter' || e.key === ' ') { e.preventDefault(); history.push(`/request/${req.id}`); } }}
                        >
                          <div>
                            <Text strong>{req.requestNo}</Text>
                          </div>
                          <div>
                            <Text type="secondary" ellipsis>
                              {req.partName || req.partNumber || '-'}
                            </Text>
                          </div>
                          <div style={{ marginTop: 4 }}>
                            <Tag color={status.color} style={{ marginRight: 4 }}>
                              {statusLabel}
                            </Tag>
                            <Tag
                              color={getRequestPriorityDefinition(req.priority).color}
                              style={{ marginRight: 4 }}
                            >
                              {formatStatusLabel(intl, getRequestPriorityDefinition(req.priority))}
                            </Tag>
                            {req.dueDate && (
                              <Tag color={getDueDateColor(req.dueDate)}>
                                {dayjs(req.dueDate).format('MMM D')}
                              </Tag>
                            )}
                          </div>
                        </Card>
                      ))}
                    </div>
                  </Col>
                );
              })}
            </Row>
          </div>
        </>
      )}
    </PageContainer>
  );
};

export default RequestKanban;
