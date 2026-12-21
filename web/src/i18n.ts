import type { Language } from "./engine";

const en = {
  tagline: "Unlimited Wordle-style puzzles in English and Spanish. Guess the 5-letter word in 6 tries.",
  play: "Play",
  continue: "Continue",
  stats: "Stats",
  settings: "Settings",
  statsTitle: "STATS",
  settingsTitle: "SETTINGS",
  notEnoughLetters: "Not enough letters",
  notInWordList: "Not in word list",
  youWon: "You won",
  theWordWas: "The word was",
  nextWord: "Next word",
  definition: "Definition",
  loadingDefinition: "Loading definition...",
  definitionNotFound: "Definition not found",
  close: "Close",
  enter: "ENTER",
  played: "Played",
  winPct: "Win %",
  streak: "Streak",
  maxStreak: "Max",
  guessDistribution: "Guess distribution",
  language: "Language",
  difficulty: "Difficulty",
  common: "Common",
  hard: "Hard",
  colorblind: "Colorblind",
  darkTheme: "Dark theme",
  credits:
    "English words come from SCOWL and AGID. Spanish words come from RLA-ES, with commonness from wordfreq. See the project notices for licenses.",
};

export type Strings = typeof en;

const es: Strings = {
  tagline: "Wordle ilimitado en inglés y español. Adivina la palabra de 5 letras en 6 intentos.",
  play: "Jugar",
  continue: "Continuar",
  stats: "Estadísticas",
  settings: "Ajustes",
  statsTitle: "ESTADÍSTICAS",
  settingsTitle: "AJUSTES",
  notEnoughLetters: "Faltan letras",
  notInWordList: "No está en la lista",
  youWon: "¡Ganaste!",
  theWordWas: "La palabra era",
  nextWord: "Siguiente palabra",
  definition: "Definición",
  loadingDefinition: "Buscando definición...",
  definitionNotFound: "No se encontró definición",
  close: "Cerrar",
  enter: "ENVIAR",
  played: "Jugadas",
  winPct: "% Victorias",
  streak: "Racha",
  maxStreak: "Máxima",
  guessDistribution: "Distribución de intentos",
  language: "Idioma",
  difficulty: "Dificultad",
  common: "Común",
  hard: "Difícil",
  colorblind: "Modo daltónico",
  darkTheme: "Tema oscuro",
  credits:
    "Las palabras en inglés provienen de SCOWL y AGID. Las palabras en español provienen de RLA-ES, con frecuencia de uso de wordfreq. Consulta los avisos del proyecto para ver las licencias.",
};

export function strings(language: Language): Strings {
  return language === "es" ? es : en;
}
