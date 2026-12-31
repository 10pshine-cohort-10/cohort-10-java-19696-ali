import PeopleWall from './PeopleWall.jsx';

/** A problem that takes the whole screen. The people on the wall sleep until it is solved. */
export default function FullPageMessage({ title, children }) {
  return (
    <div className="full-page is-asleep">
      <PeopleWall />
      <main className="glass" role="alert">
        <div className="sheet">
          <h1>{title}</h1>
          {children}
        </div>
      </main>
    </div>
  );
}
