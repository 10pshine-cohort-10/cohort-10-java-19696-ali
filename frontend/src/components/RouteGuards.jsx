import { LoaderCircle } from 'lucide-react';
import { Navigate, Outlet } from 'react-router-dom';
import { HOME_PATH } from '../config.js';
import { useAuth } from '../context/AuthContext.jsx';
import Button from './Button.jsx';
import FullPageMessage from './FullPageMessage.jsx';

/** Waits until the session is known. With an unreachable API it offers a retry instead of signing the user out. */
function SessionGate({ children }) {
  const { status, retry, logout } = useAuth();

  if (status === 'loading') {
    return (
      <div className="full-page" role="status">
        <LoaderCircle className="spin" size={32} aria-hidden="true" />
        <span className="visually-hidden">Loading</span>
      </div>
    );
  }
  if (status === 'unavailable') {
    return (
      <FullPageMessage title="We could not load your account">
        <p className="intro">The server did not answer. You are still signed in, so try again in a moment.</p>
        <div className="actions">
          <Button variant="primary" onClick={retry}>
            Try again
          </Button>
          <Button onClick={logout}>Log out</Button>
        </div>
      </FullPageMessage>
    );
  }
  return children;
}

/** Only for signed-in users; everyone else goes to the login screen. */
export function ProtectedRoute() {
  const { user } = useAuth();
  return <SessionGate>{user ? <Outlet /> : <Navigate to="/login" replace />}</SessionGate>;
}

/** Login and registration: a signed-in user goes straight to the home screen, also right after signing in. */
export function GuestRoute() {
  const { user } = useAuth();
  return <SessionGate>{user ? <Navigate to={HOME_PATH} replace /> : <Outlet />}</SessionGate>;
}
