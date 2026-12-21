import { Bell, ChevronDown, LogOut, Menu, Plus, Settings } from 'lucide-react';
import { useState } from 'react';
import { Link, useLocation, useNavigate } from 'react-router-dom';
import { useAuth } from '../../context/AuthContext';
import { MemberAvatar } from '../common/MemberAvatar';

interface AppHeaderProps {
  onOpenMobileMenu: () => void;
}

const ROUTE_TITLES: Record<string, string> = {
  '/dashboard': 'Dashboard',
  '/groups': 'My Groups',
  '/expenses': 'All Expenses',
  '/expenses/new': 'Add Expense',
  '/balances': 'Balances',
  '/simplify-debts': 'Simplify Debts',
  '/settlements': 'Settlements',
  '/analytics': 'Analytics',
  '/settings': 'Settings & Profile',
};

export function AppHeader({ onOpenMobileMenu }: AppHeaderProps) {
  const { user, logout } = useAuth();
  const location = useLocation();
  const navigate = useNavigate();
  const [menuOpen, setMenuOpen] = useState(false);

  const pageTitle =
    ROUTE_TITLES[location.pathname] ??
    (location.pathname.startsWith('/groups/') ? 'Group Details' : 'SettleUp');

  return (
    <header className="sticky top-0 z-30 flex h-16 items-center justify-between border-b border-[#E2E8F0] bg-white/95 px-4 backdrop-blur-xs sm:px-6">
      <div className="flex items-center gap-3">
        <button
          type="button"
          onClick={onOpenMobileMenu}
          aria-label="Open menu"
          className="rounded-lg p-2 text-[#64748B] hover:bg-slate-100 hover:text-[#0F172A] lg:hidden"
        >
          <Menu className="h-5 w-5" />
        </button>
        <div>
          <h1 className="text-base font-semibold text-[#0F172A] sm:text-lg">{pageTitle}</h1>
        </div>
      </div>

      <div className="flex items-center gap-2 sm:gap-3">
        <Link
          to="/expenses/new"
          className="inline-flex items-center gap-1.5 rounded-lg bg-[#059669] px-3 py-2 text-xs font-medium text-white shadow-xs transition-colors hover:bg-[#047857] sm:px-3.5 sm:text-sm"
        >
          <Plus className="h-4 w-4" />
          <span className="hidden sm:inline">Add Expense</span>
        </Link>

        <Link
          to="/balances"
          title="View balances"
          className="relative rounded-lg border border-[#E2E8F0] bg-white p-2 text-[#64748B] transition-colors hover:bg-slate-50 hover:text-[#0F172A]"
        >
          <Bell className="h-4.5 w-4.5" />
        </Link>

        <div className="relative">
          <button
            type="button"
            onClick={() => setMenuOpen((prev) => !prev)}
            className="flex items-center gap-2 rounded-lg border border-[#E2E8F0] bg-white py-1 pl-1.5 pr-2.5 text-left transition-colors hover:bg-slate-50"
          >
            <MemberAvatar name={user?.name ?? 'User'} seed={user?.id} size="sm" />
            <div className="hidden max-w-[130px] sm:block">
              <p className="truncate text-xs font-semibold text-[#0F172A]">{user?.name}</p>
              <p className="truncate text-[11px] text-[#64748B]">{user?.email}</p>
            </div>
            <ChevronDown className="h-3.5 w-3.5 text-[#64748B]" />
          </button>

          {menuOpen && (
            <>
              <div className="fixed inset-0 z-10" onClick={() => setMenuOpen(false)} />
              <div className="absolute right-0 z-20 mt-2 w-52 rounded-xl border border-[#E2E8F0] bg-white p-1.5 shadow-lg">
                <div className="border-b border-[#E2E8F0] px-3 py-2 sm:hidden">
                  <p className="truncate text-xs font-semibold text-[#0F172A]">{user?.name}</p>
                  <p className="truncate text-[11px] text-[#64748B]">{user?.email}</p>
                </div>
                <button
                  type="button"
                  onClick={() => {
                    setMenuOpen(false);
                    navigate('/settings');
                  }}
                  className="flex w-full items-center gap-2.5 rounded-lg px-3 py-2 text-sm text-[#0F172A] hover:bg-slate-50"
                >
                  <Settings className="h-4 w-4 text-[#64748B]" />
                  Settings & Profile
                </button>
                <button
                  type="button"
                  onClick={() => {
                    setMenuOpen(false);
                    logout();
                  }}
                  className="flex w-full items-center gap-2.5 rounded-lg px-3 py-2 text-sm text-rose-600 hover:bg-rose-50"
                >
                  <LogOut className="h-4 w-4" />
                  Logout
                </button>
              </div>
            </>
          )}
        </div>
      </div>
    </header>
  );
}
