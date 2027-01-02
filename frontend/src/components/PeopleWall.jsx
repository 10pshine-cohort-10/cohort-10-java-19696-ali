import { COLORS } from '../utils/portrait.js';
import Portrait from './Portrait.jsx';

const { sun, sky, mint, pink, tomato, cream, cobalt, ink } = COLORS;

const OBJECTS = {
  letter: (
    <>
      <path fill={cobalt} d="M0 0h100v100H0z" />
      <path fill={cream} d="M16 28h68v46H16z" />
      <path fill={tomato} d="M16 28h68L50 56z" />
    </>
  ),
  phone: (
    <>
      <path fill={ink} d="M0 0h100v100H0z" />
      <rect x="30" y="14" width="40" height="72" rx="8" fill={sky} />
      <circle cx="50" cy="42" r="11" fill={sun} />
      <path fill={cobalt} d="M34 66a16 12 0 0 1 32 0z" />
      <path stroke={ink} strokeWidth="3" strokeLinecap="round" d="M44 77h12" />
    </>
  ),
  chat: (
    <>
      <path fill={cream} d="M0 0h100v100H0z" />
      <path fill={cobalt} d="M14 24h56v36H36L22 72V60h-8z" />
      <path fill={pink} d="M44 48h42v30h-6v11L68 78H44z" />
    </>
  ),
  dial: (
    <>
      <path fill={cobalt} d="M0 0h100v100H0z" />
      {[24, 50, 76].map((y) =>
        [24, 50, 76].map((x) => <circle key={`${x}-${y}`} cx={x} cy={y} r="8" fill={x === 50 && y === 50 ? sun : mint} />),
      )}
    </>
  ),
};

// Drawings, and names that only serve as seeds for portraits.
const TILES = [
  'Amna', 'letter', 'Bilal', 'Chen', 'Dina', 'phone', 'Elif', 'Farah', 'Goran', 'chat', 'Hana', 'Ivan', 'Jamal',
  'Kira', 'dial', 'Leo', 'Mina', 'Noor', 'letter', 'Omar', 'Petra', 'Qasim', 'Rosa', 'phone', 'Sami', 'Tara', 'Usman',
  'Vera', 'chat', 'Wali', 'Xenia', 'Yusuf', 'Zoya',
];
// Enough rows for tall and wide screens; what does not fit is cut off.
// Created once, so that typing in a form does not draw the wall again.
const WALL = [...TILES, ...TILES, ...TILES].map((tile, index) =>
  OBJECTS[tile] ? (
    <svg key={`${tile}-${index}`} className="portrait" viewBox="0 0 100 100">
      {OBJECTS[tile]}
    </svg>
  ) : (
    <Portrait key={`${tile}-${index}`} name={tile} />
  ),
);

/** Decorative wall of contacts. The large portrait belongs to `name` as soon as there is one. */
export default function PeopleWall({ name }) {
  return (
    <div className="wall" aria-hidden="true">
      <Portrait name={name || 'Contact Book'} className="wall-large" />
      {WALL}
    </div>
  );
}
