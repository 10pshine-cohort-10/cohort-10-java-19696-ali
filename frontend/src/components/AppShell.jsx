import { Link, NavLink, Outlet } from 'react-router-dom';
import { HOME_PATH } from '../config.js';
import { useAuth } from '../context/AuthContext.jsx';
import { fullName } from '../utils/format.js';
import Backdrop from './Backdrop.jsx';
import Brand from './Brand.jsx';
import Portrait from './Portrait.jsx';

export default function AppShell() {
  const { user } = useAuth();
  const name = fullName(user);

  return (
    <>
      <a className="skip-link" href="#main">
        Skip to content
      </a>
      <Backdrop name={name} />
      <header className="topbar glass">
        <Link to={HOME_PATH}>
          <Brand />
        </Link>
        <nav aria-label="Main">
          <NavLink to="/profile">
            <Portrait name={name} />
            Profile
          </NavLink>
        </nav>
      </header>
      <main id="main" tabIndex={-1}>
        <Outlet />
      </main>
    </>
  );
}
