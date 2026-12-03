export interface PageResponse<T> {
  content: T[];
  totalElements: number;
  totalPages: number;
  size: number;
  number: number;
}

export type InvoiceStatus =
  | 'UPLOADED'
  | 'QUEUED'
  | 'PROCESSING'
  | 'EXTRACTED'
  | 'VALIDATING'
  | 'NEEDS_REVIEW'
  | 'READY_FOR_APPROVAL'
  | 'PENDING_APPROVAL'
  | 'APPROVED'
  | 'REJECTED'
  | 'FAILED'
  | 'CANCELLED';

export interface InvoiceSummary {
  id: string;
  vendorId: string | null;
  documentId: string;
  invoiceNumber: string | null;
  invoiceDate: string | null;
  dueDate: string | null;
  currencyCode: string;
  totalAmount: number | null;
  status: InvoiceStatus;
  sourceType: string;
  version: number;
  createdAt: string;
}

export interface InvoiceDetail {
  id: string;
  organizationId: string;
  vendorId: string | null;
  documentId: string;
  originalFilename: string;
  contentType: string;
  sizeBytes: number;
  documentScanStatus: string;
  invoiceNumber: string | null;
  invoiceDate: string | null;
  dueDate: string | null;
  currencyCode: string;
  totalAmount: number | null;
  status: InvoiceStatus;
  sourceType: string;
  uploadedBy: string;
  version: number;
  createdAt: string;
  updatedAt: string;
}

export interface InvoiceUploadResult {
  invoiceId: string;
  documentId: string;
  processingJobId: string;
  status: InvoiceStatus;
  deduplicated: boolean;
}

export interface Vendor {
  id: string;
  organizationId: string;
  vendorCode: string | null;
  legalName: string;
  displayName: string;
  countryCode: string;
  defaultCurrencyCode: string;
  status: string;
}

export interface OrganizationInfo {
  id: string;
  name: string;
  slug: string;
  defaultCountryCode: string;
  defaultCurrencyCode: string;
  businessTimezone: string;
  status: string;
}

export interface OrganizationSetting {
  id: string;
  settingKey: string;
  settingValue: Record<string, unknown>;
  updatedBy: string | null;
  updatedAt: string;
}

export interface PurchaseOrderLine {
  id: string;
  lineNumber: number;
  description: string;
  itemCode: string | null;
  orderedQuantity: number;
  unitPrice: number;
  lineTotal: number;
  quantityTolerance: number;
  priceTolerance: number;
}

export interface PurchaseOrder {
  id: string;
  organizationId: string;
  vendorId: string;
  poNumber: string;
  currencyCode: string;
  orderDate: string;
  validUntil: string | null;
  status: string;
  totalAmount: number;
  lines: PurchaseOrderLine[];
  generatedInvoiceId?: string | null;
  generatedInvoiceNumber?: string | null;
}

export interface MatchResult {
  matchId: string;
  invoiceId: string;
  purchaseOrderId: string;
  matchStatus: 'MATCHED' | 'PARTIALLY_MATCHED' | 'UNMATCHED' | 'OUT_OF_TOLERANCE';
  matchedAmount: number;
  unmatchedAmount: number;
}

export interface PendingApprovalTask {
  taskId: string;
  approvalRequestId: string;
  invoiceId: string | null;
  assigneeRoleCode: string | null;
  stepNumber: number;
  status: 'PENDING' | 'COMPLETED' | 'CANCELLED';
}

export interface StatusAggregate {
  status: InvoiceStatus;
  currencyCode: string;
  count: number;
  totalAmount: number;
}

export interface DashboardSummary {
  fromDate: string;
  toDate: string;
  totalInvoiceCount: number;
  statusBreakdown: StatusAggregate[];
}

export interface AssistantResponse {
  organizationId: string;
  question: string;
  answer: string;
  appliedFromDate: string;
  appliedToDate: string;
  data: StatusAggregate[];
  toolsUsed: string[];
}

export interface NotificationItem {
  id: string;
  notificationType: string;
  title: string;
  body: string;
  readAt: string | null;
  createdAt: string;
}

export interface InvoiceExtractionSummary {
  extractionId: string | null;
  modelProvider: string | null;
  modelName: string | null;
  validationStatus: 'VALID' | 'PARTIAL' | 'INVALID' | null;
  executionStatus: 'STARTED' | 'SUCCEEDED' | 'FAILED' | null;
  inputTokens: number | null;
  outputTokens: number | null;
  errorCategory: string | null;
  resultJson: Record<string, unknown>;
  extractedAt: string | null;
}

export interface OrganizationUser {
  userId: string;
  email: string;
  displayName: string;
  role: 'USER' | 'MANAGER' | 'ADMIN';
  status: string;
  joinedAt: string;
}
