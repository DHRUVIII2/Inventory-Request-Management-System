import { Link } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';

export function Navbar() {
  const { user, logout } = useAuth();

  return (
    <header className="topbar">
      <div className="topbar-inner">
        <Link to="/" className="brand">
          <span className="brand-badge">IR</span>
          <div>
            <div className="brand-title">Inventory Request System</div>
            <div className="brand-sub">FSD-06 · Role-Based Stock &amp; Fulfillment</div>
          </div>
        </Link>

        {user && (
          <div className="topbar-user">
            <div className="user-pill">
              <span className={`role-tag role-${user.role.toLowerCase()}`}>{user.role}</span>
              <span className="user-name">{user.name}</span>
              <span className="user-email">{user.email}</span>
            </div>
            <button type="button" className="btn btn-secondary" onClick={logout}>
              Logout
            </button>
          </div>
        )}
      </div>
    </header>
  );
}
