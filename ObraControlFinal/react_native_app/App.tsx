import Gestion from "./src/Gestion";
import React, { useCallback, useEffect, useRef, useState } from "react";
import {
  BackHandler,
  KeyboardAvoidingView,
  Platform,
  Pressable,
  RefreshControl,
  ScrollView,
  Text,
  View,
} from "react-native";
import type { ReactNode } from "react";
import { SafeAreaProvider, SafeAreaView } from "react-native-safe-area-context";
import { StatusBar } from "expo-status-bar";
import * as api from "./src/api";
import { Button, Busy, color, ErrorText, Field, qty, s } from "./src/ui";
import { SalidaForm } from "./src/SalidaForm";

const message = (e: unknown) =>
  e instanceof Error ? e.message : "No se pudo completar la operación.";
function Page({
  children,
  refresh,
  loading = false,
}: {
  children: ReactNode;
  refresh?: () => void;
  loading?: boolean;
}) {
  return (
    <ScrollView
      keyboardShouldPersistTaps="handled"
      contentContainerStyle={s.content}
      refreshControl={
        refresh ? (
          <RefreshControl refreshing={loading} onRefresh={refresh} />
        ) : undefined
      }
    >
      {children}
    </ScrollView>
  );
}
function Acceso({
  onLogin,
  notice,
}: {
  onLogin: (token: string) => void;
  notice: string;
}) {
  const [user, setUser] = useState(""),
    [pass, setPass] = useState(""),
    [busy, setBusy] = useState(false),
    [error, setError] = useState(notice);
  const working = useRef(false);
  async function enter(google = false) {
    if (working.current) return;
    if (!google && (!user.trim() || !pass)) {
      setError("Completa el usuario y la contraseña.");
      return;
    }
    working.current = true;
    setBusy(true);
    setError("");
    try {
      const token = await api.login(user.trim(), pass, google);
      setPass("");
      onLogin(token);
    } catch (e) {
      setError(message(e));
    } finally {
      working.current = false;
      setBusy(false);
    }
  }
  return (
    <Page>
      <View style={s.hero}>
        <Text style={s.overline}>OBRACONTROL</Text>
        <Text style={s.heroTitle}>Almacén de obra</Text>
        <Text style={{ color: color.mint }}>
          Existencias y movimientos por obra
        </Text>
      </View>
      <View style={s.card}>
        <Text style={s.title}>Iniciar sesión</Text>
        <Field
          label="Correo electrónico"
          autoCapitalize="none"
          autoCorrect={false}
          value={user}
          onChangeText={setUser}
          editable={!busy}
        />
        <Field
          label="Contraseña"
          secureTextEntry
          autoCapitalize="none"
          autoCorrect={false}
          value={pass}
          onChangeText={setPass}
          editable={!busy}
          onSubmitEditing={() => enter()}
        />
        <ErrorText text={error} />
        <Button
          title={busy ? "Ingresando…" : "Ingresar"}
          disabled={busy}
          onPress={enter}
        />
      </View>
    </Page>
  );
}

