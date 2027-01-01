import api from "./api";
import { API_ENDPOINTS } from "../utils/constants";

export const authService = {
  async login(credentials) {
    const response = await api.post(API_ENDPOINTS.AUTH.LOGIN, credentials);
    return response.data;
  },

  async registerCustomer(userData) {
    const response = await api.post(
      API_ENDPOINTS.AUTH.REGISTER_CUSTOMER,
      userData,
    );
    return response.data;
  },

  async registerOwner(userData) {
    const response = await api.post(
      API_ENDPOINTS.AUTH.REGISTER_OWNER,
      userData,
    );
    return response.data;
  },

  async getCurrentUser() {
    const response = await api.get(API_ENDPOINTS.AUTH.ME);
    return response.data;
  },

  async logout() {
    const response = await api.post(API_ENDPOINTS.AUTH.LOGOUT);
    return response.data;
  },

  async updateProfile(data) {
    const response = await api.put(API_ENDPOINTS.AUTH.UPDATE_PROFILE, data);
    return response.data;
  },

  async changePassword(data) {
    const response = await api.post(API_ENDPOINTS.AUTH.CHANGE_PASSWORD, data);
    return response.data;
  },

  async deleteAccount(password) {
    const response = await api.delete(API_ENDPOINTS.AUTH.ME, { data: { password } });
    return response.data;
  },

  async verifyEmail(otp) {
    const response = await api.post(API_ENDPOINTS.AUTH.VERIFY_EMAIL, { otp });
    return response.data;
  },

  async resendOtp() {
    const response = await api.post(API_ENDPOINTS.AUTH.RESEND_OTP);
    return response.data;
  },

};

export default authService;
