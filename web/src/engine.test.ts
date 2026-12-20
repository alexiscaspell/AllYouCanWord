import assert from "node:assert/strict";
import { readFileSync } from "node:fs";
import { dirname, resolve } from "node:path";
import { fileURLToPath } from "node:url";
import test from "node:test";
import { normalizeWord, scoreGuess } from "./engine.ts";

const root = resolve(dirname(fileURLToPath(import.meta.url)), "../..");
const fixtures = JSON.parse(readFileSync(resolve(root, "shared/fixtures/scoring.json"), "utf8")) as {
  cases: Array<{ name: string; answer: string; guess: string; marks: string[] }>;
};

test("scoring fixtures", () => {
  for (const fixture of fixtures.cases) {
    const language = /[ÑÁÉÍÓÚÜ]/.test(fixture.answer + fixture.guess) ? "es" : "en";
    assert.deepEqual(scoreGuess(fixture.answer, fixture.guess, language), fixture.marks, fixture.name);
  }
});

test("spanish normalization strips accents and keeps enye", () => {
  assert.equal(normalizeWord("ÁRBOL", "es"), "ARBOL");
  assert.equal(normalizeWord("niños", "es"), "NIÑOS");
});

test("generated answers are valid guesses", () => {
  for (const language of ["en", "es"] as const) {
    const guesses = new Set(
      readFileSync(resolve(root, `shared/words/${language}_guesses.txt`), "utf8").trim().split("\n"),
    );
    for (const difficulty of ["common", "hard"] as const) {
      const answers = readFileSync(
        resolve(root, `shared/words/${language}_answers_${difficulty}.txt`),
        "utf8",
      )
        .trim()
        .split("\n");
      for (const answer of answers) {
        assert.equal(answer.length, 5, answer);
        assert.equal(guesses.has(answer), true, `${answer} missing from ${language} guesses`);
      }
    }
  }
});
