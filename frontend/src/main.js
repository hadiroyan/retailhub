import { createApp } from "vue";
import "./style.css";
import App from "./App.vue";
import router from "./router";
import { createPinia } from "pinia";
import api from "./services/api";
import { watchSession } from "./utils/watchSession";
import '@fortawesome/fontawesome-free/css/all.min.css';

const app = createApp(App).use(createPinia());
watchSession(api);
app.use(router).mount("#app");
