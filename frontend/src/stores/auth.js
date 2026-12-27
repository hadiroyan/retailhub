import { defineStore } from "pinia";
import { ref, computed } from "vue";
import authService from "../services/authService";
import { ROUTE_PATHS } from "../utils/constants";

export const useAuthStore = defineStore("auth", () => {
  // State
  const user = ref(null);
  const loading = ref(false);
  const error = ref(null);
  const showDemoWelcome = ref(false);

  const authChecked = ref(false);
  const authCheckPromise = ref(null);

  //   Getters
  const isAuthenticated = computed(() => !!user.value);
  const userRole = computed(() => user.value?.roles[0] || null);
  const userName = computed(() => user.value?.fullName || "");
  const userEmail = computed(() => user.value?.email || "");
  const isDemo = computed(() => !!user.value?.demo);
  const assignedStore = computed(() => user.value?.assignedStore || null);
  const ownerStores = computed(() => user.value?.stores || null);

  async function checkAuth() {
    if (authCheckPromise.value) {
      return authCheckPromise.value;
    }

    if (authChecked.value) {
      return isAuthenticated.value;
    }

    authCheckPromise.value = fetchCurrentUser()
      .then(() => {
        authChecked.value = true;
        return true;
      })
      .catch((err) => {
        // Server down or broken: not known if there is a session, so ask again on the next page
        const status = err.response?.status;
        authChecked.value = !!status && status < 500;
        return false;
      })
      .finally(() => {
        authCheckPromise.value = null;
      });

    return authCheckPromise.value;
  }

  async function login(credentials) {
    loading.value = true;
    error.value = null;

    try {
      const response = await authService.login(credentials);
      user.value = response.data.user || response;
      showDemoWelcome.value = isDemo.value;

      authChecked.value = true;
      return response;
    } catch (err) {
      const errorMessage =
        err.response?.data?.message ||
        "Login failed. Please check your credentials";
      error.value = errorMessage;
      console.error("Login error:", errorMessage);
      throw err;
    } finally {
      loading.value = false;
    }
  }

  async function registerCustomer(userData) {
    loading.value = true;
    error.value = null;

    try {
      const response = await authService.registerCustomer(userData);
      user.value = response.data?.user || response.data;
      authChecked.value = true;
      console.log("Customer registration successful");
      return response;
    } catch (err) {
      const errorMessage =
        err.response?.data?.message || "Registration failed. Please try again.";
      error.value = errorMessage;
      console.error("Registration error:", errorMessage);
      throw err;
    } finally {
      loading.value = false;
    }
  }

  async function registerOwner(userData) {
    loading.value = true;
    error.value = null;

    try {
      const response = await authService.registerOwner(userData);
      user.value = response.data?.user || response.data;
      authChecked.value = true;
      console.log("Owner registration successful");
      return response;
    } catch (err) {
      const errorMessage =
        err.response?.data?.message || "Registration failed. Please try again.";
      error.value = errorMessage;
      console.error("Registration error:", errorMessage);
      throw err;
    } finally {
      loading.value = false;
    }
  }

  async function fetchCurrentUser() {
    error.value = null;

    try {
      const response = await authService.getCurrentUser();
      user.value = response.data || response.user || response;

      return response;
    } catch (err) {
      // If 401, user not authenticated - this is expected
      if (err.response?.status === 401) {
        user.value = null;
        console.log("No active session (not logged in)");
      } else {
        const errorMessage =
          err.response?.data?.message || "Failed to fetch user data.";
        error.value = errorMessage;
        console.error("Fetch user error:", errorMessage);
      }
      throw err;
    }
  }

  async function updateProfile(data) {
    loading.value = true;
    error.value = null;
    try {
      const response = await authService.updateProfile(data);
      // Update user state
      user.value = { ...user.value, ...response.data };
      return response;
    } catch (err) {
      error.value = err.response?.data?.message || 'Failed to update profile';
      throw err;
    } finally {
      loading.value = false;
    }
  }

  async function changePassword(data) {
    loading.value = true;
    error.value = null;
    try {
      const response = await authService.changePassword(data);
      return response;
    } catch (err) {
      error.value = err.response?.data?.message || 'Failed to update profile';
      throw err;
    } finally {
      loading.value = false;
    }
  }

  async function deleteAccount(password) {
    loading.value = true;
    error.value = null;
    try {
      return await authService.deleteAccount(password);
    } catch (err) {
      error.value = err.response?.data?.message || 'Failed to delete account';
      throw err;
    } finally {
      loading.value = false;
    }
  }

  async function verifyEmail(otp) {
    loading.value = true;
    error.value = null;
    try {
      const response = await authService.verifyEmail(otp);
      // refresh user agar emailVerified terupdate di state
      await fetchCurrentUser();
      return response;
    } catch (err) {
      error.value = err.response?.data?.message || 'Failed to verify email';
      throw err;
    } finally {
      loading.value = false;
    }
  }

  async function resendOtp() {
    loading.value = true;
    error.value = null;
    try {
      const response = await authService.resendOtp();
      return response;
    } catch (err) {
      error.value = err.response?.data?.message || 'Failed to resend OTP';
      throw err;
    } finally {
      loading.value = false;
    }
  }

  async function logout() {
    loading.value = true;
    error.value = null;

    try {
      await authService.logout();
      console.log("Logout successful");
    } catch (err) {
      console.error("Logout error (cleared local state anyway):", err);
    } finally {
      resetAuth();
      // A full page load, not router.push: it also clears the store data of this account from memory
      window.location.assign(ROUTE_PATHS.LOGIN);
    }
  }

  function clearError() {
    error.value = null;
  }

  function resetAuth() {
    user.value = null;
    loading.value = false;
    error.value = null;

    authChecked.value = false;
    authCheckPromise.value = null;

    console.log("Auth state reset");
  }

  return {
    // State
    user,
    loading,
    error,
    authChecked,
    showDemoWelcome,

    // Getters
    isAuthenticated,
    userRole,
    userName,
    userEmail,
    isDemo,
    assignedStore,
    ownerStores,

    // Actions
    checkAuth,
    login,
    registerCustomer,
    registerOwner,
    fetchCurrentUser,
    logout,
    clearError,
    resetAuth,
    updateProfile,
    changePassword,
    deleteAccount,
    verifyEmail,
    resendOtp,
  };
});
