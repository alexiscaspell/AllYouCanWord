import "./style.css";
import tokens from "../../shared/design/tokens.json";
import {
  applyLetter,
  keyboardMarks,
  MAX_GUESSES,
  pickAnswer,
  removeLetter,
  submitGuess,
  WORD_LENGTH,
  type Difficulty,
  type GameState,
  type Language,
} from "./engine";
import {
  loadGame,
  loadSettings,
  loadStats,
  loadUsed,
  recordResult,
  saveGame,
  saveSettings,
  saveUsed,
  type Settings,
} from "./storage";

type Screen = "home" | "game" | "stats" | "settings";

const app = document.querySelector<HTMLDivElement>("#app")!;
let settings = loadSettings();
let screen: Screen = "home";
let game: GameState | null = loadGame();
let toast = "";
let toastTimer = 0;
let shake = false;
let revealingRow: number | null = null;
let revealStart = 0;
let bounceRow: number | null = null;
let bounceStart = 0;
let popTile: { row: number; col: number } | null = null;

const FLIP_MS = 500;
const FLIP_STAGGER_MS = 300;
const REVEAL_MS = FLIP_STAGGER_MS * (WORD_LENGTH - 1) + FLIP_MS;
const BOUNCE_STAGGER_MS = 100;
const BOUNCE_MS = 1000;
let dictionaries = {
  guesses: new Set<string>(),
  answers: [] as string[],
};

function applyTheme(): void {
  document.documentElement.dataset.theme = settings.dark ? "dark" : "light";
  document.documentElement.dataset.colorblind = String(settings.colorblind);
}

async function loadLists(): Promise<void> {
  const lang = settings.language;
  const [guessText, answerText] = await Promise.all([
    fetch(`/words/${lang}_guesses.txt`).then((res) => res.text()),
    fetch(`/words/${lang}_answers_${settings.difficulty}.txt`).then((res) => res.text()),
  ]);
  dictionaries = {
    guesses: new Set(guessText.trim().split("\n")),
    answers: answerText.trim().split("\n"),
  };
}

function showToast(message: string): void {
  toast = message;
  render();
  window.clearTimeout(toastTimer);
  toastTimer = window.setTimeout(() => {
    toast = "";
    render();
  }, 1200);
}

function shakeInvalid(message: string): void {
  shake = true;
  showToast(message);
  window.setTimeout(() => {
    shake = false;
  }, 500);
}

function revealLastGuess(): void {
  if (!game) return;
  const row = game.guesses.length - 1;
  const won = game.status === "won";
  revealingRow = row;
  revealStart = performance.now();
  render();
  window.setTimeout(() => {
    revealingRow = null;
    if (won) {
      bounceRow = row;
      bounceStart = performance.now();
    }
    render();
    if (won) {
      window.setTimeout(() => {
        bounceRow = null;
      }, BOUNCE_MS);
    }
  }, REVEAL_MS);
}

function startGame(): void {
  const used = loadUsed(settings.language, settings.difficulty);
  const answer = pickAnswer(dictionaries.answers, used);
  const nextUsed = used.includes(answer) ? [answer] : [...used, answer];
  saveUsed(settings.language, settings.difficulty, nextUsed);
  game = {
    answer,
    guesses: [],
    current: "",
    status: "playing",
    language: settings.language,
    difficulty: settings.difficulty,
  };
  saveGame(game);
  screen = "game";
  render();
}

function onKey(key: string): void {
  if (!game || screen !== "game" || revealingRow !== null) return;
  if (key === "ENTER") {
    const result = submitGuess(game, dictionaries.guesses);
    if (result.error === "short") {
      shakeInvalid("Not enough letters");
      return;
    }
    if (result.error === "invalid") {
      shakeInvalid("Not in word list");
      return;
    }
    game = result.state;
    saveGame(game);
    if (game.status !== "playing") {
      recordResult(game.language, game.status === "won", game.guesses.length);
    }
    revealLastGuess();
    return;
  }
  if (key === "BACK") {
    game = removeLetter(game);
    saveGame(game);
    render();
    return;
  }
  const before = game.current.length;
  game = applyLetter(game, key, settings.language);
  saveGame(game);
  if (game.current.length > before) {
    popTile = { row: game.guesses.length, col: game.current.length - 1 };
  }
  render();
  popTile = null;
}

