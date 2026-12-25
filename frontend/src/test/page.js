import { afterEach, vi } from "vitest";
import { createPinia, setActivePinia } from "pinia";
import { enableAutoUnmount, flushPromises, mount, RouterLinkStub } from "@vue/test-utils";
import { useAuthStore } from "../stores/auth";
import { api, route } from "./mocks";

enableAutoUnmount(afterEach);

const slotOnly = {
  render() {
    return this.$slots.default?.();
  },
};
const layouts = { AuthLayout: slotOnly, CustomerLayout: slotOnly, DashboardLayout: slotOnly };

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

export async function mountPage(page, { realLayout = false, ...options } = {}) {
  const wrapper = mount(page, {
    attachTo: document.body, // a submit button only works in the document
    ...options,
    global: {
      stubs: { teleport: true, RouterLink: RouterLinkStub, ...(realLayout ? {} : layouts) },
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
