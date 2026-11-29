import path from "node:path";

/** Capture families remain separate so phone UI can never silently fill tablet slots. */
export const profiles = {
  iphone: { platform: "ios", kind: "phone", targets: ["appstore", "site"] },
  "duo-outer": {
    platform: "ios",
    kind: "phone",
    targets: ["appstore-duo-outer"],
  },
  "duo-inner": {
    platform: "ios",
    kind: "foldable",
    targets: ["appstore-duo-inner"],
  },
  ipad: { platform: "ios", kind: "tablet", targets: ["appstore-ipad"] },
  phone: {
    platform: "android",
    kind: "phone",
    targets: ["fastlane", "googleplay"],
  },
  "tablet-7": {
    platform: "android",
    kind: "tablet",
    targets: ["googleplay-tablet-7"],
  },
  "tablet-10": {
    platform: "android",
    kind: "tablet",
    targets: ["googleplay-tablet-10"],
  },
  "foldable-square": {
    platform: "android",
    kind: "foldable",
    targets: ["googleplay-foldable-square"],
    slides: ["create", "settings"],
    foldable: { posture: "unfold", width: 2106, height: 2106 },
  },
  "foldable-wide": {
    platform: "android",
    kind: "foldable",
    targets: ["googleplay-foldable-wide"],
    slides: ["gallery", "open"],
    foldable: { posture: "unfold", width: 2688, height: 2016 },
  },
  "foldable-outer": {
    platform: "android",
    kind: "foldable",
    targets: ["googleplay-foldable-outer"],
    slides: ["controls", "providers"],
    foldable: { posture: "fold", width: 1260, height: 2016 },
  },
};

export function captureProfile(platform, name) {
  const key = name || (platform === "ios" ? "iphone" : "phone");
  const profile = profiles[key];
  if (!profile || profile.platform !== platform) {
    throw new Error(`Invalid --form-factor ${key} for ${platform}`);
  }
  return { ...profile, key };
}

export function additionalOutputSpecs(root) {
  const apple = (key, label, width, height, folder) => ({
    label,
    width,
    height,
    type: "store",
    platform: "ios",
    profile: key,
    dir: (locale) =>
      path.join(root, "docs/screenshots/appstore", locale, folder),
    file: (slide, index) =>
      `${String(index + 1).padStart(2, "0")}-${slide.id}.png`,
  });
  const tablet = (key, folder) => ({
    label: `Google Play ${key}`,
    width: key === "tablet-7" ? 1080 : 1920,
    height: key === "tablet-7" ? 1920 : 1080,
    type: "framed",
    platform: "android",
    profile: key,
    dir: (locale) =>
      path.join(root, "docs/screenshots/googleplay", locale, folder),
    file: (slide, index) =>
      `${String(index + 1).padStart(2, "0")}-${slide.id}.png`,
  });
  const foldables = Object.entries(profiles)
    .filter(([, profile]) => profile.foldable)
    .map(([key, profile]) => [
      profile.targets[0],
      {
        label: `Google Play ${key}`,
        width: profile.foldable.width,
        height: profile.foldable.height,
        type: "framed",
        platform: "android",
        profile: key,
        dir: (locale) =>
          path.join(
            root,
            "docs/screenshots/googleplay",
            locale,
            "foldableScreenshots",
          ),
        file: (slide, index) =>
          `${String(index + 1).padStart(2, "0")}-${slide.id}-${key}.png`,
      },
    ]);
  return {
    "appstore-duo-outer": apple(
      "duo-outer",
      "iPhone Duo outer",
      1398,
      2034,
      "iphone-duo-outer",
    ),
    "appstore-duo-inner": apple(
      "duo-inner",
      "iPhone Duo inner",
      2853,
      2007,
      "iphone-duo-inner",
    ),
    "appstore-ipad": apple("ipad", "iPad 13-inch", 2064, 2752, "ipad-13"),
    "googleplay-tablet-7": tablet("tablet-7", "sevenInchScreenshots"),
    "googleplay-tablet-10": tablet("tablet-10", "tenInchScreenshots"),
    ...Object.fromEntries(foldables),
  };
}

/** Reject captures whose dimensions do not match the intended device and posture. */
export function validateCapture(profile, size) {
  if (profile.foldable) {
    const { width, height } = profile.foldable;
    if (size.width !== width || size.height !== height) {
      throw new Error(
        `${profile.key} capture is ${size.width}x${size.height}; expected ${width}x${height}`,
      );
    }
    return;
  }
  const ratio = size.width / size.height;
  const limits = {
    iphone: [0.44, 0.49],
    phone: [0.43, 0.65],
    "duo-outer": [0.68, 0.7],
    "duo-inner": [1.4, 1.44],
    ipad: [0.74, 0.76],
    "tablet-7": [0.6, 0.65],
    "tablet-10": [1.55, 1.65],
  }[profile.key];
  if (ratio < limits[0] || ratio > limits[1]) {
    throw new Error(
      `${profile.key} capture is ${size.width}x${size.height}; wrong device or orientation`,
    );
  }
}
