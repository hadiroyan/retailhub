import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { scrollBehavior } from "./scroll";

const at = (path, query = {}) => ({ path, query });

describe("scrollBehavior", () => {
  let height;

  beforeEach(() => {
    vi.useFakeTimers();
    height = 500;
    vi.spyOn(document.documentElement, "scrollHeight", "get").mockImplementation(() => height);
    vi.stubGlobal("innerHeight", 500);
  });
  afterEach(() => {
    vi.useRealTimers();
    vi.restoreAllMocks();
    vi.unstubAllGlobals();
  });

  it("starts a new page and the next page of a list at the top", () => {
    expect(scrollBehavior(at("/explore"), at("/"), null)).toEqual({ top: 0 });
    expect(scrollBehavior(at("/explore", { page: "2" }), at("/explore"), null)).toEqual({ top: 0 });
  });

  it("does not move while the user types a search", () => {
    expect(scrollBehavior(at("/explore", { q: "a" }), at("/explore"), null)).toBe(false);
  });

  it("waits for the list before it goes back to the old place", async () => {
    const done = vi.fn();
    scrollBehavior(at("/explore"), at("/cart"), { top: 900 }).then(done);
    await vi.advanceTimersByTimeAsync(500);
    expect(done).not.toHaveBeenCalled();

    height = 2000;
    await vi.advanceTimersByTimeAsync(50);

    expect(done).toHaveBeenCalledExactlyOnceWith({ top: 900 });
  });

  it("stops waiting when the page stays short", async () => {
    const done = vi.fn();
    scrollBehavior(at("/explore"), at("/cart"), { top: 900 }).then(done);

    await vi.advanceTimersByTimeAsync(2100);

    expect(done).toHaveBeenCalledTimes(1);
  });
});
