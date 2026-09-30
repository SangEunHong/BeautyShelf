import { deleteApi, getApi, patchApi, postApi } from './client';
import type { LoginType, UserStatus } from './authApi';

export type ProductUnitStatus = 'UNOPENED' | 'IN_USE' | 'FINISHED' | 'DISCARDED';

export type AdminDashboard = {
  totalProducts?: number;
  monthlySignups?: Array<{ month: string; count: number }>;
  userStatistics: {
    currentUsers: number;
    activeUsers: number;
    suspendedUsers: number;
    localUsers: number;
    kakaoUsers: number;
    chatbotConnectedUsers: number;
  };
  productUnitStatistics: {
    totalProductUnits: number;
    statusCounts: Record<ProductUnitStatus, number>;
  };
  categoryStatistics: {
    totalCategories: number;
    activeCategories: number;
    inactiveCategories: number;
  };
  recentUsers: AdminUserSummary[];
};

export type AdminUserSummary = {
  id: number;
  email: string;
  nickname: string;
  loginType: LoginType;
  status: Extract<UserStatus, 'ACTIVE' | 'SUSPENDED'>;
  createdAt: string;
  statusChangedAt: string | null;
  chatbotConnected: boolean;
  productCount: number;
  productUnitCount: number;
};

export type AdminUserDetail = AdminUserSummary & {
  updatedAt: string;
  statusReason: string | null;
  socialConnected: boolean;
  productUnitStatusCounts: Record<ProductUnitStatus, number>;
  termsAgreed: boolean;
  privacyAgreed: boolean;
  marketingAgreed: boolean;
  termsRequired: boolean;
};

