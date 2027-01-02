import { useEffect, useRef, useState } from 'react';
import { getErrorMessage } from '../api/client.js';

/**
 * State of one form: values, validation, submission and errors from the API.
 *
 * @param initialValues one entry per field
 * @param validate      values -> { field: message } with only the invalid fields
 * @param onSubmit      async; what it throws is shown next to the field it belongs to, or above the form
 * @param serverFields  where API errors belong when the API uses another name: maps an API field name, or a
 *                      whole API message, to a field of this form
 */
export default function useForm({ initialValues, validate, onSubmit, serverFields = {} }) {
  const formRef = useRef(null);
  const [values, setValues] = useState(initialValues);
  const [errors, setErrors] = useState({});
  const [formError, setFormError] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [failedAttempts, setFailedAttempts] = useState(0);

  useEffect(() => {
    if (failedAttempts > 0) formRef.current?.querySelector('[aria-invalid="true"]')?.focus();
  }, [failedAttempts]);

  const fail = (fieldErrors, message = '') => {
    setErrors(fieldErrors);
    setFormError(message);
    setFailedAttempts((count) => count + 1);
  };

  const failWithServerError = (error) => {
    const message = getErrorMessage(error);
    const reported = Object.entries(error.response?.data?.fieldErrors ?? { [message]: message });
    const known = {};
    const unknown = [];
    reported.forEach(([name, text]) => {
      const field = serverFields[name] ?? name;
      if (field in initialValues) known[field] = text;
      else unknown.push(text);
    });
    fail(known, reported.length > 0 ? unknown.join('. ') : message);
  };

  const handleSubmit = async (event) => {
    event.preventDefault();
    if (submitting) return;
    const found = validate(values);
    if (Object.keys(found).length > 0) {
      fail(found);
      return;
    }
    setErrors({});
    setFormError('');
    setSubmitting(true);
    try {
      await onSubmit(values);
    } catch (error) {
      failWithServerError(error);
    } finally {
      setSubmitting(false);
    }
  };

  /** Props that connect an input to the form. */
  const field = (name) => ({
    name,
    value: values[name],
    error: errors[name],
    // The answer from the API is about the values that were sent, so they stay as they are until it arrives.
    readOnly: submitting,
    onChange: (event) => {
      const { value } = event.target;
      setValues((current) => ({ ...current, [name]: value }));
      setErrors((current) => ({ ...current, [name]: undefined }));
      setFormError('');
    },
  });

  return { values, field, formError, submitting, formProps: { ref: formRef, onSubmit: handleSubmit, noValidate: true } };
}
