import { designTokens } from './index';

/** 全局语义色 token 名称；状态配置只允许引用这里定义的主题色。 */
export type StatusColorToken = keyof typeof designTokens.color;

/** antd Tag 的预设语义，供筛选枚举与状态标签共同使用。 */
export type StatusTagSemantic = 'Default' | 'Processing' | 'Success' | 'Warning' | 'Error';

export interface StatusDefinition {
  /** 本地化文案 key，组件不直接展示状态枚举值。 */
  labelKey: string;
  /** 语义色 token 名称，便于追踪状态使用了哪个主题色。 */
  colorToken: StatusColorToken;
  /** 从主题 token 解析出的实际颜色，供图表、徽标和标签统一消费。 */
  color: string;
  /** Tag 语义，决定筛选枚举与标签的语义类别。 */
  tagSemantic: StatusTagSemantic;
}

function defineStatus(
  labelKey: string,
  colorToken: StatusColorToken,
  tagSemantic: StatusTagSemantic,
): StatusDefinition {
  return {
    labelKey,
    colorToken,
    color: designTokens.color[colorToken],
    tagSemantic,
  };
}

/** Request（委托单）生命周期状态的唯一配置源。 */
export const requestStatusConfig = {
  DRAFT: defineStatus('request.status.DRAFT', 'textSecondary', 'Default'),
  SUBMITTED: defineStatus('request.status.SUBMITTED', 'secondary', 'Processing'),
  ASSIGNED: defineStatus('request.status.ASSIGNED', 'primary', 'Processing'),
  SAMPLING: defineStatus('request.status.SAMPLING', 'accent', 'Warning'),
  REPORTING: defineStatus('request.status.REPORTING', 'secondary', 'Processing'),
  APPROVING: defineStatus('request.status.APPROVING', 'accent', 'Warning'),
  COMPLETED: defineStatus('request.status.COMPLETED', 'primary', 'Success'),
  REJECTED: defineStatus('request.status.REJECTED', 'destructive', 'Error'),
} as const;

export type RequestStatusCode = keyof typeof requestStatusConfig;
export const requestStatusCodes = Object.keys(requestStatusConfig) as RequestStatusCode[];

/** Report（报告）生命周期状态的唯一配置源。 */
export const reportStatusConfig = {
  DRAFT: defineStatus('report.status.DRAFT', 'textSecondary', 'Default'),
  IN_REVIEW: defineStatus('report.status.IN_REVIEW', 'secondary', 'Processing'),
  APPROVED: defineStatus('report.status.APPROVED', 'primary', 'Success'),
  REVISING: defineStatus('report.status.REVISING', 'accent', 'Warning'),
} as const;

export type ReportStatusCode = keyof typeof reportStatusConfig;
export const reportStatusCodes = Object.keys(reportStatusConfig) as ReportStatusCode[];

const unknownStatus = defineStatus('common.status', 'textSecondary', 'Default');

/** Request（委托单）优先级配置：文案 key、语义色 token 与 Tag 语义的唯一配置源。 */
export const requestPriorityConfig = {
  LOW: defineStatus('request.priority.LOW', 'textSecondary', 'Default'),
  NORMAL: defineStatus('request.priority.NORMAL', 'secondary', 'Processing'),
  HIGH: defineStatus('request.priority.HIGH', 'accent', 'Warning'),
  URGENT: defineStatus('request.priority.URGENT', 'destructive', 'Error'),
} as const;

export type RequestPriorityCode = keyof typeof requestPriorityConfig;
export const requestPriorityCodes = Object.keys(requestPriorityConfig) as RequestPriorityCode[];

export function getRequestPriorityDefinition(priority: string | undefined): StatusDefinition {
  return (priority && requestPriorityConfig[priority as RequestPriorityCode]) || unknownStatus;
}

/** 到期日期语义色；看板不再硬编码 antd 预设色名。 */
export const dueDateColors = {
  overdue: designTokens.color.destructive,
  dueSoon: designTokens.color.accent,
  upcoming: designTokens.color.secondary,
  none: designTokens.color.textSecondary,
} as const;

export function getRequestStatusDefinition(status: string | undefined): StatusDefinition {
  return (status && requestStatusConfig[status as RequestStatusCode]) || unknownStatus;
}

export function getReportStatusDefinition(status: string | undefined): StatusDefinition {
  return (status && reportStatusConfig[status as ReportStatusCode]) || unknownStatus;
}

type MessageFormatter = {
  formatMessage: (descriptor: { id: string }) => string;
};

/** 所有状态消费点统一通过 labelKey 生成本地化文案。 */
export function formatStatusLabel(intl: MessageFormatter, definition: StatusDefinition): string {
  return intl.formatMessage({ id: definition.labelKey });
}