export type AdminUsersPage = {
  content: AdminUserSummary[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
  first: boolean;
  last: boolean;
};

export type AdminUserListParams = {
  query?: string;
  loginType?: LoginType;
  status?: Extract<UserStatus, 'ACTIVE' | 'SUSPENDED'>;
  page?: number;
  size?: number;
  sort?: string;
};

export type AdminUserStatusUpdate = {
  status: Extract<UserStatus, 'ACTIVE' | 'SUSPENDED'>;
  reason?: string;
};

export type AdminUserStatusResponse = {
  id: number;
  status: Extract<UserStatus, 'ACTIVE' | 'SUSPENDED'>;
  statusChangedAt: string | null;
  statusReason: string | null;
};

export type AdminCategory = {
  id: number;
  parentId: number | null;
  name: string;
  displayOrder: number;
  active: boolean;
  productCount: number;
  children: AdminCategory[];
  createdAt: string;
  updatedAt: string;
};

export type AdminCategoryCreateRequest = {
  parentId: number | null;
  name: string;
  displayOrder: number;
};

export type AdminCategoryUpdateRequest = {
  name?: string;
  displayOrder?: number;
  active?: boolean;
};

export type AdminCategoryOrderRequest = {
  parentId: number | null;
  items: Array<{ id: number; displayOrder: number }>;
};

export type AdminProductStatus = 'UNOPENED' | 'IN_USE' | 'FINISHED' | 'DISCARDED';
export type AdminProductDateStatus = 'SAFE' | 'EXPIRING' | 'EXPIRED';

export type AdminProduct = {
  id: number;
  productName: string;
  brand: string | null;
  imageUrl: string | null;
  categoryId: number;
  categoryName: string;
  userId: number;
  userNickname: string;
  userEmail: string;
  totalUnitCount: number;
  usageStatus: AdminProductStatus | null;
  dDay: number | null;
  dateStatus: AdminProductDateStatus | null;
  registeredDate: string;
};

export type AdminProductOverview = {
  products: AdminProduct[];
  totalElements: number;
  expiredCount: number;
  expiringSoonCount: number;
};

export type AdminProductListParams = {
  query?: string;
  categoryId?: number;
  status?: AdminProductStatus;
};

export type AdminNotificationDeliveryStatus = 'PENDING' | 'SUCCESS' | 'FAILED';
export type AdminNotificationType = 'D_90' | 'D_60' | 'D_30' | 'D_7' | 'D_DAY' | 'EXPIRED' | 'OPEN_AFTER_EXPIRY_DECISION';
export type AdminNotificationDelivery = {
  id: number;
  memberName: string;
  memberEmail: string;
  productName: string;
  brand: string | null;
  notificationType: AdminNotificationType;
  channel: 'IN_APP';
  status: AdminNotificationDeliveryStatus;
  failureReason: string | null;
  scheduledAt: string;
  sentAt: string | null;
  createdAt: string;
};
export type AdminNotificationSummary = {
  scheduledToday: number;
  success: number;
  failed: number;
  total: number;
  byType: Record<AdminNotificationType, { total: number; success: number; failed: number }>;
};
export type AdminNotificationDeliveriesPage = AdminUsersPage & { content: AdminNotificationDelivery[] };
export type AdminNotificationDeliveryParams = {
  query?: string;
  type?: AdminNotificationType;
  status?: AdminNotificationDeliveryStatus;
  from?: string;
  to?: string;
  page?: number;
  size?: number;
};

export function getAdminDashboard() {
  return getApi<AdminDashboard>('/api/admin/dashboard');
}

export function getAdminUsers(params: AdminUserListParams) {
  const searchParams = new URLSearchParams();
  if (params.query?.trim()) searchParams.set('query', params.query.trim());
  if (params.loginType) searchParams.set('loginType', params.loginType);
  if (params.status) searchParams.set('status', params.status);
  searchParams.set('page', String(params.page ?? 0));
  searchParams.set('size', String(params.size ?? 20));
  searchParams.set('sort', params.sort ?? 'createdAt,desc');
  return getApi<AdminUsersPage>(`/api/admin/users?${searchParams.toString()}`);
}

export function getAdminUser(userId: number) {
  return getApi<AdminUserDetail>(`/api/admin/users/${userId}`);
}

export function updateAdminUserStatus(userId: number, request: AdminUserStatusUpdate) {
  return patchApi<AdminUserStatusResponse, AdminUserStatusUpdate>(`/api/admin/users/${userId}/status`, request);
}

export function getAdminCategories() {
  return getApi<AdminCategory[]>('/api/admin/categories');
}

export function getAdminProducts(params: AdminProductListParams) {
  const searchParams = new URLSearchParams();
  if (params.query?.trim()) searchParams.set('query', params.query.trim());
  if (params.categoryId) searchParams.set('categoryId', String(params.categoryId));
  if (params.status) searchParams.set('status', params.status);
  const query = searchParams.toString();
  return getApi<AdminProductOverview>(`/api/admin/products${query ? `?${query}` : ''}`);
}

export function getAdminNotificationDeliveries(params: AdminNotificationDeliveryParams = {}) {
  const searchParams = new URLSearchParams();
  Object.entries(params).forEach(([key, value]) => {
    if (value !== undefined && value !== '') searchParams.set(key, String(value));
  });
  return getApi<AdminNotificationDeliveriesPage>(`/api/admin/notification-deliveries?${searchParams.toString()}`);
}

export function getAdminNotificationSummary() {
  return getApi<AdminNotificationSummary>('/api/admin/notification-deliveries/summary');
}

export type AdminAuditLog = { id: number; actorName: string; actorEmail: string; area: 'MEMBER' | 'CATEGORY' | 'PRODUCT' | 'NOTIFICATION'; action: string; target: string; detail: string | null; createdAt: string };
export type AdminAuditLogPage = { content: AdminAuditLog[]; totalElements: number; totalPages: number; number: number; size: number; first: boolean; last: boolean };
export type AdminAuditLogParams = { query?: string; area?: AdminAuditLog['area']; from?: string; to?: string; page?: number; size?: number };
export type AdminAuditLogSummary = { member: number; category: number; product: number; notification: number };
export function getAdminAuditLogs(params: AdminAuditLogParams = {}) { const search = new URLSearchParams(); Object.entries(params).forEach(([key, value]) => { if (value !== undefined && value !== '') search.set(key, String(value)); }); return getApi<AdminAuditLogPage>(`/api/admin/activity-logs?${search.toString()}`); }
export function getAdminAuditLogSummary() { return getApi<AdminAuditLogSummary>('/api/admin/activity-logs/summary'); }

export type AdminOcrMonitoringSummary = {
  todayUsage: number;
  todayLimit: number;
  monthlyUsage: number;
  monthlyLimit: number;
  successRate: number;
  averageDurationMs: number;
  limits: { userMinute: number; userDaily: number; globalDaily: number; globalMonthly: number };
};
export type AdminOcrDailyUsage = { date: string; count: number };
export type AdminOcrMemberUsage = { userId: number; nickname: string | null; todayUsage: number; monthlyUsage: number; successCount: number; failureCount: number; lastUsed: string };
export type AdminOcrMemberUsagePage = { content: AdminOcrMemberUsage[]; page: number; size: number; totalElements: number; totalPages: number; first: boolean; last: boolean };
export type AdminOcrLog = { id: number; createdAt: string; userId: number; nickname: string | null; status: 'PENDING' | 'SUCCESS' | 'FAILED'; detectedFieldCount: number; durationMs: number; failureCode: string | null };
export type AdminOcrLogsPage = { content: AdminOcrLog[]; page: number; size: number; totalElements: number; totalPages: number; first: boolean; last: boolean };
export function getAdminOcrMonitoringSummary() { return getApi<AdminOcrMonitoringSummary>('/api/admin/ocr-monitoring/summary'); }
export function getAdminOcrDailyUsage() { return getApi<AdminOcrDailyUsage[]>('/api/admin/ocr-monitoring/daily'); }
export function getAdminOcrLogs(page = 0, size = 20, userId?: number) { return getApi<AdminOcrLogsPage>(`/api/admin/ocr-monitoring?page=${page}&size=${size}${userId ? `&userId=${userId}` : ''}`); }
export function getAdminOcrMemberUsage(page = 0, size = 20) { return getApi<AdminOcrMemberUsagePage>(`/api/admin/ocr-monitoring/members?page=${page}&size=${size}`); }

export function createAdminCategory(request: AdminCategoryCreateRequest) {
  return postApi<AdminCategory, AdminCategoryCreateRequest>('/api/admin/categories', request);
}

export function updateAdminCategory(categoryId: number, request: AdminCategoryUpdateRequest) {
  return patchApi<AdminCategory, AdminCategoryUpdateRequest>(`/api/admin/categories/${categoryId}`, request);
}

export function reorderAdminCategories(request: AdminCategoryOrderRequest) {
  return patchApi<AdminCategory[], AdminCategoryOrderRequest>('/api/admin/categories/order', request);
}

export function deleteAdminCategory(categoryId: number) {
  return deleteApi<void>(`/api/admin/categories/${categoryId}`);
}
