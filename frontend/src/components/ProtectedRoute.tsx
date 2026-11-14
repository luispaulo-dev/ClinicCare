import { Navigate, Outlet, useLocation } from 'react-router-dom'
import { useAuth } from '../auth/AuthContext'
import { canAccessRoute, homePathForRole } from '../auth/roleAccess'

export default function ProtectedRoute({ allowPatient = false, allowSuperAdmin = false, accessPath }: {
  allowPatient?: boolean; allowSuperAdmin?: boolean; accessPath?: string
}) {
  const { user, loading, features, soloMode, mustChangePassword } = useAuth()
  const location = useLocation()
  if (loading) return <div className="auth-loading" role="status">Verificando sessão...</div>
  if (!user) {
    const from = `${location.pathname}${location.search}`
    return <Navigate to="/login" replace state={{ from }} />
  }
  if (user.role === 'SUPER_ADMIN' && !allowSuperAdmin) return <Navigate to="/admin" replace />
  if (user.role !== 'SUPER_ADMIN' && allowSuperAdmin) return <Navigate to={homePathForRole(user.role)} replace />
  if (user.role === 'PATIENT' && !allowPatient) return <Navigate to="/portal" replace />
  if (user.role !== 'PATIENT' && allowPatient) return <Navigate to={homePathForRole(user.role)} replace />
  if (mustChangePassword && user.role !== 'PATIENT' && user.role !== 'SUPER_ADMIN' && location.pathname !== '/app/perfil') return <Navigate to="/app/perfil" replace />
  if (accessPath && !canAccessRoute(user, accessPath, features, soloMode)) {
    return <Navigate to={homePathForRole(user.role)} replace />
  }
  return <Outlet />
}
