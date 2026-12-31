import { portraitOf } from '../utils/portrait.js';

/** Large shapes in the colours of the user's portrait, for the glass panels to sit on. */
export default function Backdrop({ name }) {
  const { background, clothes, accent, face } = portraitOf(name);

  return (
    <svg className="backdrop" viewBox="0 0 1280 800" preserveAspectRatio="xMidYMid slice" aria-hidden="true">
      <path fill={background} d="M0 0h1280v800H0z" />
      <circle cx="1040" cy="160" r="320" fill={accent} />
      <path fill={face} d="M640 800a320 320 0 0 1 640 0z" />
      <path fill={clothes} d="M640 160a240 240 0 0 0 0 480z" />
    </svg>
  );
}
