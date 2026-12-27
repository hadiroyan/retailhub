import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { createPinia, setActivePinia } from "pinia";
import authService from "../services/authService";
import { useAuthStore } from "./auth";

vi.mock("../services/authService", () => ({
  default: {
    login: vi.fn(),
    registerCustomer: vi.fn(),
    registerOwner: vi.fn(),
    getCurrentUser: vi.fn(),
    logout: vi.fn(),
    updateProfile: vi.fn(),
    changePassword: vi.fn(),
    deleteAccount: vi.fn(),
    verifyEmail: vi.fn(),
    resendOtp: vi.fn(),
  },
}));

const owner = {
  fullName: "Budi",
  email: "budi@mail.com",
  roles: ["OWNER"],
  stores: [{ id: "s1" }],
};
const apiError = (status, message) => ({ response: { status, data: { message } } });

describe("auth store", () => {
  let auth;

  beforeEach(() => {
    vi.resetAllMocks();
    vi.spyOn(console, "log").mockImplementation(() => {});
    vi.spyOn(console, "error").mockImplementation(() => {});
    setActivePinia(createPinia());
    auth = useAuthStore();
  });

  afterEach(() => vi.restoreAllMocks());

  describe("getters", () => {
    it("read the logged in user", () => {
      auth.user = owner;

      expect(auth.isAuthenticated).toBe(true);
      expect(auth.userRole).toBe("OWNER");
      expect(auth.userName).toBe("Budi");
      expect(auth.userEmail).toBe("budi@mail.com");
      expect(auth.ownerStores).toEqual([{ id: "s1" }]);
    });

    it("are empty without a user", () => {
      expect(auth.isAuthenticated).toBe(false);
      expect(auth.userRole).toBeNull();
      expect(auth.userName).toBe("");
      expect(auth.assignedStore).toBeNull();
    });
  });

  describe("login", () => {
    it("stores the user", async () => {
      authService.login.mockResolvedValue({ data: { user: owner } });

      await auth.login({ email: "budi@mail.com", password: "password123" });

      expect(auth.user).toEqual(owner);
      expect(auth.loading).toBe(false);
    });

    it.each([[true, true], [false, false], [undefined, false]])("welcomes only a demo account: demo=%s", async (demo, shown) => {
      authService.login.mockResolvedValue({ data: { user: { ...owner, demo } } });

      await auth.login({ email: "budi@mail.com", password: "password123" });

      expect(auth.isDemo).toBe(shown);
      expect(auth.showDemoWelcome).toBe(shown);
    });

    it("keeps the user logged out and shows the server message", async () => {
      authService.login.mockRejectedValue(apiError(401, "Invalid email or password"));

      await expect(auth.login({ email: "budi@mail.com", password: "wrong" })).rejects.toMatchObject({ response: { status: 401 } });

      expect(auth.isAuthenticated).toBe(false);
      expect(auth.error).toBe("Invalid email or password");
      expect(auth.loading).toBe(false);
    });
  });

  describe.each(["registerCustomer", "registerOwner"])("%s", (action) => {
    it("logs in the new user", async () => {
      authService[action].mockResolvedValue({ data: { user: owner } });

      await auth[action]({ email: "budi@mail.com" });

      expect(auth.user).toEqual(owner);
    });

    it("throws and does not log in when registration fails", async () => {
      authService[action].mockRejectedValue(apiError(409, "Email already exists"));

      await expect(auth[action]({})).rejects.toBeDefined();

      expect(auth.isAuthenticated).toBe(false);
      expect(auth.error).toBe("Email already exists");
      expect(auth.loading).toBe(false);
    });
  });

  describe("fetchCurrentUser", () => {
    it("restores the session", async () => {
      authService.getCurrentUser.mockResolvedValue({ data: owner });

      await auth.fetchCurrentUser();

      expect(auth.user).toEqual(owner);
    });

    it("clears the user on 401 without an error message", async () => {
      auth.user = owner;
      authService.getCurrentUser.mockRejectedValue(apiError(401));

      await expect(auth.fetchCurrentUser()).rejects.toBeDefined();

      expect(auth.user).toBeNull();
      expect(auth.error).toBeNull();
    });

    it("keeps the user and sets an error on a server failure", async () => {
      auth.user = owner;
      authService.getCurrentUser.mockRejectedValue(apiError(500, "Server error"));

      await expect(auth.fetchCurrentUser()).rejects.toBeDefined();

      expect(auth.user).toEqual(owner);
      expect(auth.error).toBe("Server error");
    });
  });

  describe("checkAuth", () => {
    it("asks the server once for parallel and later calls", async () => {
      authService.getCurrentUser.mockResolvedValue({ data: owner });

      expect(await Promise.all([auth.checkAuth(), auth.checkAuth()])).toEqual([true, true]);
      expect(await auth.checkAuth()).toBe(true);

      expect(authService.getCurrentUser).toHaveBeenCalledTimes(1);
    });

    it("returns false when there is no session", async () => {
      authService.getCurrentUser.mockRejectedValue(apiError(401));

      expect(await auth.checkAuth()).toBe(false);
      expect(await auth.checkAuth()).toBe(false);
      expect(authService.getCurrentUser).toHaveBeenCalledTimes(1);
    });

    it("asks again after the server failed", async () => {
      authService.getCurrentUser.mockRejectedValueOnce(apiError(500)).mockResolvedValue({ data: owner });

      expect(await auth.checkAuth()).toBe(false);
      expect(auth.authChecked).toBe(false);
      expect(await auth.checkAuth()).toBe(true);
    });
  });

  describe("updateProfile", () => {
    it("merges the changed fields", async () => {
      auth.user = owner;
      authService.updateProfile.mockResolvedValue({ data: { fullName: "Andi" } });

      await auth.updateProfile({ fullName: "Andi" });

      expect(auth.user).toEqual({ ...owner, fullName: "Andi" });
    });

    it("keeps the old profile when saving fails", async () => {
      auth.user = owner;
      authService.updateProfile.mockRejectedValue(apiError(400, "Full name is required"));

      await expect(auth.updateProfile({ fullName: "" })).rejects.toBeDefined();

      expect(auth.user).toEqual(owner);
      expect(auth.error).toBe("Full name is required");
    });
  });

  describe.each(["changePassword", "deleteAccount", "resendOtp"])("%s", (action) => {
    it("returns the server response", async () => {
      authService[action].mockResolvedValue({ status: 200 });

      await expect(auth[action]({})).resolves.toEqual({ status: 200 });

      expect(auth.error).toBeNull();
    });

    it("throws and sets the error", async () => {
      authService[action].mockRejectedValue(apiError(400, "Rejected"));

      await expect(auth[action]({})).rejects.toBeDefined();

      expect(auth.error).toBe("Rejected");
      expect(auth.loading).toBe(false);
    });
  });

  describe("verifyEmail", () => {
    it("reloads the user after verification", async () => {
      authService.verifyEmail.mockResolvedValue({ status: 200 });
      authService.getCurrentUser.mockResolvedValue({ data: { ...owner, emailVerified: true } });

      await auth.verifyEmail("123456");

      expect(authService.verifyEmail).toHaveBeenCalledWith("123456");
      expect(auth.user.emailVerified).toBe(true);
    });

    it("does not reload the user when the OTP is wrong", async () => {
      authService.verifyEmail.mockRejectedValue(apiError(400, "Invalid OTP"));

      await expect(auth.verifyEmail("000000")).rejects.toBeDefined();

      expect(authService.getCurrentUser).not.toHaveBeenCalled();
      expect(auth.error).toBe("Invalid OTP");
    });
  });

  describe("logout", () => {
    beforeEach(() => vi.spyOn(window.location, "assign").mockImplementation(() => {}));

    it("clears the session", async () => {
      auth.user = owner;
      authService.logout.mockResolvedValue({});

      await auth.logout();

      expect(auth.isAuthenticated).toBe(false);
      expect(window.location.assign).toHaveBeenCalledExactlyOnceWith("/login");
    });

    it("clears the local session even when the server fails", async () => {
      auth.user = owner;
      authService.logout.mockRejectedValue(apiError(500));

      await auth.logout();

      expect(auth.isAuthenticated).toBe(false);
      expect(auth.loading).toBe(false);
    });
  });

  describe("clearError and resetAuth", () => {
    it("clearError only removes the error", () => {
      auth.user = owner;
      auth.error = "Failed";

      auth.clearError();

      expect(auth.error).toBeNull();
      expect(auth.user).toEqual(owner);
    });

    it("resetAuth makes checkAuth ask the server again", async () => {
      authService.getCurrentUser.mockResolvedValue({ data: owner });
      await auth.checkAuth();

      auth.resetAuth();
      expect(auth.user).toBeNull();
      await auth.checkAuth();

      expect(authService.getCurrentUser).toHaveBeenCalledTimes(2);
    });
  });
});
