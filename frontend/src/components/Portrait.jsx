import { COLORS, portraitOf } from '../utils/portrait.js';

// Everything is drawn in a 100 x 100 square with the face centred on (50, 46).
const HEAD_SHAPES = {
  round: { base: 'M24 46a26 26 0 0 1 52 0a26 26 0 0 1-52 0z', side: 'M50 20a26 26 0 0 1 0 52z' },
  square: {
    base: 'M40 20h20a16 16 0 0 1 16 16v20a16 16 0 0 1-16 16H40a16 16 0 0 1-16-16V36a16 16 0 0 1 16-16z',
    side: 'M50 20h10a16 16 0 0 1 16 16v20a16 16 0 0 1-16 16H50z',
  },
  arch: { base: 'M24 72V46a26 26 0 0 1 52 0v26z', side: 'M50 20a26 26 0 0 1 26 26v26H50z' },
};
const CAPS = {
  round: 'M25.300 38a26 26 0 0 1 49.400 0z',
  square: 'M24 38v-2a16 16 0 0 1 16-16h20a16 16 0 0 1 16 16v2z',
  arch: 'M25.300 38a26 26 0 0 1 49.400 0z',
};
const BODY_SHAPES = {
  round: 'M12 100a38 34 0 0 1 76 0z',
  square: 'M16 100V86a14 14 0 0 1 14-14h40a14 14 0 0 1 14 14v14z',
  split: 'M12 100a38 34 0 0 1 76 0z',
};
const MOUTH_SHAPES = {
  smile: 'M42 57q8 7 16 0',
  grin: 'M41 56h18a9 8 0 0 1-18 0z',
  calm: 'M44 57.500q6 4 12 0',
};

/** Decorative: always show the person's name as text next to it. */
export default function Portrait({ name, className = '' }) {
  const { background, face, clothes, accent, head, detail, body, mouth, glasses } = portraitOf(name);

  return (
    <svg className={`portrait ${className}`.trim()} viewBox="0 0 100 100" aria-hidden="true">
      <path className="portrait-background" fill={background} d="M0 0h100v100H0z" />
      <path fill={clothes} d={BODY_SHAPES[body]} />
      {body === 'split' && <path fill={accent} d="M50 66a38 34 0 0 1 38 34H50z" />}
      <path fill={face} d={HEAD_SHAPES[head].base} />
      {detail === 'side' && <path fill={accent} opacity="0.35" d={HEAD_SHAPES[head].side} />}
      {detail === 'cap' && <path fill={accent} d={CAPS[head]} />}
      <g className="portrait-eyes" fill={COLORS.ink}>
        <circle cx="40.500" cy="47" r="3.100" />
        <circle cx="59.500" cy="47" r="3.100" />
      </g>
      <g fill="none" stroke={COLORS.ink} strokeWidth="2.600" strokeLinecap="round">
        {glasses && <path strokeWidth="2" d="M33 47a7.500 7.500 0 1 0 15 0a7.500 7.500 0 1 0-15 0M52 47a7.500 7.500 0 1 0 15 0a7.500 7.500 0 1 0-15 0M48 46q2-1.500 4 0" />}
        <path d={MOUTH_SHAPES[mouth]} fill={mouth === 'grin' ? COLORS.ink : 'none'} strokeLinejoin="round" />
      </g>
    </svg>
  );
}
