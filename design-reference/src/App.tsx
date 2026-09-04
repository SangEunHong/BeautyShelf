import { useState, useRef, useEffect } from "react";
import AdminApp from "./AdminApp";

// 관리자 계정 (실제 서비스에서는 서버 인증으로 대체)
const ADMIN_EMAIL = "admin@beautyshelf.com";
const ADMIN_PASSWORD = "admin1234";

// ─── Types ─────────────────────────────────────────────────────────────────

type Status = "미개봉" | "사용 중" | "사용완료" | "폐기";
type AppView = "landing" | "login" | "signup" | "app" | "admin-login" | "admin";
type Page =
  | "intro"
  | "dashboard"
  | "products"
  | "register"
  | "notifications"
  | "stats"
  | "chatbot"
  | "mypage";

interface Stock {
  id: number;
  status: Status;
  expiryDate: string;
  openedDate?: string;
  paoMonths?: number; // period after opening in months
  openedExpiry?: string;
  registeredDate: string;
  isCurrent: boolean;
  reorder?: boolean;
}

interface Product {
  id: number;
  brand: string;
  name: string;
  category: string;
  type: string;
  color?: string;
  imageUrl: string;
  price?: string;
  location?: string;
  stocks: Stock[];
}

// ─── Mock Data ──────────────────────────────────────────────────────────────

const PRODUCTS: Product[] = [
  {
    id: 1,
    brand: "Laneige",
    name: "립 슬리핑 마스크",
    category: "립케어",
    type: "색조",
    color: "베리",
    imageUrl: "https://images.unsplash.com/photo-1586495777744-4e6232bf2c38?w=400&h=400&fit=crop&auto=format",
    stocks: [
      { id: 1, status: "사용 중", expiryDate: "2025-08-15", openedDate: "2024-10-01", paoMonths: 6, openedExpiry: "2025-04-01", registeredDate: "2024-09-20", isCurrent: true },
      { id: 2, status: "미개봉", expiryDate: "2026-06-20", registeredDate: "2024-11-05", isCurrent: false },
    ],
  },
  {
    id: 2,
    brand: "Sulwhasoo",
    name: "퍼스트 케어 에센스",
    category: "에센스",
    type: "기초",
    imageUrl: "https://images.unsplash.com/photo-1620916566398-39f1143ab7be?w=400&h=400&fit=crop&auto=format",
    stocks: [
      { id: 3, status: "사용 중", expiryDate: "2025-09-20", openedDate: "2024-09-10", paoMonths: 12, openedExpiry: "2025-09-10", registeredDate: "2024-09-10", isCurrent: true },
    ],
  },
  {
    id: 3,
    brand: "NARS",
    name: "라디언트 크리미 컨실러",
    category: "컨실러",
    type: "색조",
    color: "Custard",
    imageUrl: "https://images.unsplash.com/photo-1512496015851-a90fb38ba796?w=400&h=400&fit=crop&auto=format",
    stocks: [
      { id: 4, status: "미개봉", expiryDate: "2026-11-30", registeredDate: "2024-12-01", isCurrent: true },
    ],
  },
  {
    id: 4,
    brand: "Dr.Jart+",
    name: "세라마이딘 크림",
    category: "크림",
    type: "기초",
    imageUrl: "https://images.unsplash.com/photo-1556229010-6c3f2c9ca5f8?w=400&h=400&fit=crop&auto=format",
    stocks: [
      { id: 5, status: "사용 중", expiryDate: "2024-12-01", openedDate: "2024-06-01", paoMonths: 6, openedExpiry: "2024-12-01", registeredDate: "2024-05-28", isCurrent: true },
    ],
  },
  {
    id: 5,
    brand: "Hera",
    name: "블랙 쿠션",
    category: "파운데이션",
    type: "색조",
    color: "21N",
    imageUrl: "https://images.unsplash.com/photo-1599733594230-6b823276a078?w=400&h=400&fit=crop&auto=format",
    stocks: [
      { id: 6, status: "사용완료", expiryDate: "2024-08-30", openedDate: "2024-02-01", paoMonths: 6, openedExpiry: "2024-08-01", registeredDate: "2024-01-20", isCurrent: false },
      { id: 7, status: "사용 중", expiryDate: "2026-05-15", openedDate: "2024-11-01", paoMonths: 6, openedExpiry: "2025-05-01", registeredDate: "2024-10-30", isCurrent: true },
    ],
  },
  {
    id: 6,
    brand: "Innisfree",
    name: "그린티 씨드 세럼",
    category: "세럼",
    type: "기초",
    imageUrl: "https://images.unsplash.com/photo-1601049541271-77c7f25db22d?w=400&h=400&fit=crop&auto=format",
    stocks: [
      { id: 8, status: "미개봉", expiryDate: "2026-03-10", registeredDate: "2024-12-10", isCurrent: true, reorder: true },
    ],
  },
  {
    id: 7,
    brand: "Etude House",
    name: "순정 립틴트",
    category: "립틴트",
    type: "색조",
    color: "RD301",
    imageUrl: "https://images.unsplash.com/photo-1598440947619-2c35fc9aa908?w=400&h=400&fit=crop&auto=format",
    stocks: [
      { id: 9, status: "폐기", expiryDate: "2023-12-31", openedDate: "2023-01-10", paoMonths: 12, openedExpiry: "2024-01-10", registeredDate: "2023-01-08", isCurrent: false },
    ],
  },
];

const CATEGORIES = [
  { id: 1, name: "스킨케어", count: 12, icon: "💧" },
  { id: 2, name: "색조", count: 8, icon: "💄" },
  { id: 3, name: "선케어", count: 3, icon: "☀️" },
  { id: 4, name: "클렌징", count: 5, icon: "🧴" },
  { id: 5, name: "마스크팩", count: 7, icon: "🎭" },
  { id: 6, name: "향수", count: 2, icon: "✨" },
];

// ─── Helpers ────────────────────────────────────────────────────────────────

function calcDday(dateStr: string): number {
  const now = new Date();
  const target = new Date(dateStr);
  now.setHours(0, 0, 0, 0);
  target.setHours(0, 0, 0, 0);
  return Math.ceil((target.getTime() - now.getTime()) / 86400000);
}

function fmtDday(days: number): string {
  if (days === 0) return "D-day";
  if (days > 0) return `D-${days}`;
  return `D+${Math.abs(days)}`;
}

function ddayColors(days: number) {
  if (days < 0) return { pill: "bg-rose-50 text-rose-600", bar: "#C94C37", dot: "bg-rose-500" };
  if (days <= 14) return { pill: "bg-orange-50 text-orange-600", bar: "#C98332", dot: "bg-orange-400" };
  if (days <= 30) return { pill: "bg-amber-50 text-amber-600", bar: "#C9A832", dot: "bg-amber-400" };
  return { pill: "bg-emerald-50 text-emerald-700", bar: "#5A8F6E", dot: "bg-emerald-500" };
}

function statusStyle(s: Status) {
  switch (s) {
    case "미개봉": return "bg-violet-50 text-violet-700";
    case "사용 중": return "bg-emerald-50 text-emerald-700";
    case "사용완료": return "bg-stone-100 text-stone-500";
    case "폐기": return "bg-rose-50 text-rose-600";
  }
}

function effectiveExpiry(stock: Stock): { date: string; label: string; isOpened: boolean } {
  if (stock.openedDate && stock.openedExpiry) {
    return { date: stock.openedExpiry, label: "개봉 후 만료", isOpened: true };
  }
  return { date: stock.expiryDate, label: "유통기한", isOpened: false };
}

// ─── Icon Set ────────────────────────────────────────────────────────────────

const Ic = {
  home: <svg viewBox="0 0 20 20" fill="currentColor" className="w-[18px] h-[18px]"><path fillRule="evenodd" d="M9.293 2.293a1 1 0 0 1 1.414 0l7 7A1 1 0 0 1 17 11h-1v6a1 1 0 0 1-1 1h-2a1 1 0 0 1-1-1v-3a1 1 0 0 0-1-1H9a1 1 0 0 0-1 1v3a1 1 0 0 1-1 1H5a1 1 0 0 1-1-1v-6H3a1 1 0 0 1-.707-1.707l7-7Z" /></svg>,
  grid: <svg viewBox="0 0 20 20" fill="currentColor" className="w-[18px] h-[18px]"><path fillRule="evenodd" d="M4.25 2A2.25 2.25 0 0 0 2 4.25v2.5A2.25 2.25 0 0 0 4.25 9h2.5A2.25 2.25 0 0 0 9 6.75v-2.5A2.25 2.25 0 0 0 6.75 2h-2.5Zm0 9A2.25 2.25 0 0 0 2 13.25v2.5A2.25 2.25 0 0 0 4.25 18h2.5A2.25 2.25 0 0 0 9 15.75v-2.5A2.25 2.25 0 0 0 6.75 11h-2.5Zm9-9A2.25 2.25 0 0 0 11 4.25v2.5A2.25 2.25 0 0 0 13.25 9h2.5A2.25 2.25 0 0 0 18 6.75v-2.5A2.25 2.25 0 0 0 15.75 2h-2.5Zm0 9A2.25 2.25 0 0 0 11 13.25v2.5A2.25 2.25 0 0 0 13.25 18h2.5A2.25 2.25 0 0 0 18 15.75v-2.5A2.25 2.25 0 0 0 15.75 11h-2.5Z" /></svg>,
  plus: <svg viewBox="0 0 20 20" fill="currentColor" className="w-[18px] h-[18px]"><path d="M10.75 6.75a.75.75 0 0 0-1.5 0v2.5h-2.5a.75.75 0 0 0 0 1.5h2.5v2.5a.75.75 0 0 0 1.5 0v-2.5h2.5a.75.75 0 0 0 0-1.5h-2.5v-2.5Z" /></svg>,
  bell: <svg viewBox="0 0 20 20" fill="currentColor" className="w-[18px] h-[18px]"><path d="M4.214 3.227a.75.75 0 0 0-1.156-.956 8.97 8.97 0 0 0-1.856 5.741.75.75 0 0 0 1.498.058A7.47 7.47 0 0 1 4.214 3.227Zm11.072-.956a.75.75 0 0 0-1.156.956 7.47 7.47 0 0 1 1.514 4.843.75.75 0 0 0 1.498-.058 8.97 8.97 0 0 0-1.856-5.741ZM10 2a6 6 0 0 0-6 6v1.076l-1.583 3.166A.75.75 0 0 0 3.085 13.5h2.006a5 5 0 0 0 9.818 0h2.006a.75.75 0 0 0 .668-1.258L16 9.076V8a6 6 0 0 0-6-6Z" /></svg>,
  chart: <svg viewBox="0 0 20 20" fill="currentColor" className="w-[18px] h-[18px]"><path d="M15.5 2A1.5 1.5 0 0 0 14 3.5v13a1.5 1.5 0 0 0 3 0v-13A1.5 1.5 0 0 0 15.5 2ZM10 7A1.5 1.5 0 0 0 8.5 8.5v8A1.5 1.5 0 0 0 11 17.5v-9A1.5 1.5 0 0 0 10 7ZM4.5 12A1.5 1.5 0 0 0 3 13.5v3a1.5 1.5 0 0 0 3 0v-3A1.5 1.5 0 0 0 4.5 12Z" /></svg>,
  chat: <svg viewBox="0 0 20 20" fill="currentColor" className="w-[18px] h-[18px]"><path d="M3.505 2.365A41.369 41.369 0 0 1 9 2c1.863 0 3.697.124 5.495.365 1.247.167 2.318 1.174 2.showtimes474 2.417.005.042.009.084.013.126l.001.01.006.05A6.978 6.978 0 0 1 17 7c0 2.07-.888 3.93-2.304 5.23.085.23.168.463.249.698l.077.231c.21.625-.397 1.172-1.023 1.172H11.5l-1.58 1.737a.75.75 0 0 1-1.24-.02L7.1 14.1H3a1 1 0 0 1-1-1V5.7c0-1.43.967-2.675 2.32-3.025l.185-.31Z" /><path d="M3.505 2.365A41.369 41.369 0 0 1 9 2c1.863 0 3.697.124 5.495.365 1.247.167 2.318 1.174 2.474 2.417.005.042.009.084.013.126l.001.01.006.05A6.978 6.978 0 0 1 17 7c0 2.07-.888 3.93-2.304 5.23.085.23.168.463.249.698l.077.231c.21.625-.397 1.172-1.023 1.172H11.5l-1.58 1.737a.75.75 0 0 1-1.24-.02L7.1 14.1H3a1 1 0 0 1-1-1V5.7c0-1.43.967-2.675 2.32-3.025l.185-.31Z" /></svg>,
  user: <svg viewBox="0 0 20 20" fill="currentColor" className="w-[18px] h-[18px]"><path d="M10 8a3 3 0 1 0 0-6 3 3 0 0 0 0 6ZM3.465 14.493a1.23 1.23 0 0 0 .41 1.412A9.957 9.957 0 0 0 10 18c2.31 0 4.438-.784 6.125-2.095.39-.3.55-.822.41-1.412a7.001 7.001 0 0 0-13.07 0Z" /></svg>,
  shield: <svg viewBox="0 0 20 20" fill="currentColor" className="w-[18px] h-[18px]"><path fillRule="evenodd" d="M9.661 2.237a.531.531 0 0 1 .678 0 11.947 11.947 0 0 0 7.078 2.749.5.5 0 0 1 .479.425c.069.52.104 1.05.104 1.589 0 5.162-3.26 9.563-7.834 11.256a.48.48 0 0 1-.332 0C5.26 16.563 2 12.162 2 7c0-.538.035-1.069.104-1.589a.5.5 0 0 1 .48-.425 11.947 11.947 0 0 0 7.077-2.749Z" /></svg>,
  tag: <svg viewBox="0 0 20 20" fill="currentColor" className="w-[18px] h-[18px]"><path fillRule="evenodd" d="M5.5 3A2.5 2.5 0 0 0 3 5.5v2.879a2.5 2.5 0 0 0 .732 1.767l6.5 6.5a2.5 2.5 0 0 0 3.536 0l2.878-2.878a2.5 2.5 0 0 0 0-3.536l-6.5-6.5A2.5 2.5 0 0 0 8.38 3H5.5ZM6 7a1 1 0 1 0 0-2 1 1 0 0 0 0 2Z" /></svg>,
  logout: <svg viewBox="0 0 20 20" fill="currentColor" className="w-4 h-4"><path fillRule="evenodd" d="M3 4.25A2.25 2.25 0 0 1 5.25 2h5.5A2.25 2.25 0 0 1 13 4.25v2a.75.75 0 0 1-1.5 0v-2a.75.75 0 0 0-.75-.75h-5.5a.75.75 0 0 0-.75.75v11.5c0 .414.336.75.75.75h5.5a.75.75 0 0 0 .75-.75v-2a.75.75 0 0 1 1.5 0v2A2.25 2.25 0 0 1 10.75 18h-5.5A2.25 2.25 0 0 1 3 15.75V4.25Zm9.47 4.53a.75.75 0 0 1 1.06 0l2.25 2.25a.75.75 0 0 1 0 1.06l-2.25 2.25a.75.75 0 1 1-1.06-1.06l.97-.97H8.75a.75.75 0 0 1 0-1.5h4.69l-.97-.97a.75.75 0 0 1 0-1.06Z" /></svg>,
  chevRight: <svg viewBox="0 0 20 20" fill="currentColor" className="w-4 h-4"><path fillRule="evenodd" d="M8.22 5.22a.75.75 0 0 1 1.06 0l4.25 4.25a.75.75 0 0 1 0 1.06l-4.25 4.25a.75.75 0 0 1-1.06-1.06L11.94 10 8.22 6.28a.75.75 0 0 1 0-1.06Z" /></svg>,
  chevLeft: <svg viewBox="0 0 20 20" fill="currentColor" className="w-4 h-4"><path fillRule="evenodd" d="M11.78 5.22a.75.75 0 0 1 0 1.06L8.06 10l3.72 3.72a.75.75 0 1 1-1.06 1.06l-4.25-4.25a.75.75 0 0 1 0-1.06l4.25-4.25a.75.75 0 0 1 1.06 0Z" /></svg>,
  menu: <svg viewBox="0 0 20 20" fill="none" stroke="currentColor" strokeWidth="1.5" strokeLinecap="round" className="w-5 h-5"><path d="M2.5 5h15M2.5 10h15M2.5 15h15" /></svg>,
  close: <svg viewBox="0 0 20 20" fill="currentColor" className="w-5 h-5"><path d="M6.28 5.22a.75.75 0 0 0-1.06 1.06L8.94 10l-3.72 3.72a.75.75 0 1 0 1.06 1.06L10 11.06l3.72 3.72a.75.75 0 1 0 1.06-1.06L11.06 10l3.72-3.72a.75.75 0 0 0-1.06-1.06L10 8.94 6.28 5.22Z" /></svg>,
  edit: <svg viewBox="0 0 20 20" fill="currentColor" className="w-3.5 h-3.5"><path d="m5.433 13.917 1.262-3.155A4 4 0 0 1 7.58 9.42l6.92-6.918a2.121 2.121 0 0 1 3 3l-6.92 6.918c-.383.383-.84.685-1.343.886l-3.154 1.262a.5.5 0 0 1-.65-.65Z" /><path d="M3.5 5.75c0-.69.56-1.25 1.25-1.25H10A.75.75 0 0 0 10 3H4.75A2.75 2.75 0 0 0 2 5.75v9.5A2.75 2.75 0 0 0 4.75 18h9.5A2.75 2.75 0 0 0 17 15.25V10a.75.75 0 0 0-1.5 0v5.25c0 .69-.56 1.25-1.25 1.25h-9.5c-.69 0-1.25-.56-1.25-1.25v-9.5Z" /></svg>,
  trash: <svg viewBox="0 0 20 20" fill="currentColor" className="w-3.5 h-3.5"><path fillRule="evenodd" d="M8.75 1A2.75 2.75 0 0 0 6 3.75v.443c-.795.077-1.584.176-2.365.298a.75.75 0 1 0 .23 1.482l.149-.022.841 10.518A2.75 2.75 0 0 0 7.596 19h4.807a2.75 2.75 0 0 0 2.742-2.53l.841-10.52.149.023a.75.75 0 0 0 .23-1.482A41.03 41.03 0 0 0 14 4.193V3.75A2.75 2.75 0 0 0 11.25 1h-2.5ZM10 4c.84 0 1.673.025 2.5.075V3.75c0-.69-.56-1.25-1.25-1.25h-2.5c-.69 0-1.25.56-1.25 1.25v.325C8.327 4.025 9.16 4 10 4ZM8.58 7.72a.75.75 0 0 0-1.5.06l.3 7.5a.75.75 0 1 0 1.5-.06l-.3-7.5Zm4.34.06a.75.75 0 1 0-1.5-.06l-.3 7.5a.75.75 0 1 0 1.5.06l.3-7.5Z" /></svg>,
  pin: <svg viewBox="0 0 20 20" fill="currentColor" className="w-3.5 h-3.5"><path d="M9.828.722a.5.5 0 0 1 .354 0l8 3a.5.5 0 0 1-.354.928L10 1.653l-7.828 3-.354-.928 8-3ZM10 5a.5.5 0 0 1 .5.5v9a.5.5 0 0 1-1 0v-9A.5.5 0 0 1 10 5Z" /></svg>,
  search: <svg viewBox="0 0 20 20" fill="currentColor" className="w-4 h-4"><path fillRule="evenodd" d="M9 3.5a5.5 5.5 0 1 0 0 11 5.5 5.5 0 0 0 0-11ZM2 9a7 7 0 1 1 12.452 4.391l3.328 3.329a.75.75 0 1 1-1.06 1.06l-3.329-3.328A7 7 0 0 1 2 9Z" /></svg>,
  camera: <svg viewBox="0 0 20 20" fill="currentColor" className="w-5 h-5"><path fillRule="evenodd" d="M1 8a2 2 0 0 1 2-2h.93a2 2 0 0 0 1.664-.89l.812-1.22A2 2 0 0 1 8.07 3h3.86a2 2 0 0 1 1.664.89l.812 1.22A2 2 0 0 0 16.07 6H17a2 2 0 0 1 2 2v7a2 2 0 0 1-2 2H3a2 2 0 0 1-2-2V8Zm13.5 3a4.5 4.5 0 1 1-9 0 4.5 4.5 0 0 1 9 0ZM10 14a3 3 0 1 0 0-6 3 3 0 0 0 0 6Z" /></svg>,
  star: <svg viewBox="0 0 20 20" fill="currentColor" className="w-4 h-4"><path fillRule="evenodd" d="M10.868 2.884c-.321-.772-1.415-.772-1.736 0l-1.83 4.401-4.753.381c-.833.067-1.171 1.107-.536 1.651l3.62 3.102-1.106 4.637c-.194.813.691 1.456 1.405 1.02L10 15.591l4.069 2.485c.713.436 1.598-.207 1.404-1.02l-1.106-4.637 3.62-3.102c.635-.544.297-1.584-.536-1.65l-4.752-.382-1.831-4.401Z" /></svg>,
  info: <svg viewBox="0 0 20 20" fill="currentColor" className="w-4 h-4"><path fillRule="evenodd" d="M18 10a8 8 0 1 1-16 0 8 8 0 0 1 16 0Zm-7-4a1 1 0 1 1-2 0 1 1 0 0 1 2 0ZM9 9a.75.75 0 0 0 0 1.5h.253a.25.25 0 0 1 .244.304l-.459 2.066A1.75 1.75 0 0 0 10.747 15H11a.75.75 0 0 0 0-1.5h-.253a.25.25 0 0 1-.244-.304l.459-2.066A1.75 1.75 0 0 0 9.253 9H9Z" /></svg>,
  check: <svg viewBox="0 0 20 20" fill="currentColor" className="w-4 h-4"><path fillRule="evenodd" d="M16.704 4.153a.75.75 0 0 1 .143 1.052l-8 10.5a.75.75 0 0 1-1.127.075l-4.5-4.5a.75.75 0 0 1 1.06-1.06l3.894 3.893 7.48-9.817a.75.75 0 0 1 1.05-.143Z" /></svg>,
};

