import { useState } from "react";

// ─── Types ────────────────────────────────────────────────────────────────────

type AdminPage = "dashboard" | "members" | "categories";

// ─── Mock Data ────────────────────────────────────────────────────────────────

const MEMBERS = [
  { name: "김민지", email: "minji@email.com", joined: "2024-01-15", products: 7, status: "활성" },
  { name: "이수진", email: "sujin@email.com", joined: "2026-09-04", products: 8, status: "활성" },
  { name: "박지현", email: "jihyun@email.com", joined: "2026-09-03", products: 15, status: "활성" },
  { name: "최예린", email: "yerin@email.com", joined: "2026-09-02", products: 4, status: "활성" },
  { name: "강서연", email: "seoyeon@email.com", joined: "2026-08-28", products: 11, status: "활성" },
  { name: "윤하늘", email: "haneul@email.com", joined: "2026-08-20", products: 2, status: "비활성" },
];

const CATEGORIES = [
  { id: 1, name: "스킨케어", count: 42, icon: "💧", sub: ["토너", "세럼", "에센스", "크림"] },
  { id: 2, name: "색조", count: 31, icon: "💄", sub: ["파운데이션", "컨실러", "블러셔"] },
  { id: 3, name: "선케어", count: 12, icon: "☀️", sub: ["선크림", "선스틱"] },
  { id: 4, name: "클렌징", count: 18, icon: "🧴", sub: ["폼클렌저", "오일클렌저"] },
  { id: 5, name: "마스크팩", count: 27, icon: "🎭", sub: ["시트마스크", "워시오프"] },
  { id: 6, name: "향수", count: 9, icon: "✨", sub: ["오드퍼퓸", "오드뚜왈렛"] },
];

// ─── Shared Icons ─────────────────────────────────────────────────────────────

