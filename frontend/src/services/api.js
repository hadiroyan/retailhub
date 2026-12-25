import axios from "axios";
import { API_BASE_URL } from "../utils/constants";

const api = axios.create({
  baseURL: API_BASE_URL,
  timeout: 30000,
  withCredentials: true,
  headers: {
    "Content-Type": "application/json",
  },
});

// Request interceptor
api.interceptors.request.use(
  (config) => {
    console.log(`Request:`, config.method?.toUpperCase(), config.url);
    return config;
  },
  (error) => {
    console.error("Request error: ", error);
    return Promise.reject(error);
  },
);

// Response interceptor
api.interceptors.response.use(
  (response) => {
    console.log("Response:", response.status, response.config.url);
    return response;
  },
  (error) => {
    console.error("Response Error:", error.response?.status, error.config?.url);

    // No answer: server down, no internet or timeout. Without a message the pages blame the input.
    if (!error.response) {
      error.response = { data: { message: "Cannot reach the server. Check your connection and try again." } };
    }

    // Validation errors have a list of violations in place of a message
    const data = error.response?.data;
    if (data?.violations?.length && !data.message) {
      data.message = data.violations.map((v) => v.message).join(", ");
    }

    // Handle common errors
    if (error.response?.status === 401) {
      // Unauthorized - redirect to login
      console.log("Unauthorized - Need to login");
    }

    if (error.response?.status === 403) {
      // Forbidden - no permission
      console.log("Forbidden - No permission");
    }

    return Promise.reject(error);
  },
);

export default api;
