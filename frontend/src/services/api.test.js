import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import api from "./api";

describe("api", () => {
  const originalAdapter = api.defaults.adapter;

  beforeEach(() => {
    vi.spyOn(console, "log").mockImplementation(() => {});
    vi.spyOn(console, "error").mockImplementation(() => {});
  });

  afterEach(() => {
    api.defaults.adapter = originalAdapter;
    vi.restoreAllMocks();
  });

  it("sends the session cookie and returns a successful response", async () => {
    api.defaults.adapter = vi.fn(async (config) => ({ status: 200, data: "ok", headers: {}, config }));

    const response = await api.get("/ping");

    expect(response.data).toBe("ok");
    expect(api.defaults.adapter.mock.calls[0][0].withCredentials).toBe(true);
  });

  it.each([401, 403, 500])("rejects a %i response so the caller can handle it", async (status) => {
    api.defaults.adapter = async (config) => {
      throw Object.assign(new Error("Request failed"), { config, response: { status } });
    };

    await expect(api.get("/ping")).rejects.toMatchObject({ response: { status } });
  });

  it("rejects when the server cannot be reached", async () => {
    api.defaults.adapter = async () => {
      throw new Error("Network Error");
    };

    await expect(api.get("/ping")).rejects.toThrow("Network Error");
  });
});