const Ic = {
  shield: <svg viewBox="0 0 20 20" fill="currentColor" className="w-[18px] h-[18px]"><path fillRule="evenodd" d="M9.661 2.237a.531.531 0 0 1 .678 0 11.947 11.947 0 0 0 7.078 2.749.5.5 0 0 1 .479.425c.069.52.104 1.05.104 1.589 0 5.162-3.26 9.563-7.834 11.256a.48.48 0 0 1-.332 0C5.26 16.563 2 12.162 2 7c0-.538.035-1.069.104-1.589a.5.5 0 0 1 .48-.425 11.947 11.947 0 0 0 7.077-2.749Z" /></svg>,
  user: <svg viewBox="0 0 20 20" fill="currentColor" className="w-[18px] h-[18px]"><path d="M10 8a3 3 0 1 0 0-6 3 3 0 0 0 0 6ZM3.465 14.493a1.23 1.23 0 0 0 .41 1.412A9.957 9.957 0 0 0 10 18c2.31 0 4.438-.784 6.125-2.095.39-.3.55-.822.41-1.412a7.001 7.001 0 0 0-13.07 0Z" /></svg>,
  tag: <svg viewBox="0 0 20 20" fill="currentColor" className="w-[18px] h-[18px]"><path fillRule="evenodd" d="M5.5 3A2.5 2.5 0 0 0 3 5.5v2.879a2.5 2.5 0 0 0 .732 1.767l6.5 6.5a2.5 2.5 0 0 0 3.536 0l2.878-2.878a2.5 2.5 0 0 0 0-3.536l-6.5-6.5A2.5 2.5 0 0 0 8.38 3H5.5ZM6 7a1 1 0 1 0 0-2 1 1 0 0 0 0 2Z" /></svg>,
  logout: <svg viewBox="0 0 20 20" fill="currentColor" className="w-4 h-4"><path fillRule="evenodd" d="M3 4.25A2.25 2.25 0 0 1 5.25 2h5.5A2.25 2.25 0 0 1 13 4.25v2a.75.75 0 0 1-1.5 0v-2a.75.75 0 0 0-.75-.75h-5.5a.75.75 0 0 0-.75.75v11.5c0 .414.336.75.75.75h5.5a.75.75 0 0 0 .75-.75v-2a.75.75 0 0 1 1.5 0v2A2.25 2.25 0 0 1 10.75 18h-5.5A2.25 2.25 0 0 1 3 15.75V4.25Zm9.47 4.53a.75.75 0 0 1 1.06 0l2.25 2.25a.75.75 0 0 1 0 1.06l-2.25 2.25a.75.75 0 1 1-1.06-1.06l.97-.97H8.75a.75.75 0 0 1 0-1.5h4.69l-.97-.97a.75.75 0 0 1 0-1.06Z" /></svg>,
  menu: <svg viewBox="0 0 20 20" fill="none" stroke="currentColor" strokeWidth="1.5" strokeLinecap="round" className="w-5 h-5"><path d="M2.5 5h15M2.5 10h15M2.5 15h15" /></svg>,
  close: <svg viewBox="0 0 20 20" fill="currentColor" className="w-5 h-5"><path d="M6.28 5.22a.75.75 0 0 0-1.06 1.06L8.94 10l-3.72 3.72a.75.75 0 1 0 1.06 1.06L10 11.06l3.72 3.72a.75.75 0 1 0 1.06-1.06L11.06 10l3.72-3.72a.75.75 0 0 0-1.06-1.06L10 8.94 6.28 5.22Z" /></svg>,
  plus: <svg viewBox="0 0 20 20" fill="currentColor" className="w-[18px] h-[18px]"><path d="M10.75 6.75a.75.75 0 0 0-1.5 0v2.5h-2.5a.75.75 0 0 0 0 1.5h2.5v2.5a.75.75 0 0 0 1.5 0v-2.5h2.5a.75.75 0 0 0 0-1.5h-2.5v-2.5Z" /></svg>,
  edit: <svg viewBox="0 0 20 20" fill="currentColor" className="w-3.5 h-3.5"><path d="m5.433 13.917 1.262-3.155A4 4 0 0 1 7.58 9.42l6.92-6.918a2.121 2.121 0 0 1 3 3l-6.92 6.918c-.383.383-.84.685-1.343.886l-3.154 1.262a.5.5 0 0 1-.65-.65Z" /><path d="M3.5 5.75c0-.69.56-1.25 1.25-1.25H10A.75.75 0 0 0 10 3H4.75A2.75 2.75 0 0 0 2 5.75v9.5A2.75 2.75 0 0 0 4.75 18h9.5A2.75 2.75 0 0 0 17 15.25V10a.75.75 0 0 0-1.5 0v5.25c0 .69-.56 1.25-1.25 1.25h-9.5c-.69 0-1.25-.56-1.25-1.25v-9.5Z" /></svg>,
  trash: <svg viewBox="0 0 20 20" fill="currentColor" className="w-3.5 h-3.5"><path fillRule="evenodd" d="M8.75 1A2.75 2.75 0 0 0 6 3.75v.443c-.795.077-1.584.176-2.365.298a.75.75 0 1 0 .23 1.482l.149-.022.841 10.518A2.75 2.75 0 0 0 7.596 19h4.807a2.75 2.75 0 0 0 2.742-2.53l.841-10.52.149.023a.75.75 0 0 0 .23-1.482A41.03 41.03 0 0 0 14 4.193V3.75A2.75 2.75 0 0 0 11.25 1h-2.5ZM10 4c.84 0 1.673.025 2.5.075V3.75c0-.69-.56-1.25-1.25-1.25h-2.5c-.69 0-1.25.56-1.25 1.25v.325C8.327 4.025 9.16 4 10 4ZM8.58 7.72a.75.75 0 0 0-1.5.06l.3 7.5a.75.75 0 1 0 1.5-.06l-.3-7.5Zm4.34.06a.75.75 0 1 0-1.5-.06l-.3 7.5a.75.75 0 1 0 1.5.06l.3-7.5Z" /></svg>,
  search: <svg viewBox="0 0 20 20" fill="currentColor" className="w-4 h-4"><path fillRule="evenodd" d="M9 3.5a5.5 5.5 0 1 0 0 11 5.5 5.5 0 0 0 0-11ZM2 9a7 7 0 1 1 12.452 4.391l3.328 3.329a.75.75 0 1 1-1.06 1.06l-3.329-3.328A7 7 0 0 1 2 9Z" /></svg>,
  chevRight: <svg viewBox="0 0 20 20" fill="currentColor" className="w-4 h-4"><path fillRule="evenodd" d="M8.22 5.22a.75.75 0 0 1 1.06 0l4.25 4.25a.75.75 0 0 1 0 1.06l-4.25 4.25a.75.75 0 0 1-1.06-1.06L11.94 10 8.22 6.28a.75.75 0 0 1 0-1.06Z" /></svg>,
  grid: <svg viewBox="0 0 20 20" fill="currentColor" className="w-[18px] h-[18px]"><path fillRule="evenodd" d="M4.25 2A2.25 2.25 0 0 0 2 4.25v2.5A2.25 2.25 0 0 0 4.25 9h2.5A2.25 2.25 0 0 0 9 6.75v-2.5A2.25 2.25 0 0 0 6.75 2h-2.5Zm0 9A2.25 2.25 0 0 0 2 13.25v2.5A2.25 2.25 0 0 0 4.25 18h2.5A2.25 2.25 0 0 0 9 15.75v-2.5A2.25 2.25 0 0 0 6.75 11h-2.5Zm9-9A2.25 2.25 0 0 0 11 4.25v2.5A2.25 2.25 0 0 0 13.25 9h2.5A2.25 2.25 0 0 0 18 6.75v-2.5A2.25 2.25 0 0 0 15.75 2h-2.5Zm0 9A2.25 2.25 0 0 0 11 13.25v2.5A2.25 2.25 0 0 0 13.25 18h2.5A2.25 2.25 0 0 0 18 15.75v-2.5A2.25 2.25 0 0 0 15.75 11h-2.5Z" /></svg>,
  star: <svg viewBox="0 0 20 20" fill="currentColor" className="w-4 h-4"><path fillRule="evenodd" d="M10.868 2.884c-.321-.772-1.415-.772-1.736 0l-1.83 4.401-4.753.381c-.833.067-1.171 1.107-.536 1.651l3.62 3.102-1.106 4.637c-.194.813.691 1.456 1.405 1.02L10 15.591l4.069 2.485c.713.436 1.598-.207 1.404-1.02l-1.106-4.637 3.62-3.102c.635-.544.297-1.584-.536-1.65l-4.752-.382-1.831-4.401Z" /></svg>,
  chart: <svg viewBox="0 0 20 20" fill="currentColor" className="w-[18px] h-[18px]"><path d="M15.5 2A1.5 1.5 0 0 0 14 3.5v13a1.5 1.5 0 0 0 3 0v-13A1.5 1.5 0 0 0 15.5 2ZM10 7A1.5 1.5 0 0 0 8.5 8.5v8A1.5 1.5 0 0 0 11 17.5v-9A1.5 1.5 0 0 0 10 7ZM4.5 12A1.5 1.5 0 0 0 3 13.5v3a1.5 1.5 0 0 0 3 0v-3A1.5 1.5 0 0 0 4.5 12Z" /></svg>,
};

