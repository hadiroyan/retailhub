import { watch } from "vue";
import { createRouter, createWebHistory } from "vue-router";
import { ROUTE_PATHS, ROUTE_NAMES } from "../utils/constants";
import { scrollBehavior } from "../utils/scroll";
import { useAuthStore } from "../stores/auth";
import { locale, t } from "../i18n";

// Existing views
import Home from "../views/Home.vue";
import Login from "../views/auth/Login.vue";
import Register from "../views/auth/Register.vue";
import OwnerDashboard from "../views/dashboard/OwnerDashboard.vue";
import CustomerDashboard from "../views/dashboard/CustomerDashboard.vue";
import SuperAdminDashboard from "../views/dashboard/SuperAdminDashboard.vue";
import Profile from "../views/profile/Profile.vue";
import ErrorPage from "../views/ErrorPage.vue";

// Store views
import CreateStorePage from "../views/stores/CreateStorePage.vue";
import EditStorePage from "../views/stores/EditStorePage.vue";
import EmployeeListPage from "../views/stores/EmployeeListPage.vue";
import CategoryListPage from "../views/stores/CategoryListPage.vue";
import ProductListPage from "../views/stores/ProductListPage.vue";
import StoreSettingPage from "../views/stores/StoreSettingPage.vue";
import StoreDashboardPage from "../views/stores/StoreDashboardPage.vue";
import ExplorePage from "../views/customer/ExplorePage.vue";
import StoreDetailPage from "../views/customer/StoreDetailPage.vue";
import ProductDetailPage from "../views/customer/ProductDetailPage.vue";
import CartPage from "../views/customer/CartPage.vue";
import CheckoutPage from "../views/customer/CheckoutPage.vue";
import OrderHistoryPage from "../views/customer/OrderHistoryPage.vue";
import StoreOrderListPage from "../views/stores/StoreOrderListPage.vue";
import SupplierListPage from "../views/stores/SupplierListPage.vue";
import PurchaseOrderListPage from "../views/stores/PurchaseOrderListPage.vue";
import VerifyEmailPage from "../views/auth/VerifyEmailPage.vue";

