import { expect, it } from 'vitest';
import { portraitOf } from './portrait.js';

it('gives a person the same portrait everywhere, whatever the capitals or outer spaces', () => {
  expect(portraitOf(' sara AHMED ')).toEqual(portraitOf('Sara Ahmed'));
});

it('gives different people different portraits', () => {
  const names = ['Sara Ahmed', 'Ali Khan', 'Ann Lee', 'علی خان', 'Omar Farooq'];
  expect(new Set(names.map((name) => JSON.stringify(portraitOf(name)))).size).toBe(names.length);
});

it('never repeats a colour inside one portrait, so every part stays visible', () => {
  for (let index = 0; index < 500; index += 1) {
    const { background, face, clothes, accent } = portraitOf(`Person ${index}`);
    expect(new Set([background, face, clothes, accent]).size).toBe(4);
  }
});

it('draws something for an empty name', () => {
  expect(portraitOf('').background).toMatch(/^#/);
});
