import { useId, useLayoutEffect, useRef } from 'react';

/**
 * Modal dialog on the native <dialog>: the browser keeps focus inside, closes on Escape and returns focus to
 * the control that opened it. Render it only while it is open; `busy` blocks closing during a request.
 */
export default function Dialog({ title, onClose, busy = false, children }) {
  const titleId = useId();
  const dialogRef = useRef(null);

  // A layout effect cleans up before the element leaves the page, which is what lets focus return.
  useLayoutEffect(() => {
    const dialog = dialogRef.current;
    dialog.showModal();
    return () => dialog.close();
  }, []);

  return (
    <dialog
      ref={dialogRef}
      className="dialog glass"
      aria-labelledby={titleId}
      closedby={busy ? 'none' : undefined}
      onCancel={(event) => {
        if (busy) event.preventDefault();
      }}
      onClose={() => {
        const dialog = dialogRef.current;
        if (!dialog || dialog.open) return;
        // Browsers without `closedby` let a second Escape through.
        if (busy) dialog.showModal();
        else onClose();
      }}
    >
      <div className="sheet">
        <h2 id={titleId}>{title}</h2>
        {children}
      </div>
    </dialog>
  );
}
