import { NotificationItem } from './notificationApi';
import { ProductSummary, ProductUnit } from './productApi';
import { getApi } from './client';

export type Dashboard = {
  totalProductCount: number;
  inUseUnitCount: number;
  unopenedUnitCount: number;
  sampleProductCount: number;
  expiringUnitCount: number;
  expiredUnitCount: number;
  recentProducts: ProductSummary[];
  firstUseToday: ProductUnit[];
  recentNotifications: NotificationItem[];
};

export function getDashboard() {
  return getApi<Dashboard>('/api/dashboard');
}
