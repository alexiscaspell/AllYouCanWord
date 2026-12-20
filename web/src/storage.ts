import type { Difficulty, GameState, Language } from "./engine";

export interface Stats {
  played: number;
  wins: number;
  currentStreak: number;
  maxStreak: number;
  distribution: number[];
}

export interface Settings {
  language: Language;
  difficulty: Difficulty;
  colorblind: boolean;
  dark: boolean;
}

const SETTINGS_KEY = "worder.settings";
const STATS_KEY = "worder.stats";
const GAME_KEY = "worder.game";
const USED_KEY = "worder.used";

export const defaultSettings: Settings = {
  language: "en",
  difficulty: "common",
  colorblind: false,
  dark: true,
};

export function emptyStats(): Stats {
  return { played: 0, wins: 0, currentStreak: 0, maxStreak: 0, distribution: [0, 0, 0, 0, 0, 0] };
}

function readJson<T>(key: string, fallback: T): T {
  try {
    const raw = localStorage.getItem(key);
    return raw ? (JSON.parse(raw) as T) : fallback;
  } catch {
    return fallback;
  }
}

export function loadSettings(): Settings {
  return { ...defaultSettings, ...readJson(SETTINGS_KEY, defaultSettings) };
}

export function saveSettings(settings: Settings): void {
  localStorage.setItem(SETTINGS_KEY, JSON.stringify(settings));
}

export function statsKey(language: Language): string {
  return `${STATS_KEY}.${language}`;
}

export function loadStats(language: Language): Stats {
  return { ...emptyStats(), ...readJson(statsKey(language), emptyStats()) };
}

export function saveStats(language: Language, stats: Stats): void {
  localStorage.setItem(statsKey(language), JSON.stringify(stats));
}

export function recordResult(language: Language, won: boolean, guessCount: number): Stats {
  const stats = loadStats(language);
  stats.played += 1;
  if (won) {
    stats.wins += 1;
    stats.currentStreak += 1;
    stats.maxStreak = Math.max(stats.maxStreak, stats.currentStreak);
    stats.distribution[guessCount - 1] += 1;
  } else {
    stats.currentStreak = 0;
  }
  saveStats(language, stats);
  return stats;
}

export function loadGame(): GameState | null {
  return readJson<GameState | null>(GAME_KEY, null);
}

export function saveGame(game: GameState | null): void {
  if (!game) localStorage.removeItem(GAME_KEY);
  else localStorage.setItem(GAME_KEY, JSON.stringify(game));
}

export function loadUsed(language: Language, difficulty: Difficulty): string[] {
  return readJson(`${USED_KEY}.${language}.${difficulty}`, []);
}

export function saveUsed(language: Language, difficulty: Difficulty, used: string[]): void {
  localStorage.setItem(`${USED_KEY}.${language}.${difficulty}`, JSON.stringify(used));
}
