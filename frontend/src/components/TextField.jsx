import { Eye, EyeOff } from 'lucide-react';
import { useId, useState } from 'react';

/** Label, input, hint and error message, connected for screen readers. */
export function TextField({ label, hint, error, trailing, ...inputProps }) {
  const id = useId();
  const messageId = `${id}-message`;
  const message = error || hint;

  return (
    <div className="field">
      <label htmlFor={id}>{label}</label>
      <div className="field-control">
        <input
          id={id}
          aria-invalid={error ? true : undefined}
          aria-describedby={message ? messageId : undefined}
          {...inputProps}
        />
        {trailing}
      </div>
      {message && (
        <p id={messageId} className={error ? 'field-error' : 'field-hint'}>
          {message}
        </p>
      )}
    </div>
  );
}

export function PasswordField({ label, ...props }) {
  const [visible, setVisible] = useState(false);
  const Icon = visible ? EyeOff : Eye;
  const action = `${visible ? 'Hide' : 'Show'} ${label.toLowerCase()}`;

  return (
    <TextField
      {...props}
      label={label}
      type={visible ? 'text' : 'password'}
      trailing={
        <button
          type="button"
          className="field-toggle"
          aria-label={action}
          title={action}
          onClick={() => setVisible(!visible)}
        >
          <Icon size={16} aria-hidden="true" />
        </button>
      }
    />
  );
}
