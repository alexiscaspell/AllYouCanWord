import type { Language } from "./engine";

export interface DefinitionItem {
  partOfSpeech?: string;
  text: string;
}

export interface WordDefinition {
  word: string;
  items: DefinitionItem[];
}

export async function fetchDefinition(word: string, language: Language): Promise<WordDefinition | null> {
  const query = word.trim().toLowerCase();
  if (!query) return null;
  return language === "es" ? fetchSpanish(query) : fetchEnglish(query);
}

async function fetchEnglish(word: string): Promise<WordDefinition | null> {
  const response = await fetch(`https://api.dictionaryapi.dev/api/v2/entries/en/${encodeURIComponent(word)}`);
  if (!response.ok) return null;
  const entries = (await response.json()) as Array<{
    word?: string;
    meanings?: Array<{
      partOfSpeech?: string;
      definitions?: Array<{ definition?: string }>;
    }>;
  }>;
  const items: DefinitionItem[] = [];
  for (const entry of entries) {
    for (const meaning of entry.meanings ?? []) {
      for (const def of meaning.definitions ?? []) {
        const text = def.definition?.trim();
        if (text) {
          items.push({ partOfSpeech: meaning.partOfSpeech, text });
          if (items.length >= 4) return { word: entry.word || word, items };
        }
      }
    }
  }
  return items.length ? { word: entries[0]?.word || word, items } : null;
}

async function fetchSpanish(word: string, followSuggestion = true): Promise<WordDefinition | null> {
  const response = await fetch(`https://rae-api.com/api/words/${encodeURIComponent(word)}`);
  const payload = (await response.json().catch(() => null)) as {
    ok?: boolean;
    suggestions?: string[];
    data?: {
      word?: string;
      meanings?: Array<{
        senses?: Array<{ category?: string; description?: string; raw?: string }>;
      }>;
    };
  } | null;
  if (!payload) return null;
  if (!response.ok || payload.ok === false || !payload.data) {
    const suggestion = followSuggestion ? payload.suggestions?.[0] : undefined;
    if (suggestion && suggestion.toLowerCase() !== word) {
      return fetchSpanish(suggestion.toLowerCase(), false);
    }
    return null;
  }
  const items: DefinitionItem[] = [];
  for (const meaning of payload.data.meanings ?? []) {
    for (const sense of meaning.senses ?? []) {
      const text = (sense.description || sense.raw || "").trim();
      if (text) {
        items.push({ partOfSpeech: sense.category, text });
        if (items.length >= 4) return { word: payload.data.word || word, items };
      }
    }
  }
  return items.length ? { word: payload.data.word || word, items } : null;
}
