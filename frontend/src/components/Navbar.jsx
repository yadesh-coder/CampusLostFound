import { Link, NavLink, useNavigate } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';

export default function Navbar() {
  const { isAuthenticated, user, logout } = useAuth();
  const navigate = useNavigate();

  async function handleLogout() {
    await logout();
    navigate('/login');
  }

  return (
    <header className="navbar">
      <div className="navbar-inner">
        <Link to="/" className="brand">
          <span className="brand-mark">CLF</span>
          <span className="brand-text">Campus Lost &amp; Found</span>
        </Link>

        <nav className="nav-links">
          {isAuthenticated ? (
            <>
              <NavLink to="/dashboard" className="nav-link">
                Dashboard
              </NavLink>
              <NavLink to="/lost-items" className="nav-link">
                Lost Items
              </NavLink>
              <NavLink to="/found-items" className="nav-link">
                Found Items
              </NavLink>
              <NavLink to="/search" className="nav-link">
                Search
              </NavLink>
              <NavLink to="/matches" className="nav-link">
                Matches
              </NavLink>
              <NavLink to="/my-reports" className="nav-link">
                My Reports
              </NavLink>
              <NavLink to="/my-claims" className="nav-link">
                My Claims
              </NavLink>
              {(user.role === 'FACULTY' || user.role === 'ADMIN') && (
                <NavLink to="/faculty" className="nav-link">
                  Faculty Portal
                </NavLink>
              )}
              {user.role === 'ADMIN' && (
                <>
                  <NavLink to="/admin/dashboard" className="nav-link">
                    Admin Dashboard
                  </NavLink>
                  <NavLink to="/admin/users" className="nav-link">
                    Users
                  </NavLink>
                  <NavLink to="/admin/claims" className="nav-link">
                    Claim Review
                  </NavLink>
                  <NavLink to="/admin" className="nav-link">
                    Admin Console
                  </NavLink>
                </>
              )}
              <span className={`role-pill role-${user.role.toLowerCase()}`}>
                {user.role}
              </span>
              <button type="button" className="btn btn-outline btn-sm" onClick={handleLogout}>
                Logout
              </button>
            </>
          ) : (
            <>
              <NavLink to="/login" className="nav-link">
                Login
              </NavLink>
              <Link to="/register" className="btn btn-primary btn-sm">
                Register
              </Link>
            </>
          )}
        </nav>
      </div>
    </header>
  );
}
