import { PageContainer } from '@ant-design/pro-components';
import { Card, Col, Row, Tag, Typography, Badge, Empty, Spin } from 'antd';
import { useRequest } from 'ahooks';
import { history, useIntl } from '@umijs/max';
import { listRequests } from '@/services/commands/request';
import {
  formatStatusLabel,
  getRequestStatusDefinition,
  requestStatusCodes,
} from '@/theme/status';
import dayjs from 'dayjs';

const { Text } = Typography;

const RequestKanban: React.FC = () => {
  const intl = useIntl();
  const { data, loading } = useRequest(() => listRequests({ page: 0, size: 200 }));

  const requests = data?.records ?? [];

  const getDueDateColor = (dueDate: string) => {
    if (!dueDate) return 'default';
    const due = dayjs(dueDate);
    const now = dayjs();
    const diff = due.diff(now, 'day');
    if (diff < 0) return 'red';
    if (diff <= 1) return 'orange';
    if (diff <= 3) return 'gold';
    return 'default';
  };

  return (
    <PageContainer title={intl.formatMessage({ id: 'menu.request.kanban' })}>
      <Spin spinning={loading}>
        <Row gutter={[12, 12]} style={{ overflowX: 'auto', flexWrap: 'nowrap' }}>
          {requestStatusCodes.map((key) => {
            const status = getRequestStatusDefinition(key);
            const statusLabel = formatStatusLabel(intl, status);
            const items = requests.filter((r: API.Request) => r.status === key);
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
                  {items.map((req: API.Request) => (
                    <Card
                      key={req.id}
                      size="small"
                      hoverable
                      role="button"
                      tabIndex={0}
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
                        <Tag color={req.priority === 'URGENT' ? 'red' : req.priority === 'HIGH' ? 'orange' : 'blue'} style={{ marginRight: 4 }}>
                          {req.priority}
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
      </Spin>
    </PageContainer>
  );
};

export default RequestKanban;
