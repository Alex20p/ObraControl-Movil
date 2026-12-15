import React, { useState } from "react";
import { Modal, ScrollView, Text, View, Platform } from "react-native";
import { SafeAreaView } from "react-native-safe-area-context";
import { randomUUID } from "expo-crypto";
import { File, Paths } from "expo-file-system";
import * as Picker from "expo-image-picker";
import { shareAsync } from "expo-sharing";
import catalog from "./gestion.json";
import { request, role, Obra } from "./api";
import { Button, Field, ErrorText, s } from "./ui";

type Section = (typeof catalog.menu)[number];
type Action = Section["actions"][number];
type Row = Record<string, any>;
const title = (k: string) =>
  k.replace(/([A-Z])/g, " $1").replace(/^./, (x) => x.toUpperCase());
function display(x: any): string {
  if (typeof x === "boolean") return x ? "Sí" : "No";
  if (Array.isArray(x)) return x.map(display).join("\n\n");
  if (x && typeof x === "object")
    return Object.entries(x)
      .filter(([, v]) => v != null)
      .map(
        ([k, v]) =>
          title(k) + ": " + (typeof v === "object" ? "\n" : "") + display(v),
      )
      .join("\n");
  return String(x ?? "");
}
export default function Gestion({
  token,
  obra,
  reload,
  fail,
}: {
  token: string;
  obra?: Obra;
  reload: () => Promise<void>;
  fail: (e: unknown) => string;
}) {
  const [open, show] = useState(false),
    [section, select] = useState<Section>(),
    [rows, list] = useState<Row[]>([]),
    [error, warn] = useState(""),
    [busy, wait] = useState(false);
  const [action, edit] = useState<Action>(),
    [values, set] = useState<Row>({}),
    [row, pick] = useState<Row>({}),
    [uuid, identify] = useState("");
  const code =
    role === "ADMINISTRADOR" ? "I" : role === "ALMACENERO" ? "A" : "P";
  const url = (path: string) =>
    path.startsWith("/") ? path : "/obras/" + obra!.id + "/" + path;
  const choices = (k: string) =>
    ((catalog.options as Record<string, string[]>)[k] || []).filter(
      (v) =>
        k !== "informe" || !(catalog.restricted[code] as string[]).includes(v),
    );
  async function run(fn: () => Promise<void>) {
    if (busy) return;
    wait(true);
    warn("");
    try {
      await fn();
    } catch (e) {
      warn(fail(e));
    } finally {
      wait(false);
    }
  }
  async function load(m: Section) {
    select(m);
    list([]);
    const result = await request<any>(url(m.path), token);
    list(Array.isArray(result) ? result : [result]);
  }
  function back() {
    if (busy) return;
    warn("");
    if (action) edit(undefined);
    else if (section) select(undefined);
    else {
      show(false);
      void reload();
    }
  }
  function start(a: Action, x: Row) {
    warn("");
    pick(x);
    identify(randomUUID());
    edit(a);
    const v: Row = {};
    for (const field of a.fields) {
      const k = field.replace("?", "");
      v[k] = String((a.verb === "PUT" ? x[k] : null) ?? choices(k)[0] ?? "");
    }
    set(v);
  }
  async function submit() {
    if (!action || !section) return;
    const { verb } = action;
    let path = url(action.path)
      .replace("{id}", String(row.id))
      .replace("{uid}", encodeURIComponent(row.uid));
    const data: Row = {};
    for (const field of action.fields) {
      const k = field.replace("?", ""),
        v = values[k].trim();
      if (!v && field.endsWith("?")) continue;
      if (!v) throw Error("Completa " + title(k));
      data[k] = catalog.numbers.includes(k)
        ? Number(v.replace(",", "."))
        : ["activo", "visible"].includes(k)
          ? v === "true"
          : v;
      if (Number.isNaN(data[k])) throw Error("Número inválido en " + title(k));
    }
    if (verb === "FILE" || verb === "IMAGE") {
      if (verb === "FILE") {
        path += "/" + data.informe;
        delete data.informe;
        path += "?" + new URLSearchParams(data).toString();
      }
      const bytes = new Uint8Array(
        await request<ArrayBuffer>(path, token, undefined, "GET", true),
      );
      const file = new File(
        Paths.cache,
        "ObraControl-" +
          uuid +
          "." +
          (data.formato || (bytes[0] === 137 ? "png" : "jpg")),
      );
      file.write(bytes);
      try {
        await shareAsync(file.uri);
      } finally {
        if (file.exists) file.delete();
      }
      edit(undefined);
      return;
    }
    if (verb === "UPLOAD") {
      const result = await Picker.launchImageLibraryAsync({
        mediaTypes: ["images"],
      });
      if (result.canceled) return;
      const image = result.assets[0],
        form = new FormData();
      Object.entries(data).forEach(([k, v]) => form.append(k, String(v)));
      if (Platform.OS === "web" && image.file)
        form.append("archivo", image.file);
      else
        form.append("archivo", {
          uri: image.uri,
          name: image.fileName || "obra.jpg",
          type: image.mimeType || "image/jpeg",
        } as any);
      await request(path, token, form);
    } else {
      if (action.path === "solicitudes") {
        data.detalles = [
          { materialId: data.materialId, cantidad: data.cantidad },
        ];
        delete data.materialId;
        delete data.cantidad;
      }
      if ("tipo" in action) data.tipo = action.tipo;
      if (data.tipo || path.endsWith("/atender")) data.solicitudId = uuid;
      if (action.path === "avances") data.actividadId = row.id;
      if (action.path.startsWith("consultas/") && verb === "PATCH")
        data.estado = "CERRADA";
      if (path.endsWith("/activo")) {
        path += "?activo=" + data.activo;
        delete data.activo;
      }
      await request(
        path,
        token,
        Object.keys(data).length ? data : undefined,
        verb,
      );
    }
    edit(undefined);
    await load(section);
  }
  const buttons = (x?: Row) =>
    section?.actions
      .filter(
        (a) =>
          a.roles.includes(code) &&
          a.row === !!x &&
          (obra || a.path.startsWith("/")),
      )
      .map((a) => (
        <Button
          key={a.label}
          title={a.label}
          secondary
          disabled={busy}
          onPress={() => start(a, x || {})}
        />
      ));
  return (
    <>
      <Button
        title={obra ? "Gestión de obra" : "Gestión general"}
        onPress={() => show(true)}
      />
      <Modal visible={open} onRequestClose={back} animationType="slide">
        <SafeAreaView style={s.root}>
          <View style={s.bar}>
            <Text style={{ color: "white", flex: 1, fontWeight: "700" }}>
              {action?.label || section?.name || obra?.nombre || "Gestión"}
            </Text>
            <Button
              title={busy ? "Cargando…" : "Volver"}
              secondary
              onPress={back}
              disabled={busy}
            />
          </View>
          <ErrorText text={error} />
          <ScrollView
            key={action?.label || section?.name || "menu"}
            contentContainerStyle={s.content}
            keyboardShouldPersistTaps="handled"
          >
            {!section ? (
              catalog.menu
                .filter(
                  (m) =>
                    m.roles.includes(code) && (obra || m.path.startsWith("/")),
                )
                .map((m) => (
                  <Button
                    key={m.name}
                    title={m.name}
                    disabled={busy}
                    onPress={() => run(() => load(m))}
                  />
                ))
            ) : action ? (
              <>
                {action.fields.map((field) => {
                  const k = field.replace("?", ""),
                    opts = choices(k),
                    label =
                      title(k) + (field.endsWith("?") ? " (opcional)" : "");
                  return opts.length ? (
                    <View key={k} style={{ gap: 6 }}>
                      <Text style={s.label}>{label}</Text>
                      {opts.map((v) => (
                        <Button
                          key={v}
                          title={v === "true" ? "Sí" : v === "false" ? "No" : v}
                          secondary={values[k] !== v}
                          onPress={() => set({ ...values, [k]: v })}
                        />
                      ))}
                    </View>
                  ) : (
                    <Field
                      key={k}
                      label={label}
                      value={values[k]}
                      onChangeText={(v) => set({ ...values, [k]: v })}
                      placeholder={
                        /fecha|inicio|fin|desde|hasta/.test(k)
                          ? "AAAA-MM-DD"
                          : ""
                      }
                    />
                  );
                })}
                <Button
                  title={"Confirmar · " + action.label}
                  onPress={() => run(submit)}
                  disabled={busy}
                />
              </>
            ) : (
              <>
                {buttons()}
                <Button
                  title="Actualizar"
                  secondary
                  disabled={busy}
                  onPress={() => run(() => load(section))}
                />
                {!busy && !rows.length && <Text>Sin registros</Text>}
                {rows.map((x, i) => (
                  <View
                    key={i}
                    style={{
                      backgroundColor: "white",
                      padding: 16,
                      borderRadius: 14,
                      gap: 10,
                    }}
                  >
                    <Text selectable style={{ lineHeight: 22 }}>
                      {display(x)}
                    </Text>
                    {section.detail && (
                      <Button
                        title="Ver detalle"
                        secondary
                        disabled={busy}
                        onPress={() =>
                          run(async () => {
                            const d = await request<Row>(
                              url(section.path) + "/" + x.id,
                              token,
                            );
                            list(
                              rows.map((y) => (y === x ? { ...x, ...d } : y)),
                            );
                          })
                        }
                      />
                    )}
                    {buttons(x)}
                  </View>
                ))}
              </>
            )}
          </ScrollView>
        </SafeAreaView>
      </Modal>
    </>
  );
}
