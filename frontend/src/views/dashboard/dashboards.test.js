import { beforeEach, describe, expect, it, vi } from "vitest";
import { flushPromises } from "@vue/test-utils";
import { setLocale } from "../../i18n";
import { api, router } from "../../test/mocks";
import {
  answerGet, click, findButtons, mountPage, ok, pageOf, rejection, resetPage,
} from "../../test/page";
import { useStoreStore } from "../../stores/storeStore";
import CustomerDashboard from "./CustomerDashboard.vue";
import OwnerDashboard from "./OwnerDashboard.vue";
import SuperAdminDashboard from "./SuperAdminDashboard.vue";

vi.mock("../../services/api", async () => (await import("../../test/mocks")).apiModule);
vi.mock("vue-router", async () => (await import("../../test/mocks")).vueRouterModule);

beforeEach(() => setLocale("en"));

const url = "/api/v1/stores";
const store = (status = "ACTIVE") => ({ id: "s1", name: "Toko A", slug: "toko-a", status });

it("CustomerDashboard replaces itself with the explore page and loads no data", async () => {
  resetPage("CUSTOMER");
  await mountPage(CustomerDashboard);

  expect(router.replace).toHaveBeenCalledExactlyOnceWith({ name: "explore" });
  expect(router.push).not.toHaveBeenCalled();
  expect(api.get).not.toHaveBeenCalled();
});

describe("OwnerDashboard", () => {
  beforeEach(() => {
    resetPage("OWNER");
    answerGet({ [url]: pageOf([store()]) });
  });

  it("opens the chosen store", async () => {
    const wrapper = await mountPage(OwnerDashboard);

    await click(wrapper, "Manage");

    expect(useStoreStore().activeStore).toEqual(store());
    expect(router.push).toHaveBeenCalledWith({ name: "store-dashboard", params: { storeId: "s1" } });
  });

  // The edit and delete buttons only have an icon: they follow "Manage".
  const deleteStore = async (wrapper) => {
    await wrapper.findAll("button").at(-1).trigger("click");
    await click(wrapper, "Delete");
  };

  it("deletes a store after confirmation", async () => {
    api.delete.mockResolvedValue(ok(null));
    const wrapper = await mountPage(OwnerDashboard);

    await deleteStore(wrapper);

    expect(api.delete).toHaveBeenCalledExactlyOnceWith("/api/v1/stores/s1");
    expect(wrapper.text()).toContain("No stores yet");
  });

  it("shows the page before it when the last store of a page is deleted", async () => {
    answerGet({ [url]: pageOf([store()], 11) });
    api.delete.mockResolvedValue(ok(null));
    const wrapper = await mountPage(OwnerDashboard);
    await click(wrapper, "Next page");

    await wrapper.find(".fa-trash").trigger("click");
    await flushPromises();
    await click(wrapper, "Delete");

    expect(api.get.mock.lastCall[1].params.page).toBe(0);
  });

  it("offers delete for an active store but not for a suspended one", async () => {
    expect((await mountPage(OwnerDashboard)).find(".fa-trash").exists()).toBe(true);

    answerGet({ [url]: pageOf([store("SUSPEND")]) });
    const wrapper = await mountPage(OwnerDashboard);

    expect(wrapper.text()).toContain("Manage");
    expect(wrapper.find(".fa-trash").exists()).toBe(false);
  });

  it("does not delete when the owner cancels", async () => {
    const wrapper = await mountPage(OwnerDashboard);

    await wrapper.findAll("button").at(-1).trigger("click");
    await click(wrapper, "Cancel");

    expect(api.delete).not.toHaveBeenCalled();
    expect(wrapper.text()).toContain("Toko A");
  });

  it("keeps the store when the server refuses to delete it", async () => {
    api.delete.mockRejectedValue(rejection("Store still has orders"));
    const wrapper = await mountPage(OwnerDashboard);

    await deleteStore(wrapper);

    expect(wrapper.text()).toContain("Store still has orders");
    expect(wrapper.text()).toContain("Manage");
    expect(useStoreStore().stores).toEqual([store()]);
  });

  it("shows the error when loading fails", async () => {
    api.get.mockRejectedValue(rejection("Server error", 500));

    expect((await mountPage(OwnerDashboard)).text()).toContain("Server error");
  });
});

describe("SuperAdminDashboard", () => {
  beforeEach(() => resetPage("SUPER_ADMIN"));

  it.each([
    ["ACTIVE", "Suspend", "Suspend", "SUSPEND"],
    ["ACTIVE", "Close", "Close Store", "CLOSED"],
    ["SUSPEND", "Unsuspend", "Reopen", "ACTIVE"],
    ["CLOSED", "Reopen", "Reopen", "ACTIVE"],
  ])("%s store: '%s' changes the status after confirmation", async (status, action, confirm, newStatus) => {
    answerGet({ [url]: pageOf([store(status)]) });
    api.patch.mockResolvedValue(ok(store(newStatus)));
    const wrapper = await mountPage(SuperAdminDashboard);

    await click(wrapper, action);
    expect(wrapper.find("dialog").text()).toContain("Toko A");
    expect(api.patch).not.toHaveBeenCalled();
    await click(wrapper, confirm);

    expect(api.patch).toHaveBeenCalledExactlyOnceWith("/api/v1/stores/s1/status", { status: newStatus });
    expect(useStoreStore().stores[0].status).toBe(newStatus);
  });

  it("offers no close or reopen for a suspended store", async () => {
    answerGet({ [url]: pageOf([store("SUSPEND")]) });
    const wrapper = await mountPage(SuperAdminDashboard);

    for (const action of ["Suspend", "Close", "Reopen"]) expect(findButtons(wrapper, action)).toHaveLength(0);
  });

  it("keeps the status when the server rejects the change", async () => {
    answerGet({ [url]: pageOf([store()]) });
    api.patch.mockRejectedValue(rejection("Status change not allowed"));
    const wrapper = await mountPage(SuperAdminDashboard);

    await click(wrapper, "Suspend");
    await click(wrapper, "Suspend");

    expect(wrapper.text()).toContain("Status change not allowed");
    expect(wrapper.text()).toContain("Toko A");
    expect(useStoreStore().stores[0].status).toBe("ACTIVE");
  });
});
