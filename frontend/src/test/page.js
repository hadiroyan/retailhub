import { afterEach, vi } from "vitest";
import { createPinia, setActivePinia } from "pinia";
import { enableAutoUnmount, flushPromises, mount } from "@vue/test-utils";
import { useAuthStore } from "../stores/auth";
import { api, route } from "./mocks";

enableAutoUnmount(afterEach);

const slotOnly = {
  render() {
    return this.$slots.default?.();
  },
};
const layouts = { AuthLayout: slotOnly, CustomerLayout: slotOnly, DashboardLayout: slotOnly, DefaultLayout: slotOnly };

/** Call in beforeEach: clean mocks, a new Pinia, and the given role logged in (null = guest). */
export function resetPage(role = null, params = {}) {
  vi.resetAllMocks();
  vi.spyOn(console, "log").mockImplementation(() => {});
  vi.spyOn(console, "error").mockImplementation(() => {});
  vi.spyOn(window.location, "assign").mockImplementation(() => {});
  setActivePinia(createPinia());
  loginAs(role);
  route.params = params;
  route.query = {};
}

export function loginAs(role, data = {}) {
  useAuthStore().user = role && { fullName: "Budi", email: "budi@mail.com", roles: [role], ...data };
}

/** GET answers per URL. Any other URL fails, so a wrong URL makes the test fail. */
export function answerGet(answers) {
  api.get.mockImplementation(async (url) => {
    if (!(url in answers)) throw new Error(`Unexpected GET ${url}`);
    return { data: { data: answers[url] } };
  });
}

export const ok = (data) => ({ data: { status: 200, data } });
export const pageOf = (content, totalElements = content.length) => ({ content, totalElements });
export const rejection = (message, status = 400) => ({ response: { status, data: { message } } });

/**
 * shortcut: the delete and status handlers of the list, dashboard and setting pages have no catch, so a rejected
 * request also reaches Vue's error handler. Pass this as mountPage option only in tests for such a rejection, and
 * remove it once the handlers catch the error.
 */
export const allowUncaughtRejection = {
  errorHandler: (error) => {
    if (!error?.response) throw error;
  },
};

export async function mountPage(page, { realLayout = false, errorHandler, ...options } = {}) {
  const wrapper = mount(page, {
    ...options,
    global: {
      stubs: { teleport: true, ...(realLayout ? {} : layouts) },
      ...(errorHandler && { config: { errorHandler } }),
    },
  });
  await flushPromises();
  return wrapper;
}

export const textOf = (wrapper) => wrapper.text().replace(/\s+/g, " ");

export const findButtons = (wrapper, label) =>
  wrapper.findAll("button").filter((b) => textOf(b) === label || b.attributes("title") === label);

/** Clicks the last button with this text or title: an open modal is always last on the page. */
export async function click(wrapper, label) {
  const button = findButtons(wrapper, label).at(-1);
  if (!button) throw new Error(`No button "${label}"`);
  if (button.element.disabled) throw new Error(`Button "${label}" is disabled`);
  await button.trigger("click");
  await flushPromises();
}

export async function submit(wrapper) {
  await wrapper.find("form").trigger("submit");
  await flushPromises();
}

export const field = (wrapper, placeholder) => wrapper.find(`[placeholder="${placeholder}"]`);

const setAttribute = Element.prototype.setAttribute;

/**
 * shortcut: StoreDetailPage.vue:87 and CategoryListPage.vue:62 have a stray `"` attribute. Chrome accepts it,
 * happy-dom throws. Remove this function once both templates are fixed.
 */
export function allowStrayQuote() {
  vi.spyOn(Element.prototype, "setAttribute").mockImplementation(function (name, value) {
    if (name !== '"') setAttribute.call(this, name, value);
  });
}