// ─── Primitives ──────────────────────────────────────────────────────────────

function DdayPill({ date, compact }: { date: string; compact?: boolean }) {
  const d = calcDday(date);
  const c = ddayColors(d);
  return (
    <span className={`inline-flex items-center gap-1.5 px-2 py-0.5 rounded-full text-xs font-semibold ${c.pill}`}>
      <span className={`w-1.5 h-1.5 rounded-full flex-shrink-0 ${c.dot}`} />
      {compact ? fmtDday(d) : `${fmtDday(d)} · ${date}`}
    </span>
  );
}

function Badge({ status }: { status: Status }) {
  return (
    <span className={`inline-flex items-center px-2 py-0.5 rounded-full text-xs font-medium ${statusStyle(status)}`}>
      {status}
    </span>
  );
}

function Tag({ children }: { children: React.ReactNode }) {
  return <span className="text-[11px] bg-stone-50 text-stone-500 border border-stone-200 px-2 py-0.5 rounded-full">{children}</span>;
}

function SectionLabel({ children }: { children: React.ReactNode }) {
  return <p className="text-[10px] font-bold text-stone-400 uppercase tracking-[0.12em] mb-3">{children}</p>;
}

function Input({ label, ...props }: { label: string } & React.InputHTMLAttributes<HTMLInputElement>) {
  return (
    <div>
      <label className="block text-xs font-medium text-stone-600 mb-1.5">{label}</label>
      <input
        {...props}
        className="w-full px-3.5 py-2.5 rounded-xl border border-stone-200 text-sm focus:outline-none focus:border-violet-400 focus:ring-2 focus:ring-violet-100 transition-all placeholder:text-stone-300 bg-white"
      />
    </div>
  );
}

function Select({ label, children, ...props }: { label: string } & React.SelectHTMLAttributes<HTMLSelectElement>) {
  return (
    <div>
      <label className="block text-xs font-medium text-stone-600 mb-1.5">{label}</label>
      <select
        {...props}
        className="w-full px-3.5 py-2.5 rounded-xl border border-stone-200 text-sm focus:outline-none focus:border-violet-400 bg-white text-stone-800"
      >
        {children}
      </select>
    </div>
  );
}

// ─── Landing Page ────────────────────────────────────────────────────────────

function LandingPage({ onLogin, onSignup }: { onLogin: () => void; onSignup: () => void }) {
  return (
    <div className="min-h-screen bg-[#FAF8F5] overflow-x-hidden">
      {/* Nav */}
      <nav className="sticky top-0 z-20 bg-[#FAF8F5]/90 backdrop-blur-md border-b border-stone-100">
        <div className="max-w-6xl mx-auto px-6 h-16 flex items-center justify-between">
          <div>
            <span className="font-display italic text-[#7B5EA7] text-xl">BeautyShelf</span>
          </div>
          <div className="flex items-center gap-3">
            <button onClick={onLogin} className="text-sm font-medium text-stone-600 hover:text-stone-900 transition-colors px-4 py-2">
              로그인
            </button>
            <button
              onClick={onSignup}
              className="text-sm font-semibold bg-[#7B5EA7] hover:bg-[#5C3E8A] text-white px-5 py-2 rounded-xl transition-all shadow-sm"
            >
              무료 시작하기
            </button>
          </div>
        </div>
      </nav>

      {/* Hero */}
      <section className="max-w-6xl mx-auto px-6 pt-20 pb-16">
        <div className="grid lg:grid-cols-2 gap-12 items-center">
          <div>
            <span className="inline-flex items-center gap-2 bg-violet-50 text-violet-700 text-xs font-semibold px-3 py-1.5 rounded-full mb-6">
              <span className="w-1.5 h-1.5 bg-violet-500 rounded-full" />
              화장품 유통기한 관리 서비스
            </span>
            <h1 className="font-display text-3xl sm:text-5xl text-stone-900 leading-[1.15] mb-6">
              화장대 위 화장품,
              <br />
              <em className="text-[#7B5EA7]">제대로</em> 관리하세요
            </h1>
            <p className="text-stone-500 text-lg leading-relaxed mb-8 max-w-md">
              사놓고 개봉도 못한 화장품이 한두 개가 아니죠. 간편하게 등록하고 유통기한을 지켜 사용하세요.
              어떤 걸 많이 썼는지, 어떤 제품을 전혀 안 썼는지도 한눈에 파악할 수 있어요.
            </p>
            <div className="flex flex-wrap gap-3">
              <button
                onClick={onSignup}
                className="flex items-center gap-2 bg-[#7B5EA7] hover:bg-[#5C3E8A] text-white px-6 py-3 rounded-xl text-sm font-semibold transition-all shadow-md hover:shadow-lg"
              >
                지금 시작하기 — 무료
                {Ic.chevRight}
              </button>
              <button
                onClick={onLogin}
                className="flex items-center gap-2 border border-stone-200 hover:border-stone-300 text-stone-700 px-6 py-3 rounded-xl text-sm font-medium transition-all bg-white"
              >
                로그인
              </button>
            </div>
            <p className="mt-4 text-xs text-stone-400">신용카드 없이 무료로 시작 · 카카오 로그인 지원</p>
          </div>

          {/* Hero visual */}
          <div className="relative hidden lg:block">
            <div className="absolute inset-0 bg-gradient-to-br from-violet-100 to-rose-50 rounded-3xl" />
            <div className="relative p-8 space-y-3">
              {/* Mock product cards */}
              {[
                { brand: "Laneige", name: "립 슬리핑 마스크", d: -3, status: "사용 중" as Status, img: "https://images.unsplash.com/photo-1571781926291-c477ebfd024b?w=80&h=80&fit=crop" },
                { brand: "Dr.Jart+", name: "세라마이딘 크림", d: 12, status: "사용 중" as Status, img: "https://images.unsplash.com/photo-1556229010-6c3f2c9ca5f8?w=80&h=80&fit=crop" },
                { brand: "NARS", name: "라디언트 컨실러", d: 340, status: "미개봉" as Status, img: "https://images.unsplash.com/photo-1512496015851-a90fb38ba796?w=80&h=80&fit=crop" },
              ].map((p, i) => {
                const c = ddayColors(p.d);
                return (
                  <div key={i} className="bg-white rounded-2xl p-4 flex items-center gap-4 shadow-sm border border-white">
                    <img src={p.img} alt="" className="w-12 h-12 rounded-xl object-cover bg-stone-100" />
                    <div className="flex-1 min-w-0">
                      <p className="text-xs text-stone-400">{p.brand}</p>
                      <p className="text-sm font-semibold text-stone-800 truncate">{p.name}</p>
                    </div>
                    <div className="flex flex-col items-end gap-1">
                      <span className={`text-xs font-bold px-2 py-0.5 rounded-full ${c.pill}`}>{fmtDday(p.d)}</span>
                      <span className={`text-[10px] px-2 py-0.5 rounded-full ${statusStyle(p.status)}`}>{p.status}</span>
                    </div>
                  </div>
                );
              })}
              {/* KPI row */}
              <div className="grid grid-cols-3 gap-2 mt-2">
                {[
                  { label: "전체 제품", value: "24", color: "text-violet-700", bg: "bg-violet-50" },
                  { label: "30일 내 만료", value: "3", color: "text-orange-600", bg: "bg-orange-50" },
                  { label: "미개봉", value: "8", color: "text-emerald-700", bg: "bg-emerald-50" },
                ].map((k) => (
                  <div key={k.label} className={`${k.bg} rounded-xl p-3 text-center`}>
                    <p className={`text-xl font-bold ${k.color}`}>{k.value}</p>
                    <p className="text-[10px] text-stone-500 mt-0.5">{k.label}</p>
                  </div>
                ))}
              </div>
            </div>
          </div>
        </div>
      </section>

      {/* Features (merged) */}
      <section className="bg-white border-y border-stone-100 py-20">
        <div className="max-w-6xl mx-auto px-6">
          <div className="text-center mb-12">
            <h2 className="font-display text-3xl text-stone-900">BeautyShelf가 필요한 이유</h2>
            <p className="text-stone-500 mt-3">한 곳에서 편하게, 더 이상 버리지 마세요.</p>
          </div>
          <div className="grid md:grid-cols-3 gap-8">
            {[
              {
                icon: "📦",
                title: "등록은 간단하게",
                desc: "브랜드, 제품명, 유통기한만 입력하면 끝. 같은 제품이 여러 개여도 보유분마다 수량과 기한을 따로 기록할 수 있습니다.",
              },
              {
                icon: "⏰",
                title: "기한은 정확하게",
                desc: "유통기한과 개봉 후 사용기한을 함께 관리. 개봉일을 입력하면 실제 사용 권장 기한을 자동으로 계산해 D-day로 표시합니다.",
              },
              {
                icon: "📊",
                title: "확인은 빠르게",
                desc: "웹앱 대시보드에서 임박·만료 제품을 한눈에 파악하고, 어떤 제품을 많이 썼는지 안 썼는지 통계로 확인하세요.",
              },
            ].map((f) => (
              <div key={f.title} className="p-6 rounded-2xl border border-stone-100 hover:shadow-md transition-shadow">
                <div className="text-3xl mb-4">{f.icon}</div>
                <h3 className="font-semibold text-stone-800 mb-2">{f.title}</h3>
                <p className="text-sm text-stone-500 leading-relaxed">{f.desc}</p>
              </div>
            ))}
          </div>
        </div>
      </section>

      {/* Footer */}
      <footer className="py-10 px-6">
        <div className="max-w-6xl mx-auto flex flex-col sm:flex-row items-center justify-between gap-4">
          <div className="flex items-center gap-3">
            <span className="font-display italic text-[#7B5EA7] text-lg">BeautyShelf</span>
            <span className="text-stone-300 text-xs">|</span>
            <span className="text-xs text-stone-400">화장품 유통기한 관리 서비스</span>
          </div>
          <div className="flex items-center gap-5 text-xs text-stone-400">
            <button className="hover:text-stone-600 transition-colors">이용약관</button>
            <button className="hover:text-stone-600 transition-colors">개인정보처리방침</button>
            <button className="hover:text-stone-600 transition-colors">고객센터</button>
          </div>
          <p className="text-xs text-stone-400">© 2026 BeautyShelf. All rights reserved.</p>
        </div>
      </footer>
    </div>
  );
}

// ─── Auth Pages ──────────────────────────────────────────────────────────────

