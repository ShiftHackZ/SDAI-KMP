#!/usr/bin/env node

import { execFileSync } from "node:child_process";
import fs from "node:fs";
import path from "node:path";
import { fileURLToPath } from "node:url";

import {
  additionalOutputSpecs,
  captureProfile,
  validateCapture,
} from "./store_screenshots/profiles.mjs";
import { deviceFrame, framedSize } from "./store_screenshots/device-frame.mjs";
import { shouldRenderCutout } from "./store_screenshots/capture-cutout.mjs";

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const root = path.resolve(__dirname, "..");
const deckFile = path.join(root, "docs", "screenshots", "deck.json");
const svgFontFamily =
  '"Helvetica Neue", "Avenir Next", Helvetica, Arial, sans-serif';
const storeHeadlineFontFamily =
  '"Helvetica Neue", Helvetica, Arial, sans-serif';
const galleryTargetImageCount = 6;

const platformDefaults = {
  android: {
    defaultDevice: "emulator-5554",
    packageByFlavor: {
      playstore: "com.shifthackz.aisdv1.app",
      full: "com.shifthackz.aisdv1.app.full.dev",
      foss: "com.shifthackz.aisdv1.app.foss",
    },
  },
  ios: {
    defaultDevice: "booted",
    bundleId: "com.shifthackz.aisdv1.app",
  },
};

const localeFolders = {
  "en-US": "en-US",
  ru: "ru",
  uk: "uk",
};

const localeTags = {
  "en-US": {
    android: "en",
    iosLanguage: "en",
    iosLocale: "en_US",
  },
  ru: {
    android: "ru",
    iosLanguage: "ru",
    iosLocale: "ru_RU",
  },
  uk: {
    android: "uk",
    iosLanguage: "uk",
    iosLocale: "uk_UA",
  },
};

const outputSpecs = {
  ...additionalOutputSpecs(root),
  fastlane: {
    label: "F-Droid fastlane phone screenshots",
    width: 778,
    height: 1440,
    type: "store",
    platform: "android",
    dir: (locale) =>
      path.join(
        root,
        "fastlane",
        "metadata",
        "android",
        localeFolders[locale],
        "images",
        "phoneScreenshots",
      ),
    file: (_slide, index) => `${index + 1}.png`,
  },
  googleplay: {
    label: "Google Play phone screenshots",
    width: 1080,
    height: 1920,
    type: "store",
    platform: "android",
    dir: (locale) =>
      path.join(
        root,
        "docs",
        "screenshots",
        "googleplay",
        localeFolders[locale],
        "phoneScreenshots",
      ),
    file: (slide, index) =>
      `${String(index + 1).padStart(2, "0")}-${slide.id}.png`,
  },
  appstore: {
    label: "App Store iPhone 6.9 screenshots",
    width: 1320,
    height: 2868,
    type: "store",
    platform: "ios",
    dir: (locale) =>
      path.join(
        root,
        "docs",
        "screenshots",
        "appstore",
        localeFolders[locale],
        "iphone-6.9",
      ),
    file: (slide, index) =>
      `${String(index + 1).padStart(2, "0")}-${slide.id}.png`,
  },
  site: {
    label: "Website banners",
    width: 1600,
    height: 900,
    type: "site",
    platform: "ios",
    dir: () => path.join(root, "docs", "screenshots", "site", "ios", "en-US"),
    file: (slide, index) =>
      `${String(index + 1).padStart(2, "0")}-${slide.id}.png`,
  },
};

const readmeRows = [
  {
    file: path.join(root, "docs", "screenshots", "site", "readme-row-1.png"),
    slides: [0, 1, 2],
  },
  {
    file: path.join(root, "docs", "screenshots", "site", "readme-row-2.png"),
    slides: [3, 4, 5],
  },
];

const featureSpecs = {
  fastlane: { width: 512, height: 250 },
  googleplay: { width: 1024, height: 500 },
};

function parseArgs(argv) {
  const args = { _: [] };
  for (let i = 0; i < argv.length; i += 1) {
    const item = argv[i];
    if (!item.startsWith("--")) {
      args._.push(item);
      continue;
    }

    const raw = item.slice(2);
    if (raw.startsWith("no-")) {
      args[raw.slice(3)] = false;
      continue;
    }

    const eq = raw.indexOf("=");
    if (eq >= 0) {
      args[raw.slice(0, eq)] = raw.slice(eq + 1);
      continue;
    }

    const next = argv[i + 1];
    if (next && !next.startsWith("--")) {
      args[raw] = next;
      i += 1;
    } else {
      args[raw] = true;
    }
  }
  return args;
}

function readDeck() {
  return JSON.parse(fs.readFileSync(deckFile, "utf8"));
}

function canonicalLocale(value = "en-US") {
  const normalized = String(value).replace("_", "-").toLowerCase();
  if (normalized.startsWith("ru")) return "ru";
  if (normalized.startsWith("uk")) return "uk";
  return "en-US";
}

function list(value, fallback) {
  if (value === undefined || value === true || value === "") return fallback;
  return String(value)
    .split(",")
    .map((item) => item.trim())
    .filter(Boolean);
}

function mkdirp(dir) {
  fs.mkdirSync(dir, { recursive: true });
}

function executablePath(command) {
  const pathEnv = process.env.PATH || "";
  for (const dir of pathEnv.split(path.delimiter)) {
    const candidate = path.join(dir, command);
    try {
      fs.accessSync(candidate, fs.constants.X_OK);
      return candidate;
    } catch {
      // Continue looking through PATH.
    }
  }
  return null;
}

function requireCommand(command, installHint) {
  const found = executablePath(command);
  if (found) return found;
  const hint = installHint ? `\n${installHint}` : "";
  throw new Error(`Required command not found: ${command}${hint}`);
}

function run(command, args, options = {}) {
  execFileSync(command, args, {
    cwd: root,
    stdio: options.stdio || "inherit",
    env: { ...process.env, ...(options.env || {}) },
  });
}

