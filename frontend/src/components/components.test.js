import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { mount } from "@vue/test-utils";
import { locale, setLocale } from "../i18n";
import { api } from "../test/mocks";
import { click, field, findButtons, loginAs, mountPage, ok, rejection, resetPage, submit, textOf } from "../test/page";
import BaseButton from "./common/BaseButton.vue";
import BaseInput from "./common/BaseInput.vue";
import BaseModal from "./common/BaseModal.vue";
import LanguageSwitcher from "./common/LanguageSwitcher.vue";
import ListState from "./common/ListState.vue";
import PaginationBar from "./common/PaginationBar.vue";
import StatusLabel from "./common/StatusLabel.vue";
import StoreCard from "./common/StoreCard.vue";
import EmailOtpVerificationForm from "./forms/EmailOtpVerificationForm.vue";
import StoreForm from "./forms/StoreForm.vue";
import DeleteConfirmModal from "./modals/DeleteConfirmModal.vue";
import DemoWelcomeModal from "./modals/DemoWelcomeModal.vue";
import OrderDetailModal from "./modals/OrderDetailModal.vue";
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

describe("StatusLabel", () => {
  afterEach(() => setLocale("id"));

  const label = (status) => mount(StatusLabel, { props: { status } });

  it.each([
    ["PENDING", "Menunggu", "fa-clock"],
    ["PROCESSING", "Diproses", "fa-box"],
    ["SHIPPED", "Dikirim", "fa-truck"],
    ["DELIVERED", "Diterima", "fa-circle-check"],
    ["CANCELLED", "Dibatalkan", "fa-circle-xmark"],
    ["CONFIRMED", "Dikonfirmasi", "fa-check"],
    ["RECEIVED", "Diterima", "fa-circle-check"],
    ["ACTIVE", "Aktif", "fa-circle-check"],
    ["CLOSED", "Tutup", "fa-door-closed"],
    ["SUSPEND", "Ditangguhkan", "fa-ban"],
    ["DRAFT", "Draf", "fa-pen"],
    ["OUT_OF_STOCK", "Stok habis", "fa-box-open"],
  ])("shows %s as '%s' with its icon", (status, text, icon) => {
    expect(label(status).text()).toBe(text);
    expect(label(status).find("i").classes()).toContain(icon);
  });

  it("gives only a waiting order a background", () => {
    expect(label("PENDING").attributes("class")).toContain("bg-");
    expect(label("PROCESSING").attributes("class")).not.toContain("bg-");
  });

  it("follows the language and shows an unknown status unchanged", () => {
    setLocale("en");

    expect(label("SHIPPED").text()).toBe("Shipped");
    expect(label("OTHER").text()).toBe("OTHER");
  });
});

describe("BaseModal", () => {
  const open = (props = {}, slot = "<input />") => mountPage(BaseModal, {
    props: { modelValue: true, title: "Ubah", ...props }, slots: { default: slot },
  });
  const closed = (wrapper) => wrapper.emitted("update:modelValue");

  it("is a labelled dialog that puts the focus on the first field", async () => {
    const wrapper = await open({ submitLabel: "Simpan" });
    const dialog = wrapper.find("dialog");

    expect(dialog.element.open).toBe(true);
    expect(wrapper.find(`[id="${dialog.attributes("aria-labelledby")}"]`).text()).toBe("Ubah");
    expect(document.activeElement).toBe(wrapper.find("input").element);
  });

  it("submits without closing: the page decides when it is done", async () => {
    const wrapper = await open({ submitLabel: "Simpan" });

    await click(wrapper, "Simpan");

    expect(wrapper.emitted("submit")).toHaveLength(1);
    expect(closed(wrapper)).toBeUndefined();
  });

  it("closes with Escape", async () => {
    const wrapper = await open({ submitLabel: "Simpan" });

    await wrapper.find("dialog").trigger("keydown", { key: "Escape" });

    expect(closed(wrapper)).toEqual([[false]]);
    expect(wrapper.find("dialog").exists()).toBe(false);
  });

  it("closes with a click outside only when nothing can be lost", async () => {
    const info = await open();
    await info.find("dialog").trigger("mousedown");
    expect(closed(info)).toEqual([[false]]);

    const form = await open({ submitLabel: "Simpan" });
    await form.find("dialog").trigger("mousedown");
    expect(closed(form)).toBeUndefined();
  });

  it("stays open while saving", async () => {
    const wrapper = await open({ submitLabel: "Simpan", loading: true });

    await wrapper.find("dialog").trigger("keydown", { key: "Escape" });

    expect(closed(wrapper)).toBeUndefined();
    expect(wrapper.findAll("button").every((button) => button.element.disabled)).toBe(true);
  });

  it("stays open when the file picker inside it is cancelled", async () => {
    const wrapper = await open({}, '<input type="file" />');

    wrapper.find("input").element.dispatchEvent(new Event("cancel", { bubbles: true }));

    expect(closed(wrapper)).toBeUndefined();
  });
});