function AuthPage({ mode, onSwitch, onEnter, onBack, email, password, onEmailChange, onPasswordChange, error }: {
  mode: "login" | "signup";
  onSwitch: () => void;
  onEnter: () => void;
  onBack: () => void;
  email: string;
  password: string;
  onEmailChange: (v: string) => void;
  onPasswordChange: (v: string) => void;
  error: string;
}) {
  const isLogin = mode === "login";
  const [showPw, setShowPw] = useState(false);
  const [showPwConfirm, setShowPwConfirm] = useState(false);
  const [agreedAll, setAgreedAll] = useState(false);
  const [agreed, setAgreed] = useState({ terms: false, privacy: false, marketing: false });

  function toggleAll(v: boolean) {
    setAgreedAll(v);
    setAgreed({ terms: v, privacy: v, marketing: v });
  }
  function toggleOne(key: keyof typeof agreed, v: boolean) {
    const next = { ...agreed, [key]: v };
    setAgreed(next);
    setAgreedAll(next.terms && next.privacy && next.marketing);
  }

  const eyeOff = (
    <svg viewBox="0 0 20 20" fill="currentColor" className="w-4 h-4">
      <path fillRule="evenodd" d="M3.28 2.22a.75.75 0 0 0-1.06 1.06l14.5 14.5a.75.75 0 1 0 1.06-1.06l-1.745-1.745a10.029 10.029 0 0 0 3.3-4.38 1.651 1.651 0 0 0 0-1.185A10.004 10.004 0 0 0 9.999 3a9.956 9.956 0 0 0-4.744 1.194L3.28 2.22ZM7.752 6.69l1.092 1.092a2.5 2.5 0 0 1 3.374 3.373l1.091 1.092a4 4 0 0 0-5.557-5.557Z" /><path d="m10.748 13.93 2.523 2.523a10.04 10.04 0 0 1-3.27.547c-4.258 0-7.894-2.66-9.337-6.41a1.651 1.651 0 0 1 0-1.186A10.007 10.007 0 0 1 2.839 6.02L6.07 9.252a4 4 0 0 0 4.678 4.678Z" />
    </svg>
  );
  const eyeOn = (
    <svg viewBox="0 0 20 20" fill="currentColor" className="w-4 h-4">
      <path d="M10 12.5a2.5 2.5 0 1 0 0-5 2.5 2.5 0 0 0 0 5Z" /><path fillRule="evenodd" d="M.664 10.59a1.651 1.651 0 0 1 0-1.186A10.004 10.004 0 0 1 10 3c4.257 0 7.893 2.66 9.336 6.41.147.381.146.804 0 1.186A10.004 10.004 0 0 1 10 17c-4.257 0-7.893-2.66-9.336-6.41ZM14 10a4 4 0 1 1-8 0 4 4 0 0 1 8 0Z" />
    </svg>
  );

  return (
    <div className="min-h-screen bg-[#FAF8F5] flex">
      {/* Left: decorative — lighter muted violet */}
      <div
        className="hidden lg:flex lg:w-1/2 p-12 flex-col justify-between relative overflow-hidden"
        style={{ background: "linear-gradient(145deg, #c4b5e8 0%, #a78ecf 40%, #8b6dbf 100%)" }}
      >
        {/* Subtle concentric circles */}
        <div className="absolute inset-0 opacity-15 pointer-events-none">
          {Array.from({ length: 6 }).map((_, i) => (
            <div
              key={i}
              className="absolute rounded-full border border-white"
              style={{ width: `${(i + 1) * 120}px`, height: `${(i + 1) * 120}px`, top: "50%", left: "50%", transform: "translate(-50%, -50%)" }}
            />
          ))}
        </div>
        <div>
          <button onClick={onBack} className="font-display italic text-white text-2xl hover:opacity-80 transition-opacity text-left">BeautyShelf</button>
        </div>
        <div className="relative space-y-6">
          {/* Badge */}
          <span className="inline-block text-xs font-medium text-white/80 border border-white/30 bg-white/10 px-3 py-1 rounded-full">
            화장품 유통기한 관리 서비스
          </span>
          {/* Heading */}
          <div className="font-display text-white leading-[1.2]">
            <p className="text-3xl font-bold not-italic">내 화장품 선반,</p>
            <p className="text-3xl italic">똑똑하게</p>
            <p className="text-3xl italic">관리하세요.</p>
          </div>
          <p className="text-white/70 text-sm leading-relaxed max-w-xs">
            유통기한부터 개봉 후 사용기한까지 — D-day 알림으로 낭비 없는 뷰티 루틴을 완성하세요.
          </p>
          {/* Feature cards */}
          <div className="space-y-2.5">
            {[
              { title: "📦  보유 제품 관리", desc: "같은 제품도 보유분별로 기한과 개봉일을 따로 기록해요." },
              { title: "💬  카카오톡 챗봇", desc: "챗봇 연결 한 번으로 임박·만료 제품을 바로 확인해요." },
            ].map((f) => (
              <div key={f.title} className="bg-white/15 backdrop-blur-sm border border-white/20 rounded-xl px-4 py-3">
                <p className="text-sm font-semibold text-white">{f.title}</p>
                <p className="text-xs text-white/60 mt-0.5">{f.desc}</p>
              </div>
            ))}
          </div>
        </div>
        {/* 하단 여백 확보용 빈 공간 (썸네일 제거) */}
        <div />
      </div>

      {/* Right: form */}
      <div className="flex-1 flex items-center justify-center px-6 py-12">
        <div className="w-full max-w-sm">
          {/* Mobile logo */}
          <div className="lg:hidden text-center mb-8">
            <button onClick={onBack} className="font-display italic text-[#7B5EA7] text-2xl hover:opacity-80 transition-opacity">BeautyShelf</button>
          </div>

          {/* Tab toggle — 로그인 / 회원가입 */}
          <div className="flex gap-1 mb-7 bg-stone-50 border border-stone-200 rounded-full p-1 self-start w-fit">
            {(["login", "signup"] as const).map((t) => (
              <button
                key={t}
                onClick={() => t !== mode && onSwitch()}
                className={"px-5 py-1.5 rounded-full text-sm font-semibold transition-all " + (mode === t ? "bg-[#7B5EA7] text-white shadow-sm" : "text-stone-500 hover:text-stone-700")}
              >
                {t === "login" ? "로그인" : "회원가입"}
              </button>
            ))}
          </div>

          <p className="text-[10px] font-bold text-stone-400 tracking-widest uppercase mb-1">BEAUTYSHELF</p>
          <h2 className="text-2xl font-bold text-stone-900 mb-1">
            {isLogin ? "로그인" : "회원가입"}
          </h2>
          <p className="text-sm text-stone-500 mb-6">
            {isLogin ? "내 화장품 선반으로 돌아가세요." : "BeautyShelf 계정을 만들고 보유 제품을 관리해보세요."}
          </p>

          <div className="space-y-3.5">
            {/* 닉네임 — signup only */}
            {!isLogin && (
              <div>
                <label className="block text-xs font-medium text-stone-600 mb-1.5">닉네임</label>
                <input type="text" placeholder="홍길동" className="w-full px-3.5 py-2.5 rounded-xl border border-stone-200 text-sm focus:outline-none focus:border-violet-400 focus:ring-2 focus:ring-violet-100 transition-all placeholder:text-stone-300 bg-white" />
              </div>
            )}

            {/* 이름 — signup only */}
            {!isLogin && (
              <div>
                <label className="block text-xs font-medium text-stone-600 mb-1.5">이름 <span className="text-rose-400">*</span></label>
                <input type="text" placeholder="홍길동" className="w-full px-3.5 py-2.5 rounded-xl border border-stone-200 text-sm focus:outline-none focus:border-violet-400 focus:ring-2 focus:ring-violet-100 transition-all placeholder:text-stone-300 bg-white" />
              </div>
            )}

            {/* 생년월일 + 성별 — signup only */}
            {!isLogin && (
              <div className="flex gap-2">
                <div className="flex-1">
                  <label className="block text-xs font-medium text-stone-600 mb-1.5">생년월일 <span className="text-rose-400">*</span></label>
                  <input type="date" className="w-full px-3.5 py-2.5 rounded-xl border border-stone-200 text-sm focus:outline-none focus:border-violet-400 focus:ring-2 focus:ring-violet-100 transition-all bg-white text-stone-700" />
                </div>
                <div>
                  <label className="block text-xs font-medium text-stone-600 mb-1.5">성별 <span className="text-rose-400">*</span></label>
                  <div className="flex gap-1 h-[42px]">
                    {["여성", "남성"].map((g) => (
                      <button key={g} type="button" className="px-4 h-full rounded-xl border border-stone-200 text-xs font-medium text-stone-600 hover:border-violet-400 hover:text-violet-700 hover:bg-violet-50 transition-all bg-white focus:border-violet-400 focus:ring-2 focus:ring-violet-100">
                        {g}
                      </button>
                    ))}
                  </div>
                </div>
              </div>
            )}

            {/* 이메일 */}
            <div>
              <label className="block text-xs font-medium text-stone-600 mb-1.5">이메일</label>
              {!isLogin ? (
                <div className="flex gap-2">
                  <input
                    type="email"
                    value={email}
                    onChange={(e) => onEmailChange(e.target.value)}
                    placeholder="beauty@example.com"
                    className="flex-1 px-3.5 py-2.5 rounded-xl border border-stone-200 text-sm focus:outline-none focus:border-violet-400 focus:ring-2 focus:ring-violet-100 transition-all placeholder:text-stone-300 bg-white"
                  />
                  <button className="px-3 py-2.5 bg-violet-50 hover:bg-violet-100 text-violet-700 text-xs font-semibold rounded-xl whitespace-nowrap transition-colors border border-violet-100">
                    인증번호 받기
                  </button>
                </div>
              ) : (
                <input
                  type="email"
                  value={email}
                  onChange={(e) => onEmailChange(e.target.value)}
                  placeholder="beauty@example.com"
                  className="w-full px-3.5 py-2.5 rounded-xl border border-stone-200 text-sm focus:outline-none focus:border-violet-400 focus:ring-2 focus:ring-violet-100 transition-all placeholder:text-stone-300 bg-white"
                />
              )}
            </div>

            {/* 인증번호 확인 — signup only */}
            {!isLogin && (
              <div className="flex gap-2">
                <input type="text" placeholder="인증번호 6자리" className="flex-1 px-3.5 py-2.5 rounded-xl border border-stone-200 text-sm focus:outline-none focus:border-violet-400 focus:ring-2 focus:ring-violet-100 transition-all placeholder:text-stone-300 bg-white" />
                <button className="px-3 py-2.5 bg-violet-50 hover:bg-violet-100 text-violet-700 text-xs font-semibold rounded-xl whitespace-nowrap transition-colors border border-violet-100">
                  인증 확인
                </button>
              </div>
            )}

            {/* 비밀번호 */}
            <div>
              <label className="block text-xs font-medium text-stone-600 mb-1.5">비밀번호</label>
              <div className="relative">
                <input
                  type={showPw ? "text" : "password"}
                  value={password}
                  onChange={(e) => onPasswordChange(e.target.value)}
                  placeholder="••••••••"
                  onKeyDown={(e) => e.key === "Enter" && isLogin && onEnter()}
                  className="w-full px-3.5 py-2.5 pr-10 rounded-xl border border-stone-200 text-sm focus:outline-none focus:border-violet-400 focus:ring-2 focus:ring-violet-100 transition-all placeholder:text-stone-300 bg-white"
                />
                <button onClick={() => setShowPw(!showPw)} className="absolute right-3 top-1/2 -translate-y-1/2 text-stone-400 hover:text-stone-600 transition-colors">
                  {showPw ? eyeOn : eyeOff}
                </button>
              </div>
              {isLogin && (
                <p className="text-right mt-1.5">
                  <button className="text-xs text-violet-600 hover:text-violet-800 transition-colors">비밀번호를 잊으셨나요?</button>
                </p>
              )}
            </div>

            {/* 비밀번호 확인 — signup only */}
            {!isLogin && (
              <div>
                <label className="block text-xs font-medium text-stone-600 mb-1.5">비밀번호 확인</label>
                <div className="relative">
                  <input
                    type={showPwConfirm ? "text" : "password"}
                    placeholder="••••••••"
                    className="w-full px-3.5 py-2.5 pr-10 rounded-xl border border-stone-200 text-sm focus:outline-none focus:border-violet-400 focus:ring-2 focus:ring-violet-100 transition-all placeholder:text-stone-300 bg-white"
                  />
                  <button onClick={() => setShowPwConfirm(!showPwConfirm)} className="absolute right-3 top-1/2 -translate-y-1/2 text-stone-400 hover:text-stone-600 transition-colors">
                    {showPwConfirm ? eyeOn : eyeOff}
                  </button>
                </div>
              </div>
            )}

            {/* 약관 동의 — signup only */}
            {!isLogin && (
              <div className="border border-stone-200 rounded-xl p-3.5 space-y-2.5 bg-stone-50/50">
                <label className="flex items-center gap-2.5 cursor-pointer">
                  <input type="checkbox" checked={agreedAll} onChange={(e) => toggleAll(e.target.checked)} className="w-3.5 h-3.5 accent-violet-600 rounded" />
                  <span className="text-xs font-semibold text-stone-700">전체 동의</span>
                </label>
                <div className="border-t border-stone-200 pt-2.5 space-y-2">
                  {([
                    { key: "terms" as const, label: "[필수] 이용약관 동의" },
                    { key: "privacy" as const, label: "[필수] 개인정보 처리방침 동의" },
                    { key: "marketing" as const, label: "[선택] 마케팅 정보 수신 동의" },
                  ]).map((item) => (
                    <div key={item.key} className="flex items-center justify-between">
                      <label className="flex items-center gap-2.5 cursor-pointer">
                        <input type="checkbox" checked={agreed[item.key]} onChange={(e) => toggleOne(item.key, e.target.checked)} className="w-3.5 h-3.5 accent-violet-600 rounded" />
                        <span className="text-xs text-stone-500">{item.label}</span>
                      </label>
                      <button className="text-[10px] text-stone-400 border border-stone-200 rounded-md px-2 py-0.5 hover:text-violet-600 hover:border-violet-200 transition-colors">보기</button>
                    </div>
                  ))}
                </div>
              </div>
            )}
          </div>

          {error && (
            <p className="mt-3 text-xs text-rose-600 bg-rose-50 border border-rose-100 rounded-xl px-3 py-2">{error}</p>
          )}

          <button
            onClick={onEnter}
            className="mt-4 w-full py-3 bg-[#7B5EA7] hover:bg-[#5C3E8A] text-white rounded-xl text-sm font-semibold transition-all shadow-sm hover:shadow-md"
          >
            {isLogin ? "로그인" : "회원가입"}
          </button>

          <div className="flex items-center gap-3 my-5">
            <div className="flex-1 h-px bg-stone-200" />
            <span className="text-xs text-stone-400">또는</span>
            <div className="flex-1 h-px bg-stone-200" />
          </div>

          <button className="w-full py-3 bg-[#FEE500] hover:bg-[#F5DC00] text-stone-900 rounded-xl text-sm font-semibold transition-all flex items-center justify-center gap-2">
            <span className="text-base">💬</span>
            카카오로 {isLogin ? "로그인" : "시작하기"}
          </button>
        </div>
      </div>
    </div>
  );
}

// ─── Sidebar ────────────────────────────────────────────────────────────────

const NAV: { id: Page; label: string; icon: React.ReactNode }[] = [
  { id: "intro", label: "서비스 소개", icon: Ic.info },
  { id: "dashboard", label: "대시보드", icon: Ic.home },
  { id: "products", label: "내 화장품", icon: Ic.grid },
  { id: "register", label: "제품 등록", icon: Ic.plus },
  { id: "notifications", label: "알림", icon: Ic.bell },
  { id: "stats", label: "통계", icon: Ic.chart },
  { id: "chatbot", label: "챗봇 연결", icon: Ic.chat },
];


function Sidebar({ page, onChange, mobile, onClose, onLogout }: {
  page: Page; onChange: (p: Page) => void;
  mobile?: boolean; onClose?: () => void; onLogout: () => void;
}) {
  return (
    <aside className="flex flex-col h-full w-60 bg-white border-r border-stone-100">
      {/* Logo */}
      <div className="flex items-center justify-between px-5 py-[18px] border-b border-stone-100">
        <button onClick={() => onChange("dashboard")} className="text-left hover:opacity-80 transition-opacity">
          <div className="font-display italic text-[#7B5EA7] text-xl leading-none">BeautyShelf</div>
          <div className="text-[9px] text-stone-400 tracking-[0.16em] uppercase mt-1 font-medium">화장품 유통기한 관리</div>
        </button>
        {mobile && (
          <button onClick={onClose} className="text-stone-400 hover:text-stone-700 transition-colors">{Ic.close}</button>
        )}
      </div>

      {/* Nav */}
      <nav className="flex-1 overflow-y-auto scrollbar-hide px-3 py-4">
        <div className="space-y-0.5">
          <SectionLabel>메뉴</SectionLabel>
          {NAV.map((item) => {
            const active = page === item.id;
            return (
              <button
                key={item.id}
                onClick={() => { onChange(item.id); onClose?.(); }}
                className={`w-full flex items-center gap-3 px-3 py-2.5 rounded-xl text-sm font-medium transition-all ${
                  active ? "bg-violet-50 text-violet-700" : "text-stone-600 hover:bg-stone-50 hover:text-stone-900"
                }`}
              >
                <span className={active ? "text-violet-500" : "text-stone-400"}>{item.icon}</span>
                <span className="flex-1 text-left">{item.label}</span>
                {item.id === "notifications" && (
                  <span className="bg-rose-500 text-white text-[9px] font-bold w-4 h-4 rounded-full flex items-center justify-center">3</span>
                )}
              </button>
            );
          })}
        </div>
      </nav>

      {/* User card */}
      <div className="p-3 border-t border-stone-100">
        <div className="flex items-center gap-3 px-3 py-2.5 rounded-xl hover:bg-stone-50 transition-colors group">
          <button
            onClick={() => { onChange("mypage"); onClose?.(); }}
            className="flex items-center gap-3 flex-1 min-w-0 text-left"
          >
            <div className="w-8 h-8 rounded-full bg-gradient-to-br from-rose-300 to-violet-500 flex items-center justify-center text-white text-xs font-bold flex-shrink-0">
              김
            </div>
            <div className="flex-1 min-w-0">
              <p className="text-sm font-semibold text-stone-800 truncate">김민지</p>
              <p className="text-[11px] text-stone-400 truncate">minji@email.com</p>
            </div>
          </button>
          <button
            onClick={onLogout}
            className="text-stone-300 hover:text-rose-500 transition-colors p-1 flex-shrink-0"
            title="로그아웃"
          >
            {Ic.logout}
          </button>
        </div>
      </div>
    </aside>
  );
}

// ─── Topbar ──────────────────────────────────────────────────────────────────

function Topbar({ page, onMenu, onAdd, showNotif, onNotif }: {
  page: Page; onMenu: () => void; onAdd: () => void;
  showNotif: boolean; onNotif: () => void;
}) {
  const labels: Partial<Record<Page, string>> = {
    intro: "서비스 소개",
    dashboard: "대시보드",
    products: "내 화장품",
    register: "제품 등록",
    notifications: "알림",
    stats: "통계",
    chatbot: "챗봇 연결",
    mypage: "마이페이지",
  };

  return (
    <header className="sticky top-0 z-10 h-14 bg-white/80 backdrop-blur-sm border-b border-stone-100 flex items-center px-4 gap-3 flex-shrink-0">
      <button onClick={onMenu} className="lg:hidden text-stone-500 hover:text-stone-800 transition-colors p-1">{Ic.menu}</button>
      <h1 className="text-sm font-bold text-stone-800 flex-1">{labels[page]}</h1>

      {/* Notification popover trigger */}
      <div className="relative">
        <button
          onClick={onNotif}
          className="relative p-2 text-stone-500 hover:text-violet-600 hover:bg-violet-50 rounded-xl transition-all"
        >
          {Ic.bell}
          <span className="absolute top-1.5 right-1.5 w-2 h-2 bg-rose-500 rounded-full border-2 border-white" />
        </button>
        {showNotif && (
          <div className="absolute right-0 top-full mt-2 w-72 sm:w-80 bg-white rounded-2xl shadow-2xl border border-stone-100 z-50 max-w-[calc(100vw-2rem)]">
            <div className="px-4 py-3 border-b border-stone-100 flex items-center justify-between">
              <p className="text-sm font-semibold text-stone-800">알림</p>
              <span className="text-xs text-stone-400">읽지 않음 3</span>
            </div>
            {[
              { text: "세라마이딘 크림 유통기한이 만료되었습니다!", type: "danger" },
              { text: "퍼스트 케어 에센스 개봉 후 만료 22일 전입니다.", type: "warning" },
              { text: "립 슬리핑 마스크 개봉 후 만료가 임박했습니다.", type: "warning" },
            ].map((n, i) => (
              <div key={i} className={`px-4 py-3 text-xs text-stone-600 border-b border-stone-50 hover:bg-stone-50 cursor-pointer flex gap-2.5 items-start ${!i ? "bg-rose-50/30" : ""}`}>
                <span className={`mt-0.5 w-1.5 h-1.5 rounded-full flex-shrink-0 ${n.type === "danger" ? "bg-rose-500" : "bg-amber-400"}`} />
                {n.text}
              </div>
            ))}
            <div className="px-4 py-3">
              <button className="text-xs text-violet-600 font-medium hover:text-violet-800 transition-colors">모두 읽음 처리</button>
            </div>
          </div>
        )}
      </div>

      <button
        onClick={onAdd}
        className="flex items-center gap-1.5 bg-[#7B5EA7] hover:bg-[#5C3E8A] text-white text-sm font-semibold px-4 py-2 rounded-xl transition-all shadow-sm"
      >
        {Ic.plus}
        <span className="hidden sm:inline">제품 추가</span>
      </button>
    </header>
  );
}

// ─── Intro Page ──────────────────────────────────────────────────────────────