function header(title: string, back = false): string {
  return `
    <header class="topbar">
      <button class="icon-btn" data-action="${back ? "home" : "stats"}">${back ? "←" : "▦"}</button>
      <h1>${title}</h1>
      <button class="icon-btn" data-action="settings">⚙</button>
    </header>
  `;
}

function renderHome(): string {
  return `
    ${header("All You Can Word")}
    <section class="screen home">
      <img class="home-logo" src="/logo.png" alt="All You Can Word" />
      <p>Unlimited Wordle-style puzzles in English and Spanish. Guess the 5-letter word in 6 tries.</p>
      <button class="primary-btn" data-action="play">${game?.status === "playing" ? "Continue" : "Play"}</button>
      <button class="choice" data-action="stats">Stats</button>
      <button class="choice" data-action="settings">Settings</button>
    </section>
  `;
}

function renderBoard(): string {
  if (!game) return "";
  const rows = [];
  for (let r = 0; r < MAX_GUESSES; r += 1) {
    const guess = game.guesses[r];
    const current = r === game.guesses.length ? game.current : "";
    const tiles = [];
    for (let c = 0; c < WORD_LENGTH; c += 1) {
      const letter = guess ? guess.word[c] : current[c] ?? "";
      const mark = guess ? guess.marks[c] : "";
      const classes = ["tile", letter ? "filled" : "", mark];
      let style = "";
      if (r === revealingRow) {
        classes.push("reveal");
        style = `animation-delay:${c * FLIP_STAGGER_MS - (performance.now() - revealStart)}ms`;
      } else if (r === bounceRow) {
        classes.push("bounce");
        style = `animation-delay:${c * BOUNCE_STAGGER_MS - (performance.now() - bounceStart)}ms`;
      } else if (popTile && popTile.row === r && popTile.col === c) {
        classes.push("pop");
      }
      tiles.push(`<div class="${classes.join(" ")}" style="${style}">${letter}</div>`);
    }
    const shakeClass = shake && r === game.guesses.length ? "shake" : "";
    rows.push(`<div class="row ${shakeClass}">${tiles.join("")}</div>`);
  }
  return `<div class="board">${rows.join("")}</div>`;
}

function renderKeyboard(): string {
  if (!game) return "";
  const marks = keyboardMarks(revealingRow === null ? game.guesses : game.guesses.slice(0, revealingRow));
  const rows = settings.language === "es" ? tokens.keyboard.spanish : tokens.keyboard.english;
  return `
    <div class="keyboard">
      ${rows
        .map((row, index) => {
          const keys = [...row]
            .map((letter) => `<button class="key ${marks[letter] ?? ""}" data-key="${letter}">${letter}</button>`)
            .join("");
          if (index === 2) {
            return `<div class="key-row"><button class="key wide" data-key="ENTER">ENTER</button>${keys}<button class="key wide" data-key="BACK">⌫</button></div>`;
          }
          return `<div class="key-row">${keys}</div>`;
        })
        .join("")}
    </div>
  `;
}

function renderGame(): string {
  const result =
    game && game.status !== "playing" && revealingRow === null
      ? `<div class="result">
          <strong>${game.status === "won" ? "You won" : "The word was " + game.answer}</strong>
          <div style="margin-top:12px;display:flex;gap:8px;justify-content:center;">
            <button class="primary-btn" data-action="next">Next word</button>
            <button class="choice" data-action="stats">Stats</button>
          </div>
        </div>`
      : "";
  return `
    ${header("All You Can Word", true)}
    <section class="screen">
      ${renderBoard()}
      ${result}
      ${renderKeyboard()}
    </section>
  `;
}