function tryRun(command, args) {
  try {
    run(command, args);
    return true;
  } catch {
    return false;
  }
}

function escapeXml(value) {
  return String(value)
    .replaceAll("&", "&amp;")
    .replaceAll("<", "&lt;")
    .replaceAll(">", "&gt;")
    .replaceAll('"', "&quot;");
}

function yamlString(value) {
  return JSON.stringify(String(value));
}

function pngSize(file) {
  const buffer = fs.readFileSync(file);
  if (buffer.length < 24 || buffer.readUInt32BE(0) !== 0x89504e47) {
    throw new Error(`${path.relative(root, file)} is not a PNG file`);
  }
  return {
    width: buffer.readUInt32BE(16),
    height: buffer.readUInt32BE(20),
  };
}

function imageHref(file) {
  return `data:image/png;base64,${fs.readFileSync(file).toString("base64")}`;
}

function slideCopy(deck, locale, slideId) {
  const localeDeck = deck.locales[locale];
  const copy = localeDeck?.slides?.[slideId];
  if (!copy) {
    throw new Error(
      `Missing localized copy for ${locale}/${slideId} in ${path.relative(
        root,
        deckFile,
      )}`,
    );
  }
  return copy;
}

function labels(deck, locale) {
  const result = deck.locales[locale]?.labels;
  if (!result) throw new Error(`Missing labels for ${locale}`);
  return result;
}

function rawDirFor(platform, locale, args) {
  return path.resolve(
    root,
    args["raw-dir"] ||
      path.join(
        "docs",
        "screenshots",
        "raw",
        platform,
        ...(args["form-factor"] &&
        !["iphone", "phone"].includes(args["form-factor"])
          ? [args["form-factor"]]
          : []),
        localeFolders[locale],
      ),
  );
}

function rawFileFor(rawDir, slide, index) {
  return path.join(
    rawDir,
    `${String(index + 1).padStart(2, "0")}-${slide.id}.png`,
  );
}

function screenshotSlides(deck, profile) {
  return deck.slides
    .map((slide, index) => ({ slide, index }))
    .filter(
      ({ slide }) => !profile.slides || profile.slides.includes(slide.id),
    );
}

function screenshotStemFor(rawDir, slide, index) {
  const file = rawFileFor(rawDir, slide, index);
  return path.relative(root, file).replace(/\.png$/i, "");
}

function sourceForSlide(rawDir, slide, index) {
  const file = rawFileFor(rawDir, slide, index);
  if (!fs.existsSync(file)) {
    throw new Error(
      `Missing raw simulator screenshot: ${path.relative(root, file)}\n` +
        `Run capture first, for example:\n` +
        `  node scripts/generate_store_screenshots.mjs capture --platform android --locale en-US --package com.shifthackz.aisdv1.app.full.dev`,
    );
  }
  return { file, size: pngSize(file) };
}

function waitForFoldableDisplay(deviceArgs, { width, height }) {
  const expected = `${width}x${height}`;
  let actual;
  for (let attempt = 0; attempt < 10; attempt += 1) {
    const output = execFileSync("adb", [...deviceArgs, "shell", "wm", "size"], {
      encoding: "utf8",
    });
    actual = [...output.matchAll(/(?:Physical|Override) size: (\d+x\d+)/g)].at(
      -1,
    )?.[1];
    if (actual === expected) return;
    run("adb", [...deviceArgs, "shell", "sleep", "0.5"]);
  }
  throw new Error(
    `Active foldable display is ${actual ?? "unknown"}, expected ${expected}. Check the emulator hardware profile and posture support.`,
  );
}

function prepareAndroid({ args, packageName, locale, profile }) {
  requireCommand(
    "adb",
    "Install Android platform tools or make sure adb is in PATH.",
  );
  const device = args.device || platformDefaults.android.defaultDevice;
  const deviceArgs = device ? ["-s", device] : [];
  const shouldReset =
    args.prepare !== "existing" &&
    args.reset !== false &&
    args["keep-state"] !== true;
  const tag = localeTags[locale].android;

  if (profile.foldable) {
    run("adb", [
      ...deviceArgs,
      "shell",
      "settings",
      "put",
      "system",
      "fold_lock_behavior_setting",
      "stay_awake_on_fold_key",
    ]);
    run("adb", [...deviceArgs, "emu", profile.foldable.posture]);
    run("adb", [...deviceArgs, "shell", "input", "keyevent", "KEYCODE_WAKEUP"]);
    run("adb", [...deviceArgs, "shell", "wm", "dismiss-keyguard"]);
  }
  run("adb", [...deviceArgs, "shell", "wm", "user-rotation", "lock", "0"]);
  if (profile.foldable) waitForFoldableDisplay(deviceArgs, profile.foldable);

  tryRun("adb", [...deviceArgs, "shell", "input", "keyevent", "KEYCODE_BACK"]);
  tryRun("adb", [...deviceArgs, "shell", "input", "keyevent", "KEYCODE_BACK"]);

  if (shouldReset) {
    run("adb", [...deviceArgs, "shell", "pm", "clear", packageName]);
  }

  for (const setting of [
    "window_animation_scale",
    "transition_animation_scale",
    "animator_duration_scale",
  ]) {
    tryRun("adb", [
      ...deviceArgs,
      "shell",
      "settings",
      "put",
      "global",
      setting,
      "0",
    ]);
  }

  if (args["light-theme"] !== false) {
    tryRun("adb", [...deviceArgs, "shell", "cmd", "uimode", "night", "no"]);
    tryRun("adb", [
      ...deviceArgs,
      "shell",
      "settings",
      "put",
      "secure",
      "ui_night_mode",
      "1",
    ]);
  }

  if (
    !tryRun("adb", [
      ...deviceArgs,
      "shell",
      "cmd",
      "locale",
      "set-app-locales",
      packageName,
      "--user",
      "0",
      "--locales",
      tag,
    ])
  ) {
    tryRun("adb", [
      ...deviceArgs,
      "shell",
      "cmd",
      "locale",
      "set-app-locales",
      packageName,
      tag,
    ]);
  }

  if (args["demo-status-bar"] !== false) {
    tryRun("adb", [
      ...deviceArgs,
      "shell",
      "settings",
      "put",
      "global",
      "sysui_demo_allowed",
      "1",
    ]);
    tryRun("adb", [
      ...deviceArgs,
      "shell",
      "am",
      "broadcast",
      "-a",
      "com.android.systemui.demo",
      "-e",
      "command",
      "enter",
    ]);
    tryRun("adb", [
      ...deviceArgs,
      "shell",
      "am",
      "broadcast",
      "-a",
      "com.android.systemui.demo",
      "-e",
      "command",
      "clock",
      "-e",
      "hhmm",
      "0941",
    ]);
    tryRun("adb", [
      ...deviceArgs,
      "shell",
      "am",
      "broadcast",
      "-a",
      "com.android.systemui.demo",
      "-e",
      "command",
      "battery",
      "-e",
      "level",
      "100",
      "-e",
      "plugged",
      "false",
    ]);
    tryRun("adb", [
      ...deviceArgs,
      "shell",
      "am",
      "broadcast",
      "-a",
      "com.android.systemui.demo",
      "-e",
      "command",
      "network",
      "-e",
      "wifi",
      "show",
      "-e",
      "level",
      "4",
      "-e",
      "mobile",
      "show",
      "-e",
      "datatype",
      "5g",
      "-e",
      "sims",
      "1",
    ]);
  }
}

