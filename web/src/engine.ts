export type Mark = "correct" | "present" | "absent";
export type Language = "en" | "es";
export type Difficulty = "common" | "hard";
export type GameStatus = "playing" | "won" | "lost";

export interface GuessRow {
  word: string;
  marks: Mark[];
}

export interface GameState {
  answer: string;
  guesses: GuessRow[];
  current: string;
  status: GameStatus;
  language: Language;
  difficulty: Difficulty;
}

const WORD_LENGTH = 5;
const MAX_GUESSES = 6;

export function normalizeWord(raw: string, language: Language): string {
  const upper = raw.trim().toUpperCase();
  if (language === "en") {
    return upper.replace(/[^A-Z]/g, "");
  }
  return upper
    .replace(/Ñ/g, "\u0001")
    .normalize("NFD")
    .replace(/\p{M}/gu, "")
    .replace(/\u0001/g, "Ñ")
    .replace(/[^A-ZÑ]/g, "");
}

export function scoreGuess(answerRaw: string, guessRaw: string, language: Language = "en"): Mark[] {
  const answer = normalizeWord(answerRaw, language);
  const guess = normalizeWord(guessRaw, language);
  const marks: Mark[] = Array(WORD_LENGTH).fill("absent");
  const remaining: Record<string, number> = {};

  for (let i = 0; i < WORD_LENGTH; i += 1) {
    if (guess[i] === answer[i]) {
      marks[i] = "correct";
    } else {
      remaining[answer[i]] = (remaining[answer[i]] ?? 0) + 1;
    }
  }

  for (let i = 0; i < WORD_LENGTH; i += 1) {
    if (marks[i] === "correct") continue;
    const letter = guess[i];
    if ((remaining[letter] ?? 0) > 0) {
      marks[i] = "present";
      remaining[letter] -= 1;
    }
  }

  return marks;
}

export function isAllowedGuess(word: string, guesses: Set<string>, language: Language): boolean {
  const normalized = normalizeWord(word, language);
  return normalized.length === WORD_LENGTH && guesses.has(normalized);
}

export function pickAnswer(answers: string[], used: string[]): string {
  const unused = answers.filter((word) => !used.includes(word));
  const pool = unused.length > 0 ? unused : answers;
  return pool[Math.floor(Math.random() * pool.length)];
}

export function applyLetter(
  state: GameState,
  letter: string,
  language: Language,
): GameState {
  if (state.status !== "playing" || state.current.length >= WORD_LENGTH) return state;
  const normalized = normalizeWord(letter, language);
  if (normalized.length !== 1) return state;
  return { ...state, current: state.current + normalized };
}

export function removeLetter(state: GameState): GameState {
  if (state.status !== "playing" || state.current.length === 0) return state;
  return { ...state, current: state.current.slice(0, -1) };
}

export function submitGuess(
  state: GameState,
  allowed: Set<string>,
): { state: GameState; error?: "short" | "invalid" } {
  if (state.status !== "playing") return { state };
  if (state.current.length < WORD_LENGTH) return { state, error: "short" };
  if (!isAllowedGuess(state.current, allowed, state.language)) {
    return { state, error: "invalid" };
  }
  const marks = scoreGuess(state.answer, state.current, state.language);
  const guesses = [...state.guesses, { word: state.current, marks }];
  let status: GameStatus = "playing";
  if (state.current === state.answer) status = "won";
  else if (guesses.length >= MAX_GUESSES) status = "lost";
  return {
    state: {
      ...state,
      guesses,
      current: "",
      status,
    },
  };
}

export function keyboardMarks(guesses: GuessRow[]): Record<string, Mark> {
  const rank: Record<Mark, number> = { absent: 1, present: 2, correct: 3 };
  const result: Record<string, Mark> = {};
  for (const row of guesses) {
    [...row.word].forEach((letter, index) => {
      const mark = row.marks[index];
      if (!result[letter] || rank[mark] > rank[result[letter]]) {
        result[letter] = mark;
      }
    });
  }
  return result;
}

export { WORD_LENGTH, MAX_GUESSES };