const NAV: { id: AdminPage; label: string; icon: React.ReactNode }[] = [
  { id: "dashboard", label: "대시보드", icon: Ic.shield },
  { id: "members", label: "회원 관리", icon: Ic.user },
  { id: "categories", label: "카테고리 관리", icon: Ic.tag },
];

// ─── Admin Dashboard ──────────────────────────────────────────────────────────

function AdminDashboard() {
  const kpis = [
    { label: "전체 회원", val: 142, change: "+3 오늘", icon: Ic.user, color: "text-violet-400", bg: "bg-violet-900/40" },
    { label: "활성 회원", val: 138, change: "97.2%", icon: Ic.star, color: "text-emerald-400", bg: "bg-emerald-900/40" },
    { label: "전체 제품", val: 1284, change: "+18 이번주", icon: Ic.grid, color: "text-sky-400", bg: "bg-sky-900/40" },
    { label: "카테고리", val: CATEGORIES.length, change: "활성", icon: Ic.tag, color: "text-amber-400", bg: "bg-amber-900/40" },
  ];

  const recentMembers = MEMBERS.slice(0, 4);

  const signupData = [18, 24, 15, 30, 22, 28, 35, 19, 42, 31, 27, 38];
  const maxSignup = Math.max(...signupData);

  return (
    <div className="p-6 max-w-5xl space-y-6">
      {/* KPIs */}
      <div className="grid grid-cols-2 lg:grid-cols-4 gap-4">
        {kpis.map((k) => (
          <div key={k.label} className="bg-stone-900 border border-stone-800 rounded-2xl p-5">
            <div className="flex items-center justify-between mb-4">
              <div className={`w-9 h-9 rounded-xl flex items-center justify-center ${k.bg}`}>
                <span className={k.color}>{k.icon}</span>
              </div>
              <span className="text-[10px] text-stone-500 font-medium">{k.change}</span>
            </div>
            <p className={`text-3xl font-bold ${k.color}`}>{k.val}</p>
            <p className="text-xs text-stone-500 mt-1">{k.label}</p>
          </div>
        ))}
      </div>

      <div className="grid lg:grid-cols-5 gap-5">
        {/* Recent signups */}
        <div className="lg:col-span-3 bg-stone-900 border border-stone-800 rounded-2xl overflow-hidden">
          <div className="px-5 py-4 border-b border-stone-800 flex items-center justify-between">
            <h3 className="text-sm font-bold text-white">최근 가입 회원</h3>
            <span className="text-xs text-stone-500">오늘 3명 가입</span>
          </div>
          <div className="divide-y divide-stone-800">
            {recentMembers.map((m) => (
              <div key={m.email} className="flex items-center gap-4 px-5 py-3.5 hover:bg-stone-800/50 transition-colors">
                <div className="w-8 h-8 rounded-full bg-gradient-to-br from-violet-600 to-rose-500 flex items-center justify-center text-white text-xs font-bold flex-shrink-0">
                  {m.name[0]}
                </div>
                <div className="flex-1 min-w-0">
                  <p className="text-sm font-semibold text-white">{m.name}</p>
                  <p className="text-xs text-stone-500">{m.email}</p>
                </div>
                <div className="text-right flex-shrink-0">
                  <p className="text-xs font-medium text-stone-300">{m.products}개 제품</p>
                  <p className="text-[10px] text-stone-600">{m.joined}</p>
                </div>
                <span className={`text-[10px] px-2 py-0.5 rounded-full font-semibold flex-shrink-0 ${m.status === "활성" ? "bg-emerald-900/50 text-emerald-400" : "bg-stone-800 text-stone-500"}`}>
                  {m.status}
                </span>
              </div>
            ))}
          </div>
        </div>

        {/* Signup trend */}
        <div className="lg:col-span-2 bg-stone-900 border border-stone-800 rounded-2xl p-5">
          <h3 className="text-sm font-bold text-white mb-1">월별 가입 추이</h3>
          <p className="text-xs text-stone-500 mb-4">최근 12개월</p>
          <div className="flex items-end gap-1.5 h-28">
            {signupData.map((v, i) => (
              <div key={i} className="flex-1 flex flex-col items-center gap-1">
                <div
                  className="w-full rounded-sm bg-violet-600/70 hover:bg-violet-500 transition-colors"
                  style={{ height: `${(v / maxSignup) * 100}%` }}
                />
              </div>
            ))}
          </div>
          <div className="flex justify-between text-[9px] text-stone-600 mt-2">
            <span>10월</span>
            <span>9월</span>
          </div>

          <div className="mt-4 pt-4 border-t border-stone-800 space-y-2">
            {[
              { label: "이번달 가입", val: "38명", color: "text-violet-400" },
              { label: "지난달 대비", val: "+40.7%", color: "text-emerald-400" },
            ].map((s) => (
              <div key={s.label} className="flex items-center justify-between">
                <span className="text-xs text-stone-500">{s.label}</span>
                <span className={`text-sm font-bold ${s.color}`}>{s.val}</span>
              </div>
            ))}
          </div>
        </div>
      </div>
    </div>
  );
}

