// Totality — Tailwind v3 preset. Use: presets: [require('./brand/css/tailwind.preset.cjs')]
module.exports = { theme: { extend: { colors: { brand: {
  "daylight": {
    "DEFAULT": "#EEEEEA",
    "50": "#FEFEFD",
    "100": "#FCFCFC",
    "200": "#FAFAF8",
    "300": "#F6F6F4",
    "400": "#F2F2EF",
    "500": "#EEEEEA",
    "600": "#CDCDC9",
    "700": "#A7A7A4",
    "800": "#81817E",
    "900": "#5A5A59"
  },
  "penumbra": {
    "DEFAULT": "#2C2C30",
    "50": "#EEEEEE",
    "100": "#DDDDDE",
    "200": "#BBBBBD",
    "300": "#919193",
    "400": "#636366",
    "500": "#2C2C30",
    "600": "#262629",
    "700": "#1F1F22",
    "800": "#18181A",
    "900": "#111112"
  },
  "halflight": {
    "DEFAULT": "#8D8D91",
    "50": "#F6F6F6",
    "100": "#EDEDED",
    "200": "#DBDBDC",
    "300": "#C4C4C6",
    "400": "#ABABAE",
    "500": "#8D8D91",
    "600": "#79797D",
    "700": "#636366",
    "800": "#4C4C4E",
    "900": "#363637"
  },
  "umbra": "#0E0E10",
  "corona": "#FAFAF8"
} }, fontFamily: {"heading": ["Schibsted Grotesk", "system-ui", "sans-serif"], "body": ["IBM Plex Sans", "system-ui", "sans-serif"], "mono": ["JetBrains Mono", "monospace"]} } } };
