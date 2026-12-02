import { useEffect, useState } from 'react'
import {
  Bar,
  BarChart,
  CartesianGrid,
  Cell,
  Pie,
  PieChart,
  ResponsiveContainer,
  Tooltip,
  XAxis,
  YAxis
} from 'recharts'
import client from '../api/client'
import { Empty, ErrorState, Loading } from '../components/State'
import Icon from '../components/Icon'

const colors = ['#38e1ff', '#8b5cf6', '#34d399', '#fbbf24', '#fb7185', '#60a5fa']
const chartTooltip = {
  background: 'rgba(8, 15, 30, 0.96)',
  border: '1px solid rgba(120, 160, 220, 0.22)',
  borderRadius: 14,
  boxShadow: '0 20px 45px rgba(0, 0, 0, 0.45)',
  color: '#eaf2ff'
}

export default function DashboardPage() {
  const [data, setData] = useState<any>(null)
  const [error, setError] = useState('')
  const [loading, setLoading] = useState(true)

  useEffect(() => {
    client
      .get('/v1/dashboard/executive')
      .then((r) => setData(r.data))
      .catch((e: any) => setError(e.response?.data?.message || 'Failed to load dashboard'))
      .finally(() => setLoading(false))
  }, [])

  if (loading) return <Loading />
  if (error) return <ErrorState message={error} />
  if (!data) return <Empty />

  const positiveChange = Number(data.changePct) >= 0
  const cards = [
    { label: 'Total Cost', value: `$${data.totalCost}`, meta: 'Current period', icon: 'coin', tone: 'cyan' },
    { label: 'Daily Avg', value: `$${data.dailyAverage}`, meta: 'Average daily burn', icon: 'activity', tone: 'violet' },
    {
      label: 'Change',
      value: `${positiveChange ? '+' : ''}${data.changePct}%`,
      meta: 'Period over period',
      icon: 'trend',
      tone: positiveChange ? 'rose' : 'emerald',
      trend: positiveChange ? 'up' : 'down'
    },
    { label: 'Open Anomalies', value: data.openAnomalies, meta: 'Needs attention', icon: 'alert', tone: 'amber' },
    { label: 'Budgets Over Threshold', value: data.budgetsOverThreshold, meta: 'Risk exposure', icon: 'wallet', tone: 'rose' },
    { label: 'Potential Savings', value: `$${data.potentialSavings}`, meta: 'Identified opportunities', icon: 'zap', tone: 'emerald' },
    { label: 'Forecast Next Month', value: `$${data.forecastedNextMonth}`, meta: 'Projected spend', icon: 'calendar', tone: 'blue' },
    { label: 'Unread Notifications', value: data.unreadNotifications, meta: 'In your inbox', icon: 'bell', tone: 'violet' }
  ]
  const topTotal = (data.topServices || []).reduce((sum: number, row: any) => sum + Number(row.amount || 0), 0)

  return (
    <div className="grid dashboard-grid">
      <div className="grid cards stat-grid">
        {cards.map((card) => (
          <div className={`card stat-card tone-${card.tone}`} key={card.label}>
            <div className="stat-top">
              <span className="stat-icon">
                <Icon name={card.icon} size={18} />
              </span>
              {card.trend && (
                <span className={`trend-badge ${card.trend}`}>
                  <Icon name="trend" size={13} />
                  {card.trend === 'up' ? 'Rising' : 'Falling'}
                </span>
              )}
            </div>
            <div className="muted">{card.label}</div>
            <div className="metric">{String(card.value)}</div>
            <div className="stat-meta">{card.meta}</div>
          </div>
        ))}
      </div>

      <div className="dashboard-charts">
        <div className="card chart-card">
          <div className="card-heading">
            <div>
              <h3>Provider Spend</h3>
              <p>Cost distribution across connected cloud providers.</p>
            </div>
            <span className="chip">
              <Icon name="cloud" size={14} />
              Live
            </span>
          </div>
          {data.providerBreakdown?.length ? (
            <ResponsiveContainer width="100%" height={300}>
              <BarChart data={data.providerBreakdown} barCategoryGap={28}>
                <defs>
                  <linearGradient id="providerGradient" x1="0" y1="0" x2="0" y2="1">
                    <stop offset="0%" stopColor="#38e1ff" stopOpacity={0.95} />
                    <stop offset="100%" stopColor="#8b5cf6" stopOpacity={0.45} />
                  </linearGradient>
                </defs>
                <CartesianGrid strokeDasharray="4 8" vertical={false} stroke="rgba(120,160,220,.14)" />
                <XAxis dataKey="label" stroke="#8ea2c4" tickLine={false} axisLine={false} />
                <YAxis stroke="#8ea2c4" tickLine={false} axisLine={false} />
                <Tooltip cursor={{ fill: 'rgba(56,225,255,.06)' }} contentStyle={chartTooltip} />
                <Bar
                  dataKey="amount"
                  fill="url(#providerGradient)"
                  radius={[10, 10, 4, 4]}
                  animationDuration={1200}
                />
              </BarChart>
            </ResponsiveContainer>
          ) : (
            <Empty label="No provider breakdown available." />
          )}
        </div>

        <div className="card chart-card">
          <div className="card-heading">
            <div>
              <h3>Top Services</h3>
              <p>Highest spend categories this period.</p>
            </div>
            <span className="chip">
              <Icon name="pie" size={14} />
              Mix
            </span>
          </div>
          {data.topServices?.length ? (
            <>
              <div className="donut-wrap">
                <ResponsiveContainer width="100%" height={210}>
                  <PieChart>
                    <Pie
                      data={data.topServices}
                      dataKey="amount"
                      nameKey="label"
                      innerRadius={64}
                      outerRadius={92}
                      paddingAngle={4}
                      stroke="rgba(8,15,30,.8)"
                      strokeWidth={3}
                      animationDuration={1100}
                    >
                      {data.topServices.map((_: any, i: number) => (
                        <Cell key={i} fill={colors[i % colors.length]} />
                      ))}
                    </Pie>
                    <Tooltip contentStyle={chartTooltip} />
                  </PieChart>
                </ResponsiveContainer>
                <div className="donut-center">
                  <span>Top services</span>
                  <strong>${topTotal.toLocaleString()}</strong>
                </div>
              </div>
              <ul className="chart-legend">
                {data.topServices.slice(0, 5).map((row: any, i: number) => (
                  <li key={row.label}>
                    <span className="legend-dot" style={{ background: colors[i % colors.length] }} />
                    <span>{row.label}</span>
                    <strong>${row.amount}</strong>
                  </li>
                ))}
              </ul>
            </>
          ) : (
            <Empty label="No service data available." />
          )}
        </div>
      </div>

      <div className="card">
        <div className="card-heading">
          <div>
            <h3>Recent Anomalies</h3>
            <p>Latest deviations detected across your cloud estate.</p>
          </div>
          <span className="chip">
            <Icon name="alert" size={14} />
            Monitoring
          </span>
        </div>
        {data.recentAnomalies?.length ? (
          <div className="table-wrap">
            <table>
              <thead>
                <tr>
                  <th>Date</th>
                  <th>Scope</th>
                  <th>Expected</th>
                  <th>Actual</th>
                  <th>Deviation</th>
                  <th>Severity</th>
                </tr>
              </thead>
              <tbody>
                {data.recentAnomalies.map((a: any) => (
                  <tr key={a.id}>
                    <td>{a.detectionDate}</td>
                    <td>{a.scopeKey}</td>
                    <td>${a.expectedAmount}</td>
                    <td>${a.actualAmount}</td>
                    <td className="warn-text">{a.deviationPct}%</td>
                    <td>
                      <span className={`pill severity-${String(a.severity).toLowerCase()}`}>{a.severity}</span>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        ) : (
          <Empty label="No anomalies detected." />
        )}
      </div>
    </div>
  )
}
