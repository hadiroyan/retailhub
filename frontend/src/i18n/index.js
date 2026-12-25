import { ref } from "vue";
import id from "./id";
import en from "./en";
import serverMessages from "./server";

const messages = { id, en };
const STORAGE_KEY = "locale";

export const LOCALES = Object.keys(messages);
export const locale = ref("id");

export function setLocale(value) {
  if (!LOCALES.includes(value)) return;
  locale.value = value;
  document.documentElement.lang = value;
  try {
    localStorage.setItem(STORAGE_KEY, value);
  } catch {
    // Storage is blocked: the choice lasts until the page is closed
  }
}

// Reads locale.value, so a template that calls t() updates when the language changes
export function t(key, params = {}) {
  const text = messages[locale.value][key] ?? key;
  return text.replace(/\{(\w+)\}/g, (placeholder, name) => params[name] ?? placeholder);
}

/** Translates an error message that arrives in English from the backend or a store. */
export function tServer(message) {
  if (locale.value === "en") return message;
  const match = serverMessages.find(([pattern]) => pattern.test(message));
  return match ? message.replace(...match) : message;
}

function savedLocale() {
  try {
    return localStorage.getItem(STORAGE_KEY);
  } catch {
    return null;
  }
}

setLocale(savedLocale());
