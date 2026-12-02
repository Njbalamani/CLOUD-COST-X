import { createContext, useContext, useEffect, useState } from 'react'
import client, { getAuth, setAuth } from '../api/client'
import type { AuthState } from '../types'

type Ctx = { auth: AuthState | null; loading: boolean; login: (email: string, password: string) => Promise<void>; register: (payload: any) => Promise<void>; logout: () => void; setActiveOrganization: (id: string) => void }
const C = createContext<Ctx>(null as any)
export function AuthProvider({ children }: { children: React.ReactNode }) {
  const [auth, setAuthState] = useState<AuthState | null>(getAuth()); const [loading, setLoading] = useState(false)
  useEffect(() => setAuth(auth), [auth])
  const normalize = (d: any): AuthState => ({ accessToken: d.accessToken, refreshToken: d.refreshToken, userId: d.userId, email: d.email, fullName: d.fullName, organizations: d.organizations || [], activeOrganizationId: d.organizations?.[0]?.organizationId })
  const login = async (email: string, password: string) => { setLoading(true); try { const res = await client.post('/v1/auth/login', { email, password }); setAuthState(normalize(res.data)) } finally { setLoading(false) } }
  const register = async (payload: any) => { setLoading(true); try { const res = await client.post('/v1/auth/register-organization', payload); setAuthState(normalize(res.data)) } finally { setLoading(false) } }
  const logout = () => { setAuthState(null); setAuth(null) }
  const setActiveOrganization = (id: string) => { if (auth) setAuthState({ ...auth, activeOrganizationId: id }) }
  return <C.Provider value={{ auth, loading, login, register, logout, setActiveOrganization }}>{children}</C.Provider>
}
export const useAuth = () => useContext(C)
