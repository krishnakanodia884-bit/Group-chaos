import { loadFont as loadInstrumentSans } from "@remotion/google-fonts/InstrumentSans";
import { loadFont as loadSourceSans3 } from "@remotion/google-fonts/SourceSans3";
import { loadFont as loadIbmPlexMono } from "@remotion/google-fonts/IBMPlexMono";

export const { fontFamily: displayFont } = loadInstrumentSans("normal", {
  weights: ["600", "700"],
  subsets: ["latin"],
});

export const { fontFamily: bodyFont } = loadSourceSans3("normal", {
  weights: ["400", "600", "700"],
  subsets: ["latin"],
});

export const { fontFamily: monoFont } = loadIbmPlexMono("normal", {
  weights: ["400", "500"],
  subsets: ["latin"],
});