const routes = [
  // =========================================================================
  // Public Routes
  // =========================================================================
  {
    path: ROUTE_PATHS.HOME,
    name: ROUTE_NAMES.HOME,
    component: Home,
  },

  // =========================================================================
  // Auth Routes
  // =========================================================================
  {
    path: ROUTE_PATHS.LOGIN,
    name: ROUTE_NAMES.LOGIN,
    component: Login,
    meta: { guest: true, title: "auth.login" },
  },
  {
    path: ROUTE_PATHS.REGISTER,
    name: ROUTE_NAMES.REGISTER,
    component: Register,
    meta: { guest: true, title: "auth.registerTitle" },
  },
  {
    // Old addresses, from before register became one page
    path: `${ROUTE_PATHS.REGISTER}/:as(customer|owner)`,
    redirect: (to) => ({ name: ROUTE_NAMES.REGISTER, query: { ...to.query, as: to.params.as } }),
  },
  {
    path: ROUTE_PATHS.VERIFY_EMAIL,
    name: ROUTE_NAMES.VERIFY_EMAIL,
    component: VerifyEmailPage,
    meta: { requiresAuth: true, title: "verify.title" },
  },

  // =========================================================================
  // Dashboard Routes
  // =========================================================================
  {
    path: ROUTE_PATHS.DASHBOARD,
    name: ROUTE_NAMES.DASHBOARD,
    component: ErrorPage, // never shown, beforeEnter always redirects
    // Not "redirect": that runs before the global guard has loaded the user
    beforeEnter: () => {
      const authStore = useAuthStore();
      const role = authStore.userRole;
      if (role === "OWNER") return { name: ROUTE_NAMES.DASHBOARD_OWNER };
      if (role === "CUSTOMER") return { name: ROUTE_NAMES.DASHBOARD_CUSTOMER };
      if (role === "SUPER_ADMIN") return { name: ROUTE_NAMES.DASHBOARD_ADMIN };
      if (role === "ADMIN" || role === "MANAGER" || role === "STAFF") {
        const assignedStoreId = authStore.assignedStore?.id;
        if (assignedStoreId) {
          return {
            name: ROUTE_NAMES.EMPLOYEE_STORE_DASHBOARD,
            params: { storeId: assignedStoreId }
          };
        }
      }
      // An employee without a store, or an account without a role
      return { name: ROUTE_NAMES.FORBIDDEN };
    },
    meta: { requiresAuth: true },
  },
  {
    path: ROUTE_PATHS.DASHBOARD_OWNER,
    name: ROUTE_NAMES.DASHBOARD_OWNER,
    component: OwnerDashboard,
    meta: {
      requiresAuth: true,
      roles: ["OWNER"],
      title: "nav.stores",
    },
  },
  {
    path: ROUTE_PATHS.DASHBOARD_CUSTOMER,
    name: ROUTE_NAMES.DASHBOARD_CUSTOMER,
    component: CustomerDashboard,
    meta: {
      requiresAuth: true,
      roles: ["CUSTOMER"],
      title: "nav.explore",
    },
  },
  {
    path: ROUTE_PATHS.DASHBOARD_ADMIN,
    name: ROUTE_NAMES.DASHBOARD_ADMIN,
    component: SuperAdminDashboard,
    meta: {
      requiresAuth: true,
      roles: ["SUPER_ADMIN"],
      title: "nav.allStores",
    },
  },

  // =========================================================================
  // Owner Store Management
  // =========================================================================
  {
    path: ROUTE_PATHS.OWNER_STORES,
    name: ROUTE_NAMES.OWNER_STORES,
    component: OwnerDashboard,
    meta: {
      requiresAuth: true,
      roles: ["OWNER"],
      title: "nav.stores",
    },
  },
  {
    path: ROUTE_PATHS.OWNER_STORE_CREATE,
    name: ROUTE_NAMES.OWNER_STORE_CREATE,
    component: CreateStorePage,
    meta: {
      requiresAuth: true,
      roles: ["OWNER"],
      title: "title.createStore",
    },
  },
  {
    path: ROUTE_PATHS.OWNER_STORE_EDIT,
    name: ROUTE_NAMES.OWNER_STORE_EDIT,
    component: EditStorePage,
    meta: {
      requiresAuth: true,
      roles: ["OWNER"],
      title: "title.editStore",
    },
  },
  {
    path: ROUTE_PATHS.STORE_DASHBOARD,
    name: ROUTE_NAMES.STORE_DASHBOARD,
    component: StoreDashboardPage,
    meta: {
      requiresAuth: true,
      roles: ["OWNER", "ADMIN", "MANAGER", "STAFF"],
      title: "nav.dashboard",
    },
  },
  {
    path: ROUTE_PATHS.STORE_EMPLOYEES,
    name: ROUTE_NAMES.STORE_EMPLOYEES,
    component: EmployeeListPage,
    meta: {
      requiresAuth: true,
      roles: ["OWNER", "ADMIN", "MANAGER"],
      title: "nav.employees",
    },
  },
  {
    path: ROUTE_PATHS.STORE_CATEGORIES,
    name: ROUTE_NAMES.STORE_CATEGORIES,
    component: CategoryListPage,
    meta: {
      requiresAuth: true,
      roles: ["OWNER", "ADMIN", "MANAGER", "STAFF"],
      title: "nav.categories",
    },
  },
  {
    path: ROUTE_PATHS.STORE_PRODUCTS,
    name: ROUTE_NAMES.STORE_PRODUCTS,
    component: ProductListPage,
    meta: {
      requiresAuth: true,
      roles: ["OWNER", "ADMIN", "MANAGER", "STAFF"],
      title: "nav.products",
    },
  },
  {
    path: ROUTE_PATHS.STORE_SETTINGS,
    name: ROUTE_NAMES.STORE_SETTINGS,
    component: StoreSettingPage,
    meta: {
      requiresAuth: true,
      roles: ["OWNER"],
      title: "nav.settings",
    },
  },
  {
    path: ROUTE_PATHS.STORE_ORDERS,
    name: ROUTE_NAMES.STORE_ORDERS,
    component: StoreOrderListPage,
    meta: {
      requiresAuth: true,
      roles: ["OWNER"],
      title: "nav.orders",
    },
  },
  {
    path: ROUTE_PATHS.STORE_SUPPLIER,
    name: ROUTE_NAMES.STORE_SUPPLIER,
    component: SupplierListPage,
    meta: {
      requiresAuth: true,
      roles: ["OWNER"],
      title: "nav.suppliers",
    },
  },
  {
    path: ROUTE_PATHS.STORE_PURCHASE_ORDER,
    name: ROUTE_NAMES.STORE_PURCHASE_ORDER,
    component: PurchaseOrderListPage,
    meta: {
      requiresAuth: true,
      roles: ["OWNER"],
      title: "nav.purchaseOrders",
    },
  },

  // =========================================================================
  // Employee
  // =========================================================================
  {
    path: ROUTE_PATHS.EMPLOYEE_STORE_DASHBOARD,
    name: ROUTE_NAMES.EMPLOYEE_STORE_DASHBOARD,
    component: StoreDashboardPage,
    meta: {
      requiresAuth: true,
      roles: ["ADMIN", "MANAGER", "STAFF"],
      title: "nav.dashboard",
    },
  },
  {
    path: ROUTE_PATHS.EMPLOYEE_STORE_EMPLOYEES,
    name: ROUTE_NAMES.EMPLOYEE_STORE_EMPLOYEES,
    component: () => import("../views/stores/EmployeeListPage.vue"),
    meta: {
      requiresAuth: true,
      roles: ["ADMIN", "MANAGER"],
      title: "nav.employees",
    },
  },
  {
    path: ROUTE_PATHS.EMPLOYEE_STORE_CATEGORIES,
    name: ROUTE_NAMES.EMPLOYEE_STORE_CATEGORIES,
    component: CategoryListPage,
    meta: {
      requiresAuth: true,
      roles: ["ADMIN", "MANAGER", "STAFF"],
      title: "nav.categories",
    },
  },
  {
    path: ROUTE_PATHS.EMPLOYEE_STORE_PRODUCTS,
    name: ROUTE_NAMES.EMPLOYEE_STORE_PRODUCTS,
    component: ProductListPage,
    meta: {
      requiresAuth: true,
      roles: ["ADMIN", "MANAGER", "STAFF"],
      title: "nav.products",
    },
  },
  {
    path: ROUTE_PATHS.EMPLOYEE_STORE_ORDERS,
    name: ROUTE_NAMES.EMPLOYEE_STORE_ORDERS,
    component: StoreOrderListPage,
    meta: {
      requiresAuth: true,
      roles: ["ADMIN", "MANAGER", "STAFF"],
      title: "nav.orders",
    },
  },

  {
    path: ROUTE_PATHS.EMPLOYEE_STORE_SUPPLIER,
    name: ROUTE_NAMES.EMPLOYEE_STORE_SUPPLIER,
    component: SupplierListPage,
    meta: {
      requiresAuth: true,
      roles: ["ADMIN", "MANAGER"],
      title: "nav.suppliers",
    },
  },

  {
    path: ROUTE_PATHS.EMPLOYEE_STORE_PURCHASE_ORDER,
    name: ROUTE_NAMES.EMPLOYEE_STORE_PURCHASE_ORDER,
    component: PurchaseOrderListPage,
    meta: {
      requiresAuth: true,
      roles: ["ADMIN", "MANAGER", "STAFF"],
      title: "nav.purchaseOrders",
    },
  },

  // =========================================================================
  // Customer Routes — public
  // =========================================================================
  {
    path: ROUTE_PATHS.EXPLORE,
    name: ROUTE_NAMES.EXPLORE,
    component: ExplorePage,
    meta: { title: "nav.explore" },
  },
  {
    path: ROUTE_PATHS.STORE_DETAIL,
    name: ROUTE_NAMES.STORE_DETAIL,
    component: StoreDetailPage,
    meta: { title: "title.store" },
  },
  {
    path: ROUTE_PATHS.PRODUCT_DETAIL,
    name: ROUTE_NAMES.PRODUCT_DETAIL,
    component: ProductDetailPage,
    meta: { title: "title.product" },
  },

  // =========================================================================
  // Customer Routes — auth required
  // =========================================================================
  {
    path: ROUTE_PATHS.CART,
    name: ROUTE_NAMES.CART,
    component: CartPage,
    meta: { title: "nav.cart" },
  },
  {
    path: ROUTE_PATHS.CHECKOUT,
    name: ROUTE_NAMES.CHECKOUT,
    component: CheckoutPage,
    meta: { requiresAuth: true, roles: ["CUSTOMER"], title: "title.checkout" },
  },
  {
    path: ROUTE_PATHS.ORDER_HISTORY,
    name: ROUTE_NAMES.ORDER_HISTORY,
    component: OrderHistoryPage,
    meta: { requiresAuth: true, roles: ["CUSTOMER"], title: "nav.myOrders" },
  },

  // =========================================================================
  // Profile
  // =========================================================================
  {
    path: ROUTE_PATHS.PROFILE,
    name: ROUTE_NAMES.PROFILE,
    component: Profile,
    meta: {
      requiresAuth: true,
      title: "nav.profile",
    },
  },

  // =========================================================================
  // Error Pages
  // =========================================================================
  {
    path: ROUTE_PATHS.FORBIDDEN,
    name: ROUTE_NAMES.FORBIDDEN,
    component: ErrorPage,
    props: { type: "forbidden" },
    meta: { title: "error.forbidden" },
  },

  // These two match every address and must be last. The address stays, so a refresh tries it again.
  {
    path: "/:pathMatch(.*)*",
    name: ROUTE_NAMES.NOT_FOUND,
    component: ErrorPage,
    props: { type: "notFound" },
    meta: { title: "error.notFound" },
  },
  {
    // Only opened by name, from the guard below
    path: "/:pathMatch(.*)*",
    name: ROUTE_NAMES.SERVER_ERROR,
    component: ErrorPage,
    props: { type: "server" },
    meta: { title: "error.server" },
  },
];

