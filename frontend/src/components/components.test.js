import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { mount } from "@vue/test-utils";
import { locale, setLocale } from "../i18n";
import { api } from "../test/mocks";
import { click, field, findButtons, mountPage, ok, rejection, resetPage, submit, textOf } from "../test/page";
import BaseButton from "./common/BaseButton.vue";
import BaseInput from "./common/BaseInput.vue";
import LanguageSwitcher from "./common/LanguageSwitcher.vue";
import StoreCard from "./common/StoreCard.vue";
import StoreStatusBadge from "./common/StoreStatusBadge.vue";
import EmailOtpVerificationForm from "./forms/EmailOtpVerificationForm.vue";
import StoreForm from "./forms/StoreForm.vue";
import DeleteConfirmModal from "./modals/DeleteConfirmModal.vue";
import StatusChangeModal from "./modals/StatusChangeModal.vue";

vi.mock("../services/api", async () => (await import("../test/mocks")).apiModule);

beforeEach(() => resetPage());

describe("BaseButton", () => {
  it("emits one click", async () => {
    const wrapper = mount(BaseButton, { slots: { default: "Save" } });

    await wrapper.trigger("click");

    expect(wrapper.text()).toBe("Save");
    expect(wrapper.emitted("click")).toHaveLength(1);
  });

  it.each(["disabled", "loading"])("does not emit a click while %s", async (state) => {
    const wrapper = mount(BaseButton, { props: { [state]: true } });

    wrapper.element.dispatchEvent(new Event("click"));

    expect(wrapper.element.disabled).toBe(true);
    expect(wrapper.emitted("click")).toBeUndefined();
  });
});

describe("BaseInput", () => {
  it("shows the value and help text and emits the typed text", async () => {
    const wrapper = mount(BaseInput, { props: { modelValue: "old", label: "Name", helpText: "Full name" } });
    const input = wrapper.find("input");
    expect(input.element.value).toBe("old");
    expect(wrapper.text()).toContain("Full name");

    await input.setValue("new");

    expect(wrapper.emitted("update:modelValue")).toEqual([["new"]]);
  });

  it("shows the error in place of the help text", () => {
    const wrapper = mount(BaseInput, { props: { modelValue: "", error: "Name is required", helpText: "Full name" } });

    expect(wrapper.text()).toContain("Name is required");
    expect(wrapper.text()).not.toContain("Full name");
  });

  it("links the label and the error to its own input", () => {
    const wrapper = mount({
      components: { BaseInput },
      template: `<BaseInput label="Email" error="Wrong email" /><BaseInput label="Name" />`,
    });
    const [email, name] = wrapper.findAll("input").map((input) => input.attributes());
    const [emailLabel, nameLabel] = wrapper.findAll("label").map((label) => label.attributes("for"));

    expect([emailLabel, nameLabel]).toEqual([email.id, name.id]);
    expect(email.id).not.toBe(name.id);
    expect(email["aria-invalid"]).toBe("true");
    expect(wrapper.find(`[id="${email["aria-describedby"]}"]`).text()).toBe("Wrong email");
    expect(name["aria-invalid"]).toBe("false");
    expect(name["aria-describedby"]).toBeUndefined();
  });
});

describe("BaseInput for a password", () => {
  const show = 'button[aria-label="Tampilkan kata sandi"]';

  it("shows and hides the password without submitting the form", async () => {
    const wrapper = mount(BaseInput, { props: { modelValue: "rahasia1", type: "password" } });
    const input = wrapper.find("input");
    expect(input.attributes("type")).toBe("password");
    expect(wrapper.find(show).attributes("type")).toBe("button");

    await wrapper.find(show).trigger("click");
    expect(input.attributes("type")).toBe("text");

    await wrapper.find('button[aria-label="Sembunyikan kata sandi"]').trigger("click");
    expect(input.attributes("type")).toBe("password");
  });

  it("has no show button on other inputs", () => {
    expect(mount(BaseInput, { props: { type: "email" } }).find("button").exists()).toBe(false);
  });

  it("puts extra attributes on the input, not on the wrapper", () => {
    const wrapper = mount(BaseInput, { attrs: { autocomplete: "new-password" } });

    expect(wrapper.find("input").attributes("autocomplete")).toBe("new-password");
    expect(wrapper.attributes("autocomplete")).toBeUndefined();
  });
});

