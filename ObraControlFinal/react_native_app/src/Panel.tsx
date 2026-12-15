import React, { useState, useRef, useEffect } from "react";
import {
  View,
  Text,
  Pressable,
  ActivityIndicator,
  ScrollView,
  ImageBackground,
  NativeModules,
  BackHandler,
  useColorScheme,
  StatusBar,
  Modal,
  StyleSheet,
} from "react-native";
import { SafeAreaProvider, SafeAreaView } from "react-native-safe-area-context";
import config from "./panel.json";

type Obra = { id: string; nombre: string; direccion: string };
type Cuenta = {
  empresa: string;
  rol: keyof typeof config.menu;
  obras: Obra[];
  modo: string;
  grande: boolean;
  contraste: boolean;
  abrir: string;
};
type Fila = {
  materialId: number;
  fecha: string;
  tipo: string;
  cantidad: number;
  saldoAnterior: number;
  saldoPosterior: number;
  partida?: string;
  zona?: string;
  observacion?: string;
  registradoPor?: string;
};
type Resumen = {
  avisos?: number;
  pendientes?: number;
  avance?: number;
  error?: boolean;
  filas?: Fila[];
  materiales?: { id: number; nombre: string; unidad: string }[];
};
const tipos: Record<string, string> = {
  INGRESO: "Ingreso",
  SALIDA: "Salida",
  CONTEO: "Conteo",
  DEVOLUCION: "Devolución",
  MERMA: "Merma",
};
const iconos: Record<string, string> = config.icons;
const codigos: Record<string, number> = config.codes;
const fecha = (v: string) => {
  const d = new Date(v);
  return isNaN(d.getTime())
    ? ""
    : d.toLocaleString("es-PE", {
        timeZone: "America/Lima",
        hour12: false,
        day: "2-digit",
        month: "2-digit",
        year: "numeric",
        hour: "2-digit",
        minute: "2-digit",
      });
};
const estilos = StyleSheet.create({
  fila: { flexDirection: "row", alignItems: "center", gap: 9 },
  flex: { flex: 1 },
  centro: { justifyContent: "center", alignItems: "center" },
  tarjeta: { borderWidth: 1, borderRadius: 16, padding: 13 },
  barra: { paddingHorizontal: 16, paddingVertical: 8 },
  boton: { borderRadius: 10, paddingHorizontal: 10, minHeight: 36 },
  circulo: { width: 34, height: 34, borderRadius: 17 },
});
const { fila, flex, centro, tarjeta, barra, boton, circulo } = estilos;
export default function Panel() {
  return (
    <SafeAreaProvider>
      <Principal />
    </SafeAreaProvider>
  );
}
function Principal() {
  const [ses, setSes] = useState<Cuenta>(),
    [id, elegir] = useState(""),
    [grupo, expandir] = useState(""),
    [info, datos] = useState<Resumen>({}),
    [historial, hist] = useState(false),
    [cargando, esperar] = useState(false),
    [material, filtrar] = useState(""),
    [tipo, clase] = useState(""),
    [filtro, modal] = useState(""),
    [detalle, mas] = useState(-1);
  const ocupado = useRef(false),
    lectura = useRef(0);
  const menu = ses && config.menu[ses.rol],
    obra = ses?.obras.find((o) => o.id === id);
  const sistema = useColorScheme(),
    noche =
      ses?.modo === "OSCURO" || (ses?.modo === "SISTEMA" && sistema === "dark");
  const papel = noche ? "#191c22" : "white",
    fondo = noche ? "#0c0e12" : "#e9eff7",
    tinta = noche ? "#f5f6fa" : "#0f172a",
    gris = ses?.contraste ? tinta : noche ? "#c2cad9" : "#475569",
    azul = noche ? "#89b7ff" : "#1856be",
    borde = ses?.contraste ? gris : noche ? "#444d60" : "#c6d3e4",
    tenue = noche ? "#203451" : "#e5efff";
  const card = [tarjeta, { backgroundColor: papel, borderColor: borde }];
  const txt = (s: string, size = 14, bold = false, color = tinta) => (
    <Text
      style={{
        color,
        fontSize: size * (ses?.grande ? 1.18 : 1),
        fontWeight: bold ? "700" : "400",
      }}
    >
      {s}
    </Text>
  );
  const ico = (n: string, size = 22, color = azul) => (
    <Text
      accessible={false}
      allowFontScaling={false}
      style={{
        fontFamily: "ObraIcons",
        fontSize: size,
        color,
        includeFontPadding: false,
      }}
    >
      {String.fromCodePoint(codigos[iconos[n] || n] || codigos.folder)}
    </Text>
  );
  async function leer(oid: string, h: boolean) {
    const key = ++lectura.current;
    if (!oid) {
      esperar(false);
      return;
    }
    esperar(true);
    try {
      const raw = await NativeModules.Obra.call(
        h ? "historial" : "resumen",
        oid,
      );
      if (key === lectura.current) datos(JSON.parse(raw));
    } catch {
      if (key === lectura.current) datos({ error: true });
    } finally {
      if (key === lectura.current) esperar(false);
    }
  }
  function mostrar(oid: string, h = false) {
    elegir(oid);
    hist(h);
    filtrar("");
    clase("");
    mas(-1);
    modal("");
    expandir("");
    datos({});
    void leer(oid, h);
  }
  async function ir(op: string, oid = id) {
    if (ocupado.current) return;
    if (["Elegir", "Kardex", "Inicio"].includes(op)) {
      mostrar(op === "Elegir" ? "" : oid, op === "Kardex");
      return;
    }
    ocupado.current = true;
    try {
      const raw = await NativeModules.Obra.call(op, oid);
      if (!raw) {
        if (!ses?.rol) BackHandler.exitApp();
        return;
      }
      const s: Cuenta = JSON.parse(raw);
      setSes(s);
      const nuevo =
        s.obras?.some((x) => x.id === oid) && s.abrir !== "Elegir" ? oid : "";
      if (!nuevo) mostrar("");
      ocupado.current = false;
      if (s.abrir && s.abrir !== "Elegir") {
        await ir(s.abrir, nuevo);
        return;
      }
      if (nuevo) void leer(nuevo, historial);
    } catch {
      datos({ error: true });
    } finally {
      ocupado.current = false;
    }
  }
  useEffect(() => {
    void ir("Acceso");
  }, []);
  useEffect(() => {
    const sub = BackHandler.addEventListener("hardwareBackPress", () => {
      if (!id) return false;
      mostrar(historial ? id : "");
      return true;
    });
    return () => sub.remove();
  }, [id, historial]);
  const btn = (icon: string, label: string, op: string) => (
    <Pressable
      accessibilityRole="button"
      onPress={() => ir(op)}
      style={[fila, boton, { backgroundColor: tenue }]}
    >
      {ico(icon, 17)}
      {txt(label, 13, true, azul)}
    </Pressable>
  );
  if (!ses?.rol || !menu)
    return (
      <View style={[flex, centro, { backgroundColor: fondo }]}>
        {info.error ? (
          btn("refresh", "Reintentar", "Acceso")
        ) : (
          <ActivityIndicator color={azul} />
        )}
      </View>
    );
  const pedidos = ses.rol === "ALMACENERO",
    valor = pedidos ? info.pendientes : info.avance;
  const lista = () => (
    <>
      <View style={fila}>
        {ico("business")}
        {txt(ses.empresa, 17, true)}
      </View>
      <View style={fila}>
        <View style={flex}>{txt("Elige una obra", 16, true)}</View>
        {btn("refresh", "Actualizar", "Actualizar")}
      </View>
      {ses.obras.map((o) => (
        <Pressable
          key={o.id}
          style={[...card, fila]}
          onPress={() => mostrar(o.id)}
        >
          {ico("apartment")}
          <View style={[flex, { gap: 4 }]}>
            {txt(o.nombre, 16, true)}
            {txt(o.direccion, 13, false, gris)}
          </View>
          {ico("chevron_right")}
        </Pressable>
      ))}
      {!ses.obras.length && (
        <View style={card}>
          {ses.rol === "ADMINISTRADOR" ? (
            <>
              {txt("Empieza con tu primera obra", 17, true)}
              {btn("business", "Ir a Obras", "Obras")}
            </>
          ) : (
            txt(
              "Aún no tienes obras asignadas. Pide al administrador que te asigne una obra.",
            )
          )}
        </View>
      )}
    </>
  );
  const inicio = () => (
    <>
      <View>
        {txt("Inicio", 23, true)}
        {txt(menu.label, 13, false, gris)}
      </View>
      <Pressable accessibilityRole="button" onPress={() => ir("Panel de obra")}>
        <ImageBackground
          source={noche ? require("./noche.png") : require("./plano.png")}
          resizeMode="stretch"
          style={{
            padding: 17,
            borderRadius: 22,
            overflow: "hidden",
            backgroundColor: "#164696",
          }}
        >
          <View style={{ width: "59%", alignItems: "flex-start", gap: 7 }}>
            {txt(
              valor == null
                ? "Resumen de la obra"
                : pedidos
                  ? "Solicitudes pendientes"
                  : "Avance de la obra",
              15,
              true,
              "white",
            )}
            {valor != null &&
              txt(
                pedidos ? String(valor) : Number(valor.toFixed(2)) + " %",
                32,
                true,
                "white",
              )}
            {!pedidos && valor != null && (
              <View
                style={{
                  width: "100%",
                  height: 5,
                  borderRadius: 4,
                  backgroundColor: "#ffffff42",
                }}
              >
                <View
                  style={{
                    width: `${Math.min(100, Math.max(0, valor))}%`,
                    height: 5,
                    backgroundColor: "white",
                    borderRadius: 4,
                  }}
                />
              </View>
            )}
            <View
              style={[
                boton,
                centro,
                { backgroundColor: noche ? "#2363da" : "white" },
              ]}
            >
              {txt("Ver resumen  ›", 13, true, noche ? "white" : "#123f97")}
            </View>
          </View>
        </ImageBackground>
      </Pressable>
      {txt("Accesos rápidos", 16, true)}
      {menu.fast.map(
        (_, i) =>
          i % 2 === 0 && (
            <View key={i} style={[fila, { alignItems: "stretch" }]}>
              {menu.fast.slice(i, i + 2).map((t) => (
                <Pressable
                  key={t}
                  onPress={() => ir(t)}
                  style={[flex, ...card, fila, { padding: 10, minHeight: 62 }]}
                >
                  <View style={[circulo, centro, { backgroundColor: tenue }]}>
                    {ico(t, 20)}
                  </View>
                  <View style={flex}>
                    {txt(
                      t === "Dar acceso al equipo" ? "Dar acceso" : t,
                      13,
                      true,
                    )}
                  </View>
                </Pressable>
              ))}
            </View>
          ),
      )}
      {txt("Secciones", 16, true)}
      {menu.groups.map((g) => (
        <View style={[...card, { padding: 0 }]} key={g.title}>
          <Pressable
            accessibilityRole="button"
            accessibilityState={{ expanded: grupo === g.title }}
            onPress={() => expandir(grupo === g.title ? "" : g.title)}
            style={[fila, { padding: 13 }]}
          >
            {ico(g.icon)}
            <View style={flex}>{txt(g.title, 16, true)}</View>
            {ico(grupo === g.title ? "expand_less" : "expand_more", 22, gris)}
          </Pressable>
          {grupo === g.title &&
            g.items.map((t) => (
              <Pressable
                key={t}
                onPress={() => ir(t)}
                style={[
                  fila,
                  {
                    padding: 14,
                    marginLeft: 24,
                    borderTopWidth: 1,
                    borderColor: borde,
                  },
                ]}
              >
                <View style={flex}>
                  {txt(
                    t === "Materiales"
                      ? "Inventario"
                      : t === "Kardex"
                        ? "Historial de movimientos"
                        : t,
                  )}
                </View>
                {ico("chevron_right")}
              </Pressable>
            ))}
        </View>
      ))}
    </>
  );
  const mats = info.materiales ?? [],
    filas = (info.filas ?? []).filter(
      (x) =>
        (!material || String(x.materialId) === material) &&
        (!tipo || tipo === x.tipo),
    );
  const opciones: Record<string, string> =
    filtro === "material"
      ? {
          "": "Todos los materiales",
          ...Object.fromEntries(mats.map((x) => [String(x.id), x.nombre])),
        }
      : { "": "Todos los tipos", ...tipos };
  const kardex = () => (
    <>
      <View style={[fila, { justifyContent: "space-between" }]}>
        {btn("arrow_back", "Volver", "Inicio")}
        <Pressable
          onPress={() => leer(id, true)}
          style={[fila, boton, { backgroundColor: tenue }]}
        >
          {ico("refresh", 17)}
          {txt("Actualizar", 13, true, azul)}
        </Pressable>
      </View>
      {txt("Historial de movimientos", 21, true)}
      <View style={fila}>
        {["material", "tipo"].map((x) => (
          <Pressable key={x} style={[flex, ...card]} onPress={() => modal(x)}>
            {txt(
              x === "material"
                ? mats.find((m) => String(m.id) === material)?.nombre ||
                    "Todos los materiales"
                : tipos[tipo] || "Todos los tipos",
              13,
            )}
          </Pressable>
        ))}
      </View>
      <Modal visible={!!filtro} transparent onRequestClose={() => modal("")}>
        <Pressable
          onPress={() => modal("")}
          style={[flex, centro, { backgroundColor: "#0007" }]}
        >
          <View style={[...card, { width: "85%", maxHeight: "75%" }]}>
            <ScrollView>
              {Object.entries(opciones).map(([key, value]) => (
                <Pressable
                  key={key}
                  style={{ padding: 15 }}
                  onPress={() => {
                    (filtro === "material" ? filtrar : clase)(key);
                    modal("");
                    mas(-1);
                  }}
                >
                  {txt(value)}
                </Pressable>
              ))}
            </ScrollView>
          </View>
        </Pressable>
      </Modal>
      {!filas.length && !cargando && txt("Sin movimientos para mostrar.")}
      {filas.map((x, i) => {
        const m = mats.find((m) => m.id === x.materialId);
        return (
          <Pressable
            key={i}
            onPress={() => mas(detalle === i ? -1 : i)}
            style={[...card, { gap: 6 }]}
          >
            {txt(m?.nombre || "Material", 16, true)}
            {txt(
              tipos[x.tipo] + " · " + x.cantidad + " " + (m?.unidad || ""),
              14,
              true,
              azul,
            )}
            {txt(fecha(x.fecha), 12, false, gris)}
            {txt(
              "Saldo de " + x.saldoAnterior + " a " + x.saldoPosterior,
              13,
              false,
              gris,
            )}
            {detalle === i &&
              [x.partida, x.zona, x.observacion, x.registradoPor]
                .filter((t) => t && !/^[\w-]{22,}$/.test(t))
                .map((t, j) => <View key={j}>{txt(t!)}</View>)}
            {txt(detalle === i ? "Ver menos" : "Ver más", 13, true, azul)}
          </Pressable>
        );
      })}
    </>
  );
  return (
    <SafeAreaView style={[flex, { backgroundColor: papel }]}>
      <StatusBar barStyle={noche ? "light-content" : "dark-content"} />
      <View style={[barra, fila, { minHeight: 64 }]}>
        {obra ? (
          <>
            <Pressable style={flex} onPress={() => mostrar("")}>
              {txt(obra.nombre, 14, true)}
              {txt(ses.empresa + "  ·  Cambiar obra", 11, false, gris)}
            </Pressable>
            <Pressable
              hitSlop={8}
              accessibilityLabel="Cambiar obra"
              onPress={() => mostrar("")}
            >
              {ico("arrow_drop_down", 19, gris)}
            </Pressable>
            <Pressable
              accessibilityLabel="Notificaciones"
              onPress={() => ir("Notificaciones")}
              style={[centro, { width: 40, height: 42 }]}
            >
              {ico("notifications", 21, gris)}
              {!!info.avisos && (
                <View
                  style={{
                    position: "absolute",
                    right: 5,
                    top: 6,
                    width: 10,
                    height: 10,
                    borderRadius: 5,
                    backgroundColor: "#c92727",
                  }}
                />
              )}
            </Pressable>
          </>
        ) : (
          <View style={flex}>{txt("Mis obras", 23, true)}</View>
        )}
        <Pressable
          accessibilityLabel="Mi perfil"
          onPress={() => ir("Mi perfil")}
          style={[centro, { width: 42, height: 42 }]}
        >
          {ico("account_circle", 26)}
        </Pressable>
      </View>
      <ScrollView
        style={{ backgroundColor: fondo }}
        key={id + historial}
        contentContainerStyle={{ padding: 16, gap: 11 }}
      >
        {cargando && <ActivityIndicator color={azul} />}
        {info.error && (
          <Pressable onPress={() => leer(id, historial)}>
            {txt("Sin conexión. Reintentar", 14, true, azul)}
          </Pressable>
        )}
        {!obra ? lista() : historial ? kardex() : inicio()}
      </ScrollView>
      {obra && (
        <View style={fila}>
          {menu.tabs.map((t) => {
            const on = t === (historial ? "Kardex" : "Inicio");
            return (
              <Pressable
                key={t}
                onPress={() => ir(t)}
                style={[flex, centro, { paddingVertical: 9, gap: 4 }]}
              >
                <View
                  style={[
                    centro,
                    {
                      width: 48,
                      height: 29,
                      borderRadius: 18,
                      backgroundColor: on ? azul : papel,
                    },
                  ]}
                >
                  {ico(t, 20, on ? papel : gris)}
                </View>
                {txt(
                  t === "Evidencias" ? "Fotos" : t,
                  11,
                  true,
                  on ? azul : gris,
                )}
              </Pressable>
            );
          })}
        </View>
      )}
    </SafeAreaView>
  );
}
