export const fullName = ({ firstName, lastName }) => `${firstName.trim()} ${lastName.trim()}`.trim();

export const formatDate = (iso) =>
  new Date(iso).toLocaleDateString(undefined, { year: 'numeric', month: 'long', day: 'numeric' });
