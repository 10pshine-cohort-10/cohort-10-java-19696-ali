import { LoaderCircle } from 'lucide-react';

/**
 * `loading` shows a spinner. The button stays focusable, so keyboard and screen-reader users keep their place;
 * the form ignores a second submit while the first one runs.
 */
export default function Button({ variant = 'secondary', icon: Icon, loading = false, children, ...props }) {
  const Glyph = loading ? LoaderCircle : Icon;
  return (
    <button type="button" className={`button button-${variant}`} aria-disabled={loading || undefined} {...props}>
      {Glyph && <Glyph size={16} className={loading ? 'spin' : undefined} aria-hidden="true" />}
      {children}
    </button>
  );
}
