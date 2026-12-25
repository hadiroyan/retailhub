import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { api, route, router } from "../../test/mocks";
import { click, field, loginAs, mountPage, ok, rejection, resetPage, submit } from "../../test/page";
import { useAuthStore } from "../../stores/auth";
import Forbidden from "../Forbidden.vue";
import Home from "../Home.vue";
import NotFound from "../NotFound.vue";
import Login from "./Login.vue";
import RegisterChoice from "./RegisterChoice.vue";
import RegisterCustomer from "./RegisterCustomer.vue";
import RegisterOwner from "./RegisterOwner.vue";
import VerifyEmailPage from "./VerifyEmailPage.vue";

vi.mock("../../services/api", async () => (await import("../../test/mocks")).apiModule);
vi.mock("vue-router", async () => (await import("../../test/mocks")).vueRouterModule);

beforeEach(() => {
  vi.useFakeTimers({ toFake: ["setTimeout", "clearTimeout"] });
  resetPage();
});
afterEach(() => vi.useRealTimers());

const fill = async (wrapper, values) => {
  const inputs = wrapper.findAll("input");
  for (const [i, value] of values.entries()) await inputs[i].setValue(value);
};

describe("Login", () => {
  it("logs in and opens the dashboard", async () => {
    api.post.mockResolvedValue(ok({ user: { email: "budi@mail.com", roles: ["CUSTOMER"] } }));
    const wrapper = await mountPage(Login);

    await fill(wrapper, ["budi@mail.com", "password123"]);
    await submit(wrapper);

    expect(api.post).toHaveBeenCalledExactlyOnceWith("/api/auth/login", {
      email: "budi@mail.com",
      password: "password123",
    });
    expect(useAuthStore().isAuthenticated).toBe(true);
    expect(router.push).toHaveBeenCalledWith({ name: "dashboard" });
  });

  it.each([
    ["CUSTOMER", ["CUSTOMER"], "/checkout"],
    ["CUSTOMER", undefined, "/checkout"],
    ["OWNER", ["CUSTOMER"], { name: "dashboard" }],
  ])("opens the page a guest asked for: %s, allowed roles %s", async (role, roles, expected) => {
    route.query = { redirect: "/checkout" };
    router.resolve.mockImplementation((path) => ({ path, meta: { roles } }));
    api.post.mockResolvedValue(ok({ user: { email: "budi@mail.com", roles: [role] } }));
    const wrapper = await mountPage(Login);

    await fill(wrapper, ["budi@mail.com", "password123"]);
    await submit(wrapper);

    const target = router.push.mock.lastCall[0];
    expect(target.path ?? target).toEqual(expected);
  });

  it.each([
    ["", "password123", "Email is required"],
    ["wrong", "password123", "Please enter a valid email"],
    ["budi@mail.com", "", "Password is required"],
    ["budi@mail.com", "12345", "Password must be at least 6 characters"],
  ])("does not send '%s' / '%s'", async (email, password, message) => {
    const wrapper = await mountPage(Login);

    await fill(wrapper, [email, password]);
    await submit(wrapper);

    expect(wrapper.text()).toContain(message);
    expect(api.post).not.toHaveBeenCalled();
    expect(router.push).not.toHaveBeenCalled();
  });

  it("shows the server message and stays logged out", async () => {
    api.post.mockRejectedValue(rejection("Invalid email or password", 401));
    const wrapper = await mountPage(Login);

    await fill(wrapper, ["budi@mail.com", "password123"]);
    await submit(wrapper);

    expect(wrapper.text()).toContain("Invalid email or password");
    expect(useAuthStore().isAuthenticated).toBe(false);
    expect(router.push).not.toHaveBeenCalled();
  });
});