function prepareIos({ args, bundleId }) {
  requireCommand(
    "xcrun",
    "Install Xcode command line tools or make sure xcrun is in PATH.",
  );
  const device = args.device || platformDefaults.ios.defaultDevice;
  tryRun("xcrun", ["simctl", "terminate", device, bundleId]);
  if (args["light-theme"] !== false) {
    tryRun("xcrun", ["simctl", "ui", device, "appearance", "light"]);
  }
  tryRun("xcrun", [
    "simctl",
    "status_bar",
    device,
    "override",
    "--time",
    "9:41",
    "--wifiBars",
    "3",
    "--cellularBars",
    "4",
    "--batteryState",
    "charged",
    "--batteryLevel",
    "100",
  ]);
}

function setupDemoFlow(deck, locale, prepareMode) {
  if (prepareMode === "existing") return [];
  const l = labels(deck, locale);
  return [
    ...onboardingFlow(l),
    ...maybeTap(l.startFresh),
    ...waitDone(),
    ...tap(l.next),
    ...waitDone(1500),
    ...hideKeyboard(),
    ...waitVisible(l.demoMode, 45000),
    ...tap(l.demoMode),
    ...waitDone(),
    ...tap(l.connect),
    "- runFlow:",
    "    when:",
    `      visible: ${yamlString(l.demoTitle)}`,
    "    commands:",
    "      - scrollUntilVisible:",
    "          element:",
    `            text: ${yamlString(l.demoUnderstand)}`,
    "          direction: DOWN",
    `      - tapOn: ${yamlString(l.demoUnderstand)}`,
    "      - scrollUntilVisible:",
    "          element:",
    `            text: ${yamlString(l.demoFeedback)}`,
    "          direction: DOWN",
    `      - tapOn: ${yamlString(l.demoFeedback)}`,
    `      - tapOn: ${yamlString(l.demoContinue)}`,
    ...waitVisible(l.txt2img, 45000),
  ];
}

function onboardingFlow(l) {
  const commands = [...waitVisible(l.next, 45000)];
  for (let index = 0; index < 5; index += 1) {
    commands.push(
      "- tapOn:",
      `    text: ${yamlString(l.next)}`,
      `    index: ${index === 1 ? 1 : 0}`,
      ...waitDone(1500),
    );
  }
  return commands;
}

function tap(text) {
  return [`- tapOn: ${yamlString(text)}`];
}

function tapPoint(point) {
  return ["- tapOn:", `    point: ${yamlString(point)}`];
}

function waitVisible(text, timeout = 20000) {
  return [
    "- extendedWaitUntil:",
    `    visible: ${yamlString(text)}`,
    `    timeout: ${timeout}`,
  ];
}

function waitDone(timeout = 5000) {
  return ["- waitForAnimationToEnd:", `    timeout: ${timeout}`];
}

function take(rawDir, slide, index) {
  return [
    `- takeScreenshot: ${yamlString(screenshotStemFor(rawDir, slide, index))}`,
  ];
}

function takeNamed(rawDir, name) {
  const file = path.join(rawDir, `${name}.png`);
  return [
    `- takeScreenshot: ${yamlString(
      path.relative(root, file).replace(/\.png$/i, ""),
    )}`,
  ];
}

function maybeTap(text) {
  return ["- tapOn:", `    text: ${yamlString(text)}`, "    optional: true"];
}

function hideKeyboard() {
  return ["- hideKeyboard"];
}

function fillPromptFlow(localeDeck, l, prepareMode) {
  if (prepareMode === "existing")
    return [
      ...tap(l.txt2img),
      ...waitVisible(l.textToImageTitle),
      ...maybeTap(l.showAdvanced),
    ];
  return [
    ...tap(l.txt2img),
    ...waitVisible(l.textToImageTitle, 20000),
    ...waitDone(),
    ...tap(l.promptHint),
    `- inputText: ${yamlString(`${localeDeck.mockPrompt},`)}`,
    ...hideKeyboard(),
    ...tap(l.negativePromptHint),
    `- inputText: ${yamlString(`${localeDeck.mockNegativePrompt},`)}`,
    ...hideKeyboard(),
    ...tap(l.textToImageTitle),
    ...waitDone(),
    ...maybeTap(l.showAdvanced),
    ...waitDone(),
  ];
}

function extraGenerationsFlow(l, count = 2) {
  const commands = [];
  for (let index = 0; index < count; index += 1) {
    commands.push(
      ...tap(l.generate),
      ...waitVisible(l.close, 90000),
      ...waitDone(9000),
      ...tap(l.close),
      ...waitDone(3000),
    );
  }
  return commands;
}