// ─── Admin Members ─────────────────────────────────────────────────────────────

function AdminMembers() {
  const [search, setSearch] = useState("");
  const [filter, setFilter] = useState<"전체" | "활성" | "비활성">("전체");
  const [selected, setSelected] = useState<string | null>(null);

  const filtered = MEMBERS
    .filter((m) => filter === "전체" || m.status === filter)
    .filter((m) => !search || m.name.includes(search) || m.email.includes(search));

  return (
    <div className="p-6 max-w-5xl space-y-4">
      {/* Toolbar */}
      <div className="flex flex-wrap items-center gap-3">
        <div className="relative flex-1 min-w-[200px] max-w-sm">
          <span className="absolute left-3 top-1/2 -translate-y-1/2 text-stone-500">{Ic.search}</span>
          <input
            value={search}
            onChange={(e) => setSearch(e.target.value)}
            placeholder="이름, 이메일 검색"
            className="w-full pl-9 pr-4 py-2 rounded-xl border border-stone-700 bg-stone-800 text-white text-sm placeholder:text-stone-600 focus:outline-none focus:border-violet-500 transition-colors"
          />
        </div>
        <div className="flex gap-2">
          {(["전체", "활성", "비활성"] as const).map((f) => (
            <button
              key={f}
              onClick={() => setFilter(f)}
              className={`px-3 py-1.5 rounded-full text-xs font-semibold transition-all ${
                filter === f ? "bg-violet-600 text-white" : "bg-stone-800 text-stone-400 border border-stone-700 hover:border-violet-500 hover:text-violet-400"
              }`}
            >
              {f}
            </button>
          ))}
        </div>
        <span className="text-xs text-stone-500 ml-auto">{filtered.length}명</span>
      </div>

      {/* Table */}
      <div className="bg-stone-900 border border-stone-800 rounded-2xl overflow-hidden">
        <table className="w-full">
          <thead>
            <tr className="border-b border-stone-800">
              <th className="text-left px-5 py-3 text-[10px] font-bold text-stone-500 uppercase tracking-wider">회원</th>
              <th className="text-left px-4 py-3 text-[10px] font-bold text-stone-500 uppercase tracking-wider hidden md:table-cell">가입일</th>
              <th className="text-left px-4 py-3 text-[10px] font-bold text-stone-500 uppercase tracking-wider hidden sm:table-cell">제품</th>
              <th className="text-left px-4 py-3 text-[10px] font-bold text-stone-500 uppercase tracking-wider">상태</th>
              <th className="px-4 py-3" />
            </tr>
          </thead>
          <tbody className="divide-y divide-stone-800">
            {filtered.map((m) => (
              <tr key={m.email} className="hover:bg-stone-800/50 transition-colors">
                <td className="px-5 py-3.5">
                  <div className="flex items-center gap-3">
                    <div className="w-8 h-8 rounded-full bg-gradient-to-br from-violet-600 to-rose-500 flex items-center justify-center text-white text-xs font-bold flex-shrink-0">
                      {m.name[0]}
                    </div>
                    <div>
                      <p className="text-sm font-semibold text-white">{m.name}</p>
                      <p className="text-xs text-stone-500">{m.email}</p>
                    </div>
                  </div>
                </td>
                <td className="px-4 py-3.5 text-xs text-stone-400 hidden md:table-cell">{m.joined}</td>
                <td className="px-4 py-3.5 text-xs text-stone-400 hidden sm:table-cell">{m.products}개</td>
                <td className="px-4 py-3.5">
                  <span className={`text-[10px] px-2 py-1 rounded-full font-semibold ${m.status === "활성" ? "bg-emerald-900/50 text-emerald-400" : "bg-stone-800 text-stone-500"}`}>
                    {m.status}
                  </span>
                </td>
                <td className="px-4 py-3.5">
                  <div className="flex items-center gap-2 justify-end">
                    <button
                      onClick={() => setSelected(selected === m.email ? null : m.email)}
                      className="text-stone-500 hover:text-violet-400 transition-colors p-1"
                    >
                      {Ic.edit}
                    </button>
                    <button className="text-stone-500 hover:text-rose-400 transition-colors p-1">{Ic.trash}</button>
                    <span className="text-stone-600">{Ic.chevRight}</span>
                  </div>
                </td>
              </tr>
            ))}
          </tbody>
        </table>

        {filtered.length === 0 && (
          <div className="py-12 text-center">
            <p className="text-stone-500 text-sm">검색 결과가 없습니다.</p>
          </div>
        )}
      </div>
    </div>
  );
}