function IntroPage() {
  return (
    <div className="p-4 sm:p-6 max-w-6xl">
      {/* Hero banner */}
      <div className="relative overflow-hidden rounded-3xl p-8 mb-6" style={{ background: "linear-gradient(135deg, #f2e8e5 0%, #e8e0f0 40%, #d8ddf0 100%)" }}>
        <div className="absolute inset-0 opacity-20">
          {Array.from({ length: 4 }).map((_, i) => (
            <div key={i} className="absolute rounded-full border border-violet-300"
              style={{ width: `${(i + 1) * 180}px`, height: `${(i + 1) * 180}px`, right: "-90px", bottom: "-90px" }} />
          ))}
        </div>
        <div className="relative">
          <span className="text-stone-500 text-xs font-bold uppercase tracking-widest">BeautyShelf</span>
          <h2 className="font-sans font-black text-3xl text-stone-900 mt-2 mb-3">화장품을 더 스마트하게</h2>
          <p className="text-stone-500 text-sm leading-relaxed max-w-lg">
            화장대에 쌓여 있는 화장품들, 사놓고 개봉도 못한 제품이 한두 개가 아니죠.<br className="hidden sm:block" />
            간편하게 등록하고 유통기한 챙겨 사용하세요. 한 곳에서 유통기한을 한눈에 확인하고,
            어떤 제품을 많이 썼는지 어떤 제품을 안 썼는지도 파악해 보세요.
          </p>
        </div>
      </div>

      {/* Feature grid */}
      <div className="grid md:grid-cols-3 gap-4 mb-6">
        {[
          { icon: "⏰", title: "실시간 D-day", desc: "유통기한 & 개봉 후 만료일 동시 관리" },
          { icon: "📦", title: "보유분 관리", desc: "제품별 여러 보유분 상태 분리 기록" },
          { icon: "🔔", title: "카카오 알림", desc: "임박 제품 자동 알림 수신" },
          { icon: "📊", title: "사용 통계", desc: "카테고리별 현황 및 만료 분포 분석" },
          { icon: "🤖", title: "챗봇 연결", desc: "카카오 챗봇으로 어디서든 확인" },
        ].map((f) => (
          <div key={f.title} className="bg-white rounded-2xl border border-stone-100 p-5 hover:shadow-sm transition-shadow">
            <div className="text-2xl mb-3">{f.icon}</div>
            <p className="text-sm font-semibold text-stone-800 mb-1">{f.title}</p>
            <p className="text-xs text-stone-400 leading-relaxed">{f.desc}</p>
          </div>
        ))}
      </div>

      <div className="bg-violet-50 border border-violet-100 rounded-2xl p-5 flex items-start gap-3">
        <span className="text-violet-500 mt-0.5">{Ic.info}</span>
        <div>
          <p className="text-sm font-semibold text-violet-900 mb-1">첫 번째 제품을 등록해보세요</p>
          <p className="text-xs text-violet-600 leading-relaxed">
            제품 등록 메뉴에서 브랜드명, 제품명, 유통기한을 입력하면 바로 D-day 추적이 시작됩니다.
            개봉 후 사용기한(PAO)도 함께 기록하면 더 정확하게 관리할 수 있어요.
          </p>
        </div>
      </div>
    </div>
  );
}

// ─── Dashboard ───────────────────────────────────────────────────────────────

function Dashboard({ onNavigate }: { onNavigate: (p: Page, filter?: string) => void }) {
  const allStocks = PRODUCTS.flatMap((p) => p.stocks.map((s) => ({ ...s, product: p })));
  const currentStocks = allStocks.filter((s) => s.isCurrent);

  const expired = currentStocks.filter((s) => calcDday(effectiveExpiry(s).date) < 0);
  const soon = currentStocks.filter((s) => { const d = calcDday(effectiveExpiry(s).date); return d >= 0 && d <= 30; });
  const unopened = currentStocks.filter((s) => s.status === "미개봉");

  const priority = currentStocks
    .filter((s) => s.status !== "사용완료" && s.status !== "폐기")
    .map((s) => ({ ...s, dval: calcDday(effectiveExpiry(s).date) }))
    .sort((a, b) => a.dval - b.dval)
    .slice(0, 5);

  const recent = [...PRODUCTS].sort((a, b) => {
    const aDate = a.stocks.reduce((m, s) => s.registeredDate > m ? s.registeredDate : m, "");
    const bDate = b.stocks.reduce((m, s) => s.registeredDate > m ? s.registeredDate : m, "");
    return bDate.localeCompare(aDate);
  }).slice(0, 4);

  return (
    <div className="p-4 sm:p-6 max-w-5xl space-y-6">
      {/* Greeting */}
      <div className="flex flex-wrap items-end justify-between gap-2">
        <div>
          <h2 className="font-display italic text-2xl text-stone-900">
            좋은 아침이에요, 민지님 <span className="not-italic text-2xl">🌸</span>
          </h2>
          <p className="text-sm text-stone-400 mt-1">2026년 9월 4일 · 총 {PRODUCTS.length}개 제품 관리 중</p>
        </div>
        <button onClick={() => onNavigate("register")} className="hidden sm:flex items-center gap-1.5 text-sm font-medium text-violet-600 hover:text-violet-800 transition-colors">
          제품 추가 {Ic.chevRight}
        </button>
      </div>

      {/* Alert banner */}
      {(expired.length > 0 || soon.length > 0) && (
        <div className={`flex flex-wrap items-start gap-3 px-5 py-4 rounded-2xl border ${expired.length > 0 ? "bg-rose-50 border-rose-100" : "bg-amber-50 border-amber-100"}`}>
          <span className={expired.length > 0 ? "text-rose-500" : "text-amber-500"}>{Ic.bell}</span>
          <div>
            <p className={`text-sm font-semibold ${expired.length > 0 ? "text-rose-800" : "text-amber-800"}`}>
              {expired.length > 0 ? `${expired.length}개 제품 만료됨` : `${soon.length}개 제품 30일 내 만료 예정`}
            </p>
            <p className={`text-xs mt-0.5 ${expired.length > 0 ? "text-rose-600" : "text-amber-600"}`}>
              제품 상태를 확인하고 사용완료 또는 폐기 처리해 주세요.
            </p>
          </div>
          <button onClick={() => onNavigate("products", "만료")} className={`ml-auto text-xs font-semibold flex-shrink-0 ${expired.length > 0 ? "text-rose-600 hover:text-rose-800" : "text-amber-600 hover:text-amber-800"} transition-colors flex items-center gap-1`}>
            확인 {Ic.chevRight}
          </button>
        </div>
      )}

      {/* KPIs */}
      <div className="grid grid-cols-2 lg:grid-cols-4 gap-4">
        {[
          { label: "만료됨", value: expired.length, sub: "즉시 처리 필요", val: expired.length, icon: "⚠️" },
          { label: "30일 내 만료", value: soon.length, sub: "우선 사용 권장", val: soon.length, icon: "⏰" },
          { label: "미개봉 보유", value: unopened.length, sub: "개봉 대기 중", val: -1, icon: "📦" },
          { label: "전체 제품", value: PRODUCTS.length, sub: `보유분 ${allStocks.length}개`, val: -1, icon: "✨" },
        ].map((k) => {
          const urgent = k.val > 0;
          return (
            <div key={k.label} className={`bg-white rounded-2xl p-5 border transition-shadow hover:shadow-md ${urgent ? (k.val > 0 && k.label === "만료됨" ? "border-rose-100" : "border-amber-100") : "border-stone-100"}`}>
              <div className="flex items-center justify-between mb-3">
                <p className="text-xs font-medium text-stone-400 uppercase tracking-wider">{k.label}</p>
                <span className="text-xl">{k.icon}</span>
              </div>
              <p className={`text-3xl font-bold ${k.label === "만료됨" && k.val > 0 ? "text-rose-600" : k.label === "30일 내 만료" && k.val > 0 ? "text-amber-600" : "text-stone-800"}`}>
                {k.value}
              </p>
              <p className="text-xs text-stone-400 mt-1">{k.sub}</p>
            </div>
          );
        })}
      </div>

      {/* Priority + Recent */}
      <div className="grid lg:grid-cols-5 gap-5">
        {/* Priority */}
        <div className="lg:col-span-3 bg-white rounded-2xl border border-stone-100 overflow-hidden">
          <div className="px-5 py-4 border-b border-stone-100 flex items-center justify-between">
            <h3 className="text-sm font-bold text-stone-800">우선 사용 제품</h3>
            <button onClick={() => onNavigate("products")} className="text-xs text-violet-600 hover:text-violet-800 font-medium flex items-center gap-0.5 transition-colors">
              전체 {Ic.chevRight}
            </button>
          </div>
          <div>
            {priority.map(({ product, dval, ...stock }) => {
              const { date, label, isOpened } = effectiveExpiry({ ...stock });
              return (
                <div key={stock.id} className="flex items-center gap-3 px-5 py-3 border-b border-stone-50 hover:bg-stone-50 transition-colors last:border-0">
                  <img src={product.imageUrl} alt={product.name} className="w-9 h-9 rounded-xl object-cover bg-stone-100 flex-shrink-0" />
                  <div className="flex-1 min-w-0">
                    <p className="text-[11px] text-stone-400">{product.brand}</p>
                    <p className="text-sm font-semibold text-stone-800 truncate">{product.name}</p>
                    <p className="text-[10px] text-stone-400">{label}{isOpened ? " 기준" : ""}</p>
                  </div>
                  <div className="flex flex-col items-end gap-1">
                    <DdayPill date={date} compact />
                    <Badge status={stock.status} />
                  </div>
                </div>
              );
            })}
          </div>
        </div>

        {/* Recent + tip */}
        <div className="lg:col-span-2 flex flex-col gap-5">
          <div className="bg-white rounded-2xl border border-stone-100 overflow-hidden flex-1">
            <div className="px-5 py-4 border-b border-stone-100">
              <h3 className="text-sm font-bold text-stone-800">최근 등록 제품</h3>
            </div>
            <div className="p-3 grid grid-cols-2 gap-2">
              {recent.map((p) => (
                <div key={p.id} className="rounded-xl overflow-hidden border border-stone-100 hover:shadow-sm transition-shadow">
                  <img src={p.imageUrl} alt={p.name} className="w-full h-20 object-cover bg-stone-100" />
                  <div className="p-2">
                    <p className="text-[10px] text-stone-400 truncate">{p.brand}</p>
                    <p className="text-xs font-semibold text-stone-800 truncate leading-tight">{p.name}</p>
                  </div>
                </div>
              ))}
            </div>
          </div>
          <div className="bg-violet-50 border border-violet-100 rounded-2xl p-4">
            <p className="text-xs font-bold text-violet-700 mb-1">💡 뷰티 팁</p>
            <p className="text-xs text-violet-600 leading-relaxed">
              마스카라는 개봉 후 3개월, 파운데이션은 6~12개월이 적정 사용 기간입니다.
            </p>
          </div>
        </div>
      </div>
    </div>
  );
}

// ─── Product List ─────────────────────────────────────────────────────────────

function ProductList({ onNavigate, initialFilter = "전체", onFilterChange, initialProduct = null, onProductOpened }: { onNavigate: (p: Page) => void; initialFilter?: Status | "전체" | "샘플" | "만료"; onFilterChange?: (f: Status | "전체" | "샘플" | "만료") => void; initialProduct?: Product | null; onProductOpened?: () => void }) {
  const [filter, setFilter] = useState<Status | "전체" | "샘플" | "만료">(initialFilter);
  function changeFilter(f: Status | "전체" | "샘플" | "만료") { setFilter(f); onFilterChange?.(f); }
  const [search, setSearch] = useState("");
  const [selected, setSelected] = useState<Product | null>(initialProduct);
  const [expiryMode, setExpiryMode] = useState<Record<number, "pao" | "expiry">>({});

  useEffect(() => {
    if (initialProduct) { setSelected(initialProduct); onProductOpened?.(); }
  }, []);

  if (selected) return <ProductDetail product={selected} onBack={() => setSelected(null)} />;

  const filtered = PRODUCTS
    .filter((p) => {
      if (filter === "전체") return true;
      if (filter === "샘플") return p.category === "샘플";
      if (filter === "만료") return p.stocks.some((s) => s.isCurrent && calcDday(effectiveExpiry(s).date) < 0);
      return p.stocks.some((s) => s.status === filter && s.isCurrent);
    })
    .filter((p) => !search || p.name.includes(search) || p.brand.includes(search));

  return (
    <div className="p-4 sm:p-6 max-w-5xl space-y-5">
      {/* Toolbar */}
      <div className="flex flex-wrap gap-3 items-center">
        <div className="relative flex-1 min-w-[200px] max-w-xs">
          <span className="absolute left-3 top-1/2 -translate-y-1/2 text-stone-400">{Ic.search}</span>
          <input
            value={search}
            onChange={(e) => setSearch(e.target.value)}
            placeholder="브랜드, 제품명 검색"
            className="w-full pl-9 pr-4 py-2 rounded-xl border border-stone-200 text-sm focus:outline-none focus:border-violet-400 focus:ring-2 focus:ring-violet-100 transition-all bg-white"
          />
        </div>
        <div className="overflow-x-auto scrollbar-hide">
        <div className="flex bg-stone-100 rounded-xl p-1 gap-0.5 min-w-max">
          {(["전체", "미개봉", "사용 중", "사용완료", "폐기", "샘플", "만료"] as const).map((f) => (
            <button
              key={f}
              onClick={() => changeFilter(f)}
              className={`px-3.5 py-1.5 rounded-lg text-xs font-semibold transition-all whitespace-nowrap ${
                filter === f
                  ? f === "만료" ? "bg-rose-50 text-rose-600 shadow-sm" : "bg-white text-violet-700 shadow-sm"
                  : "text-stone-500 hover:text-stone-700"
              }`}
            >
              {f}
            </button>
          ))}
        </div>
        </div>
        <span className="text-xs text-stone-400 ml-auto">{filtered.length}개</span>
      </div>

      {/* Grid */}
      <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-4">
        {filtered.map((p) => {
          const cur = p.stocks.find((s) => s.isCurrent) ?? p.stocks[0];
          const hasPao = !!(cur.openedDate && cur.openedExpiry);
          const mode = expiryMode[p.id] ?? (hasPao ? "pao" : "expiry");
          const showPao = mode === "pao" && hasPao;
          const displayDate = showPao ? cur.openedExpiry! : cur.expiryDate;
          const displayLabel = showPao ? "개봉 후 사용기한" : "유통기한";
          const d = calcDday(displayDate);
          const c = ddayColors(d);
          const unopenedCount = p.stocks.filter((s) => s.status === "미개봉").length;
          return (
            <div
              key={p.id}
              onClick={() => setSelected(p)}
              className="bg-white rounded-2xl border border-stone-100 overflow-hidden hover:shadow-lg hover:-translate-y-0.5 transition-all duration-200 text-left group cursor-pointer"
            >
              <div className="relative overflow-hidden">
                <img src={p.imageUrl} alt={p.name} className="w-full h-44 object-cover bg-stone-100 group-hover:scale-[1.02] transition-transform duration-300" />
                {/* D-day badge */}
                <div className={`absolute top-3 right-3 flex items-center gap-1 px-2.5 py-1 rounded-full text-xs font-bold shadow ${c.pill}`}>
                  <span className={`w-1.5 h-1.5 rounded-full ${c.dot}`} />
                  {fmtDday(d)}
                </div>
                {unopenedCount > 0 && (
                  <div className="absolute top-3 left-3 bg-white/90 backdrop-blur-sm text-violet-700 text-[10px] font-bold px-2 py-0.5 rounded-full shadow">
                    +{unopenedCount} 미개봉
                  </div>
                )}
                {/* Status overlay on bottom */}
                <div className="absolute bottom-0 left-0 right-0 h-12 bg-gradient-to-t from-black/20 to-transparent" />
              </div>
              <div className="p-4">
                <div className="flex items-start justify-between gap-2">
                  <div className="min-w-0">
                    <p className="text-[11px] text-stone-400 font-medium">{p.brand}</p>
                    <p className="text-sm font-bold text-stone-800 mt-0.5 truncate">{p.name}</p>
                  </div>
                  <Badge status={cur.status} />
                </div>
                <div className="flex flex-wrap gap-1.5 mt-2.5">
                  <Tag>{p.category}</Tag>
                  <Tag>{p.type}</Tag>
                  {p.color && <Tag>{p.color}</Tag>}
                </div>
                <div className="mt-3 pt-3 border-t border-stone-100 flex items-center text-xs text-stone-400 gap-1.5">
                  {hasPao ? (
                    <button
                      onClick={(e) => { e.stopPropagation(); setExpiryMode((prev) => ({ ...prev, [p.id]: mode === "pao" ? "expiry" : "pao" })); }}
                      className="flex items-center gap-1 text-violet-500 hover:text-violet-700 transition-colors font-medium shrink-0"
                      title="클릭하여 전환"
                    >
                      ⇄ {displayLabel}
                    </button>
                  ) : (
                    <span>{displayLabel}</span>
                  )}
                  <span className={`ml-auto font-semibold ${d < 0 ? "text-rose-600" : d <= 30 ? "text-amber-600" : "text-stone-600"}`}>{displayDate}</span>
                </div>
              </div>
            </div>
          );
        })}

        {/* Add card */}
        <button
          onClick={() => onNavigate("register")}
          className="bg-white rounded-2xl border-2 border-dashed border-stone-200 hover:border-violet-300 flex flex-col items-center justify-center p-8 gap-3 min-h-[300px] transition-all group"
        >
          <div className="w-12 h-12 rounded-full bg-stone-100 group-hover:bg-violet-100 flex items-center justify-center transition-colors">
            <span className="text-stone-400 group-hover:text-violet-600 transition-colors">{Ic.plus}</span>
          </div>
          <p className="text-sm font-medium text-stone-400 group-hover:text-violet-600 transition-colors">제품 추가하기</p>
        </button>
      </div>
    </div>
  );
}

// ─── Product Detail ───────────────────────────────────────────────────────────

