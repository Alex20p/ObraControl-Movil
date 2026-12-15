import { GoogleSignin } from "@react-native-google-signin/google-signin";
import { GoogleAuthProvider, signInWithCredential } from "firebase/auth";
import { webClientId } from "./firebaseConfig";
import axios from "axios";
import { PermissionsAndroid, Platform } from "react-native";

export interface Obra {
  id: number;
  nombre: string;
  direccion: string;
}
export interface Material {
  id: number;
  nombre: string;
  codigo: string;
  unidad: string;
  ubicacion: string;
  costoUnitario: number;
  stockActual: number;
  stockMinimo: number;
  stockObjetivo: number;
}
export interface Movimiento {
  id: number;
  materialId: number;
  tipo: string;
  cantidad: number;
  saldoAnterior: number;
  saldoPosterior: number;
  partida: string | null;
  zona: string | null;
  fecha: string;
  registradoPor: string;
  observacion: string | null;
}
export interface Salida {
  solicitudId: string;
  materialId: number;
  tipo: "SALIDA";
  cantidad: number;
  partida: string;
  zona: string;
}
export class ApiError extends Error {
  constructor(
    public status: number,
    message: string,
  ) {
    super(message);
  }
}
const base = (
  process.env.EXPO_PUBLIC_API_URL ||
  "https://obracontrolservice.onrender.com/api"
).replace(/\/$/, "");

import { initializeApp } from "firebase/app";
import { getAuth, signInWithEmailAndPassword, signOut } from "firebase/auth";
import * as Push from "expo-notifications";
import config from "./firebaseConfig";
const auth = getAuth(initializeApp(config));
export let role = "";
let device: number | undefined;
let listener: ReturnType<typeof Push.addPushTokenListener> | undefined;
async function notifications(uid: string) {
  const bind = async (t: string) => {
    if (auth.currentUser?.uid !== uid) return;
    try {
      const { id } = await request<{ id: number }>("/dispositivos", uid, {
        token: t,
      });
      if (device && id !== device)
        await request("/dispositivos/" + device, uid, undefined, "DELETE");
      device = id;
    } catch {}
  };
  if (
    Platform.OS !== "android" ||
    !(await Push.requestPermissionsAsync()).granted ||
    auth.currentUser?.uid !== uid
  )
    return;
  listener = Push.addPushTokenListener((t) => void bind(String(t.data)));
  await bind(String((await Push.getDevicePushTokenAsync()).data));
}
export async function logout() {
  listener?.remove();
  const uid = auth.currentUser?.uid,
    id = device;
  role = "";
  device = undefined;
  if (uid && id)
    try {
      await request("/dispositivos/" + id, uid, undefined, "DELETE");
    } catch {}
  if (auth.currentUser?.uid === uid) await signOut(auth);
}
export async function request<T>(
  path: string,
  uid: string,
  body?: object,
  method = body ? "POST" : "GET",
  binary = false,
): Promise<T> {
  const user = auth.currentUser;
  if (user?.uid === uid) {
    for (const refresh of [false, true]) {
      try {
        const token = await user.getIdToken(refresh);
        const res = await axios.request({
          url: base + path,
          method,
          data: body,
          adapter: "xhr",
          responseType: binary ? "arraybuffer" : "json",
          headers: {
            Accept: "*/*",
            Authorization: "Bearer " + token,
            ...(body instanceof FormData
              ? { "Content-Type": "multipart/form-data" }
              : {}),
          },
          timeout: method === "GET" ? 210000 : 45000,
          validateStatus: () => true,
        });
        if (res.status === 401) continue;
        if (res.status === 403 && path === "/auth/me")
          throw new ApiError(
            403,
            "Solicita al administrador acceso para este correo.",
          );
        if (res.status >= 300)
          throw new ApiError(
            res.status,
            res.data?.detail || "Operación rechazada (" + res.status + ")",
          );
        return res.data as T;
      } catch (e) {
        if (e instanceof ApiError) throw e;
        throw new ApiError(0, "Comprueba la conexión con Firebase y la API.");
      }
    }
  }
  throw new ApiError(401, "Sesión vencida. Vuelve a ingresar.");
}
async function googleLogin() {
  GoogleSignin.configure({ webClientId });
  await GoogleSignin.hasPlayServices();
  const res = await GoogleSignin.signIn();
  if (res.type !== "success" || !res.data.idToken)
    throw new ApiError(0, "Ingreso cancelado");
  return signInWithCredential(
    auth,
    GoogleAuthProvider.credential(res.data.idToken),
  );
}
export async function login(usuario: string, password: string, google = false) {
  if (
    Platform.OS === "android" &&
    Platform.Version >= 37 &&
    new URL(base).hostname === "10.0.2.2"
  ) {
    const permission = PermissionsAndroid.PERMISSIONS.ACCESS_LOCAL_NETWORK;
    if (!(await PermissionsAndroid.check(permission))) {
      const result = await PermissionsAndroid.request(permission);
      if (result !== PermissionsAndroid.RESULTS.GRANTED)
        throw new Error(
          "Permite el acceso a la red local para conectar con el almacén de este equipo.",
        );
    }
  }

  try {
    const { user } = google
      ? await googleLogin()
      : await signInWithEmailAndPassword(auth, usuario.trim(), password);
    const me = await request<{ uid: string; rol: string }>(
      "/auth/me",
      user.uid,
    );
    if (
      me.uid !== user.uid ||
      !["ADMINISTRADOR", "ALMACENERO", "PROPIETARIO"].includes(me.rol)
    )
      throw new ApiError(403, "Perfil sin acceso.");
    role = me.rol;
    void notifications(user.uid).catch(() => {});
    return user.uid;
  } catch (e) {
    await signOut(auth);
    if (e instanceof ApiError) throw e;
    throw new Error("Verifica tu correo, contraseña y conexión a Firebase.");
  }
}
export const obras = (token: string) => request<Obra[]>("/obras", token);
export const materiales = (token: string, id: number) =>
  request<Material[]>("/obras/" + id + "/materiales", token);
export const kardex = (token: string, id: number) =>
  request<Movimiento[]>("/obras/" + id + "/movimientos", token);
export const registrar = (token: string, id: number, body: Salida) =>
  request<Movimiento>("/obras/" + id + "/movimientos", token, body);