function renderStats(): string {
  const stats = loadStats(settings.language);
  const winPct = stats.played ? Math.round((stats.wins / stats.played) * 100) : 0;
  const max = Math.max(1, ...stats.distribution);
  return `
    ${header("STATS", true)}
    <section class="screen panel">
      <div class="stats-grid">
        <div><strong>${stats.played}</strong><span class="muted">Played</span></div>
        <div><strong>${winPct}</strong><span class="muted">Win %</span></div>
        <div><strong>${stats.currentStreak}</strong><span class="muted">Streak</span></div>
        <div><strong>${stats.maxStreak}</strong><span class="muted">Max</span></div>
      </div>
      <h2>Guess distribution</h2>
      ${stats.distribution
        .map(
          (count, index) => `
            <div class="dist-row">
              <span>${index + 1}</span>
              <div class="dist-bar" style="width:${Math.max(8, (count / max) * 100)}%">${count}</div>
            </div>`,
        )
        .join("")}
    </section>
  `;
}

function renderSettings(): string {
  return `
    ${header("SETTINGS", true)}
    <section class="screen panel">
      <label class="setting">Language
        <select data-setting="language">
          <option value="en" ${settings.language === "en" ? "selected" : ""}>English</option>
          <option value="es" ${settings.language === "es" ? "selected" : ""}>Español</option>
        </select>
      </label>
      <label class="setting">Difficulty
        <select data-setting="difficulty">
          <option value="common" ${settings.difficulty === "common" ? "selected" : ""}>Common</option>
          <option value="hard" ${settings.difficulty === "hard" ? "selected" : ""}>Hard</option>
        </select>
      </label>
      <label class="setting">Colorblind
        <input type="checkbox" data-setting="colorblind" ${settings.colorblind ? "checked" : ""} />
      </label>
      <label class="setting">Dark theme
        <input type="checkbox" data-setting="dark" ${settings.dark ? "checked" : ""} />
      </label>
      <p class="muted">English words come from SCOWL and AGID. Spanish words come from RLA-ES, with commonness from wordfreq. See the project notices for licenses.</p>
    </section>
  `;
}

function render(): void {
  applyTheme();
  const view =
    screen === "home"
      ? renderHome()
      : screen === "game"
        ? renderGame()
        : screen === "stats"
          ? renderStats()
          : renderSettings();
  const toastHtml = toast ? `<div class="toast ${shake ? "shake" : ""}">${toast}</div>` : "";
  app.innerHTML = `<div class="shell">${view}${toastHtml}</div>`;
}

async function onSettingChange(target: HTMLSelectElement | HTMLInputElement): Promise<void> {
  const key = target.dataset.setting as keyof Settings;
  if (target instanceof HTMLInputElement) {
    settings = { ...settings, [key]: target.checked };
  } else if (key === "language") {
    settings = { ...settings, language: target.value as Language };
  } else if (key === "difficulty") {
    settings = { ...settings, difficulty: target.value as Difficulty };
  }
  saveSettings(settings);
  await loadLists();
  if (key === "language" || key === "difficulty") {
    game = null;
    saveGame(null);
  }
  render();
}

app.addEventListener("click", async (event) => {
  const target = (event.target as HTMLElement).closest("button");
  if (!target) return;
  const action = target.dataset.action;
  const key = target.dataset.key;
  if (key) onKey(key);
  if (action === "home") {
    screen = "home";
    render();
  }
  if (action === "stats") {
    screen = "stats";
    render();
  }
  if (action === "settings") {
    screen = "settings";
    render();
  }
  if (action === "play") {
    if (game?.status === "playing" && game.language === settings.language && game.difficulty === settings.difficulty) {
      screen = "game";
      render();
    } else {
      startGame();
    }
  }
  if (action === "next") startGame();
});

app.addEventListener("change", (event) => {
  const target = event.target as HTMLSelectElement | HTMLInputElement;
  if (target.dataset.setting) void onSettingChange(target);
});

window.addEventListener("keydown", (event) => {
  if (screen !== "game") return;
  if (event.key === "Enter") onKey("ENTER");
  else if (event.key === "Backspace") onKey("BACK");
  else if (/^[a-zA-ZñÑ]$/.test(event.key)) onKey(event.key);
});

async function boot(): Promise<void> {
  applyTheme();
  app.innerHTML = `<div class="shell splash"><img src="/fulllogo.png" alt="All You Can Word" /></div>`;
  await loadLists();
  render();
}

void boot();
