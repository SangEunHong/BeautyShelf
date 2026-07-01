import { getApi } from './client';

export type Category = {
  id: number;
  parentId: number | null;
  name: string;
  displayOrder: number;
  children: Category[];
};

export function getCategories() {
  return getApi<Category[]>('/api/categories');
}
