import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { RouterLinkStub } from "@vue/test-utils";
import { api, route, router } from "../../test/mocks";
import { click, field, findButtons, loginAs, mountPage, ok, rejection, resetPage, submit } from "../../test/page";
import { useAuthStore } from "../../stores/auth";
import ErrorPage from "../ErrorPage.vue";
import Login from "./Login.vue";
import Register from "./Register.vue";
import VerifyEmailPage from "./VerifyEmailPage.vue";

vi.mock("../../services/api", async () => (await import("../../test/mocks")).apiModule);
vi.mock("vue-router", async () => (await import("../../test/mocks")).vueRouterModule);

beforeEach(() => {
  vi.useFakeTimers({ toFake: ["setTimeout", "clearTimeout"] });
  resetPage();
});
afterEach(() => vi.useRealTimers());

const fill = async (wrapper, values) => {
  const inputs = wrapper.findAll("input:not([type=radio])");
  for (const [i, value] of values.entries()) await inputs[i].setValue(value);
};
const linkTo = (wrapper, label) =>
  wrapper.findAllComponents(RouterLinkStub).find((link) => link.text() === label).props("to");

describe("Login", () => {
  it.each([[{ expired: "1" }, true], [{}, false]])("explains why a user is here again: %o", async (query, shown) => {
    route.query = query;

    expect((await mountPage(Login)).text().includes("Sesimu sudah berakhir.")).toBe(shown);
  });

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
    ["", "password123", "Isi emailmu."],
    ["wrong", "password123", "Format email belum benar."],
    ["budi@mail.com", "", "Isi kata sandi."],
    ["budi@mail.com", "1234567", "Kata sandi minimal 8 karakter."],
  ])("does not send '%s' / '%s'", async (email, password, message) => {
    const wrapper = await mountPage(Login);

    await fill(wrapper, [email, password]);
    expect(wrapper.text()).not.toContain(message);
    await submit(wrapper);

    expect(wrapper.text()).toContain(message);
    expect(api.post).not.toHaveBeenCalled();
    expect(router.push).not.toHaveBeenCalled();
  });

  it("moves the focus to the first wrong field and removes the message once it is fixed", async () => {
    const wrapper = await mountPage(Login, { attachTo: document.body });

    await fill(wrapper, ["wrong", "password123"]);
    await submit(wrapper);
    expect(document.activeElement).toBe(wrapper.find('input[type="email"]').element);

    await fill(wrapper, ["budi@mail.com"]);
    expect(wrapper.text()).not.toContain("Format email belum benar.");
  });

  it("shows the server message and stays logged out", async () => {
    api.post.mockRejectedValue(rejection("Invalid email or password", 401));
    const wrapper = await mountPage(Login);

    await fill(wrapper, ["budi@mail.com", "password123"]);
    await submit(wrapper);

    expect(wrapper.find('[role="alert"]').text()).toBe("Email atau kata sandi salah.");
    expect(useAuthStore().isAuthenticated).toBe(false);
    expect(router.push).not.toHaveBeenCalled();
  });

  it("shows the demo accounts first and fills in the chosen one", async () => {
    const wrapper = await mountPage(Login);
    for (const shown of ["Pemilik toko", "Admin toko", "Manajer toko", "Staf toko", "demo.customer@hadrolabs.id", "cobaretailhub"]) {
      expect(wrapper.find("dialog").text()).toContain(shown);
    }
    expect(wrapper.find("dialog").text()).not.toContain("Super admin");

    await click(wrapper, "Pakai akun ini"); // the last one: customer

    expect(wrapper.find("dialog").exists()).toBe(false);
    expect(api.post).not.toHaveBeenCalled();
    api.post.mockResolvedValue(ok({ user: { roles: ["CUSTOMER"], demo: true } }));
    await submit(wrapper);
    expect(api.post).toHaveBeenCalledExactlyOnceWith("/api/auth/login", {
      email: "demo.customer@hadrolabs.id",
      password: "cobaretailhub",
    });
  });

  it("leaves the form empty for a visitor with an own account, who can still open the list again", async () => {
    const wrapper = await mountPage(Login);

    await click(wrapper, "Pakai akun sendiri");

    expect(wrapper.find("dialog").exists()).toBe(false);
    expect(wrapper.find('input[type="email"]').element.value).toBe("");
    await click(wrapper, "Lihat akun demo");
    expect(wrapper.find("dialog").exists()).toBe(true);
  });

  it("does not offer a password reset, which does not exist yet", async () => {
    expect((await mountPage(Login)).html()).not.toMatch(/forgot|lupa/i);
  });
});