function lookAndFeelFlow(l, rawDir) {
  return [
    ...tap(l.back),
    ...waitVisible(l.settings, 20000),
    ...waitDone(),
    ...appearanceFlow(l, rawDir),
  ];
}

function appearanceFlow(l, rawDir, shouldSaveLightVariant = true) {
  return [
    "- scrollUntilVisible:",
    "    element:",
    `      text: ${yamlString(l.accentColor)}`,
    "    direction: DOWN",
    "    centerElement: true",
    "    timeout: 45000",
    ...waitDone(),
    ...(shouldSaveLightVariant ? takeNamed(rawDir, "settings-light") : []),
    ...takeNamed(rawDir, "05-settings"),
  ];
}

function buildMaestroFlow({
  deck,
  platform,
  locale,
  appId,
  rawDir,
  args,
  profile,
}) {
  const l = labels(deck, locale);
  const localeDeck = deck.locales[locale];
  const prepareMode = args.prepare || "demo";
  const shouldReset =
    args.prepare !== "existing" &&
    args.reset !== false &&
    args["keep-state"] !== true;
  const shouldClearStateOnLaunch = platform === "android" ? false : shouldReset;
  const slidesById = new Map(
    screenshotSlides(deck, profile).map((entry) => [entry.slide.id, entry]),
  );
  const takeSlide = (id) => {
    const entry = slidesById.get(id);
    return entry ? take(rawDir, entry.slide, entry.index) : [];
  };
  if (args.section === "appearance") {
    return (
      [
        `appId: ${yamlString(appId)}`,
        "---",
        "- launchApp:",
        `    clearState: ${shouldClearStateOnLaunch ? "true" : "false"}`,
        "    stopApp: true",
        ...setupDemoFlow(deck, locale, prepareMode),
        ...tap(l.settings),
        ...waitVisible(l.settings),
        ...appearanceFlow(l, rawDir, !profile.foldable),
      ].join("\n") + "\n"
    );
  }
  const output = [
    `appId: ${yamlString(appId)}`,
    "---",
    "- launchApp:",
    `    clearState: ${shouldClearStateOnLaunch ? "true" : "false"}`,
    "    stopApp: true",
    ...setupDemoFlow(deck, locale, prepareMode),
    ...fillPromptFlow(localeDeck, l, prepareMode),
    ...takeSlide("controls"),
  ];

  const hasGallery = slidesById.has("gallery") || slidesById.has("open");
  const hasSettings = slidesById.has("settings");
  const hasProviders = slidesById.has("providers");
  if (slidesById.has("create")) {
    output.push(
      ...tap(l.generate),
      ...waitVisible(l.close, 90000),
      ...waitDone(9000),
      ...takeSlide("create"),
      ...tap(l.close),
      ...waitDone(3000),
    );
  }
  if (hasGallery) {
    const generationCount =
      galleryTargetImageCount - Number(slidesById.has("create"));
    output.push(
      ...extraGenerationsFlow(l, generationCount),
      ...tap(l.gallery),
      ...waitVisible(l.gallery, 20000),
      ...waitDone(12000),
      ...takeSlide("gallery"),
      ...tapPoint("72%,30%"),
      ...waitVisible(l.galleryDetails, 30000),
      ...waitDone(9000),
      ...tap(l.galleryInfo),
      ...waitDone(),
      ...takeSlide("open"),
      ...tap(l.back),
      ...waitVisible(l.gallery, 20000),
      ...waitDone(),
    );
  }
  if (hasSettings || hasProviders) {
    output.push(...tap(l.settings), ...waitVisible(l.settings, 20000));
  }
  if (hasProviders) {
    output.push(
      ...tap(l.configuration),
      ...waitVisible(l.setProvider, 20000),
      ...waitDone(2000),
      ...takeSlide("providers"),
    );
  }
  if (hasSettings) {
    output.push(
      ...(hasProviders
        ? lookAndFeelFlow(l, rawDir)
        : appearanceFlow(l, rawDir, false)),
    );
  }

  if (platform === "ios") {
    output.splice(3, 0, "    permissions:", "      photos: allow");
  }

  return `${output.join("\n")}\n`;
}

