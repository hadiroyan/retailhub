import { vi } from "vitest";

// Shared by the vi.mock() calls in the component and page tests.
export const api = { get: vi.fn(), post: vi.fn(), put: vi.fn(), patch: vi.fn(), delete: vi.fn() };
export const router = { push: vi.fn(), replace: vi.fn(), back: vi.fn(), resolve: vi.fn() };
export const route = { name: undefined, params: {}, query: {} };

export const apiModule = { default: api };
export const vueRouterModule = { useRouter: () => router, useRoute: () => route };