describe.each([
  ["customer", "/api/auth/register-customer"],
  ["owner", "/api/auth/register-owner"],
])("Register as %s", (type, url) => {
  const valid = ["Budi", "budi@mail.com", "password123", "password123"];
  const open = async () => {
    const wrapper = await mountPage(Register);
    await wrapper.find(`input[value="${type}"]`).setValue();
    return wrapper;
  };

  it("registers and then opens email verification", async () => {
    route.query = { redirect: "/cart" };
    api.post.mockResolvedValue(ok({ user: { email: "budi@mail.com" } }));
    const wrapper = await open();

    await fill(wrapper, [" Budi ", ...valid.slice(1)]);
    await submit(wrapper);

    expect(api.post).toHaveBeenCalledExactlyOnceWith(url, {
      fullName: "Budi",
      email: "budi@mail.com",
      password: "password123",
    });
    expect(router.push).toHaveBeenCalledExactlyOnceWith({ name: "verify-email", query: { redirect: "/cart" } });
  });

  it.each([
    [["", ...valid.slice(1)], "Isi nama lengkapmu."],
    [["   ", ...valid.slice(1)], "Isi nama lengkapmu."],
    [["B", ...valid.slice(1)], "Nama harus 2 sampai 255 karakter."],
    [["Budi", "wrong", "password123", "password123"], "Format email belum benar."],
    [["Budi", "budi@mail.com", "1234567", "1234567"], "Kata sandi harus 8 sampai 72 karakter."],
    [["Budi", "budi@mail.com", "a".repeat(73), "a".repeat(73)], "Kata sandi harus 8 sampai 72 karakter."],
    [["Budi", "budi@mail.com", "password123", "password124"], "Kata sandi tidak sama."],
    [["Budi", "budi@mail.com", "password123", ""], "Ketik ulang kata sandimu."],
  ])("does not send %j", async (values, message) => {
    const wrapper = await open();

    await fill(wrapper, values);
    await submit(wrapper);

    expect(wrapper.text()).toContain(message);
    expect(api.post).not.toHaveBeenCalled();
  });

  it("shows the server message and stays on the page", async () => {
    api.post.mockRejectedValue(rejection("Email 'budi@mail.com' is already registered", 409));
    const wrapper = await open();

    await fill(wrapper, valid);
    await submit(wrapper);

    expect(wrapper.find('[role="alert"]').text()).toContain("Email budi@mail.com sudah terdaftar.");
    expect(router.push).not.toHaveBeenCalled();
  });
});

describe("Register account type", () => {
  const checked = async () => (await mountPage(Register)).find("input[type=radio]:checked").element.value;

  it("starts with the type from the address", async () => {
    route.query = { as: "owner" };

    expect(await checked()).toBe("owner");
  });

  it.each([undefined, "admin"])("starts as a customer for as=%s", async (as) => {
    route.query = { as };

    expect(await checked()).toBe("customer");
  });

  it("explains only the chosen type", async () => {
    const wrapper = await mountPage(Register);
    expect(wrapper.text()).toContain("Belanja dari banyak toko dengan satu akun.");
    expect(wrapper.text()).not.toContain("Buka toko, atur stok");

    await wrapper.find('input[value="owner"]').setValue();

    expect(wrapper.text()).toContain("Buka toko, atur stok, dan terima pesanan.");
    expect(wrapper.text()).not.toContain("Belanja dari banyak toko");
  });

  it("names the chosen type on the button", async () => {
    const wrapper = await mountPage(Register);
    expect(findButtons(wrapper, "Daftar sebagai pembeli")).toHaveLength(1);

    await wrapper.find('input[value="owner"]').setValue();

    expect(findButtons(wrapper, "Daftar sebagai pembeli")).toHaveLength(0);
    expect(findButtons(wrapper, "Daftar sebagai pemilik toko")).toHaveLength(1);
  });
});