describe("LanguageSwitcher", () => {
  afterEach(() => setLocale("id"));

  const pressed = (wrapper) => wrapper.findAll("button").map((button) => button.attributes("aria-pressed"));

  it("switches the language and marks the active one", async () => {
    const wrapper = mount(LanguageSwitcher);
    expect(pressed(wrapper)).toEqual(["true", "false"]);

    await click(wrapper, "English");

    expect(locale.value).toBe("en");
    expect(pressed(wrapper)).toEqual(["false", "true"]);
    expect(wrapper.attributes("aria-label")).toBe("Language");
  });

  it("changes nothing when the active language is chosen again", async () => {
    const wrapper = mount(LanguageSwitcher);

    await click(wrapper, "Bahasa Indonesia");

    expect(locale.value).toBe("id");
    expect(pressed(wrapper)).toEqual(["true", "false"]);
  });
});

describe("StoreStatusBadge", () => {
  it("gives each known status its own style", () => {
    const classes = ["ACTIVE", "CLOSED", "SUSPEND"].map((status) =>
      mount(StoreStatusBadge, { props: { status } }).classes().join(" "),
    );

    expect(new Set(classes).size).toBe(3);
  });

  it("shows an unknown status without the active style", () => {
    const unknown = mount(StoreStatusBadge, { props: { status: "OTHER" } });
    const active = mount(StoreStatusBadge, { props: { status: "ACTIVE" } });

    expect(unknown.text()).toBe("OTHER");
    expect(unknown.classes()).not.toEqual(active.classes());
  });
});

describe("StoreCard", () => {
  const store = { name: "Toko A", slug: "toko-a", status: "ACTIVE", description: "Sepatu", address: "Jakarta" };

  it("shows the store and its actions", () => {
    const wrapper = mount(StoreCard, { props: { store }, slots: { actions: "<button>Manage</button>" } });

    for (const text of ["Toko A", "toko-a", "ACTIVE", "Sepatu", "Jakarta", "Manage"]) {
      expect(wrapper.text()).toContain(text);
    }
  });

  it("shows a placeholder when the address is empty", () => {
    const wrapper = mount(StoreCard, { props: { store: { ...store, description: null, address: null } } });

    expect(wrapper.text()).toContain("No address");
    expect(wrapper.text()).not.toContain("Sepatu");
  });
});

describe("StoreForm", () => {
  const initialData = { name: "Toko A", description: null, address: "Jakarta", phone: "0812", email: "a@mail.com" };

  it("submits the edited store", async () => {
    const wrapper = mount(StoreForm, { props: { initialData, isEdit: true } });

    await field(wrapper, "e.g. Shoes Store Jakarta").setValue("Toko B");
    await submit(wrapper);

    expect(wrapper.emitted("submit")).toEqual([[{ ...initialData, name: "Toko B", description: "" }]]);
  });

  it.each([
    ["an empty name", { ...initialData, name: "  " }, "Store name is required"],
    ["a wrong email", { ...initialData, email: "wrong" }, "Invalid email format"],
  ])("does not submit %s", async (_, data, message) => {
    const wrapper = mount(StoreForm, { props: { initialData: data } });

    await submit(wrapper);

    expect(wrapper.emitted("submit")).toBeUndefined();
    expect(wrapper.text()).toContain(message);
  });

  it("cancels without submitting and shows a server error", async () => {
    const wrapper = mount(StoreForm, { props: { initialData, serverError: "Slug already used" } });

    await click(wrapper, "Cancel");

    expect(wrapper.text()).toContain("Slug already used");
    expect(wrapper.emitted("cancel")).toHaveLength(1);
    expect(wrapper.emitted("submit")).toBeUndefined();
  });
});

