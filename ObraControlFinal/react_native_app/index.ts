import { registerRootComponent } from "expo";
import { Platform } from "react-native";
registerRootComponent(
  Platform.OS === "android"
    ? require("./src/Panel").default
    : require("./App").default,
);