function capture(args) {
  const deck = readDeck();
  const platform = args.platform || deck.defaultPlatform || "android";
  const locale = canonicalLocale(args.locale || deck.defaultLocale);
  const profile = captureProfile(platform, args["form-factor"]);
  if (profile.foldable && !args.device && !args["dry-run"]) {
    throw new Error(
      "Android foldable capture requires an explicit --device serial",
    );
  }
  if (
    args.section === "appearance" &&
    profile.slides &&
    !profile.slides.includes("settings")
  ) {
    throw new Error(
      `${profile.key} has no Settings screenshot; use foldable-square for --section appearance`,
    );
  }
  const rawDir = rawDirFor(platform, locale, args);
  mkdirp(rawDir);

  let appId;
  if (platform === "android") {
    const flavor = args.flavor || "full";
    appId =
      args.package ||
      platformDefaults.android.packageByFlavor[flavor] ||
      platformDefaults.android.packageByFlavor.full;
  } else if (platform === "ios") {
    appId = args.bundle || platformDefaults.ios.bundleId;
  } else {
    throw new Error(`Unknown platform: ${platform}`);
  }

  const flowDir = path.resolve(
    args["flow-dir"] || path.join(root, "tmp", "store-screenshots", "maestro"),
  );
  mkdirp(flowDir);
  const flowFile = path.join(
    flowDir,
    `${platform}-${args["form-factor"] || "phone"}-${locale}.yaml`,
  );
  fs.writeFileSync(
    flowFile,
    buildMaestroFlow({ deck, platform, locale, appId, rawDir, args, profile }),
  );

  if (args["dry-run"]) {
    console.log(`Wrote ${path.relative(root, flowFile)}`);
    return;
  }

  if (platform === "ios" && args["capture-backend"] !== "maestro") {
    if (!args.device || args.device === "booted")
      throw new Error("Native iOS capture requires an explicit --device UDID");
    const configFile = path.join(flowDir, `${profile.key}-${locale}.json`);
    fs.writeFileSync(
      configFile,
      JSON.stringify({
        device: args.device,
        section: args.section,
        profile: profile.key,
        bundle: appId,
        language: localeTags[locale].iosLanguage,
        locale: localeTags[locale].iosLocale,
        labels: labels(deck, locale),
        prompt: deck.locales[locale].mockPrompt,
        shouldUseLightTheme: args["light-theme"] !== false,
        output: rawDir,
        display: Number(
          args["ios-display"] || (profile.key === "duo-inner" ? 3 : 1),
        ),
        prepare: args.prepare || "demo",
        shouldReset:
          args.section !== "appearance" &&
          args.prepare !== "existing" &&
          args.reset !== false &&
          args["keep-state"] !== true,
      }),
    );
    run("python3", [
      path.join(__dirname, "store_screenshots", "capture_ios.py"),
      configFile,
    ]);
    deck.slides.forEach((slide, index) =>
      validateCapture(profile, pngSize(rawFileFor(rawDir, slide, index))),
    );
    return;
  }
  requireCommand(
    "maestro",
    "Install Maestro before capturing Android screens.",
  );

  if (platform === "android") {
    prepareAndroid({ args, packageName: appId, locale, profile });
  } else {
    prepareIos({ args, bundleId: appId });
  }

  const maestroArgs = ["test", "--platform", platform];
  if (args.device) {
    maestroArgs.push("--udid", args.device);
  }
  maestroArgs.push(flowFile);
  run("maestro", maestroArgs);

  const slides = screenshotSlides(deck, profile).filter(
    ({ slide }) =>
      !profile.foldable ||
      args.section !== "appearance" ||
      slide.id === "settings",
  );
  slides.forEach(({ slide, index }) => {
    validateCapture(profile, pngSize(rawFileFor(rawDir, slide, index)));
  });

  console.log(
    `Captured ${
      slides.length
    } raw ${platform} screenshots into ${path.relative(root, rawDir)}`,
  );
}

function defs(id, theme) {
  const [start, mid, end] = theme.background;
  return `
    <defs>
      <linearGradient id="bg-${id}" x1="0" y1="0" x2="1" y2="1">
        <stop offset="0" stop-color="${start}"/>
        <stop offset="0.55" stop-color="${mid}"/>
        <stop offset="1" stop-color="${end}"/>
      </linearGradient>
      <linearGradient id="shine-${id}" x1="0" y1="0" x2="1" y2="1">
        <stop offset="0" stop-color="#ffffff" stop-opacity="0.28"/>
        <stop offset="1" stop-color="#ffffff" stop-opacity="0"/>
      </linearGradient>
      <pattern id="grid-${id}" width="64" height="64" patternUnits="userSpaceOnUse">
        <path d="M 64 0 L 0 0 0 64" fill="none" stroke="${theme.ink}" stroke-width="1" opacity="0.08"/>
      </pattern>
      <filter id="shadow-${id}" x="-30%" y="-20%" width="160%" height="150%">
        <feDropShadow dx="0" dy="26" stdDeviation="30" flood-color="#000000" flood-opacity="0.34"/>
      </filter>
    </defs>
  `;
}

function background(id, width, height, theme) {
  const band = `M ${width * 0.52} 0 L ${width} 0 L ${width} ${
    height * 0.55
  } L ${width * 0.18} ${height} L 0 ${height} L 0 ${height * 0.78} Z`;
  const thin = `M ${width * 0.72} 0 L ${width} 0 L ${width} ${height} L ${
    width * 0.5
  } ${height} Z`;
  return `
    <rect width="${width}" height="${height}" fill="url(#bg-${id})"/>
    <path d="${band}" fill="url(#shine-${id})"/>
    <path d="${thin}" fill="${theme.accent}" opacity="0.12"/>
    <rect width="${width}" height="${height}" fill="url(#grid-${id})"/>
  `;
}

function renderStoreHeadline({ x, y, width, copy, theme, scale = 1 }) {
  const longestLine = Math.max(
    ...copy.headline.map((line) => [...line].length),
  );
  const headlineSize = Math.round(
    Math.min(122 * scale, width / (longestLine * 0.62)),
  );
  const lineHeight = Math.round(headlineSize * 1.08);
  const lines = copy.headline.map(
    (line, index) =>
      `<text x="${x}" y="${
        y + index * lineHeight
      }" text-anchor="middle" fill="${theme.ink}" font-family="${escapeXml(
        storeHeadlineFontFamily,
      )}" font-size="${headlineSize}" font-weight="900">${escapeXml(
        line,
      )}</text>`,
  );
  return lines.join("\n");
}

function phoneFrame({
  id,
  platform,
  source,
  x,
  y,
  width,
  kind = "phone",
  profile = platform === "ios" ? "iphone" : "phone",
}) {
  return deviceFrame({
    id,
    sourceHref: imageHref(source.file),
    sourceSize: source.size,
    platform,
    profile,
    shouldRenderCutout: shouldRenderCutout(source, profile),
    x,
    y,
    width,
    kind,
  });
}

