import { BrowserRouter, Navigate, Route, Routes } from 'react-router-dom';
import { Toaster } from 'sonner';
import { ProtectedRoute, PublicOnlyRoute } from './components/common/ProtectedRoute';
import { AppLayout } from './components/layout/AppLayout';
import { AuthProvider } from './context/AuthContext';
import { AnalyticsPage } from './pages/analytics/AnalyticsPage';
import { LoginPage } from './pages/auth/LoginPage';
import { RegisterPage } from './pages/auth/RegisterPage';
import { BalancesPage } from './pages/balances/BalancesPage';
import { SimplifyDebtsPage } from './pages/balances/SimplifyDebtsPage';
import { DashboardPage } from './pages/dashboard/DashboardPage';
import { AddExpensePage } from './pages/expenses/AddExpensePage';
import { AllExpensesPage } from './pages/expenses/AllExpensesPage';
import { GroupDetailsPage } from './pages/groups/GroupDetailsPage';
import { MyGroupsPage } from './pages/groups/MyGroupsPage';
import { SettingsPage } from './pages/settings/SettingsPage';
import { SettlementsPage } from './pages/settlements/SettlementsPage';

export function App() {
  return (
    <AuthProvider>
      <BrowserRouter>
        <Toaster position="top-right" richColors closeButton />
        <Routes>
          <Route element={<PublicOnlyRoute />}>
            <Route path="/login" element={<LoginPage />} />
            <Route path="/register" element={<RegisterPage />} />
          </Route>

          <Route element={<ProtectedRoute />}>
            <Route element={<AppLayout />}>
              <Route path="/" element={<Navigate to="/dashboard" replace />} />
              <Route path="/dashboard" element={<DashboardPage />} />
              <Route path="/groups" element={<MyGroupsPage />} />
              <Route path="/groups/:groupId" element={<GroupDetailsPage />} />
              <Route path="/expenses" element={<AllExpensesPage />} />
              <Route path="/expenses/new" element={<AddExpensePage />} />
              <Route
                path="/groups/:groupId/expenses/:expenseId/edit"
                element={<AddExpensePage />}
              />
              <Route path="/balances" element={<BalancesPage />} />
              <Route path="/simplify-debts" element={<SimplifyDebtsPage />} />
              <Route path="/settlements" element={<SettlementsPage />} />
              <Route path="/analytics" element={<AnalyticsPage />} />
              <Route path="/settings" element={<SettingsPage />} />
            </Route>
          </Route>

          <Route path="*" element={<Navigate to="/dashboard" replace />} />
        </Routes>
      </BrowserRouter>
    </AuthProvider>
  );
}

export default App;