describe("ListState", () => {
  const show = (props) => mount(ListState, {
    props: { icon: "fa-box", title: "Belum ada produk", text: "Tambahkan produk.", ...props },
    slots: { default: "<p>Isi</p>", action: "<button>Tambah</button>" },
  });

  it("shows the list when there is data", () => {
    expect(show({}).text()).toBe("Isi");
  });

  it.each([
    [{ loading: true, error: "Rusak", empty: true }, "Memuat"],
    [{ error: "Failed to load products", empty: true }, "Gagal memuat data"],
    [{ empty: true }, "Belum ada produk"],
    [{ empty: true, filtered: true }, "Tidak ada yang cocok"],
  ])("shows %j in place of the list", (props, text) => {
    expect(show(props).text()).toContain(text);
    expect(show(props).text()).not.toContain("Isi");
  });

  it("offers a retry after an error and a reset after an empty search", async () => {
    const failed = show({ error: "Rusak" });
    await click(failed, "Coba lagi");
    expect(failed.emitted("retry")).toHaveLength(1);

    const filtered = show({ empty: true, filtered: true });
    expect(findButtons(filtered, "Tambah")).toHaveLength(0);
    await click(filtered, "Hapus filter");
    expect(filtered.emitted("reset")).toHaveLength(1);
  });
});

describe("PaginationBar", () => {
  const show = (page, total) => mount(PaginationBar, { props: { page, size: 10, total } });

  it("shows the range and moves one page", async () => {
    const wrapper = show(1, 25);
    expect(wrapper.text()).toBe("11–20 dari 25");

    await click(wrapper, "Halaman sebelumnya");
    await click(wrapper, "Halaman berikutnya");

    expect(wrapper.emitted("change")).toEqual([[0], [2]]);
  });

  it("stops at the last page and is hidden when everything fits", () => {
    expect(show(2, 25).text()).toBe("21–25 dari 25");
    expect(findButtons(show(2, 25), "Halaman berikutnya")[0].element.disabled).toBe(true);
    expect(show(0, 10).find("nav").exists()).toBe(false);
  });
});

describe("StoreCard", () => {
  const store = { name: "Toko A", slug: "toko-a", status: "ACTIVE", description: "Sepatu", address: "Jakarta" };

  it("shows the store and its actions", () => {
    const wrapper = mount(StoreCard, { props: { store }, slots: { actions: "<button>Manage</button>" } });

    for (const text of ["Toko A", "toko-a", "Aktif", "Sepatu", "Jakarta", "Manage"]) {
      expect(wrapper.text()).toContain(text);
    }
  });

  it("shows a placeholder when the address is empty", () => {
    const wrapper = mount(StoreCard, { props: { store: { ...store, description: null, address: null } } });

    expect(wrapper.text()).toContain("Alamat belum diisi");
    expect(wrapper.text()).not.toContain("Sepatu");
  });
});