// Pages a guest can come from to log in, and wants to return to
const SHOP_PAGES = [ROUTE_NAMES.EXPLORE, ROUTE_NAMES.STORE_DETAIL, ROUTE_NAMES.PRODUCT_DETAIL, ROUTE_NAMES.CART];

const router = createRouter({
  history: createWebHistory(),
  routes,
  scrollBehavior,
});

router.beforeEach(async (to, from) => {
  const authStore = useAuthStore();

  const loggedIn = await authStore.checkAuth();

  // ================= PROTECTED ROUTE =================
  if (to.meta.requiresAuth && !loggedIn) {
    // No answer from the server: the user may still be logged in, so do not ask for a login
    if (!authStore.authChecked) {
      return {
        name: ROUTE_NAMES.SERVER_ERROR,
        params: { pathMatch: to.path.slice(1).split("/") },
        query: to.query,
        hash: to.hash,
      };
    }

    return {
      name: ROUTE_NAMES.LOGIN,
      query: { redirect: to.fullPath },
    };
  }

  // ================= ROLE CHECK =================
  if (to.meta.roles && !to.meta.roles.includes(authStore.userRole)) {
    return { name: ROUTE_NAMES.FORBIDDEN };
  }

  // ================= GUEST ONLY =================
  if (to.meta.guest && loggedIn) {
    return { name: ROUTE_NAMES.DASHBOARD };
  }

  if (to.meta.guest && !to.query.redirect && SHOP_PAGES.includes(from.name)) {
    return { name: to.name, query: { ...to.query, redirect: from.fullPath } };
  }

  return true;
});

const setTitle = () => {
  const { title } = router.currentRoute.value.meta;
  document.title = title ? `${t(title)} - RetailHub` : `RetailHub - ${t("title.home")}`;
};
watch(locale, setTitle);

router.afterEach((to, from) => {
  setTitle();
  console.log(`Navigated from ${from.path} to ${to.path}`);
});

export default router;
