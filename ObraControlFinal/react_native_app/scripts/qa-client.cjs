// Node usa el SDK real de Firebase con el emulador y Axios con transporte HTTP.
const fs = require("node:fs"),
  ts = require("typescript"),
  assert = require("node:assert/strict");
if (
  !process.env.QA_RUN ||
  process.env.EXPO_PUBLIC_API_URL !== "http://127.0.0.1:18186/api"
)
  throw Error("Solo para pruebas locales");
const auth = require("firebase/auth");
const axios = require("axios");
const api = {};
const src = fs.readFileSync(require.resolve("../src/api.ts"), "utf8");
const js = ts.transpileModule(src, {
  compilerOptions: {
    module: ts.ModuleKind.CommonJS,
    target: ts.ScriptTarget.ES2022,
    esModuleInterop: true,
  },
}).outputText;
const mocks = {
  "./firebaseConfig": { apiKey: "demo", projectId: "demo-obracontrol" },
  "react-native": { Platform: { OS: "node" } },
  "expo-notifications": {},
  "@react-native-google-signin/google-signin": {},
  "firebase/auth": {
    ...auth,
    getAuth(app) {
      const client = auth.getAuth(app);
      auth.connectAuthEmulator(client, "http://127.0.0.1:9099", {
        disableWarnings: true,
      });
      return client;
    },
  },
  axios: { request: (opts) => axios.request({ ...opts, adapter: "http" }) },
};
new Function("require", "exports", js)((k) => mocks[k] || require(k), api);
async function main() {
  for (const role of ["ADMINISTRADOR", "ALMACENERO", "PROPIETARIO"]) {
    const uid = await api.login(
      role.toLowerCase() + "-" + process.env.QA_RUN + "@example.org",
      process.env.QA_PASS,
    );
    assert.equal(api.role, role);
    const works = await api.obras(uid);
    assert.equal(works.length, role === "ADMINISTRADOR" ? 2 : 1);
    await api.request("/obras/1/dashboard", uid);
    console.log("React Native", role, "obras=" + works.length);
    await api.logout();
  }
}
main().catch((e) => {
  console.error(e.message);
  process.exitCode = 1;
});
