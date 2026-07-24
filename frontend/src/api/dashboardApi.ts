import { NotificationItem } from './notificationApi';
import { EffectiveDeadlineBasis, ProductSummary, UsageStatus } from './productApi';
import { getApi } from './client';

export type DashboardPriorityProductUnit = {
  productId: number;
  productUnitId: number;
  unitNo: number | null;
  brandName: string | null;
  productName: string;
  shadeName: string | null;
  thumbnailImageUrl: string | null;
  representativeImageUrl: string | null;
  recommendedUseByDate: string;
  expirationDate: string;
  openedExpirationDate: string | null;
  effectiveDeadlineBasis: EffectiveDeadlineBasis;
  dDay: number;
  usageStatus: UsageStatus;
};

export type Dashboard = {
  totalProductCount: number;
  inUseUnitCount: number;
  unopenedUnitCount: number;
  sampleProductCount: number;
  expiringUnitCount: number;
  expiredUnitCount: number;
  recentProducts: ProductSummary[];
  firstUseToday: DashboardPriorityProductUnit[];
  recentNotifications: NotificationItem[];
};

export function getDashboard() {
  return getApi<Dashboard>('/api/dashboard');
}
