import React, { useRef, useState } from "react";
import { Keyboard, Text, View } from "react-native";
import { randomUUID } from "expo-crypto";
import { Material, Movimiento, registrar } from "./api";
import { Button, ErrorText, Field, qty, s } from "./ui";

type Props = {
  token: string;
  obraId: number;
  material: Material;
  onCancel: () => void;
  onSaved: (m: Movimiento) => void;
  onError: (e: unknown) => string;
  onBusy: (b: boolean) => void;
};
export function SalidaForm({
  token,
  obraId,
  material: m,
  onCancel,
  onSaved,
  onError,
  onBusy,
}: Props) {
  const [cantidad, setCantidad] = useState(""),
    [partida, setPartida] = useState(""),
    [zona, setZona] = useState("");
  const [error, setError] = useState(""),
    [busy, setBusy] = useState(false);
  const sending = useRef(false),
    intent = useRef({ signature: "", id: "" });
  async function submit() {
    if (sending.current) return;
    const normalized = cantidad.trim().replace(",", "."),
      value = Number(normalized);
    if (!/^\d{1,12}(\.\d{1,3})?$/.test(normalized) || value <= 0) {
      setError("Ingresa una cantidad positiva de hasta tres decimales.");
      return;
    }
    if (!partida.trim() || !zona.trim()) {
      setError("Indica la partida y la zona de destino.");
      return;
    }
    const data = {
      materialId: m.id,
      tipo: "SALIDA" as const,
      cantidad: value,
      partida: partida.trim(),
      zona: zona.trim(),
    };
    const signature = JSON.stringify(data);
    if (signature !== intent.current.signature)
      intent.current = { signature, id: randomUUID() };
    sending.current = true;
    setBusy(true);
    onBusy(true);
    setError("");
    Keyboard.dismiss();
    try {
      const movement = await registrar(token, obraId, {
        ...data,
        solicitudId: intent.current.id,
      });
      onSaved(movement);
    } catch (e) {
      setError(onError(e));
    } finally {
      sending.current = false;
      setBusy(false);
      onBusy(false);
    }
  }
  return (
    <View style={s.card}>
      <Text style={s.title}>Registrar salida</Text>
      <Text style={s.name}>{m.nombre}</Text>
      <Text style={s.em}>
        Disponible: {qty(m.stockActual)} {m.unidad}
      </Text>
      <Field
        label="Cantidad"
        keyboardType="decimal-pad"
        value={cantidad}
        onChangeText={setCantidad}
        editable={!busy}
      />
      <Field
        label="Partida de destino"
        value={partida}
        onChangeText={setPartida}
        maxLength={150}
        editable={!busy}
      />
      <Field
        label="Zona de la obra"
        value={zona}
        onChangeText={setZona}
        maxLength={150}
        editable={!busy}
      />
      <ErrorText text={error} />
      <Button
        title={busy ? "Guardando…" : "Guardar salida"}
        disabled={busy}
        onPress={submit}
      />
      <Button title="Cancelar" secondary disabled={busy} onPress={onCancel} />
    </View>
  );
}