// ─── Admin Categories ──────────────────────────────────────────────────────────

function AdminCategories() {
  const [adding, setAdding] = useState(false);

  return (
    <div className="p-6 max-w-3xl space-y-4">
      <div className="flex justify-end">
        <button
          onClick={() => setAdding(!adding)}
          className="flex items-center gap-1.5 bg-violet-600 hover:bg-violet-500 text-white text-sm font-semibold px-4 py-2 rounded-xl transition-colors"
        >
          {Ic.plus} 카테고리 추가
        </button>
      </div>

      {/* Add form */}
      {adding && (
        <div className="bg-stone-900 border border-violet-700/50 rounded-2xl p-5 space-y-3">
          <h3 className="text-sm font-bold text-white">새 카테고리</h3>
          <div className="grid grid-cols-2 gap-3">
            <div>
              <label className="block text-xs font-medium text-stone-400 mb-1.5">카테고리명</label>
              <input
                placeholder="예: 바디케어"
                className="w-full px-3.5 py-2.5 rounded-xl border border-stone-700 bg-stone-800 text-white text-sm placeholder:text-stone-600 focus:outline-none focus:border-violet-500 transition-colors"
              />
            </div>
            <div>
              <label className="block text-xs font-medium text-stone-400 mb-1.5">이모지</label>
              <input
                placeholder="예: 🛁"
                className="w-full px-3.5 py-2.5 rounded-xl border border-stone-700 bg-stone-800 text-white text-sm placeholder:text-stone-600 focus:outline-none focus:border-violet-500 transition-colors"
              />
            </div>
          </div>
          <div className="flex gap-2 pt-1">
            <button onClick={() => setAdding(false)} className="flex-1 py-2 border border-stone-700 text-stone-400 rounded-xl text-sm hover:border-stone-600 transition-colors">취소</button>
            <button className="flex-1 py-2 bg-violet-600 hover:bg-violet-500 text-white rounded-xl text-sm font-semibold transition-colors">추가</button>
          </div>
        </div>
      )}

      {/* Category list */}
      <div className="bg-stone-900 border border-stone-800 rounded-2xl overflow-hidden">
        <div className="px-5 py-3 border-b border-stone-800">
          <p className="text-[10px] font-bold text-stone-500 uppercase tracking-wider">카테고리 목록 ({CATEGORIES.length})</p>
        </div>
        <div className="divide-y divide-stone-800">
          {CATEGORIES.map((cat) => (
            <div key={cat.id} className="flex items-center gap-4 px-5 py-4 hover:bg-stone-800/50 transition-colors group">
              <span className="text-2xl flex-shrink-0">{cat.icon}</span>
              <div className="flex-1 min-w-0">
                <div className="flex items-center gap-2">
                  <p className="text-sm font-semibold text-white">{cat.name}</p>
                  <span className="text-[10px] bg-stone-800 text-stone-400 px-2 py-0.5 rounded-full">{cat.count}개 제품</span>
                </div>
                <p className="text-xs text-stone-600 mt-0.5">{cat.sub.join(" · ")}</p>
              </div>
              <div className="flex items-center gap-1 opacity-0 group-hover:opacity-100 transition-opacity">
                <button className="p-1.5 text-stone-500 hover:text-violet-400 transition-colors">{Ic.edit}</button>
                <button className="p-1.5 text-stone-500 hover:text-rose-400 transition-colors">{Ic.trash}</button>
              </div>
            </div>
          ))}
        </div>
      </div>
    </div>
  );
}

