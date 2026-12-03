import { createApp } from "vue";
import App from "./App.vue";
import { router } from "./router";
import "./styles.css";

window.addEventListener("zoocrm:session-expired", () => {
  void router.replace("/login");
});

createApp(App).use(router).mount("#app");