function renderStoreSvg({ deck, platform, locale, slide, source, spec }) {
  const id = `${platform}-${locale}-${slide.id}-${spec.width}`;
  const copy = slideCopy(deck, locale, slide.id);
  const theme = slide.theme;
  const { width, height } = spec;
  const profile = captureProfile(platform, spec.profile);
  const isLandscape = width > height;
  const phoneTop = Math.round(height * (isLandscape ? 0.04 : 0.23));
  const availableWidth = width * (isLandscape ? 0.6 : 0.91);
  const availableHeight = height - phoneTop - height * 0.04;
  const unitHeight = framedSize(
    source.size,
    1,
    profile.kind,
    profile.key,
  ).height;
  const phoneWidth = Math.min(availableWidth, availableHeight / unitHeight);
  const phoneHeight = framedSize(
    source.size,
    phoneWidth,
    profile.kind,
    profile.key,
  ).height;
  const phoneX = isLandscape
    ? width - phoneWidth - width * 0.035
    : (width - phoneWidth) / 2;
  const phoneY = isLandscape ? (height - phoneHeight) / 2 : phoneTop;
  const textX = isLandscape ? width * 0.19 : width / 2;
  const textY = height * (isLandscape ? 0.44 : 0.075);
  const textScale = (isLandscape ? width * 0.38 : width) / 1240;

  return `
    <svg xmlns="http://www.w3.org/2000/svg" width="${width}" height="${height}" viewBox="0 0 ${width} ${height}" font-family="${escapeXml(
      svgFontFamily,
    )}">
      ${defs(id, theme)}
      ${background(id, width, height, theme)}
      ${renderStoreHeadline({
        x: textX,
        y: textY,
        width: width * (isLandscape ? 0.33 : 0.86),
        copy,
        theme,
        scale: textScale,
      })}
      ${phoneFrame({
        id,
        platform,
        source,
        x: phoneX,
        y: phoneY,
        width: phoneWidth,
        kind: profile.kind,
        profile: profile.key,
      })}
    </svg>
  `;
}

function renderFramedSvg({ source, spec, id, kind }) {
  const width = spec.width * (spec.profile === "foldable-outer" ? 0.9 : 0.94);
  const size = framedSize(source.size, width, kind, spec.profile);
  const fit = Math.min(1, (spec.height * 0.95) / size.height);
  const deviceWidth = width * fit;
  const deviceHeight = size.height * fit;
  return `<svg xmlns="http://www.w3.org/2000/svg" width="${spec.width}" height="${spec.height}" viewBox="0 0 ${spec.width} ${spec.height}">
    ${defs(id, { background: ["#161921", "#161921", "#161921"], ink: "#fff", accent: "#fff" })}
    <rect width="100%" height="100%" fill="#161921"/>
    ${phoneFrame({ id, platform: spec.platform, profile: spec.profile, source, x: (spec.width - deviceWidth) / 2, y: (spec.height - deviceHeight) / 2, width: deviceWidth, kind })}
  </svg>`;
}

function renderSiteSvg({ platform, locale, slide, source, spec }) {
  const id = `site-${platform}-${locale}-${slide.id}`;
  const theme = slide.theme;
  const { width, height } = spec;
  const phoneHeight = height - 88;
  const profile = captureProfile(platform, spec.profile);
  const phoneWidth =
    phoneHeight / framedSize(source.size, 1, profile.kind, profile.key).height;
  const phoneY = Math.round((height - phoneHeight) / 2);
  const phoneX = width - phoneWidth - 136;

  return `
    <svg xmlns="http://www.w3.org/2000/svg" width="${width}" height="${height}" viewBox="0 0 ${width} ${height}" font-family="${escapeXml(
      svgFontFamily,
    )}">
      ${defs(id, theme)}
      ${background(id, width, height, theme)}
      ${phoneFrame({
        id,
        platform,
        source,
        x: phoneX,
        y: phoneY,
        width: phoneWidth,
      })}
    </svg>
  `;
}

function renderFeatureGraphic({ deck, locale, target }) {
  const spec = featureSpecs[target];
  if (!spec) return;
  const copy = deck.locales[locale]?.featureGraphic;
  if (!copy) throw new Error(`Missing feature graphic copy for ${locale}`);

  const { width, height } = spec;
  const id = `feature-${target}-${locale}`;
  const theme = {
    background: ["#17151f", "#29264b", "#139fb3"],
    accent: "#42d3d6",
    ink: "#ffffff",
    muted: "#d7d4e9",
  };
  const iconFile = path.join(root, "docs", "assets", "sdai.png");
  const iconSize = Math.round(height * 0.62);
  const iconX = Math.round(width * 0.08);
  const iconY = Math.round((height - iconSize) / 2);
  const textX = iconX + iconSize + Math.round(width * 0.065);
  const titleSize = Math.round(height * 0.24);
  const lineSize = Math.round(height * (locale === "en-US" ? 0.084 : 0.068));
  const smallSize = Math.round(height * 0.058);
  const dir =
    target === "fastlane"
      ? path.join(
          root,
          "fastlane",
          "metadata",
          "android",
          localeFolders[locale],
          "images",
        )
      : path.join(
          root,
          "docs",
          "screenshots",
          "googleplay",
          localeFolders[locale],
        );
  mkdirp(dir);

  const { headline, subline } = copy;
  const svg = `
    <svg xmlns="http://www.w3.org/2000/svg" width="${width}" height="${height}" viewBox="0 0 ${width} ${height}" font-family="${escapeXml(
      svgFontFamily,
    )}">
      ${defs(id, theme)}
      ${background(id, width, height, theme)}
      <defs>
        <clipPath id="feature-icon-${id}">
          <rect x="${iconX}" y="${iconY}" width="${iconSize}" height="${iconSize}" rx="${Math.round(
            iconSize * 0.22,
          )}"/>
        </clipPath>
      </defs>
      <rect x="${iconX}" y="${iconY}" width="${iconSize}" height="${iconSize}" rx="${Math.round(
        iconSize * 0.22,
      )}" fill="#ffffff" opacity="0.94" filter="url(#shadow-${id})"/>
      <image href="${imageHref(
        iconFile,
      )}" x="${iconX}" y="${iconY}" width="${iconSize}" height="${iconSize}" preserveAspectRatio="xMidYMid meet" clip-path="url(#feature-icon-${id})"/>
      <text x="${textX}" y="${Math.round(height * 0.41)}" fill="${
        theme.ink
      }" font-size="${titleSize}" font-weight="800">SDAI</text>
      <text x="${textX}" y="${Math.round(height * 0.61)}" fill="${
        theme.accent
      }" font-size="${lineSize}" font-weight="800">${escapeXml(headline)}</text>
      <text x="${textX}" y="${Math.round(height * 0.78)}" fill="${
        theme.muted
      }" font-size="${smallSize}" font-weight="600">${escapeXml(subline)}</text>
    </svg>
  `;

  renderSvg(svg, path.join(dir, "featureGraphic.png"));

  if (target === "fastlane") {
    fs.copyFileSync(iconFile, path.join(dir, "icon.png"));
  }
}

