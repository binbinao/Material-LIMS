import React from 'react';
import { Button, Empty, Skeleton } from 'antd';
import { useIntl } from '@umijs/max';

interface LoadingStateProps {
  label?: string;
}

/** 统一的数据加载态：只呈现骨架，不呈现可能被误读为真实值的 0。 */
export const LoadingState: React.FC<LoadingStateProps> = ({ label }) => {
  const intl = useIntl();

  return (
    <div role="status" aria-label={label ?? intl.formatMessage({ id: 'common.loading' })}>
      <Skeleton active paragraph={false} title={{ width: '60%' }} />
    </div>
  );
};

interface EmptyStateProps {
  description: string;
  actionText?: string;
  onAction?: () => void;
}

/** 统一的空数据态：给出引导文案与明确的下一步动作。 */
export const EmptyState: React.FC<EmptyStateProps> = ({ description, actionText, onAction }) => (
  <Empty image={Empty.PRESENTED_IMAGE_SIMPLE} description={description}>
    {actionText && onAction ? (
      <Button type="primary" size="small" onClick={onAction}>
        {actionText}
      </Button>
    ) : null}
  </Empty>
);
