// Turns a name into a geometric portrait. The same name always gives the same one, so a person keeps
// their face everywhere in the app.

export const COLORS = {
  sun: '#ffc62e',
  sky: '#8fd0ff',
  mint: '#45cf9b',
  pink: '#ffb0cf',
  tomato: '#ff6a47',
  cream: '#fff0d9',
  cobalt: '#2340e8',
  ink: '#16181d',
};

const { sun, sky, mint, pink, tomato, cream, cobalt, ink } = COLORS;
const BACKGROUNDS = [sun, sky, mint, pink, tomato];
const FACES = [cream, pink, sky, sun, mint];
const CLOTHES = [cobalt, ink, tomato, cream, mint, sun];
const ACCENTS = [cobalt, ink, tomato, cream, pink];
const DETAILS = ['cap', 'cap', 'side', 'none'];
const HEADS = ['round', 'square', 'arch'];
const BODIES = ['round', 'square', 'split'];
const MOUTHS = ['smile', 'smile', 'grin', 'calm'];

/** Small deterministic random generator (FNV-1a hash of the text, then xorshift). */
function randomFrom(text) {
  let state = 0x811c9dc5;
  for (const character of text) {
    state = Math.imul(state ^ character.codePointAt(0), 0x01000193);
  }
  state = state || 1;
  return (count) => {
    state ^= state << 13;
    state ^= state >>> 17;
    state ^= state << 5;
    return (state >>> 0) % count;
  };
}

export function portraitOf(name) {
  const random = randomFrom(name.trim().toLocaleLowerCase());
  const used = [];
  const pick = (options) => {
    const free = options.filter((option) => !used.includes(option));
    return free[random(free.length)];
  };
  const pickColor = (options) => {
    const color = pick(options);
    used.push(color);
    return color;
  };

  return {
    background: pickColor(BACKGROUNDS),
    face: pickColor(FACES),
    clothes: pickColor(CLOTHES),
    accent: pickColor(ACCENTS),
    head: pick(HEADS),
    detail: pick(DETAILS),
    body: pick(BODIES),
    mouth: pick(MOUTHS),
    glasses: random(4) === 0,
  };
}
