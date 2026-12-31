import Brand from './Brand.jsx';
import PeopleWall from './PeopleWall.jsx';

/** Sign-in and registration: a glass panel over a wall of people. `name` puts the visitor on the wall. */
export default function AuthLayout({ title, heading, intro, name, children }) {
  return (
    <div className="auth">
      <title>{`${title} - Contact Book`}</title>
      <PeopleWall name={name} />
      <main className="glass">
        <div className="tray-bar">
          <Brand />
        </div>
        <div className="sheet">
          <h1>{heading}</h1>
          <p className="intro">{intro}</p>
          {children}
        </div>
      </main>
    </div>
  );
}