// ─── Admin Shell ──────────────────────────────────────────────────────────────

export default function AdminApp({ onLogout }: { onLogout: () => void }) {
  const [page, setPage] = useState<AdminPage>("dashboard");
  const [drawer, setDrawer] = useState(false);

  const pageLabels: Record<AdminPage, string> = {
    dashboard: "대시보드",
    members: "회원 관리",
    categories: "카테고리 관리",
  };

  function renderPage() {
    switch (page) {
      case "dashboard": return <AdminDashboard />;
      case "members": return <AdminMembers />;
      case "categories": return <AdminCategories />;
    }
  }

  return (
    <div className="flex h-full bg-stone-950" style={{ fontFamily: "'Noto Sans KR', system-ui, sans-serif" }}>
      {/* Sidebar — desktop */}
      <aside className="hidden lg:flex flex-col w-60 bg-stone-900 border-r border-stone-800 flex-shrink-0">
        <SidebarContent page={page} onChange={setPage} onLogout={onLogout} />
      </aside>

      {/* Drawer — mobile */}
      {drawer && (
        <div className="fixed inset-0 z-50 flex lg:hidden">
          <div className="flex-1 bg-black/50 backdrop-blur-sm" onClick={() => setDrawer(false)} />
          <aside className="w-60 h-full bg-stone-900 border-r border-stone-800 shadow-2xl">
            <SidebarContent page={page} onChange={(p) => { setPage(p); setDrawer(false); }} onLogout={onLogout} mobile onClose={() => setDrawer(false)} />
          </aside>
        </div>
      )}

      {/* Main */}
      <div className="flex flex-col flex-1 min-w-0">
        {/* Topbar */}
        <header className="sticky top-0 z-10 h-14 bg-stone-900/80 backdrop-blur-sm border-b border-stone-800 flex items-center px-4 gap-3 flex-shrink-0">
          <button onClick={() => setDrawer(true)} className="lg:hidden text-stone-500 hover:text-white p-1 transition-colors">
            {Ic.menu}
          </button>
          <h1 className="text-sm font-bold text-white flex-1">{pageLabels[page]}</h1>
          <span className="text-xs text-stone-600 hidden sm:block">2026년 9월 4일</span>
          <div className="w-px h-4 bg-stone-800 hidden sm:block" />
          <div className="flex items-center gap-2">
            <div className="w-6 h-6 rounded-full bg-violet-600 flex items-center justify-center text-white text-[10px] font-bold">A</div>
            <span className="text-xs text-stone-400 hidden sm:inline">관리자</span>
          </div>
        </header>

        <main className="flex-1 overflow-y-auto">
          {renderPage()}
        </main>
      </div>
    </div>
  );
}