function renderSvg(svg, outFile) {
  mkdirp(path.dirname(outFile));
  mkdirp(path.join("/tmp", "sdai-fontconfig-cache"));
  const tempFile = path.join(
    path.dirname(outFile),
    `.${path.basename(outFile)}.svg`,
  );
  fs.writeFileSync(tempFile, svg);
  try {
    run("rsvg-convert", ["--format", "png", "--output", outFile, tempFile], {
      env: { XDG_CACHE_HOME: path.join("/tmp", "sdai-fontconfig-cache") },
    });
  } finally {
    fs.rmSync(tempFile, { force: true });
  }
}

function renderReadmeRows(deck) {
  const spec = outputSpecs.appstore;
  const sourceDir = spec.dir("en-US", "ios");
  const rowWidth = spec.width * 3;
  const rowHeight = spec.height;
  const missing = [];

  for (const row of readmeRows) {
    for (const slideIndex of row.slides) {
      const slide = deck.slides[slideIndex];
      const file = path.join(sourceDir, spec.file(slide, slideIndex));
      if (!fs.existsSync(file)) missing.push(path.relative(root, file));
    }
  }

  if (missing.length) {
    console.warn(
      `Skipped README screenshot rows. Missing iOS App Store screenshots:\n- ${missing.join(
        "\n- ",
      )}`,
    );
    return;
  }

  readmeRows.forEach((row) => {
    const images = row.slides
      .map((slideIndex, column) => {
        const slide = deck.slides[slideIndex];
        const file = path.join(sourceDir, spec.file(slide, slideIndex));
        const size = pngSize(file);
        if (size.width !== spec.width || size.height !== spec.height) {
          throw new Error(
            `${path.relative(root, file)} is ${size.width}x${
              size.height
            }, expected ${spec.width}x${spec.height}`,
          );
        }
        return `<image href="${imageHref(file)}" x="${
          column * spec.width
        }" y="0" width="${spec.width}" height="${spec.height}"/>`;
      })
      .join("\n");

    const svg = `
      <svg xmlns="http://www.w3.org/2000/svg" width="${rowWidth}" height="${rowHeight}" viewBox="0 0 ${rowWidth} ${rowHeight}">
        ${images}
      </svg>
    `;
    renderSvg(svg, row.file);
    const size = pngSize(row.file);
    if (size.width !== rowWidth || size.height !== rowHeight) {
      throw new Error(
        `${path.relative(root, row.file)} rendered as ${size.width}x${
          size.height
        }, expected ${rowWidth}x${rowHeight}`,
      );
    }
    console.log(
      `Rendered README screenshot row: ${path.relative(root, row.file)}`,
    );
  });
}

function render(args) {
  const deck = readDeck();
  const platform = args.platform || deck.defaultPlatform || "android";
  const localeList = list(args.locales || args.locale, [
    canonicalLocale(deck.defaultLocale),
  ]);
  const targets = list(
    args.targets,
    captureProfile(platform, args["form-factor"]).targets,
  );
  requireCommand(
    "rsvg-convert",
    "Install librsvg or set rsvg-convert in PATH.",
  );

  for (const rawLocale of localeList) {
    const locale = canonicalLocale(rawLocale);

    for (const target of targets) {
      const spec = outputSpecs[target];
      if (!spec) throw new Error(`Unknown target: ${target}`);
      if (spec.platform && spec.platform !== platform) {
        throw new Error(
          `${target} is for ${spec.platform}, but --platform ${platform} was selected.`,
        );
      }
      if (target === "site" && locale !== "en-US") {
        console.log(
          `Skipped ${spec.label} for ${locale}; website screenshots use ios/en-US only.`,
        );
        continue;
      }

      const profile = captureProfile(platform, spec.profile);
      if (args["form-factor"] && args["form-factor"] !== profile.key)
        throw new Error(
          `Target ${target} requires --form-factor ${profile.key}`,
        );
      const rawDir = rawDirFor(platform, locale, {
        ...args,
        "form-factor": profile.key,
      });
      const outDir = spec.dir(locale, platform);
      mkdirp(outDir);
      screenshotSlides(deck, profile).forEach(({ slide, index }) => {
        const source = sourceForSlide(rawDir, slide, index);
        validateCapture(profile, source.size);
        const svg =
          spec.type === "framed"
            ? renderFramedSvg({
                source,
                spec,
                id: `${target}-${locale}-${slide.id}`,
                kind: profile.kind,
              })
            : spec.type === "site"
              ? renderSiteSvg({
                  platform,
                  locale,
                  slide,
                  source,
                  spec,
                })
              : renderStoreSvg({
                  deck,
                  platform,
                  locale,
                  slide,
                  source,
                  spec,
                });
        const outFile = path.join(outDir, spec.file(slide, index));
        renderSvg(svg, outFile);
        if (profile.foldable && fs.statSync(outFile).size > 8_000_000) {
          throw new Error(
            `${path.relative(root, outFile)} exceeds Google Play's 8 MB limit`,
          );
        }
        const size = pngSize(outFile);
        if (size.width !== spec.width || size.height !== spec.height) {
          throw new Error(
            `${path.relative(root, outFile)} rendered as ${size.width}x${
              size.height
            }, expected ${spec.width}x${spec.height}`,
          );
        }
      });

      renderFeatureGraphic({ deck, locale, target });
      console.log(`Rendered ${spec.label}: ${path.relative(root, outDir)}`);
    }
  }

  if (
    platform === "ios" &&
    targets.includes("appstore") &&
    localeList.some((locale) => canonicalLocale(locale) === "en-US")
  )
    renderReadmeRows(deck);
}

