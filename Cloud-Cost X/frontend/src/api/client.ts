import axios from 'axios'
import type { AuthState } from '../types'
const KEY = 'cloudcostx_auth'
export const getAuth = (): AuthState | null => { const raw = localStorage.getItem(KEY); return raw ? JSON.parse(raw) : null }
export const setAuth = (v: AuthState | null) => { if (v) localStorage.setItem(KEY, JSON.stringify(v)); else localStorage.removeItem(KEY) }
const client = axios.create({ baseURL: import.meta.env.VITE_API_BASE_URL || '/api' })
client.interceptors.request.use((config) => { const auth = getAuth(); if (auth?.accessToken) config.headers.Authorization = `Bearer ${auth.accessToken}`; if (auth?.activeOrganizationId) config.headers['X-Organization-Id'] = auth.activeOrganizationId; return config })
export default client