function SidebarContent({ page, onChange, onLogout, mobile, onClose }: {
  page: AdminPage;
  onChange: (p: AdminPage) => void;
  onLogout: () => void;
  mobile?: boolean;
  onClose?: () => void;
}) {
  return (
    <>
      {/* Logo */}
      <div className="flex items-center justify-between px-5 py-5 border-b border-stone-800">
        <div>
          <div className="flex items-center gap-2">
            <span className="text-violet-400">{Ic.shield}</span>
            <span className="font-display italic text-white text-xl leading-none">Admin</span>
          </div>
          <p className="text-[9px] text-stone-600 tracking-[0.14em] uppercase mt-1 font-medium">BeautyShelf 관리자</p>
        </div>
        {mobile && (
          <button onClick={onClose} className="text-stone-500 hover:text-white transition-colors">{Ic.close}</button>
        )}
      </div>

      {/* Nav */}
      <nav className="flex-1 px-3 py-4 space-y-0.5">
        <p className="px-3 pb-2 text-[10px] font-bold text-stone-600 uppercase tracking-[0.12em]">관리 메뉴</p>
        {NAV.map((item) => {
          const active = page === item.id;
          return (
            <button
              key={item.id}
              onClick={() => onChange(item.id)}
              className={`w-full flex items-center gap-3 px-3 py-2.5 rounded-xl text-sm font-medium transition-all ${
                active
                  ? "bg-violet-600 text-white"
                  : "text-stone-400 hover:bg-stone-800 hover:text-white"
              }`}
            >
              <span className={active ? "text-white" : "text-stone-500"}>{item.icon}</span>
              {item.label}
            </button>
          );
        })}
      </nav>

      {/* Admin user card */}
      <div className="p-3 border-t border-stone-800">
        <div className="flex items-center gap-3 px-3 py-2.5 rounded-xl hover:bg-stone-800 transition-colors">
          <div className="w-8 h-8 rounded-full bg-violet-600 flex items-center justify-center text-white text-xs font-bold flex-shrink-0">
            A
          </div>
          <div className="flex-1 min-w-0">
            <p className="text-sm font-semibold text-white truncate">관리자</p>
            <p className="text-[11px] text-stone-500 truncate">admin@beautyshelf.com</p>
          </div>
          <button
            onClick={onLogout}
            className="text-stone-600 hover:text-rose-400 transition-colors p-1 flex-shrink-0"
            title="로그아웃"
          >
            {Ic.logout}
          </button>
        </div>
      </div>
    </>
  );
}