function ProductDetail({ product, onBack }: { product: Product; onBack: () => void }) {
  const [activeStock, setActiveStock] = useState<number>(
    product.stocks.find((s) => s.isCurrent)?.id ?? product.stocks[0].id
  );
  const [editingProduct, setEditingProduct] = useState(false);
  const [editingStockId, setEditingStockId] = useState<number | null>(null);

  // 카테고리 목록
  const CATEGORY_OPTIONS = [
    "기초 > 토너", "기초 > 토너패드", "기초 > 세럼", "기초 > 앰플",
    "기초 > 크림", "기초 > 미스트", "기초 > 선크림",
    "색조 > 쿠션", "색조 > 파운데이션", "색조 > 아이", "색조 > 틴트",
    "색조 > 립밤", "색조 > 컨실러", "색조 > 블러셔", "색조 > 쉐딩",
    "색조 > 파우더", "색조 > 픽서",
    "바디 > 바디로션", "바디 > 바디크림", "바디 > 바디스크럽",
    "헤어 > 샴푸", "헤어 > 트리트먼트", "헤어 > 헤어오일", "헤어 > 헤어팩",
    "아이제품 > 렌즈", "아이제품 > 렌즈세척액", "아이제품 > 안약", "아이제품 > 인공눈물",
    "향수 > 향수", "향수 > 바디미스트",
  ];

  // 제품 편집 로컬 상태
  const [editName, setEditName] = useState(product.name);
  const [editBrand, setEditBrand] = useState(product.brand);
  const [editType, setEditType] = useState<"일반" | "샘플">(product.type === "샘플" ? "샘플" : "일반");
  const [editCategory, setEditCategory] = useState(product.category);
  const [editColor, setEditColor] = useState(product.color ?? "");
  const [editPaoMonths, setEditPaoMonths] = useState(product.stocks[0]?.paoMonths ? String(product.stocks[0].paoMonths) : "");
  const [editProductStatus, setEditProductStatus] = useState<Status>(product.stocks.find(s => s.isCurrent)?.status ?? "미개봉");
  const [showOptional, setShowOptional] = useState({ price: false, location: false });
  const [editPrice, setEditPrice] = useState(product.price ?? "");
  const [editLocation, setEditLocation] = useState(product.location ?? "");

  // 보유분 편집 로컬 상태
  const [editExpiry, setEditExpiry] = useState("");
  const [editOpened, setEditOpened] = useState("");
  const [editPao, setEditPao] = useState("");
  const [editStatus, setEditStatus] = useState<Status>("사용 중");

  function openStockEdit(stock: typeof product.stocks[0]) {
    setEditingStockId(stock.id);
    setEditExpiry(stock.expiryDate);
    setEditOpened(stock.openedDate ?? "");
    setEditPao(stock.paoMonths ? String(stock.paoMonths) : "");
    setEditStatus(stock.status);
  }

  const cur = product.stocks.find((s) => s.id === activeStock) ?? product.stocks[0];
  const { date, label, isOpened } = effectiveExpiry(cur);
  const d = calcDday(date);

  // 배너 토글 & 수정
  const hasBannerPao = !!(cur.openedDate && cur.openedExpiry);
  const [bannerMode, setBannerMode] = useState<"pao" | "expiry">(hasBannerPao ? "pao" : "expiry");
  const [editingBanner, setEditingBanner] = useState(false);
  const bannerDate = bannerMode === "pao" && hasBannerPao ? cur.openedExpiry! : cur.expiryDate;
  const bannerLabel = bannerMode === "pao" && hasBannerPao ? "개봉 후 사용기한" : "유통기한";
  const bannerD = calcDday(bannerDate);
  const [bannerDateDraft, setBannerDateDraft] = useState(bannerDate);

  return (
    <div className="p-4 sm:p-6 max-w-6xl">
      <button onClick={onBack} className="flex items-center gap-1.5 text-sm text-stone-500 hover:text-violet-600 mb-5 transition-colors">
        {Ic.chevLeft} 내 화장품
      </button>

      <div className="bg-white rounded-2xl border border-stone-100 overflow-hidden">
        {/* Product header */}
        <div className="p-6 border-b border-stone-100">
          {editingProduct ? (
            /* ── 제품 편집 폼 ── */
            <div className="flex gap-5">
              <img src={product.imageUrl} alt={product.name} className="w-24 h-24 rounded-2xl object-cover bg-stone-100 flex-shrink-0 shadow-sm self-start" />
              <div className="flex-1 min-w-0 space-y-4">
                <div className="flex items-center gap-2">
                  <span className="text-[10px] font-bold text-violet-600 bg-violet-50 border border-violet-100 px-2.5 py-1 rounded-full tracking-wide">제품 정보 수정</span>
                </div>

                {/* 1행: 타입 / 브랜드 / 제품명 / 카테고리 / 색상·호수 */}
                <div className="grid grid-cols-2 sm:grid-cols-3 lg:grid-cols-5 gap-2.5">
                  {/* 타입 — 드롭다운 */}
                  <div>
                    <label className="block text-xs font-medium text-stone-500 mb-1.5">타입</label>
                    <select value={editType} onChange={(e) => setEditType(e.target.value as "일반" | "샘플")}
                      className="w-full px-3 py-2.5 text-sm border border-stone-200 rounded-xl focus:outline-none focus:border-violet-400 focus:ring-2 focus:ring-violet-100 bg-stone-50 appearance-none transition-all">
                      <option value="일반">일반</option>
                      <option value="샘플">샘플</option>
                    </select>
                  </div>
                  {/* 브랜드 */}
                  <div>
                    <label className="block text-xs font-medium text-stone-500 mb-1.5">브랜드</label>
                    <input value={editBrand} onChange={(e) => setEditBrand(e.target.value)}
                      className="w-full px-3 py-2.5 text-sm border border-stone-200 rounded-xl focus:outline-none focus:border-violet-400 focus:ring-2 focus:ring-violet-100 bg-stone-50 transition-all" />
                  </div>
                  {/* 제품명 */}
                  <div>
                    <label className="block text-xs font-medium text-stone-500 mb-1.5">제품명</label>
                    <input value={editName} onChange={(e) => setEditName(e.target.value)}
                      className="w-full px-3 py-2.5 text-sm border border-stone-200 rounded-xl focus:outline-none focus:border-violet-400 focus:ring-2 focus:ring-violet-100 bg-stone-50 transition-all" />
                  </div>
                  {/* 카테고리 — 드롭다운 */}
                  <div>
                    <label className="block text-xs font-medium text-stone-500 mb-1.5">카테고리</label>
                    <select value={editCategory} onChange={(e) => setEditCategory(e.target.value)}
                      className="w-full px-3 py-2.5 text-sm border border-stone-200 rounded-xl focus:outline-none focus:border-violet-400 focus:ring-2 focus:ring-violet-100 bg-stone-50 appearance-none transition-all">
                      <option value="">선택</option>
                      {CATEGORY_OPTIONS.map((c) => <option key={c} value={c}>{c}</option>)}
                    </select>
                  </div>
                  {/* 색상/호수 */}
                  <div>
                    <label className="block text-xs font-medium text-stone-500 mb-1.5">색상/호수</label>
                    <input value={editColor} onChange={(e) => setEditColor(e.target.value)} placeholder="예: 체리쉬"
                      className="w-full px-3 py-2.5 text-sm border border-stone-200 rounded-xl focus:outline-none focus:border-violet-400 focus:ring-2 focus:ring-violet-100 bg-stone-50 transition-all" />
                  </div>
                </div>

                {/* 2행: 상태 / 개봉 후 사용기한 */}
                <div className="grid grid-cols-1 sm:grid-cols-2 gap-2.5">
                  {/* 상태 — 드롭다운 */}
                  <div>
                    <label className="block text-xs font-medium text-stone-500 mb-1.5">상태</label>
                    <select value={editProductStatus} onChange={(e) => setEditProductStatus(e.target.value as Status)}
                      className="w-full px-3 py-2.5 text-sm border border-stone-200 rounded-xl focus:outline-none focus:border-violet-400 focus:ring-2 focus:ring-violet-100 bg-stone-50 appearance-none transition-all">
                      <option value="미개봉">미사용</option>
                      <option value="사용 중">사용중</option>
                      <option value="사용완료">사용완료</option>
                      <option value="폐기">폐기</option>
                    </select>
                  </div>
                  {/* 개봉 후 사용기한 */}
                  <div>
                    <label className="block text-xs font-medium text-stone-500 mb-1.5">개봉 후 사용기한 <span className="text-stone-400 font-normal">(개월)</span></label>
                    <input type="number" value={editPaoMonths} onChange={(e) => setEditPaoMonths(e.target.value)} placeholder="예: 12"
                      className="w-full px-3 py-2.5 text-sm border border-stone-200 rounded-xl focus:outline-none focus:border-violet-400 focus:ring-2 focus:ring-violet-100 bg-stone-50 transition-all" />
                  </div>
                </div>

                {/* Optional 섹션 */}
                <div className="border border-dashed border-stone-200 rounded-xl p-3.5">
                  <div className="flex items-center justify-between mb-3">
                    <span className="text-[10px] font-bold text-stone-400 uppercase tracking-widest">Optional</span>
                    <div className="flex gap-2">
                      <button onClick={() => setShowOptional((p) => ({ ...p, price: !p.price }))}
                        className={`text-xs font-medium px-3 py-1 rounded-full border transition-all ${showOptional.price ? "bg-violet-50 text-violet-600 border-violet-200" : "text-stone-500 border-stone-200 hover:border-violet-300"}`}>
                        + 기본 가격
                      </button>
                      <button onClick={() => setShowOptional((p) => ({ ...p, location: !p.location }))}
                        className={`text-xs font-medium px-3 py-1 rounded-full border transition-all ${showOptional.location ? "bg-violet-50 text-violet-600 border-violet-200" : "text-stone-500 border-stone-200 hover:border-violet-300"}`}>
                        + 기본 보관 위치
                      </button>
                    </div>
                  </div>
                  {!showOptional.price && !showOptional.location && (
                    <p className="text-xs text-stone-300 text-center py-1">기본 가격이나 기본 보관 위치가 필요하면 추가해 주세요.</p>
                  )}
                  <div className="space-y-2.5">
                    {showOptional.price && (
                      <div>
                        <label className="block text-xs font-medium text-stone-500 mb-1.5">기본 가격</label>
                        <input type="number" placeholder="예: 15000" value={editPrice} onChange={(e) => setEditPrice(e.target.value)}
                          className="w-full px-3 py-2.5 text-sm border border-stone-200 rounded-xl focus:outline-none focus:border-violet-400 focus:ring-2 focus:ring-violet-100 bg-stone-50 transition-all" />
                      </div>
                    )}
                    {showOptional.location && (
                      <div>
                        <label className="block text-xs font-medium text-stone-500 mb-1.5">기본 보관 위치</label>
                        <input type="text" placeholder="예: 욕실 선반" value={editLocation} onChange={(e) => setEditLocation(e.target.value)}
                          className="w-full px-3 py-2.5 text-sm border border-stone-200 rounded-xl focus:outline-none focus:border-violet-400 focus:ring-2 focus:ring-violet-100 bg-stone-50 transition-all" />
                      </div>
                    )}
                  </div>
                </div>

                <div className="flex gap-2">
                  <button onClick={() => setEditingProduct(false)} className="flex-1 py-2.5 bg-[#7B5EA7] hover:bg-[#5C3E8A] text-white rounded-xl text-sm font-semibold transition-colors shadow-sm">저장</button>
                  <button onClick={() => setEditingProduct(false)} className="px-5 py-2.5 border border-stone-200 text-stone-500 rounded-xl text-sm font-medium hover:bg-stone-50 transition-colors">취소</button>
                </div>
              </div>
            </div>
          ) : (
            /* ── 제품 보기 모드 ── */
            <>
              {/* 상단: 제품명 + 액션 버튼 */}
              <div className="flex items-center justify-between gap-3 mb-4">
                <h2 className="text-xl font-bold text-stone-900 leading-tight">{editName}</h2>
                <div className="flex gap-2 shrink-0">
                  <button onClick={() => setEditingProduct(true)} className="p-2 border border-stone-200 rounded-xl text-stone-500 hover:border-violet-400 hover:text-violet-600 transition-all">{Ic.edit}</button>
                  <button className="p-2 border border-stone-200 rounded-xl text-stone-500 hover:border-rose-400 hover:text-rose-600 transition-all">{Ic.trash}</button>
                </div>
              </div>
              {/* 하단: 이미지 + 정보 그리드 나란히 */}
              <div className="flex flex-col sm:flex-row gap-5 items-start">
                <img src={product.imageUrl} alt={product.name} className="w-24 h-24 rounded-2xl object-cover bg-stone-100 flex-shrink-0 shadow-sm" />
                <div className="flex-1 min-w-0 divide-y divide-stone-100 border-t border-stone-100">
                  <div className="grid grid-cols-2 sm:grid-cols-3 py-2.5 gap-4">
                    {[
                      { label: "브랜드", value: editBrand },
                      { label: "제품명", value: editName },
                      { label: "카테고리", value: editCategory },
                    ].map(({ label, value }) => (
                      <div key={label}>
                        <p className="text-[10px] font-semibold text-stone-400 uppercase tracking-wider mb-0.5">{label}</p>
                        <p className="text-sm font-bold text-stone-800">{value}</p>
                      </div>
                    ))}
                  </div>
                  <div className="grid grid-cols-2 sm:grid-cols-3 py-2.5 gap-4">
                    {[
                      { label: "타입", value: editType },
                      { label: "색상/호수", value: product.color ?? "—" },
                      { label: "개봉 후 사용기한", value: product.stocks[0]?.paoMonths ? `${product.stocks[0].paoMonths}개월` : "—" },
                    ].map(({ label, value }) => (
                      <div key={label}>
                        <p className="text-[10px] font-semibold text-stone-400 uppercase tracking-wider mb-0.5">{label}</p>
                        <p className="text-sm font-bold text-stone-800">{value}</p>
                      </div>
                    ))}
                  </div>
                  <div className="flex flex-wrap gap-4 pt-2.5 text-xs text-stone-500">
                    <span>보유분 <strong className="text-stone-800">{product.stocks.length}개</strong></span>
                    <span>미개봉 <strong className="text-violet-700">{product.stocks.filter((s) => s.status === "미개봉").length}개</strong></span>
                    {editPrice && <span>기본가격 <strong className="text-stone-800">{Number(editPrice).toLocaleString()}원</strong></span>}
                    {editLocation && <span>보관위치 <strong className="text-stone-800">{editLocation}</strong></span>}
                  </div>
                </div>
              </div>
            </>
          )}
        </div>

        {/* Current expiry snapshot — compact strip */}
        <div className={`mx-6 my-3 px-4 py-2.5 rounded-xl border ${bannerD < 0 ? "bg-rose-50 border-rose-100" : bannerD <= 30 ? "bg-amber-50 border-amber-100" : "bg-violet-50 border-violet-100"}`}>
          {editingBanner ? (
            <div className="flex flex-wrap items-center gap-2">
              <div className="flex gap-1 flex-wrap">
                {(["pao", "expiry"] as const).filter((m) => m === "expiry" || hasBannerPao).map((m) => (
                  <button key={m} onClick={() => { setBannerMode(m); setBannerDateDraft(m === "pao" && hasBannerPao ? cur.openedExpiry! : cur.expiryDate); }}
                    className={`px-2.5 py-1 rounded-lg text-[11px] font-semibold border transition-all ${bannerMode === m ? "bg-violet-600 text-white border-violet-600" : "bg-white text-stone-500 border-stone-200"}`}>
                    {m === "pao" ? "개봉 후 사용기한" : "유통기한"}
                  </button>
                ))}
              </div>
              <input type="date" value={bannerDateDraft} onChange={(e) => setBannerDateDraft(e.target.value)}
                className="flex-1 min-w-[130px] text-xs border border-stone-200 rounded-lg px-2.5 py-1 focus:outline-none focus:border-violet-400 bg-white" />
              <button onClick={() => setEditingBanner(false)} className="px-3 py-1 bg-violet-600 text-white text-xs font-semibold rounded-lg hover:bg-violet-700 transition-colors">확인</button>
              <button onClick={() => setEditingBanner(false)} className="text-xs text-stone-400 hover:text-stone-600 transition-colors">취소</button>
            </div>
          ) : (
            <div className="flex items-center justify-between gap-3">
              <div className="flex items-center gap-3">
                {hasBannerPao ? (
                  <button onClick={() => setBannerMode((m) => m === "pao" ? "expiry" : "pao")}
                    className="text-xs text-stone-500 hover:text-violet-600 transition-colors flex items-center gap-1">
                    ⇄ {bannerLabel} 만료일
                  </button>
                ) : (
                  <p className="text-xs text-stone-500">{bannerLabel} 만료일</p>
                )}
                <p className={`text-sm font-bold ${bannerD < 0 ? "text-rose-700" : bannerD <= 30 ? "text-amber-700" : "text-violet-700"}`}>{bannerDateDraft !== bannerDate ? bannerDateDraft : bannerDate}</p>
              </div>
              <div className="flex items-center gap-2">
                <DdayPill date={bannerDate} compact />
                <button onClick={() => { setBannerDateDraft(bannerDate); setEditingBanner(true); }}
                  className="text-[11px] text-stone-400 hover:text-violet-600 transition-colors">수정</button>
              </div>
            </div>
          )}
        </div>

        {/* Stocks */}
        <div className="px-6 pb-6">
          <div className="flex items-center justify-between mb-3">
            <SectionLabel>보유분 ({product.stocks.length})</SectionLabel>
            <button className="flex items-center gap-1.5 text-xs text-violet-600 font-semibold hover:text-violet-800 transition-colors bg-violet-50 px-3 py-1.5 rounded-xl">
              {Ic.plus} 보유분 추가
            </button>
          </div>

          <div className="space-y-3">
            {product.stocks.map((stock, i) => {
              const exp = effectiveExpiry(stock);
              const sd = calcDday(exp.date);
              const active = stock.id === activeStock;
              const isEditing = editingStockId === stock.id;
              return (
                <div
                  key={stock.id}
                  onClick={() => { if (!isEditing) setActiveStock(stock.id); }}
                  className={`rounded-2xl border p-4 transition-all ${isEditing ? "border-violet-300 bg-white" : active ? "border-violet-200 bg-violet-50/50 cursor-pointer" : "border-stone-100 hover:border-stone-200 cursor-pointer"}`}
                >
                  <div className="flex items-center justify-between gap-3 mb-3">
                    <div className="flex items-center gap-2 flex-wrap">
                      <span className="text-xs font-bold text-stone-400">#{i + 1}</span>
                      {stock.isCurrent && <span className="text-[10px] bg-violet-600 text-white px-2 py-0.5 rounded-full font-bold">현재</span>}
                      <Badge status={isEditing ? editStatus : stock.status} />
                      {stock.reorder && <span className="text-[10px] bg-emerald-50 text-emerald-700 border border-emerald-200 px-2 py-0.5 rounded-full font-semibold">재구매 예정</span>}
                    </div>
                    <div className="flex items-center gap-2" onClick={(e) => e.stopPropagation()}>
                      {!isEditing && <DdayPill date={exp.date} compact />}
                      <button
                        onClick={() => isEditing ? setEditingStockId(null) : openStockEdit(stock)}
                        className={`transition-colors p-1 ${isEditing ? "text-violet-600" : "text-stone-300 hover:text-violet-500"}`}
                      >
                        {Ic.edit}
                      </button>
                      <button className="text-stone-300 hover:text-rose-500 transition-colors p-1">{Ic.trash}</button>
                      <button className="text-stone-300 hover:text-violet-500 transition-colors p-1">{Ic.pin}</button>
                    </div>
                  </div>

                  {isEditing ? (
                    /* ── 보유분 편집 폼 ── */
                    <div className="mt-1">
                      <div className="bg-stone-50 rounded-xl p-4 space-y-4 border border-stone-100">
                        {/* 상태 선택 — pill 버튼 방식 */}
                        <div>
                          <label className="block text-xs font-medium text-stone-500 mb-2">사용 상태</label>
                          <div className="flex flex-wrap gap-2">
                            {(["미개봉", "사용 중", "사용완료", "폐기"] as Status[]).map((s) => (
                              <button
                                key={s}
                                onClick={() => setEditStatus(s)}
                                className={`px-3.5 py-1.5 rounded-full text-xs font-semibold border transition-all ${
                                  editStatus === s
                                    ? "bg-[#7B5EA7] text-white border-[#7B5EA7] shadow-sm"
                                    : "bg-white text-stone-500 border-stone-200 hover:border-violet-300 hover:text-violet-600"
                                }`}
                              >
                                {s}
                              </button>
                            ))}
                          </div>
                        </div>

                        <div className="grid grid-cols-1 sm:grid-cols-3 gap-3">
                          <div>
                            <label className="block text-xs font-medium text-stone-500 mb-1.5">유통기한</label>
                            <input type="date" value={editExpiry} onChange={(e) => setEditExpiry(e.target.value)}
                              className="w-full px-3.5 py-2.5 text-sm bg-white border border-stone-200 rounded-xl focus:outline-none focus:border-violet-400 focus:ring-2 focus:ring-violet-100 transition-all" />
                          </div>
                          <div>
                            <label className="block text-xs font-medium text-stone-500 mb-1.5">개봉일</label>
                            <input type="date" value={editOpened} onChange={(e) => setEditOpened(e.target.value)}
                              className="w-full px-3.5 py-2.5 text-sm bg-white border border-stone-200 rounded-xl focus:outline-none focus:border-violet-400 focus:ring-2 focus:ring-violet-100 transition-all" />
                          </div>
                          <div>
                            <label className="block text-xs font-medium text-stone-500 mb-1.5">PAO <span className="text-stone-400 font-normal">(개월)</span></label>
                            <input type="number" value={editPao} onChange={(e) => setEditPao(e.target.value)} placeholder="예: 12"
                              className="w-full px-3.5 py-2.5 text-sm bg-white border border-stone-200 rounded-xl focus:outline-none focus:border-violet-400 focus:ring-2 focus:ring-violet-100 transition-all" />
                          </div>
                        </div>
                      </div>

                      <div className="flex gap-2 mt-3">
                        <button onClick={() => setEditingStockId(null)} className="flex-1 py-2.5 bg-[#7B5EA7] hover:bg-[#5C3E8A] text-white rounded-xl text-sm font-semibold transition-colors shadow-sm">저장</button>
                        <button onClick={() => setEditingStockId(null)} className="px-5 py-2.5 border border-stone-200 text-stone-500 rounded-xl text-sm font-medium hover:bg-stone-50 transition-colors">취소</button>
                      </div>
                    </div>
                  ) : (
                    /* ── 보유분 보기 모드 ── */
                    <div className="grid grid-cols-2 sm:grid-cols-4 gap-3 text-xs">
                      <div>
                        <p className="text-stone-400 mb-0.5">유통기한</p>
                        <p className="font-semibold text-stone-800">{stock.expiryDate}</p>
                      </div>
                      {stock.openedDate && (
                        <div>
                          <p className="text-stone-400 mb-0.5">개봉일</p>
                          <p className="font-semibold text-stone-800">{stock.openedDate}</p>
                        </div>
                      )}
                      {stock.openedExpiry && (
                        <div>
                          <p className="text-stone-400 mb-0.5">개봉 후 사용기한</p>
                          <p className={`font-semibold ${sd < 0 ? "text-rose-600" : sd <= 30 ? "text-amber-600" : "text-stone-800"}`}>{stock.openedExpiry}</p>
                        </div>
                      )}
                      <div>
                        <p className="text-stone-400 mb-0.5">등록일</p>
                        <p className="font-semibold text-stone-800">{stock.registeredDate}</p>
                      </div>
                    </div>
                  )}
                </div>
              );
            })}
          </div>
        </div>
      </div>
    </div>
  );
}

