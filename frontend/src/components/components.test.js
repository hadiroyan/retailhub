import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { mount } from "@vue/test-utils";
import { locale, setLocale } from "../i18n";
import { api } from "../test/mocks";
import { click, field, findButtons, mountPage, ok, rejection, resetPage, submit, textOf } from "../test/page";
import BaseButton from "./common/BaseButton.vue";
import BaseCard from "./common/BaseCard.vue";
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

describe("BaseCard", () => {
  it("shows its content with a border", () => {
    const wrapper = mount(BaseCard, { props: { bordered: true }, slots: { default: "Content" } });

    expect(wrapper.text()).toBe("Content");
    expect(wrapper.classes()).toContain("border");
  });

  it("has no border when it is turned off", () => {
    expect(mount(BaseCard, { props: { bordered: false } }).classes()).not.toContain("border");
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
  const otp = "Enter 6-digit OTP";

  it("sends an OTP, then verifies the email", async () => {
    api.post.mockResolvedValue(ok(null));
    api.get.mockResolvedValue(ok({ email: "budi@mail.com", emailVerified: true, roles: ["CUSTOMER"] }));
    const wrapper = await mountPage(EmailOtpVerificationForm, { props: { email: "budi@mail.com" } });

    await click(wrapper, "Send OTP");
    expect(api.post).toHaveBeenLastCalledWith("/api/auth/resend-otp");
    expect(textOf(wrapper)).toContain("OTP sent to budi@mail.com");

    await field(wrapper, otp).setValue("123456");
    await click(wrapper, "Verify");

    expect(api.post).toHaveBeenLastCalledWith("/api/auth/verify-email", { otp: "123456" });
    expect(wrapper.emitted("verified")).toHaveLength(1);
  });

  it("shows the error and does not emit verified when the OTP is wrong", async () => {
    api.post.mockRejectedValue(rejection("Invalid OTP"));
    const wrapper = await mountPage(EmailOtpVerificationForm, { props: { email: "budi@mail.com", autoSent: true } });

    await field(wrapper, otp).setValue("000000");
    await click(wrapper, "Verify");

    expect(wrapper.text()).toContain("Invalid OTP");
    expect(wrapper.emitted("verified")).toBeUndefined();
  });

  it("does not accept an OTP shorter than 6 digits", async () => {
    const wrapper = await mountPage(EmailOtpVerificationForm, { props: { email: "budi@mail.com", autoSent: true } });

    await field(wrapper, otp).setValue("12345");

    expect(findButtons(wrapper, "Verify")[0].element.disabled).toBe(true);
  });

  it("shows the error and keeps the OTP form closed when sending fails", async () => {
    api.post.mockRejectedValue(rejection("Too many requests", 429));
    const wrapper = await mountPage(EmailOtpVerificationForm, { props: { email: "budi@mail.com" } });

    await click(wrapper, "Send OTP");

    expect(wrapper.text()).toContain("Too many requests");
    expect(field(wrapper, otp).exists()).toBe(false);
  });
});