describe("Login and Register", () => {
  it.each([
    ["Login", Login, "Daftar", "register"],
    ["Register", Register, "Masuk", "login"],
  ])("%s links to the other page and keeps the page to return to", async (_, page, label, name) => {
    route.query = { redirect: "/cart" };

    expect(linkTo(await mountPage(page), label)).toEqual({ name, query: { redirect: "/cart" } });
  });

  it.each([["Login", Login], ["Register", Register]])("%s does not leave its error for the next page", async (_, page) => {
    const wrapper = await mountPage(page);
    useAuthStore().error = "Invalid email or password";
    await wrapper.vm.$nextTick();
    expect(wrapper.find('[role="alert"]').exists()).toBe(true);

    wrapper.unmount();

    expect(useAuthStore().error).toBeNull();
  });
});

describe("VerifyEmailPage", () => {
  beforeEach(() => loginAs("CUSTOMER"));

  it("opens the dashboard after verification", async () => {
    api.post.mockResolvedValue(ok(null));
    api.get.mockResolvedValue(ok({ email: "budi@mail.com", roles: ["CUSTOMER"], emailVerified: true }));
    const wrapper = await mountPage(VerifyEmailPage);
    expect(wrapper.text()).toContain("budi@mail.com");

    await field(wrapper, "6 angka").setValue("123456");
    await submit(wrapper);
    vi.advanceTimersByTime(1200);

    expect(router.push).toHaveBeenCalledWith({ name: "dashboard" });
  });

  it("stays on the page when the code is wrong", async () => {
    api.post.mockRejectedValue(rejection("Invalid OTP"));
    const wrapper = await mountPage(VerifyEmailPage);

    await field(wrapper, "6 angka").setValue("000000");
    await submit(wrapper);
    vi.advanceTimersByTime(1200);

    expect(wrapper.text()).toContain("Kode salah.");
    expect(router.push).not.toHaveBeenCalled();
  });

  it("can be skipped and then opens the page the guest came from", async () => {
    route.query = { redirect: "/cart" };
    router.resolve.mockImplementation((path) => ({ path, meta: {} }));

    expect(linkTo(await mountPage(VerifyEmailPage), "Nanti saja").path).toBe("/cart");
    expect(router.replace).not.toHaveBeenCalled();
  });

  it("is skipped when the email is already verified", async () => {
    loginAs("CUSTOMER", { emailVerified: true });
    await mountPage(VerifyEmailPage);

    expect(router.replace).toHaveBeenCalledExactlyOnceWith({ name: "dashboard" });
  });
});

describe("ErrorPage", () => {
  const show = (type) => mountPage(ErrorPage, { props: { type } });
  afterEach(() => window.history.replaceState(null, ""));

  it.each([
    ["notFound", null, {}, "Halaman tidak ditemukan", "Ke beranda", "home"],
    ["notFound", "OWNER", {}, "Halaman tidak ditemukan", "Ke halaman utama", "dashboard"],
    ["forbidden", "CUSTOMER", {}, "Tidak ada akses", "Ke halaman utama", "dashboard"],
    ["forbidden", "STAFF", { assignedStore: { id: "s1" } }, "Tidak ada akses", "Ke halaman utama", "dashboard"],
    // Their dashboard would only come back to this page
    ["forbidden", "STAFF", {}, "Belum terhubung ke toko", "Ke beranda", "home"],
  ])("%s for %s %o", async (type, role, data, title, button, name) => {
    loginAs(role, data);
    const wrapper = await show(type);
    expect(wrapper.find("h1").text()).toBe(title);

    await click(wrapper, button);

    expect(router.push).toHaveBeenCalledExactlyOnceWith({ name });
  });

  it("goes back only when there is a page to go back to", async () => {
    expect(findButtons(await show("notFound"), "Kembali")).toHaveLength(0);

    window.history.replaceState({ back: "/explore" }, "");
    await click(await show("notFound"), "Kembali");

    expect(router.back).toHaveBeenCalledTimes(1);
  });

  it("offers another account only to a logged in user without access", async () => {
    expect(findButtons(await show("forbidden"), "Masuk dengan akun lain")).toHaveLength(0);

    loginAs("CUSTOMER");
    api.post.mockResolvedValue({});
    await click(await show("forbidden"), "Masuk dengan akun lain");

    expect(window.location.assign).toHaveBeenCalledExactlyOnceWith("/login");
  });

  it("loads the page again when the server failed", async () => {
    const reload = vi.spyOn(window.location, "reload").mockImplementation(() => {});

    await click(await show("server"), "Coba lagi");

    expect(reload).toHaveBeenCalledTimes(1);
    expect(router.push).not.toHaveBeenCalled();
  });
});
