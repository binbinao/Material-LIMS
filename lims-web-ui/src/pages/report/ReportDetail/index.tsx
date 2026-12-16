import { PageContainer } from '@ant-design/pro-components';
import { Card, Descriptions, Tag, Button, Space, App, Modal, Form, Input, Alert } from 'antd';
import { useParams, history, useIntl } from '@umijs/max';
import { useRequest } from 'ahooks';
import {
  getReport,
  getReportCapabilities,
  submitReport,
  approveReport,
  rejectReport,
  reviseReport,
  getReportSampleWordUrl,
  syncReportFromSharePoint,
} from '@/services/commands/report';
import dayjs from 'dayjs';

const reportStatusColor: Record<string, string> = {
  DRAFT: 'default',
  IN_REVIEW: 'processing',
  APPROVED: 'success',
  REVISING: 'warning',
};

const ReportDetail: React.FC = () => {
  const params = useParams<{ id: string }>();
  const { message, modal } = App.useApp();
  const intl = useIntl();

  const [reviseForm] = Form.useForm();

  const { data: reportData, refresh } = useRequest(() => getReport(params.id));
  const { data: capabilityData, refresh: refreshCapabilities } = useRequest(
    () => getReportCapabilities(params.id),
  );
  const report = reportData;
  const capability = capabilityData;

  const getReportStatusText = (s: string) =>
    intl.formatMessage({ id: `report.status.${s}`, defaultMessage: s });

  const actionLabel = (action: API.ReportAction) =>
    intl.formatMessage({
      id: {
        SUBMIT: 'common.submit',
        APPROVE: 'common.confirm',
        REJECT: 'common.cancel',
        REVISE: 'report.detail.revise',
      }[action],
      defaultMessage: action,
    });

  const reasonMessage = (reason: API.ReportActionReason) =>
    intl.formatMessage({
      id: `report.capability.reason.${reason}`,
      defaultMessage: reason,
    });

  const refreshAll = () => {
    refresh();
    refreshCapabilities();
  };

  const handleAction = async (action: string) => {
    try {
      switch (action) {
        case 'submit':
          await submitReport(params.id);
          message.success(intl.formatMessage({ id: 'common.success' }));
          break;
        case 'approve':
          await approveReport(params.id);
          message.success(intl.formatMessage({ id: 'common.success' }));
          break;
        case 'reject':
          await rejectReport(params.id);
          message.success(intl.formatMessage({ id: 'common.success' }));
          break;
        case 'revise':
          modal.confirm({
            title: intl.formatMessage({ id: 'report.label.revisionNote', defaultMessage: 'Revise Report' }),
            content: (
              <Form form={reviseForm} layout="vertical">
                <Form.Item name="revisionNote" label={intl.formatMessage({ id: 'report.label.revisionNote', defaultMessage: 'Revision Note' })} rules={[{ required: true }]}>
                  <Input.TextArea rows={3} />
                </Form.Item>
              </Form>
            ),
            onOk: async () => {
              try {
                const values = await reviseForm.validateFields();
                await reviseReport(params.id, { revisionNote: values.revisionNote });
                reviseForm.resetFields();
                message.success(intl.formatMessage({ id: 'common.success' }));
                refreshAll();
              } catch {
                throw new Error('validation');
              }
            },
            onCancel: () => reviseForm.resetFields(),
          });
          return;
        case 'edit': {
          // The edit entry comes from the one capability result; no second fetch.
          const editUrl = capability?.editCapability.enabled
            ? capability.editCapability.editUrl
            : null;
          if (editUrl) window.open(editUrl, '_blank');
          return;
        }
        case 'sync':
          await syncReportFromSharePoint(params.id);
          message.success(intl.formatMessage({ id: 'common.success' }));
          break;
      }
      refreshAll();
    } catch {
      message.error(intl.formatMessage({ id: 'common.fail' }));
    }
  };

  const actionButtons = () => {
    if (!capability) return null;
    const allowed = new Set(capability.allowedActions);
    const btns: React.ReactNode[] = [];

    if (allowed.has('SUBMIT')) {
      btns.push(
        <Button key="submit" type="primary" onClick={() => handleAction('submit')}>
          {intl.formatMessage({ id: 'common.submit' })}
        </Button>,
      );
    }
    if (allowed.has('APPROVE')) {
      btns.push(
        <Button key="approve" type="primary" onClick={() => handleAction('approve')}>
          {intl.formatMessage({ id: 'common.confirm' })}
        </Button>,
      );
    }
    if (allowed.has('REJECT')) {
      btns.push(
        <Button key="reject" danger onClick={() => handleAction('reject')}>
          {intl.formatMessage({ id: 'common.cancel' })}
        </Button>,
      );
    }
    if (allowed.has('REVISE')) {
      btns.push(
        <Button key="revise" type="primary" onClick={() => handleAction('revise')}>
          {actionLabel('REVISE')}
        </Button>,
      );
    }

    const editEnabled = !!capability.editCapability.enabled && !!capability.editCapability.editUrl;
    btns.push(
      <Button
        key="edit"
        disabled={!editEnabled}
        title={editEnabled ? undefined : intl.formatMessage({ id: 'report.detail.sharepointUnavailable' })}
        onClick={() => handleAction('edit')}
      >
        {intl.formatMessage({ id: 'common.edit' })}
      </Button>,
    );
    if (editEnabled) {
      btns.push(
        <Button key="sync" onClick={() => handleAction('sync')}>
          {intl.formatMessage({ id: 'common.download' })}
        </Button>,
      );
    }
    return <Space>{btns}</Space>;
  };

  const unavailableActions = () => {
    if (!capability) return null;
    const reasons = Object.entries(capability.reasons) as [API.ReportAction, API.ReportActionReason][];
    if (reasons.length === 0) return null;
    return (
      <Alert
        style={{ marginBottom: 16 }}
        type="info"
        showIcon
        message={intl.formatMessage({
          id: 'report.capability.unavailable',
          defaultMessage: 'Unavailable actions',
        })}
        description={
          <ul>
            {reasons.map(([action, reason]) => (
              <li key={action}>{actionLabel(action)}: {reasonMessage(reason)}</li>
            ))}
          </ul>
        }
      />
    );
  };

  return (
    <PageContainer
      title={`${intl.formatMessage({ id: 'report.detail.document' })} ${report?.versionNumber || ''}`}
      onBack={() => history.push('/report/list')}
      extra={actionButtons()}
    >
      {unavailableActions()}
      {report && (
        <>
          <Card style={{ marginBottom: 16 }}>
            <Descriptions column={3}>
              <Descriptions.Item label={intl.formatMessage({ id: 'report.label.version', defaultMessage: 'Version' })}>{report.versionNumber}</Descriptions.Item>
              <Descriptions.Item label={intl.formatMessage({ id: 'report.label.status', defaultMessage: 'Status' })}>
                <Tag color={reportStatusColor[report.status]}>
                  {getReportStatusText(report.status)}
                </Tag>
              </Descriptions.Item>
              <Descriptions.Item label={intl.formatMessage({ id: 'report.label.author', defaultMessage: 'Author' })}>{report.authorId}</Descriptions.Item>
              <Descriptions.Item label={intl.formatMessage({ id: 'report.label.requestId', defaultMessage: 'Request ID' })}>
                <a onClick={() => history.push(`/request/${report.requestId}`)}>{report.requestId.substring(0, 8)}...</a>
              </Descriptions.Item>
              <Descriptions.Item label={intl.formatMessage({ id: 'report.label.submitted', defaultMessage: 'Submitted' })}>
                {report.submittedAt ? dayjs(report.submittedAt).format('YYYY-MM-DD HH:mm') : '-'}
              </Descriptions.Item>
              <Descriptions.Item label={intl.formatMessage({ id: 'report.label.approved', defaultMessage: 'Approved' })}>
                {report.approvedAt ? dayjs(report.approvedAt).format('YYYY-MM-DD HH:mm') : '-'}
              </Descriptions.Item>
              {report.revisionNote && (
                <Descriptions.Item label={intl.formatMessage({ id: 'report.label.revisionNote', defaultMessage: 'Revision Note' })} span={3}>{report.revisionNote}</Descriptions.Item>
              )}
            </Descriptions>
          </Card>

          <Card title={intl.formatMessage({ id: 'report.detail.document' })} style={{ marginBottom: 16 }}>
            <Space>
              <Button type="link" href={getReportSampleWordUrl(report.id)} target="_blank">{intl.formatMessage({ id: 'common.download' })} Word</Button>
              {report.pdfUrl && <Button type="link" href={report.pdfUrl} target="_blank">{intl.formatMessage({ id: 'common.download' })} PDF</Button>}
            </Space>
          </Card>

          <Card title={intl.formatMessage({ id: 'report.detail.versionHistory' })} extra={<Button onClick={() => history.push(`/report/${report.id}/revisions`)}>{intl.formatMessage({ id: 'report.detail.viewAllRevisions' })}</Button>}>
            <span>{intl.formatMessage({ id: 'report.label.version', defaultMessage: 'Version' })}: {report.versionNumber}</span>
          </Card>
        </>
      )}
    </PageContainer>
  );
};

export default ReportDetail;