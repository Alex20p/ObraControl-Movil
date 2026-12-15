import React from "react";
import {
  ActivityIndicator,
  Pressable,
  StyleSheet,
  Text,
  TextInput,
  TextInputProps,
  View,
} from "react-native";

export const color = {
  navy: "#142e36",
  green: "#086859",
  mint: "#b1edc5",
  ink: "#182f34",
  muted: "#496269",
  paper: "#f1f5f2",
  line: "#ccdcd5",
  amber: "#864600",
};
export const s = StyleSheet.create({
  root: { flex: 1, backgroundColor: color.paper },
  content: {
    width: "100%",
    maxWidth: 720,
    alignSelf: "center",
    padding: 18,
    gap: 14,
  },
  bar: {
    backgroundColor: color.navy,
    paddingHorizontal: 18,
    paddingVertical: 12,
    flexDirection: "row",
    justifyContent: "space-between",
    alignItems: "center",
    gap: 10,
  },
  brand: {
    color: "white",
    fontWeight: "800",
    fontSize: 21,
    letterSpacing: -0.7,
  },
  hero: { backgroundColor: color.navy, borderRadius: 18, padding: 22, gap: 8 },
  heroTitle: {
    fontWeight: "800",
    fontSize: 28,
    color: "white",
    letterSpacing: -1,
  },
  overline: {
    color: color.mint,
    fontSize: 11,
    letterSpacing: 1.5,
    fontWeight: "800",
  },
  card: {
    padding: 17,
    gap: 8,
    backgroundColor: "white",
    borderColor: color.line,
    borderWidth: 1,
    borderRadius: 16,
  },
  title: {
    color: color.ink,
    fontSize: 24,
    fontWeight: "800",
    letterSpacing: -0.6,
  },
  name: { color: color.ink, fontSize: 18, fontWeight: "700" },
  sub: { color: color.muted, fontSize: 14 },
  row: { flexDirection: "row", alignItems: "center", flexWrap: "wrap", gap: 8 },
  em: { color: color.green, fontSize: 18, fontWeight: "800" },
  input: {
    backgroundColor: "white",
    borderWidth: 1,
    borderColor: "#829b94",
    borderRadius: 10,
    minHeight: 46,
    paddingHorizontal: 12,
    paddingVertical: 10,
    color: color.ink,
    fontSize: 16,
  },
  label: { color: color.ink, fontWeight: "600", fontSize: 14 },
  warning: {
    color: color.amber,
    backgroundColor: "#ffebcd",
    paddingHorizontal: 10,
    paddingVertical: 5,
    alignSelf: "flex-start",
    borderRadius: 9,
    fontWeight: "700",
  },
  error: {
    color: "#902d22",
    backgroundColor: "#ffe7e2",
    borderRadius: 10,
    padding: 12,
  },
});
export function Button({
  title,
  onPress,
  secondary = false,
  disabled = false,
}: {
  title: string;
  onPress: () => void;
  secondary?: boolean;
  disabled?: boolean;
}) {
  return (
    <Pressable
      accessibilityRole="button"
      accessibilityState={{ disabled }}
      disabled={disabled}
      onPress={onPress}
      style={({ pressed }) => ({
        minHeight: 44,
        justifyContent: "center",
        alignItems: "center",
        borderRadius: 10,
        paddingHorizontal: 14,
        paddingVertical: 8,
        backgroundColor: secondary ? "white" : color.green,
        borderWidth: 1,
        borderColor: color.green,
        opacity: disabled ? 0.5 : pressed ? 0.75 : 1,
      })}
    >
      <Text
        style={{ fontWeight: "700", color: secondary ? color.green : "white" }}
      >
        {title}
      </Text>
    </Pressable>
  );
}
export function Field({ label, ...props }: TextInputProps & { label: string }) {
  return (
    <View style={{ gap: 5 }}>
      <Text style={s.label}>{label}</Text>
      <TextInput
        {...props}
        accessibilityLabel={label}
        style={s.input}
        placeholderTextColor={color.muted}
      />
    </View>
  );
}
export const ErrorText = ({ text }: { text: string }) =>
  text ? (
    <Text accessibilityRole="alert" style={s.error}>
      {text}
    </Text>
  ) : null;
export const Busy = () => (
  <ActivityIndicator accessibilityLabel="Cargando" color={color.green} />
);
export const qty = (n: number) =>
  n.toLocaleString("es-PE", { maximumFractionDigits: 3 });