// ─── Register ─────────────────────────────────────────────────────────────────

function Register() {
  const [status, setStatus] = useState<Status>("미개봉");
  const [step, setStep] = useState(1);

  return (
    <div className="p-4 sm:p-6 max-w-5xl">
      {/* Step indicator */}
      <div className="flex items-center gap-2 mb-6">
        {[1, 2, 3].map((s) => (
          <div key={s} className="flex items-center gap-2">
            <button
              onClick={() => setStep(s)}
              className={`w-7 h-7 rounded-full text-xs font-bold transition-all flex items-center justify-center ${
                step === s ? "bg-violet-600 text-white" : step > s ? "bg-emerald-500 text-white" : "bg-stone-200 text-stone-500"
              }`}
            >
              {step > s ? Ic.check : s}
            </button>
            <span className={`text-xs font-medium hidden sm:inline ${step === s ? "text-violet-700" : "text-stone-400"}`}>
              {s === 1 ? "제품 정보" : s === 2 ? "이미지" : "보유분"}
            </span>
            {s < 3 && <span className="w-8 h-px bg-stone-200 mx-1" />}
          </div>
        ))}
      </div>

      <div className="bg-white rounded-2xl border border-stone-100 overflow-hidden">
        <div className="px-6 py-5 border-b border-stone-100 bg-gradient-to-r from-violet-50 to-rose-50">
          <h2 className="font-bold text-stone-800">
            {step === 1 ? "제품 정보 입력" : step === 2 ? "대표 이미지 설정" : "보유분 등록"}
          </h2>
          <p className="text-xs text-stone-400 mt-0.5">
            {step === 1 ? "제품의 브랜드, 이름, 카테고리를 입력하세요." : step === 2 ? "이미지를 검색하거나 URL을 직접 입력하세요." : "이 제품의 첫 번째 보유분을 등록하세요."}
          </p>
        </div>

        <div className="p-6 space-y-4">
          {step === 1 && (
            <>
              <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
                <div className="col-span-2"><Input label="브랜드명 *" placeholder="예: Laneige, NARS" /></div>
                <div className="col-span-2"><Input label="제품명 *" placeholder="예: 립 슬리핑 마스크" /></div>
                <Select label="제품 유형 *">
                  <option value="">선택하세요</option>
                  <option value="일반">일반</option>
                  <option value="샘플">샘플</option>
                </Select>
                <Select label="카테고리 *">
                  <option value="">선택하세요</option>
                  {["토너/스킨", "에센스/세럼", "로션/에멀전", "크림", "아이크림", "미스트", "오일", "앰플", "선크림/선스틱", "클렌저", "마스크팩", "필링/스크럽", "파운데이션", "쿠션", "비비/씨씨크림", "컨실러", "블러셔/하이라이터", "브론저", "아이섀도우", "아이라이너", "마스카라", "립스틱", "립틴트", "립글로스", "바디로션/오일", "바디워시", "핸드크림", "샴푸/린스", "헤어트리트먼트", "향수"].map((v) => <option key={v}>{v}</option>)}
                </Select>
                <Input label="색상·호수" placeholder="예: 21N, 베리, RD301" />
              </div>
            </>
          )}

          {step === 2 && (
            <>
              <div>
                <SectionLabel>이미지 검색</SectionLabel>
                <div className="flex gap-2 mb-4">
                  <div className="relative flex-1">
                    <span className="absolute left-3 top-1/2 -translate-y-1/2 text-stone-400">{Ic.search}</span>
                    <input
                      placeholder="제품명으로 검색"
                      className="w-full pl-9 pr-4 py-2.5 rounded-xl border border-stone-200 text-sm focus:outline-none focus:border-violet-400 transition-all bg-white"
                    />
                  </div>
                  <button className="px-4 py-2.5 bg-violet-600 text-white rounded-xl text-sm font-medium hover:bg-violet-700 transition-colors">검색</button>
                </div>
                {/* Search candidates */}
                <div className="grid grid-cols-2 sm:grid-cols-4 gap-2 mb-4">
                  {[
                    "https://images.unsplash.com/photo-1586495777744-4e6232bf2c38?w=120&h=120&fit=crop",
                    "https://images.unsplash.com/photo-1620916566398-39f1143ab7be?w=120&h=120&fit=crop",
                    "https://images.unsplash.com/photo-1512496015851-a90fb38ba796?w=120&h=120&fit=crop",
                    "https://images.unsplash.com/photo-1556229010-6c3f2c9ca5f8?w=120&h=120&fit=crop",
                  ].map((url, i) => (
                    <button key={i} className={`rounded-xl overflow-hidden border-2 transition-all ${i === 0 ? "border-violet-500 ring-2 ring-violet-100" : "border-stone-200 hover:border-violet-300"}`}>
                      <img src={url} alt="" className="w-full h-20 object-cover bg-stone-100" />
                    </button>
                  ))}
                </div>
              </div>
              <div>
                <SectionLabel>직접 URL 입력</SectionLabel>
                <div className="flex gap-2">
                  <Input label="" placeholder="https://..." className="flex-1" />
                  <button className="px-4 py-2.5 border border-stone-200 text-stone-600 rounded-xl text-sm hover:border-violet-300 hover:text-violet-600 transition-all self-end">검증</button>
                </div>
              </div>
            </>
          )}

          {step === 3 && (
            <>
              <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
                <Select label="초기 상태 *" value={status} onChange={(e) => setStatus(e.target.value as Status)}>
                  {(["미개봉", "사용 중"] as Status[]).map((v) => <option key={v}>{v}</option>)}
                </Select>
                <Input label="유통기한 *" type="date" />
                {status === "사용 중" && (
                  <>
                    <Input label="개봉일 *" type="date" />
                    <Input label="개봉 후 사용기한 (개월)" type="number" placeholder="예: 6, 12" />
                  </>
                )}
                <div className="col-span-2">
                  <label className="flex items-center gap-3 cursor-pointer">
                    <div className="relative">
                      <input type="checkbox" className="sr-only peer" />
                      <div className="w-9 h-5 bg-stone-200 rounded-full peer-checked:bg-violet-500 transition-colors" />
                      <div className="absolute left-0.5 top-0.5 w-4 h-4 bg-white rounded-full shadow transition-transform peer-checked:translate-x-4" />
                    </div>
                    <span className="text-sm text-stone-600">별도 재구매 예정</span>
                  </label>
                </div>
              </div>
              {/* Notification options */}
              <div className="bg-stone-50 rounded-xl p-4">
                <p className="text-xs font-bold text-stone-500 uppercase tracking-wider mb-3">알림 설정</p>
                <div className="space-y-2">
                  {["30일 전 알림", "14일 전 알림", "7일 전 알림", "만료일 당일"].map((opt) => (
                    <label key={opt} className="flex items-center gap-2.5 cursor-pointer">
                      <input type="checkbox" defaultChecked={opt !== "만료일 당일"} className="rounded accent-violet-600" />
                      <span className="text-xs text-stone-600">{opt}</span>
                    </label>
                  ))}
                </div>
              </div>
            </>
          )}
        </div>

        <div className="px-6 pb-6 flex gap-3">
          {step > 1 && (
            <button onClick={() => setStep(step - 1)} className="flex-1 py-2.5 border border-stone-200 rounded-xl text-sm font-medium text-stone-600 hover:border-stone-300 transition-all">
              이전
            </button>
          )}
          {step < 3 ? (
            <button onClick={() => setStep(step + 1)} className="flex-1 py-2.5 bg-violet-600 hover:bg-violet-700 text-white rounded-xl text-sm font-semibold transition-all shadow-sm">
              다음
            </button>
          ) : (
            <button className="flex-1 py-2.5 bg-violet-600 hover:bg-violet-700 text-white rounded-xl text-sm font-semibold transition-all shadow-sm">
              등록 완료
            </button>
          )}
        </div>
      </div>
    </div>
  );
}

// ─── Notifications ────────────────────────────────────────────────────────────

function Notifications({ onNavigate, onSelectProduct }: { onNavigate?: (p: Page) => void; onSelectProduct?: (p: Product) => void }) {
  const [tab, setTab] = useState<"전체" | "읽지않음">("읽지않음");
  const [readIds, setReadIds] = useState<number[]>([4, 5]);
  const [deadlineFor, setDeadlineFor] = useState<number | null>(null);
  const [deadlineType, setDeadlineType] = useState<"사용기한" | "유통기한" | null>(null);
  const [deadlineDate, setDeadlineDate] = useState("");

  const baseItems = [
    { id: 1, product: PRODUCTS[3], type: "danger", message: "세라마이딘 크림의 개봉 후 사용기한이 만료되었습니다.", time: "방금 전" },
    { id: 2, product: PRODUCTS[1], type: "warning", message: "퍼스트 케어 에센스 개봉 후 만료일이 22일 남았습니다.", time: "1시간 전" },
    { id: 3, product: PRODUCTS[0], type: "warning", message: "립 슬리핑 마스크 개봉 후 사용기한이 임박했습니다.", time: "3시간 전" },
    { id: 4, product: PRODUCTS[5], type: "info", message: "그린티 씨드 세럼이 등록되었습니다.", time: "2일 전" },
    { id: 5, product: PRODUCTS[4], type: "success", message: "블랙 쿠션 보유분 #1 사용완료 처리되었습니다.", time: "5일 전" },
  ];
  const items = baseItems.map((i) => ({ ...i, read: readIds.includes(i.id) }));
  const unreadCount = items.filter((i) => !i.read).length;
  const shown = tab === "읽지않음" ? items.filter((i) => !i.read) : items;

  function markRead(id: number) { setReadIds((prev) => prev.includes(id) ? prev : [...prev, id]); }
  function markAllRead() { setReadIds(baseItems.map((i) => i.id)); }

  const typeStyle = (t: string) => ({
    danger: { border: "border-rose-100", dot: "bg-rose-500" },
    warning: { border: "border-amber-100", dot: "bg-amber-400" },
    info: { border: "border-stone-100", dot: "bg-violet-400" },
    success: { border: "border-emerald-100", dot: "bg-emerald-500" },
  }[t] ?? { border: "border-stone-100", dot: "bg-stone-400" });

  return (
    <div className="p-4 sm:p-6 max-w-2xl space-y-4">
      <div className="flex items-center justify-between">
        <div className="flex gap-2">
          {(["읽지않음", "전체"] as const).map((t) => (
            <button key={t} onClick={() => setTab(t)} className={`px-4 py-1.5 rounded-full text-xs font-semibold transition-all ${tab === t ? "bg-violet-600 text-white" : "bg-white text-stone-600 border border-stone-200"}`}>
              {t} {t === "읽지않음" && unreadCount > 0 && <span className="ml-1 bg-rose-500 text-white text-[9px] font-bold px-1.5 py-0.5 rounded-full">{unreadCount}</span>}
            </button>
          ))}
        </div>
        <button onClick={markAllRead} className="text-xs text-violet-600 font-medium hover:text-violet-800 transition-colors">모두 읽음</button>
      </div>

      {shown.map((n) => {
        const ts = typeStyle(n.type);
        return (
          <div key={n.id} className={`flex gap-4 p-4 bg-white rounded-2xl border ${ts.border} hover:shadow-sm transition-all ${!n.read ? "ring-1 ring-offset-1 ring-violet-100" : "opacity-70"}`}>
            <img src={n.product.imageUrl} alt="" className="w-10 h-10 rounded-xl object-cover bg-stone-100 flex-shrink-0" />
            <div className="flex-1 min-w-0">
              <div className="flex items-center gap-2 mb-0.5">
                <span className={`w-1.5 h-1.5 rounded-full flex-shrink-0 ${ts.dot}`} />
                <span className="text-[11px] font-medium text-stone-400">{n.product.brand} · {n.time}</span>
                {!n.read && <span className="ml-auto w-2 h-2 bg-violet-500 rounded-full flex-shrink-0" />}
              </div>
              <p className="text-sm text-stone-700">{n.message}</p>
              <div className="flex gap-2 mt-2 items-center">
                <button onClick={() => { markRead(n.id); onSelectProduct?.(n.product); }} className="text-xs text-violet-600 font-medium hover:text-violet-800 transition-colors">제품 확인</button>
                <span className="text-stone-200">·</span>
                <button onClick={() => { setDeadlineFor(n.id); setDeadlineType(null); setDeadlineDate(""); }} className="text-xs text-stone-400 hover:text-stone-600 transition-colors">기한 결정</button>
                <span className="text-stone-200">·</span>
                <button onClick={() => markRead(n.id)} className={`text-xs transition-colors ${n.read ? "text-stone-300 cursor-default" : "text-stone-400 hover:text-stone-600"}`}>{n.read ? "읽음 ✓" : "읽음"}</button>
              </div>

              {/* 기한 결정 인라인 패널 */}
              {deadlineFor === n.id && (() => {
                const cur = n.product.stocks.find((s) => s.isCurrent) ?? n.product.stocks[0];
                const paoDate = cur?.openedExpiry ?? null;
                const expiryDate = cur?.expiryDate ?? null;
                const options: { type: "사용기한" | "유통기한"; date: string }[] = [];
                if (paoDate) options.push({ type: "사용기한", date: paoDate });
                if (expiryDate) options.push({ type: "유통기한", date: expiryDate });
                return (
                  <div className="mt-3 p-3 bg-stone-50 rounded-xl border border-stone-200 space-y-2">
                    <p className="text-xs font-semibold text-stone-600">기한 유형 선택</p>
                    <div className="flex flex-col gap-2">
                      {options.map(({ type, date }) => (
                        <button key={type} onClick={() => setDeadlineType(type)}
                          className={`w-full py-2 px-3 rounded-xl text-xs font-semibold border transition-all text-left flex items-center justify-between ${deadlineType === type ? "bg-violet-600 text-white border-violet-600" : "bg-white text-stone-600 border-stone-200 hover:border-violet-300"}`}>
                          <span>{type}</span>
                          <span className="font-normal opacity-80">{date}</span>
                        </button>
                      ))}
                    </div>
                    <div className="flex gap-2 justify-end pt-1">
                      <button onClick={() => { setDeadlineFor(null); markRead(n.id); }} disabled={!deadlineType}
                        className="px-4 py-1.5 bg-violet-600 text-white text-xs font-semibold rounded-lg hover:bg-violet-700 transition-colors disabled:opacity-40 disabled:cursor-not-allowed">확인</button>
                      <button onClick={() => setDeadlineFor(null)} className="px-3 py-1.5 text-stone-400 text-xs hover:text-stone-600 transition-colors">취소</button>
                    </div>
                  </div>
                );
              })()}
            </div>
          </div>
        );
      })}

      {shown.length === 0 && (
        <div className="bg-white rounded-2xl border border-stone-100 p-12 text-center">
          <p className="text-3xl mb-3">🎉</p>
          <p className="text-sm font-semibold text-stone-700">읽지 않은 알림이 없어요</p>
          <p className="text-xs text-stone-400 mt-1">모든 알림을 확인했습니다.</p>
        </div>
      )}
    </div>
  );
}

// ─── Stats ────────────────────────────────────────────────────────────────────

