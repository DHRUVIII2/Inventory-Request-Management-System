import { Navigate } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';

export function ProtectedRoute({ allowedRoles, children }) {
  const { isAuthenticated, user, initializing } = useAuth();

  if (initializing) {
    return (
      <div className="centered-shell">
        <div className="card">Verifying session...</div>
      </div>
    );
  }

  if (!isAuthenticated || !user) {
    return <Navigate to="/login" replace />;
  }

  if (allowedRoles && !allowedRoles.includes(user.role)) {
    const fallbackRoute = user.role === 'ADMIN' ? '/admin' : '/staff';
    return <Navigate to={fallbackRoute} replace />;
  }

  return children;
}