describe("StoreForm", () => {
  beforeEach(() => setLocale("en"));
  afterEach(() => setLocale("id"));

  const initialData = { name: "Toko A", description: null, address: "Jakarta", phone: "0812", email: "a@mail.com" };

  it("submits the edited store", async () => {
    const wrapper = mount(StoreForm, { props: { initialData, isEdit: true } });

    await field(wrapper, "e.g. Shoes Store Jakarta").setValue("Toko B");
    await submit(wrapper);

    expect(wrapper.emitted("submit")).toEqual([[{ ...initialData, name: "Toko B", description: "" }]]);
  });

  it.each([
    ["an empty name", { ...initialData, name: "  " }, "Store name is required"],
    ["a wrong email", { ...initialData, email: "wrong" }, "This email is not valid."],
  ])("does not submit %s", async (_, data, message) => {
    const wrapper = mount(StoreForm, { props: { initialData: data } });

    await submit(wrapper);

    expect(wrapper.emitted("submit")).toBeUndefined();
    expect(wrapper.text()).toContain(message);
  });

  it("keeps what was typed when the store changes", async () => {
    const wrapper = mount(StoreForm, { props: { initialData } });
    await field(wrapper, "e.g. Shoes Store Jakarta").setValue("Toko B");

    await wrapper.setProps({ initialData: { ...initialData, status: "CLOSED" } });

    expect(field(wrapper, "e.g. Shoes Store Jakarta").element.value).toBe("Toko B");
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
  ["DeleteConfirmModal", DeleteConfirmModal, { title: "Delete A?", description: "Sure?" }, "Hapus", []],
  ["StatusChangeModal", StatusChangeModal, { targetStatus: "SUSPEND" }, "Tangguhkan", ["SUSPEND"]],
])("%s", (_, modal, props, confirmLabel, payload) => {
  it("emits confirm", async () => {
    const wrapper = await mountPage(modal, { props: { modelValue: true, ...props } });

    await click(wrapper, confirmLabel);

    expect(wrapper.emitted("confirm")).toEqual([payload]);
  });

  it("closes without confirming on cancel", async () => {
    const wrapper = await mountPage(modal, { props: { modelValue: true, ...props } });

    await click(wrapper, "Batal");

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

describe("DemoWelcomeModal", () => {
  it.each([
    ["OWNER", "Tambah produk", "Checkout"],
    ["ADMIN", "Tambah karyawan", "Checkout"],
    ["MANAGER", "Kelola produk", "Tambah karyawan"],
    ["STAFF", "Unggah foto", "Kelola produk"],
    ["CUSTOMER", "Checkout", "Tambah produk"],
  ])("tells a demo %s what to try", async (role, shown, hidden) => {
    loginAs(role);
    const wrapper = await mountPage(DemoWelcomeModal, { props: { modelValue: true } });

    expect(wrapper.text()).toContain(shown);
    expect(wrapper.text()).not.toContain(hidden);
    expect(wrapper.text()).not.toContain("demo.");
  });

  it("stays closed until it is opened", async () => {
    loginAs("OWNER");

    expect((await mountPage(DemoWelcomeModal, { props: { modelValue: false } })).find("dialog").exists()).toBe(false);
  });
});

describe("OrderDetailModal", () => {
  const show = (order) =>
    mountPage(OrderDetailModal, { props: { modelValue: true, order: { id: "o1", status: "DELIVERED", items: [], ...order } } });

  it("shows the recipient", async () => {
    const wrapper = await show({ recipientName: "Budi", phone: "0812", shippingAddress: "Jakarta" });

    expect(wrapper.text()).toContain("Budi");
    expect(wrapper.text()).toContain("Jakarta");
    expect(wrapper.text()).not.toContain("Akun pembeli sudah dihapus");
  });

  it("says that the customer deleted the account in place of empty lines", async () => {
    const wrapper = await show({ recipientName: null, phone: null, shippingAddress: null });

    expect(wrapper.text()).toContain("Akun pembeli sudah dihapus");
    expect(wrapper.text()).not.toContain("Telepon");
    expect(wrapper.text()).not.toContain("Alamat kirim");
  });
});