function Stats() {
  const [holdingTab, setHoldingTab] = useState<"category" | "brand">("category");

  // 상단 KPI
  const kpis = [
    { label: "사용완료", value: 2, sub: "끝까지 사용한 보유 제품", color: "text-emerald-700", bg: "bg-emerald-50", accent: "#d1fae5" },
    { label: "폐기", value: 0, sub: "폐기 처리한 보유 제품", color: "text-rose-600", bg: "bg-rose-50", accent: "#ffe4e6" },
    { label: "재구매 제품", value: 0, sub: "아직 재구매 제품이 없어요.", color: "text-violet-700", bg: "bg-violet-50", accent: "#ede9fe" },
  ];

  // 제품별 사용 결과
  const productResults = [
    { name: "스킨푸드 당근패드", total: 1, holding: 0, done: 1, discarded: 0, rate: 100 },
    { name: "헤라 센슈얼 누드 글로스 체리쉬", total: 1, holding: 0, done: 1, discarded: 0, rate: 100 },
  ];

  // 현재 보유 비율 (카테고리 / 브랜드)
  const holdingByCategory = [
    { name: "스킨케어", count: 5, pct: 42 },
    { name: "색조", count: 4, pct: 33 },
    { name: "립", count: 2, pct: 17 },
    { name: "기타", count: 1, pct: 8 },
  ];
  const holdingByBrand = [
    { name: "Laneige", count: 4, pct: 33 },
    { name: "Dr.Jart+", count: 3, pct: 25 },
    { name: "NARS", count: 3, pct: 25 },
    { name: "기타", count: 2, pct: 17 },
  ];
  const holdingData = holdingTab === "category" ? holdingByCategory : holdingByBrand;

  // 월별 사용 결과
  const monthly = [
    { month: "2026.04", done: 0, disc: 0 },
    { month: "2026.05", done: 0, disc: 0 },
    { month: "2026.06", done: 0, disc: 0 },
    { month: "2026.07", done: 0, disc: 0 },
    { month: "2026.08", done: 0, disc: 0 },
    { month: "2026.09", done: 2, disc: 0 },
  ];
  const maxMonthly = Math.max(...monthly.map((m) => m.done + m.disc), 1);

  // 카테고리별 사용 결과
  const categoryResults = [
    { name: "토너패드", done: 1, disc: 0, rate: 100 },
    { name: "틴트", done: 1, disc: 0, rate: 100 },
    { name: "세럼", done: 0, disc: 1, rate: 0 },
  ];

  return (
    <div className="p-4 sm:p-6 max-w-6xl space-y-5">

      {/* ── 상단 KPI 3개 ── */}
      <div className="grid grid-cols-1 sm:grid-cols-3 gap-4">
        {kpis.map((k) => (
          <div key={k.label} className="bg-white rounded-2xl border border-stone-100 p-5 relative overflow-hidden">
            <div className="absolute top-3 right-3 w-12 h-12 rounded-full opacity-40" style={{ backgroundColor: k.accent }} />
            <p className="text-xs text-stone-500 mb-2">{k.label}</p>
            <p className={`text-4xl font-bold ${k.color} mb-2`}>{k.value}</p>
            <p className="text-xs text-stone-400 leading-snug">{k.sub}</p>
          </div>
        ))}
      </div>

      {/* ── 제품별 사용 결과 + 현재 보유 비율 ── */}
      <div className="grid md:grid-cols-2 gap-5">
        {/* 제품별 사용 결과 */}
        <div className="bg-white rounded-2xl border border-stone-100 p-5">
          <h3 className="text-base font-bold text-stone-900 mb-1">제품별 사용 결과</h3>
          <p className="text-xs text-stone-400 mb-4">어떤 제품을 실제로 많이 사용하고 끝까지 썼는지 확인해요.</p>
          <div className="space-y-2.5">
            {productResults.map((p) => (
              <div key={p.name} className="border border-stone-100 rounded-xl px-4 py-3">
                <div className="flex items-start justify-between gap-2">
                  <p className="text-xs font-medium text-stone-700 leading-snug flex-1">{p.name}</p>
                  <span className="text-xs font-bold text-violet-600 shrink-0">사용율 {p.rate}%</span>
                </div>
                <p className="text-[11px] text-stone-400 mt-1.5">
                  전체 등록 {p.total}개 · 현재 보유 {p.holding}개 · 사용완료 {p.done}개 · 폐기 {p.discarded}개
                </p>
                <div className="h-1.5 bg-stone-100 rounded-full mt-2 overflow-hidden">
                  <div className="h-full bg-violet-400 rounded-full" style={{ width: `${p.rate}%` }} />
                </div>
              </div>
            ))}
          </div>
        </div>

        {/* 현재 보유 비율 */}
        <div className="bg-white rounded-2xl border border-stone-100 p-5">
          <h3 className="text-base font-bold text-stone-900 mb-1">현재 보유 비율</h3>
          <p className="text-xs text-stone-400 mb-4">미개봉과 사용 중인 보유 제품만 기준으로 구성합니다.</p>
          <div className="flex gap-1.5 mb-4">
            {(["category", "brand"] as const).map((t) => (
              <button
                key={t}
                onClick={() => setHoldingTab(t)}
                className={"px-4 py-1.5 rounded-full text-xs font-semibold transition-all " + (holdingTab === t ? "bg-[#7B5EA7] text-white" : "bg-stone-100 text-stone-500 hover:text-stone-700")}
              >
                {t === "category" ? "카테고리" : "브랜드"}
              </button>
            ))}
          </div>
          <div className="space-y-3">
            {holdingData.map((d) => (
              <div key={d.name}>
                <div className="flex justify-between text-xs mb-1.5">
                  <span className="font-medium text-stone-700">{d.name}</span>
                  <span className="text-stone-400">{d.count}개 · {d.pct}%</span>
                </div>
                <div className="h-2 bg-stone-100 rounded-full overflow-hidden">
                  <div className="h-full bg-violet-400 rounded-full transition-all duration-500" style={{ width: `${d.pct}%` }} />
                </div>
              </div>
            ))}
          </div>
        </div>
      </div>

      {/* ── 월별 사용 결과 + 카테고리별 사용 결과 ── */}
      <div className="grid md:grid-cols-2 gap-5">
        {/* 월별 사용 결과 */}
        <div className="bg-white rounded-2xl border border-stone-100 p-5">
          <h3 className="text-base font-bold text-stone-900 mb-1">월별 사용 결과</h3>
          <p className="text-xs text-stone-400 mb-3">최근 6개월의 사용완료와 폐기 흐름을 비교합니다.</p>
          <div className="flex items-center gap-3 mb-4 text-[11px] text-stone-500">
            <span className="flex items-center gap-1"><span className="w-2 h-2 rounded-full bg-violet-400 inline-block" />사용완료</span>
            <span className="flex items-center gap-1"><span className="w-2 h-2 rounded-full bg-rose-400 inline-block" />폐기</span>
          </div>
          <div className="flex items-end gap-2">
            {monthly.map((m) => (
              <div key={m.month} className="flex-1 flex flex-col items-center gap-1">
                <div className="w-full flex flex-col items-center gap-0.5" style={{ height: "80px", justifyContent: "flex-end" }}>
                  {m.done > 0 && (
                    <div className="w-full rounded-t-md bg-violet-400" style={{ height: `${(m.done / maxMonthly) * 70}px` }} />
                  )}
                  {m.disc > 0 && (
                    <div className="w-full bg-rose-400" style={{ height: `${(m.disc / maxMonthly) * 70}px` }} />
                  )}
                  {m.done === 0 && m.disc === 0 && (
                    <div className="w-full rounded-md bg-stone-100" style={{ height: "6px" }} />
                  )}
                </div>
                <p className="text-[9px] text-stone-400 text-center leading-tight">{m.month}</p>
                <p className="text-[9px] text-stone-300 text-center leading-tight">완료 {m.done}·폐기 {m.disc}</p>
              </div>
            ))}
          </div>
        </div>

        {/* 카테고리별 사용 결과 */}
        <div className="bg-white rounded-2xl border border-stone-100 p-5">
          <h3 className="text-base font-bold text-stone-900 mb-1">카테고리별 사용 결과</h3>
          <p className="text-xs text-stone-400 mb-4">사용완료와 폐기를 함께 비교해 폐기율을 확인합니다.</p>
          <div className="space-y-4">
            {categoryResults.map((c) => (
              <div key={c.name}>
                <div className="flex justify-between text-xs mb-1.5">
                  <span className="font-semibold text-stone-800">{c.name}</span>
                  <span className="font-semibold text-violet-600">사용율 {c.rate}%</span>
                </div>
                <div className="h-2 bg-stone-100 rounded-full overflow-hidden">
                  <div className="h-full bg-violet-400 rounded-full transition-all duration-500" style={{ width: `${c.rate}%` }} />
                </div>
                <p className="text-[11px] text-stone-400 mt-1">사용완료 {c.done} · 폐기 {c.disc}</p>
              </div>
            ))}
          </div>
        </div>
      </div>

    </div>
  );
}

// ─── Chatbot ──────────────────────────────────────────────────────────────────

function Chatbot() {
  const [connected, setConnected] = useState(false);
  const [cmdTab, setCmdTab] = useState<"today" | "expiry" | "status" | "myproduct">("today");

  const cmdCategories = {
    today: {
      label: "오늘의 추천",
      desc: "오늘 먼저 사용하면 좋은 제품을 확인합니다.",
      commands: ["오늘 뭐부터 써야 해?"],
    },
    expiry: {
      label: "기한 관리",
      desc: "임박했거나 이미 만료된 제품을 확인합니다.",
      commands: ["임박 제품 알려줘", "만료 제품 보여줘"],
    },
    status: {
      label: "제품 상태",
      desc: "현재 사용 중인 제품을 확인합니다.",
      commands: ["사용중인 제품 보여줘"],
    },
    myproduct: {
      label: "내 제품",
      desc: "보유 제품, 챗봇 간편 등록과 계정 연결 정보를 관리합니다.",
      commands: [
        "내 제품 목록",
        "제품 등록",
        "간편 등록 방법",
        "간편등록 브랜드 / 제품명 / 유통기한 / 수량 / 미개봉",
        "간편등록 브랜드 / 제품명 / 유통기한 / 수량 / 사용중 / 개봉일",
        "연결 상태",
        "연결 해제",
      ],
    },
  } as const;

  const currentCmd = cmdCategories[cmdTab];

    return (
    <div className="p-4 sm:p-6">
      <div className="flex flex-col lg:flex-row gap-5 items-start max-w-6xl">

        {/* ── 왼쪽: 챗봇 연결 카드 ── */}
        <div className="w-full lg:w-80 shrink-0 bg-white rounded-2xl border border-stone-100 overflow-hidden">
          {/* 헤더 */}
          <div
            className="px-7 pt-8 pb-7 relative overflow-hidden"
            style={{ background: "linear-gradient(145deg, #ede9f8 0%, #d8cff2 60%, #c9bfec 100%)" }}
          >
            {/* 배경 원형 장식 */}
            <div className="absolute -right-8 -top-8 w-36 h-36 rounded-full bg-white/20" />
            <div className="absolute -right-2 top-12 w-20 h-20 rounded-full bg-white/15" />

            {/* 아이콘 */}
            <div className="relative w-14 h-14 bg-white rounded-2xl shadow-sm flex items-center justify-center mb-5">
              <svg viewBox="0 0 24 24" fill="none" className="w-7 h-7 text-violet-500" stroke="currentColor" strokeWidth="1.8" strokeLinecap="round" strokeLinejoin="round"><path d="M21 15a2 2 0 0 1-2 2H7l-4 4V5a2 2 0 0 1 2-2h14a2 2 0 0 1 2 2z"/><circle cx="9" cy="10" r="1" fill="currentColor" stroke="none"/><circle cx="12" cy="10" r="1" fill="currentColor" stroke="none"/><circle cx="15" cy="10" r="1" fill="currentColor" stroke="none"/></svg>
              {connected && (
                <span className="absolute -top-1 -right-1 w-4 h-4 bg-emerald-400 border-2 border-white rounded-full" />
              )}
            </div>

            <h2 className="font-display italic text-[#5C3E8A] text-2xl leading-tight mb-1">챗봇 연결</h2>
            <p className="text-violet-500/80 text-xs leading-relaxed">
              카카오 챗봇으로 BeautyShelf를<br />손쉽게 연동하세요
            </p>

            {/* 연결 상태 배지 */}
            <div className={`mt-4 inline-flex items-center gap-1.5 text-[11px] font-semibold px-3 py-1 rounded-full ${connected ? "bg-emerald-100 text-emerald-700" : "bg-white/60 text-violet-500"}`}>
              <span className={`w-1.5 h-1.5 rounded-full ${connected ? "bg-emerald-500" : "bg-violet-400"}`} />
              {connected ? "연결됨" : "미연결"}
            </div>
          </div>

          <div className="p-6 space-y-4">
            {/* 연결 코드 */}
            <div>
              <p className="text-[10px] font-bold text-stone-400 uppercase tracking-widest mb-2">내 연결 코드</p>
              <div className="flex items-center gap-2 bg-violet-50 border border-violet-100 rounded-xl px-4 py-2.5">
                <code className="flex-1 text-sm font-mono text-violet-700 tracking-wide">BSK-2026-MINJI-8F7A</code>
                <button className="shrink-0 text-xs font-semibold text-violet-500 hover:text-violet-800 bg-white border border-violet-200 px-2.5 py-1 rounded-lg transition-colors">
                  복사
                </button>
              </div>
            </div>

            {/* 연결 방법 */}
            <div>
              <p className="text-[11px] font-bold text-stone-500 uppercase tracking-wider mb-3">연결 방법</p>
              <div className="space-y-2.5">
                {[
                  { step: "카카오 채널 '뷰티쉘프봇' 추가", icon: "💬" },
                  { step: "채팅창에 위 연결 코드 입력", icon: "🔑" },
                  { step: "연동 완료 후 챗봇으로 제품 조회", icon: "✅" },
                ].map((s, i) => (
                  <div key={i} className="flex items-center gap-3 bg-stone-50 rounded-xl px-3 py-2.5">
                    <span className="w-6 h-6 bg-white border border-stone-200 rounded-lg text-[11px] flex items-center justify-center font-bold text-violet-600 shrink-0 shadow-sm">
                      {i + 1}
                    </span>
                    <span className="text-xs text-stone-600 leading-snug">{s.step}</span>
                  </div>
                ))}
              </div>
            </div>

            {/* 카카오 버튼 */}
            <button
              onClick={() => setConnected(!connected)}
              className={`w-full py-3 rounded-xl text-sm font-bold transition-all flex items-center justify-center gap-2 ${
                connected
                  ? "bg-violet-50 text-violet-700 border border-violet-200 hover:bg-violet-100"
                  : "bg-[#FEE500] hover:bg-[#F5DC00] text-stone-900 shadow-sm hover:shadow-md"
              }`}
            >
              {connected ? (
                <><span>✓</span> 카카오 연결됨</>
              ) : (
                <><span>💬</span> 카카오 챗봇 연결하기</>
              )}
            </button>

            {connected && (
              <button className="w-full py-2 border border-stone-200 text-stone-400 rounded-xl text-xs font-medium hover:border-rose-200 hover:text-rose-500 transition-colors">
                연결 해제
              </button>
            )}
          </div>
        </div>

        {/* ── 오른쪽: COMMANDS 패널 ── */}
        <div className="flex-1 bg-white rounded-2xl border border-stone-100 p-6">
          <p className="text-[10px] font-bold text-stone-400 uppercase tracking-widest mb-1">Commands</p>
          <h3 className="text-xl font-bold text-stone-900 mb-1">무엇을 확인할까요?</h3>
          <p className="text-xs text-stone-400 mb-5 leading-relaxed">카테고리를 선택하면 카카오톡에서 사용할 수 있는 명령어를 확인할 수 있습니다.</p>

          {/* 탭 */}
          <div className="flex flex-wrap gap-2 mb-5">
            {(Object.entries(cmdCategories) as [typeof cmdTab, typeof currentCmd][]).map(([key, cat]) => (
              <button
                key={key}
                onClick={() => setCmdTab(key)}
                className={"px-4 py-1.5 rounded-full text-sm font-medium border transition-all " +
                  (cmdTab === key
                    ? "bg-[#7B5EA7] text-white border-[#7B5EA7]"
                    : "bg-white text-stone-600 border-stone-200 hover:border-violet-300 hover:text-violet-700")}
              >
                {cat.label}
              </button>
            ))}
          </div>

          {/* 선택된 카테고리 */}
          <div>
            <p className="text-sm font-bold text-stone-800 mb-1">{currentCmd.label}</p>
            <p className="text-xs text-stone-400 mb-4">{currentCmd.desc}</p>
            <div className="space-y-2">
              {currentCmd.commands.map((cmd) => (
                <div key={cmd} className="flex items-center justify-between border border-stone-100 rounded-xl px-4 py-3 bg-stone-50/50 hover:bg-violet-50/40 transition-colors group">
                  <span className="text-sm font-medium text-stone-700">{cmd}</span>
                  <button className="text-xs text-violet-500 font-semibold opacity-0 group-hover:opacity-100 transition-opacity">복사</button>
                </div>
              ))}
            </div>
            <p className="text-[11px] text-stone-400 mt-4">명령어를 눌러 복사한 뒤 카카오톡 채팅창에 붙여넣어 보세요.</p>
          </div>
        </div>

      </div>
    </div>
  );
}

// ─── My Page ──────────────────────────────────────────────────────────────────