type Fail = (e: unknown) => string;
function Obras({
  token,
  onSelect,
  fail,
}: {
  token: string;
  onSelect: (w: api.Obra) => void;
  fail: Fail;
}) {
  const [rows, setRows] = useState<api.Obra[]>([]),
    [busy, setBusy] = useState(true),
    [error, setError] = useState("");
  const serial = useRef(0);
  const load = useCallback(async () => {
    const key = ++serial.current;
    setBusy(true);
    setError("");
    try {
      const works = await api.obras(token);
      if (key === serial.current) setRows(works);
    } catch (e) {
      if (key === serial.current) setError(fail(e));
    } finally {
      if (key === serial.current) setBusy(false);
    }
  }, [token, fail]);
  useEffect(() => {
    void load();
    return () => {
      serial.current++;
    };
  }, [load]);
  return (
    <Page refresh={load} loading={busy}>
      <View style={s.hero}>
        <Text style={s.overline}>{api.role}</Text>
        <Text style={s.heroTitle}>Mis obras</Text>
      </View>
      <Gestion token={token} reload={load} fail={fail} />
      <ErrorText text={error} />
      {busy ? <Busy /> : null}
      {!busy && !rows.length && !error ? (
        <Text style={s.sub}>Todavía no hay obras registradas.</Text>
      ) : null}
      {rows.map((w) => (
        <View key={w.id} style={s.card}>
          <Text style={s.name}>{w.nombre}</Text>
          <Text style={s.sub}>{w.direccion}</Text>
          <Button title="Abrir almacén" onPress={() => onSelect(w)} />
        </View>
      ))}
      <Button
        title="Actualizar obras"
        secondary
        disabled={busy}
        onPress={load}
      />
    </Page>
  );
}
const tipos: Record<string, string> = {
  INGRESO: "Ingreso",
  SALIDA: "Salida",
  DEVOLUCION: "Devolución",
  CONTEO: "Conteo",
  MERMA: "Merma",
};
function Almacen({
  token,
  obra,
  back,
  fail,
  onBusy,
}: {
  token: string;
  obra: api.Obra;
  back: () => void;
  fail: Fail;
  onBusy: (b: boolean) => void;
}) {
  const [materials, setMaterials] = useState<api.Material[]>([]),
    [moves, setMoves] = useState<api.Movimiento[]>([]);
  const [tab, setTab] = useState<"Materiales" | "Kardex">("Materiales"),
    [selected, setSelected] = useState<api.Material | null>(null);
  const [filter, setFilter] = useState<number | null>(null),
    [query, setQuery] = useState(""),
    [busy, setBusy] = useState(true),
    [saving, setSaving] = useState(false);
  const [error, setError] = useState(""),
    [notice, setNotice] = useState("");
  const serial = useRef(0);
  const load = useCallback(async () => {
    const key = ++serial.current;
    setBusy(true);
    setError("");
    try {
      const [ms, ks] = await Promise.all([
        api.materiales(token, obra.id),
        api.kardex(token, obra.id),
      ]);
      if (key === serial.current) {
        setMaterials(ms);
        setMoves(ks);
      }
    } catch (e) {
      if (key === serial.current) setError(fail(e));
    } finally {
      if (key === serial.current) setBusy(false);
    }
  }, [token, obra.id, fail]);
  useEffect(() => {
    void load();
    return () => {
      serial.current++;
    };
  }, [load]);
  useEffect(() => {
    const sub = BackHandler.addEventListener("hardwareBackPress", () => {
      if (!saving) {
        if (selected) setSelected(null);
        else back();
      }
      return true;
    });
    return () => sub.remove();
  }, [selected, back, saving]);
  function saved(m: api.Movimiento) {
    setNotice(
      "Salida registrada · Saldo " +
        qty(m.saldoPosterior) +
        " " +
        selected?.unidad,
    );
    setSelected(null);
    setFilter(m.materialId);
    setTab("Kardex");
    void load();
  }
  const rows = materials.filter((m) =>
    (m.nombre + " " + m.codigo)
      .toLowerCase()
      .includes(query.trim().toLowerCase()),
  );
  const entries = moves.filter(
    (m) => filter === null || m.materialId === filter,
  );
  if (selected)
    return (
      <Page>
        <SalidaForm
          token={token}
          obraId={obra.id}
          material={selected}
          onError={fail}
          onSaved={saved}
          onCancel={() => setSelected(null)}
          onBusy={(b) => {
            setSaving(b);
            onBusy(b);
          }}
        />
      </Page>
    );
  return (
    <Page key={tab} refresh={load} loading={busy}>
      <View style={s.hero}>
        <Text style={s.overline}>OBRA SELECCIONADA</Text>
        <Text style={s.heroTitle}>{obra.nombre}</Text>
        <Text style={{ color: "white" }}>{obra.direccion}</Text>
      </View>
      <Gestion token={token} reload={load} fail={fail} obra={obra} />
      <View style={s.row}>
        <Button title="Cambiar obra" secondary onPress={back} />
        <Button title="Actualizar" secondary disabled={busy} onPress={load} />
      </View>
      <View style={s.row}>
        {(["Materiales", "Kardex"] as const).map((t) => (
          <Button
            key={t}
            title={t}
            secondary={tab !== t}
            onPress={() => {
              setTab(t);
              setFilter(null);
              setNotice("");
            }}
          />
        ))}
      </View>
      <ErrorText text={error} />
      {busy ? <Busy /> : null}
      {notice ? (
        <Text accessibilityLiveRegion="polite" style={s.em}>
          {notice}
        </Text>
      ) : null}
      {tab === "Materiales" ? (
        <>
          <Field
            label="Buscar material"
            value={query}
            onChangeText={setQuery}
            placeholder="Nombre o código"
          />
          {!busy && !error && !rows.length ? (
            <Text style={s.sub}>No hay materiales que mostrar.</Text>
          ) : null}
          {rows.map((m) => (
            <View key={m.id} style={s.card}>
              <Text style={s.sub}>
                {m.codigo} · {m.ubicacion}
              </Text>
              <Text style={s.name}>{m.nombre}</Text>
              <Text style={s.em}>
                {qty(m.stockActual)} {m.unidad}
              </Text>
              {m.stockActual <= m.stockMinimo ? (
                <Text style={s.warning}>
                  Stock bajo · mínimo {qty(m.stockMinimo)}
                </Text>
              ) : null}
              <View style={s.row}>
                {api.role !== "PROPIETARIO" && (
                  <Button
                    title="Registrar salida"
                    disabled={busy || m.stockActual <= 0}
                    onPress={() => {
                      setNotice("");
                      setSelected(m);
                    }}
                  />
                )}
                <Button
                  title="Ver kardex"
                  secondary
                  onPress={() => {
                    setFilter(m.id);
                    setTab("Kardex");
                  }}
                />
              </View>
            </View>
          ))}
        </>
      ) : (
        <>
          <Text style={s.title}>Kardex</Text>
          {filter !== null ? (
            <Button
              title="Mostrar todos los materiales"
              secondary
              onPress={() => setFilter(null)}
            />
          ) : null}
          {!busy && !error && !entries.length ? (
            <Text style={s.sub}>No hay movimientos registrados.</Text>
          ) : null}
          {entries.map((v) => {
            const m = materials.find((i) => i.id === v.materialId);
            return (
              <View key={v.id} style={s.card}>
                <Text style={s.sub}>
                  {new Date(v.fecha).toLocaleString("es-PE")} ·{" "}
                  {v.registradoPor}
                </Text>
                <Text style={s.name}>
                  {tipos[v.tipo] ?? v.tipo} · {qty(v.cantidad)} {m?.unidad}
                </Text>
                <Text style={s.sub}>{m?.nombre}</Text>
                <Text style={s.em}>
                  Saldo: {qty(v.saldoAnterior)} → {qty(v.saldoPosterior)}
                </Text>
                {v.partida ? <Text>Partida: {v.partida}</Text> : null}
                {v.zona ? <Text>Zona: {v.zona}</Text> : null}
                {v.observacion ? <Text>{v.observacion}</Text> : null}
              </View>
            );
          })}
        </>
      )}
    </Page>
  );
}
export default function App() {
  const [token, setToken] = useState(""),
    [work, setWork] = useState<api.Obra | null>(null),
    [notice, setNotice] = useState(""),
    [saving, setSaving] = useState(false);
  const logout = useCallback((msg = "") => {
    void api.logout();
    setToken("");
    setWork(null);
    setSaving(false);
    setNotice(msg);
  }, []);
  const fail = useCallback(
    (e: unknown) => {
      if (e instanceof api.ApiError && e.status === 401) logout(e.message);
      return message(e);
    },
    [logout],
  );
  return (
    <SafeAreaProvider>
      <SafeAreaView style={s.root}>
        <StatusBar style="dark" />
        <KeyboardAvoidingView
          style={{ flex: 1 }}
          behavior={Platform.OS === "ios" ? "padding" : undefined}
        >
          {token ? (
            <>
              <View style={s.bar}>
                <Text style={s.brand}>ObraControl</Text>
                <Pressable
                  disabled={saving}
                  accessibilityRole="button"
                  onPress={() => logout()}
                  style={{ padding: 10 }}
                >
                  <Text style={{ color: color.mint, fontWeight: "700" }}>
                    Cerrar sesión
                  </Text>
                </Pressable>
              </View>
              {work ? (
                <Almacen
                  key={work.id}
                  token={token}
                  obra={work}
                  back={() => setWork(null)}
                  fail={fail}
                  onBusy={setSaving}
                />
              ) : (
                <Obras token={token} onSelect={setWork} fail={fail} />
              )}
            </>
          ) : (
            <Acceso notice={notice} onLogin={setToken} />
          )}
        </KeyboardAvoidingView>
      </SafeAreaView>
    </SafeAreaProvider>
  );
}