function featureGraphics(args) {
  const deck = readDeck();
  const locales = list(args.locales || args.locale, [
    canonicalLocale(deck.defaultLocale),
  ]).map(canonicalLocale);
  const targets = list(args.targets, Object.keys(featureSpecs));
  for (const target of targets) {
    if (!featureSpecs[target])
      throw new Error(
        `Unknown feature graphics target: ${target}. Use fastlane or googleplay.`,
      );
  }

  const iconFile = path.join(root, "docs", "assets", "sdai.png");
  const size = pngSize(iconFile);
  if (size.width !== 512 || size.height !== 512) {
    throw new Error(
      `${path.relative(root, iconFile)} is ${size.width}x${
        size.height
      }, expected 512x512`,
    );
  }
  requireCommand(
    "rsvg-convert",
    "Install librsvg or set rsvg-convert in PATH.",
  );

  for (const locale of locales) {
    for (const target of targets) {
      renderFeatureGraphic({ deck, locale, target });
      console.log(
        `Rendered ${target} feature graphic for ${locale}${
          target === "fastlane" ? " and copied icon.png" : ""
        }.`,
      );
    }
  }
}

function plan(args) {
  const deck = readDeck();
  const platform = args.platform || deck.defaultPlatform || "android";
  const locale = canonicalLocale(args.locale || deck.defaultLocale);
  const profile = captureProfile(platform, args["form-factor"]);
  const rawDir = rawDirFor(platform, locale, args);

  console.log(`Platform: ${platform}`);
  console.log(`Locale: ${locale}`);
  console.log(`Raw source: ${path.relative(root, rawDir)}`);
  if (profile.foldable) {
    const { width, height, posture } = profile.foldable;
    console.log(
      `Display: ${width}x${height}, ${posture === "fold" ? "folded" : "unfolded"}`,
    );
  }
  console.log("");
  screenshotSlides(deck, profile).forEach(({ slide, index }) => {
    console.log(`${index + 1}. ${slide.id}`);
    console.log(
      `   raw: ${path.relative(root, rawFileFor(rawDir, slide, index))}`,
    );
    if (!profile.foldable) {
      const copy = slideCopy(deck, locale, slide.id);
      console.log(`   headline: ${copy.headline.join(" / ")}`);
      console.log(`   subline: ${copy.subline}`);
    }
  });
}

function all(args) {
  capture(args);
  render(args);
}

function printHelp() {
  console.log(`
Usage:
  node scripts/generate_store_screenshots.mjs plan --platform android --locale en-US
  node scripts/generate_store_screenshots.mjs capture --platform android --locale en-US --package com.shifthackz.aisdv1.app.full.dev
  node scripts/generate_store_screenshots.mjs render --platform android --locale en-US --targets fastlane,googleplay
  node scripts/generate_store_screenshots.mjs feature-graphics --locales en-US,ru,uk --targets fastlane,googleplay
  node scripts/generate_store_screenshots.mjs capture --platform ios --locale uk --device <udid>
  node scripts/generate_store_screenshots.mjs render --platform ios --locale en-US --targets appstore,site

Commands:
  plan              Print the localized screenshot deck and required raw files.
  capture           Drive the real app using native iOS XCTest or Android Maestro.
  render            Render raw simulator captures into store/site marketing screenshots.
  feature-graphics  Render featureGraphic.png and copy the Fastlane icon for selected locales.
  all               Run capture, then render.

Capture options:
  --platform android|ios
  --locale en-US|ru|uk
  --form-factor iphone|duo-outer|duo-inner|ipad|phone|tablet-7|tablet-10|foldable-square|foldable-wide|foldable-outer
  --device <id>             adb device id or xcrun simctl device id.
  --package <id>            Android package id. Defaults to full flavor.
  --flavor playstore|full|foss
  --bundle <id>             iOS bundle id.
  --ios-display <id>        simctl display ID; use 3 for an active Duo inner screen.
  --capture-backend maestro Use legacy Maestro instead of native iOS capture.
  --prepare demo|existing   demo resets/configures A1111 demo mode. existing skips setup.
  --section appearance      Retake the Settings view in an existing deck.
  --keep-state              Do not clear app state before capture.
  --no-light-theme          Do not force the simulator/emulator into light appearance.
  --dry-run                 Only write the Maestro flow.

Render options:
  --targets fastlane,googleplay,appstore,site,appstore-duo-outer,appstore-duo-inner,appstore-ipad,googleplay-tablet-7,googleplay-tablet-10,googleplay-foldable-square,googleplay-foldable-wide,googleplay-foldable-outer
  --raw-dir <path>          Raw simulator screenshot directory.
  --locales en-US,ru,uk     Render multiple locales for the same platform.

Feature graphics options:
  --targets fastlane,googleplay  Defaults to both targets.
  --locale en-US|ru|uk           Defaults to the deck locale.
  --locales en-US,ru,uk          Render multiple locales.

Notes:
  - Render never falls back to existing fastlane screenshots.
  - Raw screenshots must come from capture and live in docs/screenshots/raw/<platform>/<locale>/.
  - Website screenshots are generated from iOS en-US only.
  - README screenshot rows are generated from iOS en-US App Store screenshots.
  - Maestro is required for Android capture: https://docs.maestro.dev/maestro-cli/how-to-install-maestro-cli
`);
}

const args = parseArgs(process.argv.slice(2));
const command = args._[0] || "help";

try {
  if (command === "plan") plan(args);
  else if (command === "capture") capture(args);
  else if (command === "render") render(args);
  else if (command === "feature-graphics") featureGraphics(args);
  else if (command === "all") all(args);
  else {
    printHelp();
    if (command !== "help" && command !== "--help" && command !== "-h")
      process.exitCode = 1;
  }
} catch (error) {
  console.error(`\n${error.message}`);
  process.exitCode = 1;
}
