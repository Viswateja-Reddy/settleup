import { LogOut, Mail, ShieldCheck, User } from 'lucide-react';
import { MemberAvatar } from '../../components/common/MemberAvatar';
import { PageContainer } from '../../components/layout/PageContainer';
import { PageHeading } from '../../components/layout/PageHeading';
import { useAuth } from '../../context/AuthContext';

export function SettingsPage() {
  const { user, logout } = useAuth();

  return (
    <PageContainer className="max-w-3xl">
      <PageHeading
        title="Settings & Profile"
        subtitle="Review your account details and session settings."
      />

      <div className="rounded-xl border border-[#E2E8F0] bg-white p-6">
        <div className="flex flex-col gap-4 border-b border-[#E2E8F0] pb-6 sm:flex-row sm:items-center">
          <MemberAvatar name={user?.name ?? 'User'} seed={user?.id} size="lg" />
          <div>
            <h3 className="text-lg font-bold text-[#0F172A]">{user?.name}</h3>
            <p className="text-sm text-[#64748B]">{user?.email}</p>
          </div>
        </div>

        <dl className="mt-6 space-y-4 text-sm">
          <div className="flex items-center justify-between gap-4">
            <dt className="inline-flex items-center gap-2 text-[#64748B]">
              <User className="h-4 w-4" />
              Full Name
            </dt>
            <dd className="font-medium text-[#0F172A]">{user?.name}</dd>
          </div>
          <div className="flex items-center justify-between gap-4">
            <dt className="inline-flex items-center gap-2 text-[#64748B]">
              <Mail className="h-4 w-4" />
              Email Address
            </dt>
            <dd className="font-medium text-[#0F172A]">{user?.email}</dd>
          </div>
          <div className="flex items-center justify-between gap-4">
            <dt className="inline-flex items-center gap-2 text-[#64748B]">
              <ShieldCheck className="h-4 w-4" />
              Authentication
            </dt>
            <dd className="rounded-full bg-emerald-50 px-2.5 py-0.5 text-xs font-semibold text-emerald-700">
              JWT Secured
            </dd>
          </div>
        </dl>

        <div className="mt-6 rounded-lg border border-[#E2E8F0] bg-[#F8FAFC] p-4 text-xs text-[#64748B]">
          Profile editing and password change endpoints are not yet exposed by the backend API.
          Contact your administrator if you need to update your account email.
        </div>

        <div className="mt-6 flex justify-end border-t border-[#E2E8F0] pt-5">
          <button
            type="button"
            onClick={logout}
            className="inline-flex items-center gap-2 rounded-lg border border-rose-200 bg-rose-50 px-4 py-2 text-sm font-medium text-rose-600 hover:bg-rose-100"
          >
            <LogOut className="h-4 w-4" />
            Logout
          </button>
        </div>
      </div>
    </PageContainer>
  );
}