function MyPage({ onLogout }: { onLogout: () => void }) {
  // Profile edit
  const [editingProfile, setEditingProfile] = useState(false);
  const [nickname, setNickname] = useState("김민지");
  const [nicknameDraft, setNicknameDraft] = useState("김민지");

  // Account settings panel
  const [panel, setPanel] = useState<"none" | "account" | "notification" | "kakao">("none");

  // Account settings
  const [emailDraft] = useState("minji@email.com");
  const [realName, setRealName] = useState("김민지");
  const [birthDate, setBirthDate] = useState("1995-03-22");
  const [gender, setGender] = useState<"여성" | "남성" | "">("여성");
  const [currentPw, setCurrentPw] = useState("");
  const [newPw, setNewPw] = useState("");
  const [newPwConfirm, setNewPwConfirm] = useState("");
  const [pwMsg, setPwMsg] = useState("");

  // Notification settings
  const [notifExpiry, setNotifExpiry] = useState(true);
  const [notifDday, setNotifDday] = useState(true);
  const [notifDaysBefore, setNotifDaysBefore] = useState("7");
  const [kakaoAlert, setKakaoAlert] = useState(false);

  // Kakao
  const [kakaoLinked, setKakaoLinked] = useState(false);

  // Withdrawal
  const [withdrawModal, setWithdrawModal] = useState(false);
  const [withdrawPw, setWithdrawPw] = useState("");
  const [withdrawError, setWithdrawError] = useState("");

  function saveProfile() { setNickname(nicknameDraft); setEditingProfile(false); }

  function savePassword() {
    if (!currentPw) { setPwMsg("현재 비밀번호를 입력해주세요."); return; }
    if (newPw.length < 8) { setPwMsg("새 비밀번호는 8자 이상이어야 합니다."); return; }
    if (newPw !== newPwConfirm) { setPwMsg("새 비밀번호가 일치하지 않습니다."); return; }
    setPwMsg("비밀번호가 변경되었습니다.");
    setCurrentPw(""); setNewPw(""); setNewPwConfirm("");
  }

  function handleWithdraw() {
    if (!withdrawPw) { setWithdrawError("비밀번호를 입력해주세요."); return; }
    if (withdrawPw !== "test1234") { setWithdrawError("비밀번호가 올바르지 않습니다."); return; }
    onLogout();
  }

  const Toggle = ({ on, onToggle }: { on: boolean; onToggle: () => void }) => (
    <button onClick={onToggle} className={`relative w-10 h-5 rounded-full transition-colors ${on ? "bg-violet-500" : "bg-stone-200"}`}>
      <span className={`absolute top-0.5 w-4 h-4 bg-white rounded-full shadow-sm transition-all ${on ? "left-5" : "left-0.5"}`} />
    </button>
  );

  return (
    <div className="p-4 sm:p-6 max-w-4xl space-y-4">
      {/* Profile card */}
      <div className="bg-white rounded-2xl border border-stone-100 p-6">
        {!editingProfile ? (
          <div className="flex items-center gap-4">
            <div className="relative">
              <div className="w-16 h-16 rounded-2xl bg-gradient-to-br from-rose-300 to-violet-500 flex items-center justify-center text-white text-2xl font-bold">{nickname[0]}</div>
              <button className="absolute -bottom-1 -right-1 w-6 h-6 bg-white border border-stone-200 rounded-full flex items-center justify-center text-stone-500 hover:text-violet-600 transition-colors shadow-sm">
                {Ic.camera}
              </button>
            </div>
            <div className="flex-1">
              <h2 className="text-lg font-bold text-stone-900">{nickname}</h2>
              <p className="text-sm text-stone-400">{emailDraft}</p>
              <div className="flex items-center gap-2 mt-1.5">
                <span className="text-[10px] bg-violet-100 text-violet-700 px-2 py-0.5 rounded-full font-semibold">일반 회원</span>
                <span className="text-[10px] text-stone-400">2024.01.15 가입</span>
              </div>
            </div>
            <button onClick={() => { setNicknameDraft(nickname); setEditingProfile(true); }} className="text-xs text-violet-600 font-medium hover:text-violet-800 transition-colors">수정</button>
          </div>
        ) : (
          <div className="space-y-3">
            <p className="text-sm font-semibold text-stone-700">닉네임 수정</p>
            <input value={nicknameDraft} onChange={(e) => setNicknameDraft(e.target.value)}
              className="w-full border border-stone-200 rounded-xl px-3 py-2 text-sm focus:outline-none focus:border-violet-400 focus:ring-2 focus:ring-violet-100" />
            <div className="flex gap-2 justify-end">
              <button onClick={() => setEditingProfile(false)} className="px-4 py-1.5 text-xs text-stone-500 hover:text-stone-700 transition-colors">취소</button>
              <button onClick={saveProfile} className="px-4 py-1.5 bg-violet-600 text-white text-xs font-semibold rounded-lg hover:bg-violet-700 transition-colors">저장</button>
            </div>
          </div>
        )}
      </div>

      {/* Settings menu */}
      <div className="bg-white rounded-2xl border border-stone-100 overflow-hidden divide-y divide-stone-100">
        {([
          { key: "account", label: "계정 설정", desc: "이메일, 비밀번호 변경", icon: Ic.user },
          { key: "notification", label: "알림 설정", desc: "만료 알림 및 카카오 연동 설정", icon: Ic.bell },
          { key: "kakao", label: "카카오 연결", desc: "카카오 계정 연결/해제", icon: Ic.chat },
        ] as const).map((item) => (
          <div key={item.key}>
            <button onClick={() => setPanel(panel === item.key ? "none" : item.key)}
              className="w-full flex items-center gap-4 px-5 py-4 hover:bg-stone-50 transition-colors text-left">
              <span className="text-stone-400">{item.icon}</span>
              <div className="flex-1">
                <p className="text-sm font-semibold text-stone-800">{item.label}</p>
                <p className="text-xs text-stone-400">{item.desc}</p>
              </div>
              <span className={`text-stone-300 transition-transform ${panel === item.key ? "rotate-90" : ""}`}>{Ic.chevRight}</span>
            </button>

            {/* 계정 설정 패널 */}
            {panel === "account" && item.key === "account" && (
              <div className="px-5 pb-5 space-y-4 bg-stone-50 border-t border-stone-100">
                <div className="space-y-3 pt-4">
                  <div>
                    <p className="text-xs font-semibold text-stone-500 mb-1.5">이메일 <span className="text-stone-300 font-normal">(변경 불가)</span></p>
                    <div className="w-full border border-stone-100 rounded-xl px-3 py-2 text-sm bg-stone-50 text-stone-400 select-none">{emailDraft}</div>
                  </div>
                  <div>
                    <p className="text-xs font-semibold text-stone-500 mb-1.5">이름</p>
                    <input value={realName} onChange={(e) => setRealName(e.target.value)}
                      className="w-full border border-stone-200 rounded-xl px-3 py-2 text-sm bg-white focus:outline-none focus:border-violet-400 focus:ring-2 focus:ring-violet-100" />
                  </div>
                  <div className="flex flex-col sm:flex-row gap-3">
                    <div className="flex-1">
                      <p className="text-xs font-semibold text-stone-500 mb-1.5">생년월일</p>
                      <input type="date" value={birthDate} onChange={(e) => setBirthDate(e.target.value)}
                        className="w-full border border-stone-200 rounded-xl px-3 py-2 text-sm bg-white focus:outline-none focus:border-violet-400 focus:ring-2 focus:ring-violet-100" />
                    </div>
                    <div>
                      <p className="text-xs font-semibold text-stone-500 mb-1.5">성별</p>
                      <div className="flex gap-1">
                        {(["여성", "남성"] as const).map((g) => (
                          <button key={g} onClick={() => setGender(g)}
                            className={`px-4 py-2 rounded-xl text-xs font-semibold border transition-all ${gender === g ? "bg-violet-600 text-white border-violet-600" : "bg-white text-stone-600 border-stone-200 hover:border-violet-300"}`}>
                            {g}
                          </button>
                        ))}
                      </div>
                    </div>
                  </div>
                </div>
                <p className="text-xs font-semibold text-stone-500 pt-1">비밀번호 변경</p>
                {[
                  { label: "현재 비밀번호", val: currentPw, set: setCurrentPw },
                  { label: "새 비밀번호", val: newPw, set: setNewPw },
                  { label: "새 비밀번호 확인", val: newPwConfirm, set: setNewPwConfirm },
                ].map((f) => (
                  <input key={f.label} type="password" placeholder={f.label} value={f.val} onChange={(e) => f.set(e.target.value)}
                    className="w-full border border-stone-200 rounded-xl px-3 py-2 text-sm bg-white focus:outline-none focus:border-violet-400 focus:ring-2 focus:ring-violet-100" />
                ))}
                {pwMsg && <p className={`text-xs ${pwMsg.includes("변경") ? "text-emerald-600" : "text-rose-500"}`}>{pwMsg}</p>}
                <div className="flex justify-end">
                  <button onClick={savePassword} className="px-5 py-2 bg-violet-600 text-white text-xs font-semibold rounded-xl hover:bg-violet-700 transition-colors">저장</button>
                </div>
              </div>
            )}

            {/* 알림 설정 패널 */}
            {panel === "notification" && item.key === "notification" && (
              <div className="px-5 pb-5 space-y-4 bg-stone-50 border-t border-stone-100">
                <div className="pt-4 space-y-3">
                  {[
                    { label: "만료 임박 알림", desc: "유통기한이 임박한 제품 알림", on: notifExpiry, toggle: () => setNotifExpiry(!notifExpiry) },
                    { label: "D-day 알림", desc: "당일 만료 제품 알림", on: notifDday, toggle: () => setNotifDday(!notifDday) },
                    { label: "카카오 알림", desc: "카카오톡으로 알림 수신", on: kakaoAlert, toggle: () => setKakaoAlert(!kakaoAlert) },
                  ].map((row) => (
                    <div key={row.label} className="flex items-center justify-between bg-white rounded-xl px-4 py-3 border border-stone-100">
                      <div>
                        <p className="text-sm font-medium text-stone-800">{row.label}</p>
                        <p className="text-xs text-stone-400">{row.desc}</p>
                      </div>
                      <Toggle on={row.on} onToggle={row.toggle} />
                    </div>
                  ))}
                  <div className="bg-white rounded-xl px-4 py-3 border border-stone-100">
                    <p className="text-sm font-medium text-stone-800 mb-2">만료 며칠 전 알림</p>
                    <div className="flex gap-2">
                      {["3", "7", "14", "30"].map((d) => (
                        <button key={d} onClick={() => setNotifDaysBefore(d)}
                          className={`px-3 py-1.5 rounded-lg text-xs font-semibold border transition-all ${notifDaysBefore === d ? "bg-violet-600 text-white border-violet-600" : "bg-stone-50 text-stone-600 border-stone-200 hover:border-violet-300"}`}>
                          {d}일 전
                        </button>
                      ))}
                    </div>
                  </div>
                </div>
              </div>
            )}

            {/* 카카오 연결 패널 */}
            {panel === "kakao" && item.key === "kakao" && (
              <div className="px-5 pb-5 bg-stone-50 border-t border-stone-100">
                <div className="pt-4 bg-white rounded-xl px-4 py-4 border border-stone-100 flex items-center gap-4">
                  <div className="w-10 h-10 rounded-xl bg-[#FEE500] flex items-center justify-center text-[#3C1E1E] font-bold text-sm flex-shrink-0">K</div>
                  <div className="flex-1">
                    <p className="text-sm font-semibold text-stone-800">카카오 계정</p>
                    <p className="text-xs text-stone-400">{kakaoLinked ? "연결됨 · minji@kakao.com" : "연결되지 않음"}</p>
                  </div>
                  <button onClick={() => setKakaoLinked(!kakaoLinked)}
                    className={`px-4 py-1.5 rounded-lg text-xs font-semibold transition-all ${kakaoLinked ? "bg-stone-100 text-stone-600 hover:bg-stone-200" : "bg-[#FEE500] text-[#3C1E1E] hover:bg-yellow-300"}`}>
                    {kakaoLinked ? "연결 해제" : "연결하기"}
                  </button>
                </div>
                {kakaoLinked && (
                  <p className="text-xs text-stone-400 mt-2 px-1">카카오 연결 시 챗봇을 통해 알림을 받을 수 있습니다.</p>
                )}
              </div>
            )}
          </div>
        ))}
      </div>

      {/* Logout / Withdraw */}
      <div className="bg-white rounded-2xl border border-stone-100 overflow-hidden divide-y divide-stone-100">
        <button onClick={onLogout} className="w-full flex items-center gap-4 px-5 py-4 hover:bg-rose-50 transition-colors text-left">
          <span className="text-rose-400">{Ic.logout}</span>
          <span className="text-sm font-medium text-rose-600">로그아웃</span>
        </button>
        <button onClick={() => { setWithdrawPw(""); setWithdrawError(""); setWithdrawModal(true); }}
          className="w-full flex items-center gap-4 px-5 py-4 hover:bg-rose-50 transition-colors text-left">
          <span className="text-rose-300">{Ic.trash}</span>
          <span className="text-sm font-medium text-rose-400">회원 탈퇴</span>
        </button>
      </div>

      {/* Withdraw modal */}
      {withdrawModal && (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/40 backdrop-blur-sm p-4">
          <div className="bg-white rounded-2xl p-6 w-full max-w-sm shadow-2xl space-y-4 max-h-[90vh] overflow-y-auto">
            <div className="flex items-center gap-3">
              <span className="w-9 h-9 bg-rose-100 text-rose-500 rounded-xl flex items-center justify-center">{Ic.trash}</span>
              <h3 className="text-base font-bold text-stone-900">회원 탈퇴</h3>
            </div>
            <div className="bg-rose-50 border border-rose-100 rounded-xl p-3 space-y-1">
              <p className="text-xs font-semibold text-rose-700">탈퇴 전 꼭 확인하세요</p>
              <ul className="text-xs text-rose-600 space-y-0.5 list-disc list-inside">
                <li>등록된 모든 제품 및 데이터가 즉시 삭제됩니다.</li>
                <li>삭제된 데이터는 복구할 수 없습니다.</li>
                <li>탈퇴 후 <strong>7일간 동일 이메일로 재가입이 불가능</strong>합니다.</li>
              </ul>
            </div>
            <div className="space-y-1.5">
              <label className="text-xs font-medium text-stone-600">비밀번호 확인</label>
              <input type="password" placeholder="현재 비밀번호 입력" value={withdrawPw} onChange={(e) => { setWithdrawPw(e.target.value); setWithdrawError(""); }}
                className="w-full border border-stone-200 rounded-xl px-3 py-2 text-sm focus:outline-none focus:border-rose-400 focus:ring-2 focus:ring-rose-100" />
              {withdrawError && <p className="text-xs text-rose-500">{withdrawError}</p>}
            </div>
            <div className="flex gap-2 pt-1">
              <button onClick={() => setWithdrawModal(false)} className="flex-1 py-2.5 border border-stone-200 rounded-xl text-sm font-medium text-stone-600 hover:bg-stone-50 transition-colors">취소</button>
              <button onClick={handleWithdraw} className="flex-1 py-2.5 bg-rose-500 hover:bg-rose-600 text-white rounded-xl text-sm font-semibold transition-colors">탈퇴하기</button>
            </div>
          </div>
        </div>
      )}
    </div>
  );
}

// ─── App Shell ────────────────────────────────────────────────────────────────

function AppShell({ onLogout }: { onLogout: () => void }) {
  const [page, setPage] = useState<Page>("dashboard");
  const [productFilter, setProductFilter] = useState<Status | "전체" | "샘플" | "만료">("전체");
  const [selectedNotifProduct, setSelectedNotifProduct] = useState<Product | null>(null);
  const [drawer, setDrawer] = useState(false);
  const [notifOpen, setNotifOpen] = useState(false);
  const notifRef = useRef<HTMLDivElement>(null);

  useEffect(() => {
    function handler(e: MouseEvent) {
      if (notifRef.current && !notifRef.current.contains(e.target as Node)) {
        setNotifOpen(false);
      }
    }
    document.addEventListener("mousedown", handler);
    return () => document.removeEventListener("mousedown", handler);
  }, []);

  function renderPage() {
    switch (page) {
      case "intro": return <IntroPage />;
      case "dashboard": return <Dashboard onNavigate={(p, f?) => { if (f) setProductFilter(f as Status | "전체" | "샘플" | "만료"); setPage(p); }} />;
      case "products": return <ProductList onNavigate={setPage} initialFilter={productFilter} onFilterChange={setProductFilter} initialProduct={selectedNotifProduct} onProductOpened={() => setSelectedNotifProduct(null)} />;
      case "register": return <Register />;
      case "notifications": return <Notifications onNavigate={setPage} onSelectProduct={(p) => { setSelectedNotifProduct(p); setPage("products"); }} />;
      case "stats": return <Stats />;
      case "chatbot": return <Chatbot />;
      case "mypage": return <MyPage onLogout={onLogout} />;
    }
  }

  return (
    <div className="flex h-full bg-[#FAF8F5]" style={{ fontFamily: "'Noto Sans KR', system-ui, sans-serif" }}>
      {/* Desktop sidebar */}
      <div className="hidden lg:flex flex-shrink-0 border-r border-stone-100">
        <Sidebar page={page} onChange={setPage} onLogout={onLogout} />
      </div>

      {/* Mobile drawer */}
      {drawer && (
        <div className="fixed inset-0 z-50 lg:hidden flex">
          <div className="flex-1 bg-black/30 backdrop-blur-sm" onClick={() => setDrawer(false)} />
          <div className="w-64 h-full shadow-2xl">
            <Sidebar page={page} onChange={setPage} mobile onClose={() => setDrawer(false)} onLogout={onLogout} />
          </div>
        </div>
      )}

      {/* Main */}
      <div className="flex flex-col flex-1 min-w-0">
        <div ref={notifRef}>
          <Topbar page={page} onMenu={() => setDrawer(true)} onAdd={() => setPage("register")} showNotif={notifOpen} onNotif={() => setNotifOpen(!notifOpen)} />
        </div>
        <main className="flex-1 overflow-y-auto">
          {renderPage()}
        </main>
      </div>
    </div>
  );
}

// ─── Root ─────────────────────────────────────────────────────────────────────

export default function App() {
  const [view, setView] = useState<AppView>("landing");
  const [authMode, setAuthMode] = useState<"login" | "signup">("login");
  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");
  const [loginError, setLoginError] = useState("");

  function handleLogin() {
    if (email === ADMIN_EMAIL && password === ADMIN_PASSWORD) {
      setView("admin");
    } else if (email && password) {
      setView("app");
    } else {
      setLoginError("이메일과 비밀번호를 입력해주세요.");
    }
  }

  if (view === "landing") {
    return (
      <LandingPage
        onLogin={() => { setLoginError(""); setAuthMode("login"); setView("login"); }}
        onSignup={() => { setLoginError(""); setAuthMode("signup"); setView("signup"); }}
      />
    );
  }

  if (view === "login" || view === "signup") {
    return (
      <AuthPage
        mode={authMode}
        email={email}
        password={password}
        onEmailChange={setEmail}
        onPasswordChange={setPassword}
        error={loginError}
        onSwitch={() => {
          setLoginError("");
          setAuthMode(authMode === "login" ? "signup" : "login");
          setView(authMode === "login" ? "signup" : "login");
        }}
        onEnter={handleLogin}
        onBack={() => setView("landing")}
      />
    );
  }

  if (view === "admin") {
    return <AdminApp onLogout={() => { setView("landing"); setEmail(""); setPassword(""); }} />;
  }

  return <AppShell onLogout={() => { setView("landing"); setEmail(""); setPassword(""); }} />;
}