describe.each([
  ["DeleteConfirmModal", DeleteConfirmModal, { title: "Delete A?", description: "Sure?" }, "Delete", []],
  ["StatusChangeModal", StatusChangeModal, { targetStatus: "SUSPEND" }, "Suspend", ["SUSPEND"]],
])("%s", (_, modal, props, confirmLabel, payload) => {
  it("emits confirm", async () => {
    const wrapper = await mountPage(modal, { props: { modelValue: true, ...props } });

    await click(wrapper, confirmLabel);

    expect(wrapper.emitted("confirm")).toEqual([payload]);
  });

  it("closes without confirming on cancel", async () => {
    const wrapper = await mountPage(modal, { props: { modelValue: true, ...props } });

    await click(wrapper, "Cancel");

    expect(wrapper.emitted("update:modelValue")).toEqual([[false]]);
    expect(wrapper.emitted("confirm")).toBeUndefined();
  });

  it("cannot be confirmed twice while loading", async () => {
    const wrapper = await mountPage(modal, { props: { modelValue: true, loading: true, ...props } });

    expect(wrapper.findAll("button").at(-1).element.disabled).toBe(true);
  });

  it("shows an error only when there is one", async () => {
    const mountWith = (error) => mountPage(modal, { props: { modelValue: true, error, ...props } });

    expect((await mountWith("Still in use")).find('[role="alert"]').text()).toBe("Still in use");
    expect((await mountWith(null)).find('[role="alert"]').exists()).toBe(false);
  });

  it("shows nothing while closed", async () => {
    const wrapper = await mountPage(modal, { props: { modelValue: false, ...props } });

    expect(wrapper.findAll("button")).toHaveLength(0);
  });
});

describe("EmailOtpVerificationForm", () => {
  const email = "budi@mail.com";
  const code = (wrapper) => field(wrapper, "6 angka");
  const open = () => mountPage(EmailOtpVerificationForm, { props: { email, autoSent: true } });

  it("sends a code, then verifies the email", async () => {
    api.post.mockResolvedValue(ok(null));
    api.get.mockResolvedValue(ok({ email, emailVerified: true, roles: ["CUSTOMER"] }));
    const wrapper = await mountPage(EmailOtpVerificationForm, { props: { email } });

    await click(wrapper, "Kirim kode");
    expect(api.post).toHaveBeenLastCalledWith("/api/auth/resend-otp");
    expect(textOf(wrapper)).toContain("dikirim ke budi@mail.com");

    await code(wrapper).setValue("123456");
    await submit(wrapper);

    expect(api.post).toHaveBeenLastCalledWith("/api/auth/verify-email", { otp: "123456" });
    expect(wrapper.emitted("verified")).toHaveLength(1);
  });

  it("shows the error and does not emit verified when the code is wrong", async () => {
    api.post.mockRejectedValue(rejection("Invalid OTP"));
    const wrapper = await open();

    await code(wrapper).setValue("000000");
    await submit(wrapper);

    expect(wrapper.find('[role="alert"]').text()).toBe("Kode salah. Periksa lagi kode di emailmu.");
    expect(wrapper.emitted("verified")).toBeUndefined();
  });

  it.each([
    ["123 456", "123456"],
    ["12ab34", "1234"],
    ["abc", ""],
    ["12345678", "123456"],
  ])("keeps only 6 digits of '%s'", async (typed, kept) => {
    const wrapper = await open();

    await code(wrapper).setValue(typed);

    expect(code(wrapper).element.value).toBe(kept);
    expect(findButtons(wrapper, "Verifikasi")[0].element.disabled).toBe(kept.length !== 6);
  });

  it("empties the old code after a new one is sent", async () => {
    api.post.mockResolvedValue(ok(null));
    const wrapper = await open();
    await code(wrapper).setValue("111111");

    await click(wrapper, "Kirim ulang kode");

    expect(code(wrapper).element.value).toBe("");
    expect(wrapper.find('[role="status"]').text()).toContain("Kode baru sudah dikirim");
  });

  it("shows the error and keeps the code form closed when sending fails", async () => {
    api.post.mockRejectedValue(rejection("Too many OTP requests, please try again in an hour"));
    const wrapper = await mountPage(EmailOtpVerificationForm, { props: { email } });

    await click(wrapper, "Kirim kode");

    expect(wrapper.text()).toContain("Coba lagi dalam satu jam");
    expect(code(wrapper).exists()).toBe(false);
  });
});
