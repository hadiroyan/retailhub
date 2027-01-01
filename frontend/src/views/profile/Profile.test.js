import { beforeEach, describe, expect, it, vi } from "vitest";
import { setLocale } from "../../i18n";
import { api } from "../../test/mocks";
import { click, field, findButtons, loginAs, mountPage, ok, rejection, resetPage } from "../../test/page";
import { useAuthStore } from "../../stores/auth";
import Profile from "./Profile.vue";

vi.mock("../../services/api", async () => (await import("../../test/mocks")).apiModule);
vi.mock("vue-router", async () => (await import("../../test/mocks")).vueRouterModule);

describe("Profile", () => {
  beforeEach(() => {
    setLocale("en");
    resetPage();
    loginAs("CUSTOMER", { phone: "0812", address: "Jakarta", emailVerified: true });
  });

  const fillPassword = async (wrapper, current, next, confirm) => {
    await field(wrapper, "Enter current password").setValue(current);
    await field(wrapper, "Min 8 characters").setValue(next);
    await field(wrapper, "Repeat new password").setValue(confirm);
    await click(wrapper, "Change Password");
  };

  it("saves the profile", async () => {
    api.put.mockResolvedValue(ok({ fullName: "Andi" }));
    const wrapper = await mountPage(Profile);

    await field(wrapper, "Your full name").setValue("Andi");
    await click(wrapper, "Save Changes");

    expect(api.put).toHaveBeenCalledExactlyOnceWith("/api/auth/me", {
      fullName: "Andi",
      phone: "0812",
      address: "Jakarta",
    });
    expect(useAuthStore().userName).toBe("Andi");
  });

  it("does not send an empty name", async () => {
    const wrapper = await mountPage(Profile);

    await field(wrapper, "Your full name").setValue(" ");
    await click(wrapper, "Save Changes");

    expect(wrapper.text()).toContain("Enter your full name.");
    expect(api.put).not.toHaveBeenCalled();
  });

  it("keeps the old profile when the server rejects it", async () => {
    api.put.mockRejectedValue(rejection("Phone is not valid"));
    const wrapper = await mountPage(Profile);

    await field(wrapper, "Your full name").setValue("Andi");
    await click(wrapper, "Save Changes");

    expect(wrapper.text()).toContain("Phone is not valid");
    expect(useAuthStore().userName).toBe("Budi");
  });

  it("changes the password after confirmation and asks to log in again", async () => {
    api.post.mockResolvedValue(ok(null));
    const wrapper = await mountPage(Profile);

    await fillPassword(wrapper, "oldpass123", "newpass123", "newpass123");
    expect(api.post).not.toHaveBeenCalled();
    await click(wrapper, "Yes, Change");
    expect(api.post).toHaveBeenLastCalledWith("/api/auth/change-password", {
      currentPassword: "oldpass123",
      newPassword: "newpass123",
      confirmPassword: "newpass123",
    });
    await click(wrapper, "Login Again");

    expect(useAuthStore().isAuthenticated).toBe(false);
    expect(window.location.assign).toHaveBeenCalledExactlyOnceWith("/login");
  });

  it.each([
    ["", "newpass123", "newpass123", "Current password is required"],
    ["oldpass123", "short", "short", "The password must be 8 to 72 characters."],
    ["samepass123", "samepass123", "samepass123", "must be different from the current one"],
    ["oldpass123", "newpass123", "newpass124", "The passwords do not match."],
  ])("does not send password change %s / %s / %s", async (current, next, confirm, message) => {
    const wrapper = await mountPage(Profile);

    await fillPassword(wrapper, current, next, confirm);

    expect(wrapper.text()).toContain(message);
    expect(findButtons(wrapper, "Yes, Change")).toHaveLength(0);
    expect(api.post).not.toHaveBeenCalled();
  });

  it("stays logged in when the current password is wrong", async () => {
    api.post.mockRejectedValue(rejection("Current password is incorrect"));
    const wrapper = await mountPage(Profile);

    await fillPassword(wrapper, "wrongpass", "newpass123", "newpass123");
    await click(wrapper, "Yes, Change");

    expect(wrapper.text()).toContain("Current password is incorrect");
    expect(findButtons(wrapper, "Login Again")).toHaveLength(0);
    expect(useAuthStore().isAuthenticated).toBe(true);
  });

  it("locks the profile and the password of a demo account", async () => {
    loginAs("CUSTOMER", { emailVerified: true, demo: true });
    const wrapper = await mountPage(Profile);

    expect(wrapper.text()).toContain("This is a demo account");
    expect(wrapper.find("fieldset").element.disabled).toBe(true);
    expect(findButtons(wrapper, "Change Password")).toHaveLength(0);
    expect(findButtons(wrapper, "Delete account")).toHaveLength(0);
  });

  it("does not lock another account", async () => {
    const wrapper = await mountPage(Profile);

    expect(wrapper.text()).not.toContain("This is a demo account");
    expect(wrapper.find("fieldset").element.disabled).toBe(false);
  });

  it("deletes the account after the password and leaves the session", async () => {
    api.delete.mockResolvedValue(ok(null));
    api.post.mockResolvedValue(ok(null));
    const wrapper = await mountPage(Profile);

    await click(wrapper, "Delete account");
    await wrapper.find("dialog input").setValue("secret123");
    expect(api.delete).not.toHaveBeenCalled();
    await click(wrapper, "Delete my account");
    expect(api.delete).toHaveBeenCalledExactlyOnceWith("/api/auth/me", { data: { password: "secret123" } });
    expect(wrapper.text()).toContain("Your account is deleted");
    await click(wrapper, "Close");

    expect(useAuthStore().isAuthenticated).toBe(false);
    expect(window.location.assign).toHaveBeenCalledExactlyOnceWith("/login");
  });

  it("does not delete the account without a password", async () => {
    const wrapper = await mountPage(Profile);

    await click(wrapper, "Delete account");
    await click(wrapper, "Delete my account");

    expect(wrapper.find('dialog [role="alert"]').exists()).toBe(true);
    expect(api.delete).not.toHaveBeenCalled();
  });

  it("keeps the account and explains why when the server refuses", async () => {
    api.delete.mockRejectedValue(rejection("Close or delete your stores before you delete your account", 409));
    loginAs("OWNER", { emailVerified: true });
    const wrapper = await mountPage(Profile);

    await click(wrapper, "Delete account");
    await wrapper.find("dialog input").setValue("secret123");
    await click(wrapper, "Delete my account");

    expect(wrapper.find('dialog [role="alert"]').text()).toContain("Close or delete your stores");
    expect(useAuthStore().isAuthenticated).toBe(true);
  });

  it("does not let a super admin delete the account", async () => {
    loginAs("SUPER_ADMIN", { emailVerified: true });

    expect(findButtons(await mountPage(Profile), "Delete account")).toHaveLength(0);
  });

  it("offers email verification only while the email is not verified", async () => {
    expect(findButtons(await mountPage(Profile), "Send code")).toHaveLength(0);

    loginAs("CUSTOMER", { emailVerified: false });
    expect(findButtons(await mountPage(Profile), "Send code")).toHaveLength(1);
  });
});
