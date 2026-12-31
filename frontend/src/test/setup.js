import '@testing-library/jest-dom/vitest';
import { cleanup } from '@testing-library/react';
import { afterEach } from 'vitest';

// jsdom has <dialog> but not the methods that open and close it.
HTMLDialogElement.prototype.showModal ??= function showModal() {
  this.open = true;
  this.querySelector('input:not([hidden]), button')?.focus();
};
HTMLDialogElement.prototype.close ??= function close() {
  this.open = false;
};

afterEach(() => {
  cleanup();
  localStorage.clear();
});
