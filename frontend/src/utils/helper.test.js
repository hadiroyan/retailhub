import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { setLocale } from "../i18n";
import {
  debounce,
  formatCurrency,
  formatDate,
  getImageUrl,
  isStrongPassword,
  isValidEmail,
  parseJwt,
  truncate,
} from "./helper";

describe("formatCurrency", () => {
  it("formats a number as rupiah", () => {
    expect(formatCurrency(1500000).replace(/\s/g, " ")).toBe("Rp 1.500.000");
  });

  it("does not turn an invalid amount into a price", () => {
    expect(formatCurrency("abc")).toContain("NaN");
  });
});

describe("formatDate", () => {
  afterEach(() => setLocale("id"));

  it("formats a date in Indonesian", () => {
    expect(formatDate("2026-08-17T10:00:00")).toBe("17 Agustus 2026");
  });

  it("formats a date in English when English is chosen", () => {
    setLocale("en");

    expect(formatDate("2026-08-17T10:00:00")).toBe("17 August 2026");
  });

  it("throws on an invalid date", () => {
    expect(() => formatDate("not-a-date")).toThrow(RangeError);
  });
});

describe("isValidEmail", () => {
  it("accepts a valid email", () => {
    expect(isValidEmail("user.name@mail.co.id")).toBe(true);
  });

  it.each(["", "user", "user@mail", "user name@mail.com", "@mail.com"])("rejects '%s'", (email) => {
    expect(isValidEmail(email)).toBe(false);
  });
});

describe("isStrongPassword", () => {
  it("accepts upper case, lower case and a number with 8 characters", () => {
    expect(isStrongPassword("Passw0rd")).toBe(true);
  });

  it.each(["Pass0rd", "password1", "PASSWORD1", "Password"])("rejects '%s'", (password) => {
    expect(isStrongPassword(password)).toBe(false);
  });
});

describe("truncate", () => {
  it("cuts text that is too long", () => {
    expect(truncate("abcdef", 3)).toBe("abc...");
  });

  it("leaves text within the limit unchanged", () => {
    expect(truncate("abc", 3)).toBe("abc");
  });
});

describe("debounce", () => {
  beforeEach(() => vi.useFakeTimers());
  afterEach(() => vi.useRealTimers());

  it("runs once with the last arguments after the wait", () => {
    const fn = vi.fn();
    const debounced = debounce(fn, 300);

    debounced("a");
    debounced("b");
    vi.advanceTimersByTime(300);

    expect(fn).toHaveBeenCalledExactlyOnceWith("b");
  });

  it("does not run before the wait is over", () => {
    const fn = vi.fn();

    debounce(fn, 300)();
    vi.advanceTimersByTime(299);

    expect(fn).not.toHaveBeenCalled();
  });
});

describe("parseJwt", () => {
  it("returns the token payload", () => {
    const payload = btoa(JSON.stringify({ sub: "u1" }));

    expect(parseJwt(`header.${payload}.signature`)).toEqual({ sub: "u1" });
  });

  it("returns null for an invalid token", () => {
    vi.spyOn(console, "error").mockImplementation(() => {});

    expect(parseJwt("invalid")).toBeNull();
    expect(parseJwt(undefined)).toBeNull();
    vi.restoreAllMocks();
  });
});

describe("getImageUrl", () => {
  it("keeps a full URL unchanged", () => {
    expect(getImageUrl("https://cdn.test/a.png")).toBe("https://cdn.test/a.png");
  });

  it("returns null when there is no path", () => {
    expect(getImageUrl(null)).toBeNull();
    expect(getImageUrl("")).toBeNull();
  });
});
