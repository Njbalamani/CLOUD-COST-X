import { lazy, Suspense } from 'react'
import { Navigate, Route, Routes } from 'react-router-dom'
import Layout from './components/Layout'
import PointerGlow from './components/PointerGlow'
import { useAuth } from './context/AuthContext'

const LoginPage = lazy(() => import('./pages/LoginPage'))
const DashboardPage = lazy(() => import('./pages/DashboardPage'))
const AnalyticsPage = lazy(() => import('./pages/AnalyticsPage'))
const AccountsPage = lazy(() => import('./pages/AccountsPage'))
const ImportsPage = lazy(() => import('./pages/ImportsPage'))
const ResourcesPage = lazy(() => import('./pages/ResourcesPage'))
const BudgetsPage = lazy(() => import('./pages/BudgetsPage'))
const AnomaliesPage = lazy(() => import('./pages/AnomaliesPage'))
const ForecastsPage = lazy(() => import('./pages/ForecastsPage'))
const OptimizationsPage = lazy(() => import('./pages/OptimizationsPage'))
const ReportsPage = lazy(() => import('./pages/ReportsPage'))
const NotificationsPage = lazy(() => import('./pages/NotificationsPage'))
const OrganizationPage = lazy(() => import('./pages/OrganizationPage'))
const AuditPage = lazy(() => import('./pages/AuditPage'))
const CompliancePage = lazy(() => import('./pages/CompliancePage'))
const AllocationsPage = lazy(() => import('./pages/AllocationsPage'))
const ChargebackPage = lazy(() => import('./pages/ChargebackPage'))
const SchedulesPage = lazy(() => import('./pages/SchedulesPage'))
const ExportsPage = lazy(() => import('./pages/ExportsPage'))
const SavedViewsPage = lazy(() => import('./pages/SavedViewsPage'))

function Protected({ children }: { children: JSX.Element }) {
  const { auth } = useAuth()
  if (!auth?.accessToken) return <Navigate to="/login" replace />
  return children
}
export default function App() {
  return (
    <>
      <PointerGlow />
      <Suspense
        fallback={
          <div className="app-loading">
            <div className="loading-orb" />
            <div>
              <strong>CloudCostX</strong>
              <span>Preparing your workspace</span>
            </div>
          </div>
        }
      >
        <Routes>
          <Route path="/login" element={<LoginPage />} />
          <Route path="/" element={<Protected><Layout /></Protected>}>
            <Route index element={<DashboardPage />} />
            <Route path="analytics" element={<AnalyticsPage />} />
            <Route path="accounts" element={<AccountsPage />} />
            <Route path="imports" element={<ImportsPage />} />
            <Route path="resources" element={<ResourcesPage />} />
            <Route path="budgets" element={<BudgetsPage />} />
            <Route path="anomalies" element={<AnomaliesPage />} />
            <Route path="forecasts" element={<ForecastsPage />} />
            <Route path="optimizations" element={<OptimizationsPage />} />
            <Route path="reports" element={<ReportsPage />} />
            <Route path="allocations" element={<AllocationsPage />} />
            <Route path="chargeback" element={<ChargebackPage />} />
            <Route path="schedules" element={<SchedulesPage />} />
            <Route path="exports" element={<ExportsPage />} />
            <Route path="saved-views" element={<SavedViewsPage />} />
            <Route path="notifications" element={<NotificationsPage />} />
            <Route path="organization" element={<OrganizationPage />} />
            <Route path="audit" element={<AuditPage />} />
            <Route path="compliance" element={<CompliancePage />} />
          </Route>
          <Route path="*" element={<Navigate to="/" replace />} />
        </Routes>
      </Suspense>
    </>
  )
}
