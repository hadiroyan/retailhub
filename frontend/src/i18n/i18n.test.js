import { afterEach, describe, expect, it, vi } from "vitest";
import id from "./id";
import en from "./en";
import { locale, setLocale, t } from "./index";

afterEach(() => {
  vi.restoreAllMocks();
  setLocale("id");
});

/** Loads the module again, as a page refresh does. */
async function reload() {
  vi.resetModules();
  return import("./index");
}

describe("dictionaries", () => {
  it("have the same keys, so no language shows a raw key", () => {
    expect(Object.keys(en).sort()).toEqual(Object.keys(id).sort());
  });

  it("have no empty text", () => {
    expect([...Object.values(id), ...Object.values(en)].filter((text) => !text.trim())).toEqual([]);
  });
});

describe("t", () => {
  it("follows the chosen language", () => {
    expect(t("nav.login")).toBe("Masuk");

    setLocale("en");

    expect(t("nav.login")).toBe("Log in");
  });

  it("fills in values and leaves a missing one visible", () => {
    expect(t("Halo {name}, {count} item", { name: "Budi", count: 0 })).toBe("Halo Budi, 0 item");
    expect(t("Halo {name}")).toBe("Halo {name}");
  });

  it("returns an unknown key unchanged", () => {
    expect(t("no.such.key")).toBe("no.such.key");
  });
});

describe("setLocale", () => {
  it("is remembered after a refresh and sets the page language", async () => {
    setLocale("en");
    document.documentElement.lang = "id";

    expect((await reload()).locale.value).toBe("en");
    expect(document.documentElement.lang).toBe("en");
  });

  it("ignores an unknown language", () => {
    setLocale("fr");

    expect(locale.value).toBe("id");
  });

  it("starts in Indonesian when the saved language is unknown", async () => {
    localStorage.setItem("locale", "fr");

    expect((await reload()).locale.value).toBe("id");
  });

  it("still works when the browser blocks storage", async () => {
    vi.spyOn(Storage.prototype, "getItem").mockImplementation(() => { throw new Error("blocked"); });
    vi.spyOn(Storage.prototype, "setItem").mockImplementation(() => { throw new Error("blocked"); });

    const i18n = await reload();
    i18n.setLocale("en");

    expect(i18n.locale.value).toBe("en");
  });
});