describe.each([
  ["RegisterCustomer", RegisterCustomer, "/api/auth/register-customer"],
  ["RegisterOwner", RegisterOwner, "/api/auth/register-owner"],
])("%s", (_, page, url) => {
  const valid = ["Budi", "budi@mail.com", "password123", "password123"];

  it("registers and then opens email verification", async () => {
    api.post.mockResolvedValue(ok({ user: { email: "budi@mail.com" } }));
    const wrapper = await mountPage(page);

    await fill(wrapper, valid);
    await submit(wrapper);
    vi.advanceTimersByTime(2000);

    expect(api.post).toHaveBeenCalledExactlyOnceWith(url, {
      fullName: "Budi",
      email: "budi@mail.com",
      password: "password123",
    });
    expect(router.push).toHaveBeenCalledWith({ name: "verify-email" });
  });

  it.each([
    [["", ...valid.slice(1)], "Full name is required"],
    [["Budi", "wrong", "password123", "password123"], "Please enter a valid email"],
    [["Budi", "budi@mail.com", "1234567", "1234567"], "Password must be at least 8 characters"],
    [["Budi", "budi@mail.com", "a".repeat(73), "a".repeat(73)], "Password must be at most 72 characters"],
    [["Budi", "budi@mail.com", "password123", "password124"], "Passwords do not match"],
  ])("does not send %j", async (values, message) => {
    const wrapper = await mountPage(page);

    await fill(wrapper, values);
    await submit(wrapper);

    expect(wrapper.text()).toContain(message);
    expect(api.post).not.toHaveBeenCalled();
  });

  it("shows the server message and stays on the page", async () => {
    api.post.mockRejectedValue(rejection("Email already exists", 409));
    const wrapper = await mountPage(page);

    await fill(wrapper, valid);
    await submit(wrapper);
    vi.advanceTimersByTime(2000);

    expect(wrapper.text()).toContain("Email already exists");
    expect(router.push).not.toHaveBeenCalled();
  });
});

describe("VerifyEmailPage", () => {
  beforeEach(() => loginAs("CUSTOMER"));

  it("opens the dashboard after verification", async () => {
    api.post.mockResolvedValue(ok(null));
    api.get.mockResolvedValue(ok({ email: "budi@mail.com", roles: ["CUSTOMER"], emailVerified: true }));
    const wrapper = await mountPage(VerifyEmailPage);
    expect(wrapper.text()).toContain("budi@mail.com");

    await field(wrapper, "Enter 6-digit OTP").setValue("123456");
    await click(wrapper, "Verify");
    vi.advanceTimersByTime(1200);

    expect(router.push).toHaveBeenCalledWith({ name: "dashboard" });
  });

  it("stays on the page when the OTP is wrong", async () => {
    api.post.mockRejectedValue(rejection("Invalid OTP"));
    const wrapper = await mountPage(VerifyEmailPage);

    await field(wrapper, "Enter 6-digit OTP").setValue("000000");
    await click(wrapper, "Verify");
    vi.advanceTimersByTime(1200);

    expect(wrapper.text()).toContain("Invalid OTP");
    expect(router.push).not.toHaveBeenCalled();
  });
});

describe("navigation pages", () => {
  it.each([
    ["RegisterChoice", RegisterChoice, "Register as Customer", "register-customer"],
    ["RegisterChoice", RegisterChoice, "Register as Owner", "register-owner"],
    ["RegisterChoice", RegisterChoice, "Sign in to your account", "login"],
    ["Home", Home, "Get Started Free", "register"],
    ["Home", Home, "Sign In", "login"],
    ["NotFound", NotFound, "Go Home", "home"],
    ["Forbidden", Forbidden, "Go Home", "home"],
  ])("%s button %#: opens the right page", async (_, page, label, name) => {
    const wrapper = await mountPage(page);
    expect(router.push).not.toHaveBeenCalled();

    await click(wrapper, label);

    expect(router.push).toHaveBeenCalledExactlyOnceWith({ name });
  });

  it.each([["NotFound", NotFound], ["Forbidden", Forbidden]])("%s goes back without a new page", async (_, page) => {
    await click(await mountPage(page), "Go Back");

    expect(router.back).toHaveBeenCalledTimes(1);
    expect(router.push).not.toHaveBeenCalled();
  });
});
